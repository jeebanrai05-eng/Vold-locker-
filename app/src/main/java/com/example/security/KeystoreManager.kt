package com.example.security

import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyInfo
import android.security.keystore.KeyProperties
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec

/**
 * Manages hardware-backed Android Keystore keys for sealing biometric-protected vault keys.
 */
object KeystoreManager {

  private const val ANDROID_KEYSTORE = "AndroidKeyStore"
  const val BIOMETRIC_KEY_ALIAS = "blackvault_biometric_vmk_wrap_v1"

  enum class KeystoreSecurityLevel {
    STRONGBOX,
    TEE_HARDWARE,
    SOFTWARE_ONLY,
    UNAVAILABLE,
  }

  data class KeystoreCapabilities(
    val isAvailable: Boolean,
    val hasStrongBox: Boolean,
    val keyHardwareLevel: KeystoreSecurityLevel,
    val detailText: String,
  )

  fun isKeystoreAvailable(): Boolean {
    return try {
      KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
      true
    } catch (_: Exception) {
      false
    }
  }

  fun hasBiometricKey(): Boolean {
    return try {
      val ks = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
      ks.containsAlias(BIOMETRIC_KEY_ALIAS)
    } catch (_: Exception) {
      false
    }
  }

  fun deleteBiometricKey() {
    try {
      val ks = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
      if (ks.containsAlias(BIOMETRIC_KEY_ALIAS)) {
        ks.deleteEntry(BIOMETRIC_KEY_ALIAS)
      }
    } catch (e: Exception) {
      VaultLogger.w("Could not remove keystore entry: ${e.javaClass.simpleName}")
    }
  }

  /**
   * Generates an auth-per-use AES-256-GCM key inside AndroidKeyStore.
   * Requires user authentication (Strong Biometrics, plus optional Device Credential on API 30+).
   */
  fun generateBiometricKey(
    context: Context,
    allowDeviceCredential: Boolean,
  ): SecretKey {
    deleteBiometricKey()
    val keyGenerator =
      KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEYSTORE)

    val builder =
      KeyGenParameterSpec.Builder(
          BIOMETRIC_KEY_ALIAS,
          KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT,
        )
        .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
        .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
        .setKeySize(256)
        .setUserAuthenticationRequired(true)
        .setInvalidatedByBiometricEnrollment(true)

    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
      val authTypes =
        if (allowDeviceCredential) {
          KeyProperties.AUTH_BIOMETRIC_STRONG or KeyProperties.AUTH_DEVICE_CREDENTIAL
        } else {
          KeyProperties.AUTH_BIOMETRIC_STRONG
        }
      builder.setUserAuthenticationParameters(0, authTypes)
    } else {
      @Suppress("DEPRECATION")
      builder.setUserAuthenticationValidityDurationSeconds(-1)
    }

    if (
      Build.VERSION.SDK_INT >= Build.VERSION_CODES.P &&
        context.packageManager.hasSystemFeature(PackageManager.FEATURE_STRONGBOX_KEYSTORE)
    ) {
      try {
        builder.setIsStrongBoxBacked(true)
        keyGenerator.init(builder.build())
        return keyGenerator.generateKey()
      } catch (_: Exception) {
        // Fallback to TEE if StrongBox cannot allocate or rejects auth parameters
        builder.setIsStrongBoxBacked(false)
      }
    }

    keyGenerator.init(builder.build())
    return keyGenerator.generateKey()
  }

  fun getBiometricKey(): SecretKey? {
    return try {
      val ks = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
      ks.getKey(BIOMETRIC_KEY_ALIAS, null) as? SecretKey
    } catch (_: Exception) {
      null
    }
  }

  fun createEncryptCipherForBiometric(): Cipher? {
    val key = getBiometricKey() ?: return null
    val cipher = Cipher.getInstance("AES/GCM/NoPadding")
    cipher.init(Cipher.ENCRYPT_MODE, key)
    return cipher
  }

  fun createDecryptCipherForBiometric(iv: ByteArray): Cipher? {
    val key = getBiometricKey() ?: return null
    val cipher = Cipher.getInstance("AES/GCM/NoPadding")
    cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(128, iv))
    return cipher
  }

  fun inspectCapabilities(context: Context): KeystoreCapabilities {
    if (!isKeystoreAvailable()) {
      return KeystoreCapabilities(
        isAvailable = false,
        hasStrongBox = false,
        keyHardwareLevel = KeystoreSecurityLevel.UNAVAILABLE,
        detailText = "Android Keystore unavailable on this runtime.",
      )
    }

    val hasStrongBox =
      Build.VERSION.SDK_INT >= Build.VERSION_CODES.P &&
        context.packageManager.hasSystemFeature(PackageManager.FEATURE_STRONGBOX_KEYSTORE)

    val existingKey = getBiometricKey()
    val probeKey: SecretKey? = existingKey ?: createDiagnosticProbeKey()

    if (probeKey == null) {
      return KeystoreCapabilities(
        isAvailable = true,
        hasStrongBox = hasStrongBox,
        keyHardwareLevel = KeystoreSecurityLevel.SOFTWARE_ONLY,
        detailText = "Android Keystore accessible; hardware level unverified.",
      )
    }

    return try {
      val factory = SecretKeyFactory.getInstance(probeKey.algorithm, ANDROID_KEYSTORE)
      val keyInfo = factory.getKeySpec(probeKey, KeyInfo::class.java) as KeyInfo
      val level =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
          when (keyInfo.securityLevel) {
            KeyProperties.SECURITY_LEVEL_STRONGBOX -> KeystoreSecurityLevel.STRONGBOX
            KeyProperties.SECURITY_LEVEL_TRUSTED_ENVIRONMENT -> KeystoreSecurityLevel.TEE_HARDWARE
            else -> KeystoreSecurityLevel.SOFTWARE_ONLY
          }
        } else {
          @Suppress("DEPRECATION")
          if (keyInfo.isInsideSecureHardware) {
            if (hasStrongBox) KeystoreSecurityLevel.STRONGBOX else KeystoreSecurityLevel.TEE_HARDWARE
          } else {
            KeystoreSecurityLevel.SOFTWARE_ONLY
          }
        }

      val desc =
        when (level) {
          KeystoreSecurityLevel.STRONGBOX ->
            "StrongBox Hardware Security Module active for Keystore keys."
          KeystoreSecurityLevel.TEE_HARDWARE ->
            "Trusted Execution Environment (TEE) hardware-backed Keystore active."
          KeystoreSecurityLevel.SOFTWARE_ONLY ->
            "Software-backed Keystore only (no dedicated secure hardware detected)."
          KeystoreSecurityLevel.UNAVAILABLE -> "Keystore unavailable."
        }

      KeystoreCapabilities(
        isAvailable = true,
        hasStrongBox = hasStrongBox,
        keyHardwareLevel = level,
        detailText = desc,
      )
    } catch (_: Exception) {
      KeystoreCapabilities(
        isAvailable = true,
        hasStrongBox = hasStrongBox,
        keyHardwareLevel = KeystoreSecurityLevel.SOFTWARE_ONLY,
        detailText = "Keystore active; hardware backing status could not be queried.",
      )
    }
  }

  private fun createDiagnosticProbeKey(): SecretKey? {
    val probeAlias = "blackvault_probe_key_v1"
    return try {
      val ks = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
      (ks.getKey(probeAlias, null) as? SecretKey)
        ?: run {
          val kg = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEYSTORE)
          kg.init(
            KeyGenParameterSpec.Builder(
                probeAlias,
                KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT,
              )
              .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
              .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
              .setKeySize(256)
              .build()
          )
          kg.generateKey()
        }
    } catch (_: Exception) {
      null
    }
  }

  fun wipeAllKeys() {
    deleteBiometricKey()
    try {
      val ks = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
      if (ks.containsAlias("blackvault_probe_key_v1")) {
        ks.deleteEntry("blackvault_probe_key_v1")
      }
    } catch (_: Exception) {
      // Ignore
    }
  }
}
