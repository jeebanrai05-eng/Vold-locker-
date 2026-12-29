package com.example.security

import com.example.domain.model.PasswordStrength
import com.example.domain.model.PasswordStrengthLevel
import java.nio.ByteBuffer
import java.nio.CharBuffer
import java.nio.charset.StandardCharsets
import java.security.GeneralSecurityException
import java.security.MessageDigest
import java.security.SecureRandom
import java.util.Arrays
import javax.crypto.Cipher
import javax.crypto.Mac
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

/**
 * Core cryptographic engine using standard JCA/JCE primitives only:
 * - AES-256-GCM authenticated encryption with 96-bit random nonce and 128-bit auth tag
 * - PBKDF2-HMAC-SHA256 key derivation
 * - HKDF-SHA256 (RFC 5869) subkey separation
 * - SecureRandom CSPRNG
 */
object CryptoEngine {

  const val AES_KEY_SIZE_BYTES = 32
  const val GCM_IV_SIZE_BYTES = 12
  const val GCM_TAG_BITS = 128
  const val SALT_SIZE_BYTES = 32
  const val NOTE_SALT_SIZE_BYTES = 16
  const val DEFAULT_PBKDF2_ITERATIONS = 310_000
  const val NOTE_LOCK_PBKDF2_ITERATIONS = 100_000
  const val MIN_MASTER_PASSWORD_LENGTH = 12

  private val secureRandom = SecureRandom()

  data class CipherPayload(
    val iv: ByteArray,
    val ciphertext: ByteArray,
  ) {
    override fun equals(other: Any?): Boolean {
      if (this === other) return true
      if (other !is CipherPayload) return false
      return iv.contentEquals(other.iv) && ciphertext.contentEquals(other.ciphertext)
    }

    override fun hashCode(): Int {
      var result = iv.contentHashCode()
      result = 31 * result + ciphertext.contentHashCode()
      return result
    }
  }

  data class DerivedSubkeys(
    val dbKey: ByteArray,
    val noteDataKey: ByteArray,
    val integrityKey: ByteArray,
  ) {
    fun wipe() {
      dbKey.fill(0)
      noteDataKey.fill(0)
      integrityKey.fill(0)
    }
  }

  fun randomBytes(length: Int): ByteArray {
    require(length > 0) { "Length must be positive" }
    val out = ByteArray(length)
    secureRandom.nextBytes(out)
    return out
  }

  fun deriveKekPbkdf2(
    password: CharArray,
    salt: ByteArray,
    iterations: Int = DEFAULT_PBKDF2_ITERATIONS,
  ): ByteArray {
    require(password.isNotEmpty()) { "Password must not be empty" }
    require(salt.size >= 16) { "Salt must be at least 16 bytes" }
    require(iterations >= 10_000) { "Iterations below minimum floor" }

    val spec = PBEKeySpec(password, salt, iterations, AES_KEY_SIZE_BYTES * 8)
    val factory = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
    return try {
      factory.generateSecret(spec).encoded
    } finally {
      spec.clearPassword()
    }
  }

  /**
   * RFC 5869 HKDF-SHA256 Extract + Expand to cryptographically separate subkeys from VMK.
   */
  fun hkdfSha256(
    ikm: ByteArray,
    salt: ByteArray,
    info: ByteArray,
    outputLength: Int = AES_KEY_SIZE_BYTES,
  ): ByteArray {
    val effectiveSalt = if (salt.isEmpty()) ByteArray(32) else salt
    val extractMac = Mac.getInstance("HmacSHA256")
    extractMac.init(SecretKeySpec(effectiveSalt, "HmacSHA256"))
    val prk = extractMac.doFinal(ikm)

    val result = ByteArray(outputLength)
    var t = ByteArray(0)
    var offset = 0
    var counter = 1

    try {
      while (offset < outputLength) {
        val expandMac = Mac.getInstance("HmacSHA256")
        expandMac.init(SecretKeySpec(prk, "HmacSHA256"))
        expandMac.update(t)
        expandMac.update(info)
        expandMac.update(counter.toByte())
        t = expandMac.doFinal()
        val toCopy = minOf(t.size, outputLength - offset)
        System.arraycopy(t, 0, result, offset, toCopy)
        offset += toCopy
        counter++
      }
      return result
    } finally {
      prk.fill(0)
      t.fill(0)
    }
  }

  fun deriveVaultSubkeys(vmk: ByteArray, vaultSalt: ByteArray): DerivedSubkeys {
    require(vmk.size == AES_KEY_SIZE_BYTES) { "Invalid VMK size" }
    val dbKey =
      hkdfSha256(
        ikm = vmk,
        salt = vaultSalt,
        info = "BLACKVAULT:SQLCIPHER_DB_KEY:v1".toByteArray(StandardCharsets.UTF_8),
      )
    val noteDataKey =
      hkdfSha256(
        ikm = vmk,
        salt = vaultSalt,
        info = "BLACKVAULT:NOTE_AES_GCM_KEY:v1".toByteArray(StandardCharsets.UTF_8),
      )
    val integrityKey =
      hkdfSha256(
        ikm = vmk,
        salt = vaultSalt,
        info = "BLACKVAULT:HEADER_HMAC_KEY:v1".toByteArray(StandardCharsets.UTF_8),
      )
    return DerivedSubkeys(dbKey = dbKey, noteDataKey = noteDataKey, integrityKey = integrityKey)
  }

  fun encryptAesGcm(
    key: ByteArray,
    plaintext: ByteArray,
    aad: ByteArray? = null,
  ): CipherPayload {
    require(key.size == AES_KEY_SIZE_BYTES) { "AES-256 key required" }
    val iv = randomBytes(GCM_IV_SIZE_BYTES)
    val cipher = Cipher.getInstance("AES/GCM/NoPadding")
    val keySpec = SecretKeySpec(key, "AES")
    val gcmSpec = GCMParameterSpec(GCM_TAG_BITS, iv)
    cipher.init(Cipher.ENCRYPT_MODE, keySpec, gcmSpec)
    if (aad != null && aad.isNotEmpty()) {
      cipher.updateAAD(aad)
    }
    val ciphertext = cipher.doFinal(plaintext)
    return CipherPayload(iv = iv, ciphertext = ciphertext)
  }

  @Throws(GeneralSecurityException::class)
  fun decryptAesGcm(
    key: ByteArray,
    iv: ByteArray,
    ciphertext: ByteArray,
    aad: ByteArray? = null,
  ): ByteArray {
    require(key.size == AES_KEY_SIZE_BYTES) { "AES-256 key required" }
    require(iv.size == GCM_IV_SIZE_BYTES) { "Invalid GCM IV size" }
    val cipher = Cipher.getInstance("AES/GCM/NoPadding")
    val keySpec = SecretKeySpec(key, "AES")
    val gcmSpec = GCMParameterSpec(GCM_TAG_BITS, iv)
    cipher.init(Cipher.DECRYPT_MODE, keySpec, gcmSpec)
    if (aad != null && aad.isNotEmpty()) {
      cipher.updateAAD(aad)
    }
    return cipher.doFinal(ciphertext)
  }

  fun computeHmacSha256(key: ByteArray, data: ByteArray): ByteArray {
    val mac = Mac.getInstance("HmacSHA256")
    mac.init(SecretKeySpec(key, "HmacSHA256"))
    return mac.doFinal(data)
  }

  fun constantTimeEquals(a: ByteArray, b: ByteArray): Boolean {
    return MessageDigest.isEqual(a, b)
  }

  fun charArrayToUtf8Bytes(chars: CharArray): ByteArray {
    val byteBuffer: ByteBuffer = StandardCharsets.UTF_8.encode(CharBuffer.wrap(chars))
    val bytes = ByteArray(byteBuffer.remaining())
    byteBuffer.get(bytes)
    if (byteBuffer.hasArray()) {
      Arrays.fill(byteBuffer.array(), 0.toByte())
    }
    return bytes
  }

  fun wipe(vararg arrays: ByteArray?) {
    arrays.forEach { it?.fill(0) }
  }

  fun wipeChars(vararg arrays: CharArray?) {
    arrays.forEach { it?.fill('\u0000') }
  }

  fun evaluatePasswordStrength(password: String): PasswordStrength {
    if (password.isEmpty()) {
      return PasswordStrength(
        score = 0f,
        level = PasswordStrengthLevel.EMPTY,
        meetsMinimum = false,
        feedback = "Minimum $MIN_MASTER_PASSWORD_LENGTH characters required.",
      )
    }
    val hasUpper = password.any { it.isUpperCase() }
    val hasLower = password.any { it.isLowerCase() }
    val hasDigit = password.any { it.isDigit() }
    val hasSymbol = password.any { !it.isLetterOrDigit() }

    var poolSize = 0
    if (hasLower) poolSize += 26
    if (hasUpper) poolSize += 26
    if (hasDigit) poolSize += 10
    if (hasSymbol) poolSize += 33
    if (poolSize == 0) poolSize = 26

    val entropyBits = password.length * (kotlin.math.ln(poolSize.toDouble()) / kotlin.math.ln(2.0))
    val meetsMin = password.length >= MIN_MASTER_PASSWORD_LENGTH

    val uniqueChars = password.toSet().size
    val varietyPenalty = if (uniqueChars < 5 && password.length >= 8) 0.5 else 1.0
    val adjustedBits = entropyBits * varietyPenalty

    val (level, score, feedback) =
      when {
        !meetsMin ->
          Triple(
            PasswordStrengthLevel.TOO_SHORT,
            (password.length.toFloat() / MIN_MASTER_PASSWORD_LENGTH).coerceIn(0.05f, 0.28f),
            "Add ${MIN_MASTER_PASSWORD_LENGTH - password.length} more character(s) to meet minimum.",
          )
        adjustedBits < 55.0 ->
          Triple(
            PasswordStrengthLevel.WEAK,
            0.38f,
            "Meets length, but mix character classes or use a longer passphrase.",
          )
        adjustedBits < 75.0 ->
          Triple(
            PasswordStrengthLevel.FAIR,
            0.62f,
            "Acceptable strength. Adding length or symbols increases resilience.",
          )
        adjustedBits < 95.0 ->
          Triple(
            PasswordStrengthLevel.STRONG,
            0.84f,
            "Strong cryptographic passphrase.",
          )
        else ->
          Triple(
            PasswordStrengthLevel.EXCELLENT,
            1.0f,
            "High-entropy master passphrase.",
          )
      }

    return PasswordStrength(
      score = score,
      level = level,
      meetsMinimum = meetsMin,
      feedback = feedback,
    )
  }
}
