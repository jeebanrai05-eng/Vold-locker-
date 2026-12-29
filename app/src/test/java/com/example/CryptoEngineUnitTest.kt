package com.example

import com.example.domain.model.PasswordStrengthLevel
import com.example.security.CryptoEngine
import java.nio.charset.StandardCharsets
import java.security.GeneralSecurityException
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class CryptoEngineUnitTest {

  @Test
  fun `aes gcm encrypts with unique nonces and authenticates aad`() {
    val key = CryptoEngine.randomBytes(CryptoEngine.AES_KEY_SIZE_BYTES)
    val plaintext = "Top secret private key material".toByteArray(StandardCharsets.UTF_8)
    val aad = "BLACKVAULT_NOTE_V1|NORMAL|id-1|1000".toByteArray(StandardCharsets.UTF_8)

    val p1 = CryptoEngine.encryptAesGcm(key, plaintext, aad)
    val p2 = CryptoEngine.encryptAesGcm(key, plaintext, aad)

    assertFalse(p1.iv.contentEquals(p2.iv))
    assertFalse(p1.ciphertext.contentEquals(p2.ciphertext))

    val decrypted = CryptoEngine.decryptAesGcm(key, p1.iv, p1.ciphertext, aad)
    assertArrayEquals(plaintext, decrypted)

    // Wrong AAD must fail authentication
    val wrongAad = "BLACKVAULT_NOTE_V1|NORMAL|id-1|1001".toByteArray(StandardCharsets.UTF_8)
    assertThrows(GeneralSecurityException::class.java) {
      CryptoEngine.decryptAesGcm(key, p1.iv, p1.ciphertext, wrongAad)
    }

    // Tampered ciphertext must fail authentication
    val tampered = p1.ciphertext.copyOf()
    tampered[0] = (tampered[0].toInt() xor 0xFF).toByte()
    assertThrows(GeneralSecurityException::class.java) {
      CryptoEngine.decryptAesGcm(key, p1.iv, tampered, aad)
    }
  }

  @Test
  fun `hkdf produces distinct separated subkeys`() {
    val vmk = CryptoEngine.randomBytes(CryptoEngine.AES_KEY_SIZE_BYTES)
    val salt = "vault-uuid-1234".toByteArray(StandardCharsets.UTF_8)
    val subkeys = CryptoEngine.deriveVaultSubkeys(vmk, salt)

    assertEquals(32, subkeys.dbKey.size)
    assertEquals(32, subkeys.noteDataKey.size)
    assertEquals(32, subkeys.integrityKey.size)
    assertFalse(subkeys.dbKey.contentEquals(subkeys.noteDataKey))
    assertFalse(subkeys.noteDataKey.contentEquals(subkeys.integrityKey))
    assertFalse(subkeys.dbKey.contentEquals(subkeys.integrityKey))
  }

  @Test
  fun `pbkdf2 derives distinct keys for distinct salts`() {
    val salt1 = CryptoEngine.randomBytes(32)
    val salt2 = CryptoEngine.randomBytes(32)
    val k1 = CryptoEngine.deriveKekPbkdf2("Correct-Horse-Battery-99!".toCharArray(), salt1, 10_000)
    val k2 = CryptoEngine.deriveKekPbkdf2("Correct-Horse-Battery-99!".toCharArray(), salt2, 10_000)
    assertFalse(k1.contentEquals(k2))
  }

  @Test
  fun `password strength enforces 12 char minimum and scores entropy`() {
    val short = CryptoEngine.evaluatePasswordStrength("Abc123!")
    assertFalse(short.meetsMinimum)
    assertEquals(PasswordStrengthLevel.TOO_SHORT, short.level)

    val strong = CryptoEngine.evaluatePasswordStrength("Obsidian#Vault!2026#Secure")
    assertTrue(strong.meetsMinimum)
    assertNotEquals(PasswordStrengthLevel.TOO_SHORT, strong.level)
  }
}
