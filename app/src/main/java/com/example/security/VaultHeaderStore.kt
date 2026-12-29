package com.example.security

import android.content.Context
import android.util.AtomicFile
import android.util.Base64
import com.example.domain.model.AnimationIntensity
import com.example.domain.model.AutoLockTimeout
import com.example.domain.model.FontScalePreset
import com.example.domain.model.PanicShortcutMode
import com.example.domain.model.VaultType
import java.io.File
import java.nio.charset.StandardCharsets
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

/**
 * Stores vault key-wrapping headers and security preferences atomically in app-private filesDir
 * (explicitly excluded from Android backup & device transfer).
 * Never stores plaintext passwords or unwrapped encryption keys.
 */
class VaultHeaderStore(context: Context) {

  @Serializable
  data class VaultHeader(
    val version: Int = 1,
    val vaultType: VaultType,
    val vaultId: String,
    val saltB64: String,
    val kdfIterations: Int,
    val wrappedVmkB64: String,
    val wrappedVmkIvB64: String,
    val headerHmacB64: String,
    val createdAtMs: Long,
  )

  @Serializable
  data class BiometricWrapRecord(
    val vaultId: String,
    val wrappedVmkB64: String,
    val ivB64: String,
    val allowDeviceCredential: Boolean,
  )

  @Serializable
  data class SecurityPreferences(
    val autoLockTimeout: AutoLockTimeout = AutoLockTimeout.MINUTE_1,
    val biometricEnabled: Boolean = false,
    val deviceCredentialFallback: Boolean = false,
    val screenshotProtectionEnabled: Boolean = !SecurityEnvironmentInspector.isEmulatorEnvironment(),
    val privacyOverlayEnabled: Boolean = true,
    val clearClipboardOnPanic: Boolean = true,
    val notificationPrivacyEnabled: Boolean = true,
    val panicShortcutMode: PanicShortcutMode = PanicShortcutMode.TRIPLE_TAP_HEADER,
    val animationIntensity: AnimationIntensity = AnimationIntensity.BALANCED,
    val reducedMotionEnabled: Boolean = false,
    val fontScalePreset: FontScalePreset = FontScalePreset.STANDARD,
    val autoSaveNotesEnabled: Boolean = true,
    val lastBackupTimestamp: Long? = null,
    val customFolders: List<String> = listOf("Default", "Personal", "Work", "Credentials"),
    val hiddenCustomFolders: List<String> = listOf("Default"),
  )

  private val json = Json {
    ignoreUnknownKeys = true
    prettyPrint = false
  }

  private val metaDir: File = File(context.filesDir, "vault_meta").apply { mkdirs() }
  private val normalHeaderFile = File(metaDir, "vault_primary_header.dat")
  private val hiddenHeaderFile = File(metaDir, "vault_secondary_header.dat")
  private val biometricFile = File(metaDir, "vault_bio_wrap.dat")
  private val prefsFile = File(metaDir, "vault_prefs.dat")

  fun isPrimaryVaultInitialized(): Boolean = normalHeaderFile.exists()

  fun isHiddenVaultInitialized(): Boolean = hiddenHeaderFile.exists()

  fun readHeader(vaultType: VaultType): VaultHeader? {
    val file = headerFileFor(vaultType)
    if (!file.exists()) return null
    return try {
      val raw = String(AtomicFile(file).readFully(), StandardCharsets.UTF_8)
      json.decodeFromString<VaultHeader>(raw)
    } catch (e: Exception) {
      VaultLogger.e("Failed to parse vault header for $vaultType", e)
      null
    }
  }

  fun writeHeader(header: VaultHeader) {
    val file = headerFileFor(header.vaultType)
    writeAtomic(file, json.encodeToString(header))
  }

  fun readBiometricWrap(): BiometricWrapRecord? {
    if (!biometricFile.exists()) return null
    return try {
      val raw = String(AtomicFile(biometricFile).readFully(), StandardCharsets.UTF_8)
      json.decodeFromString<BiometricWrapRecord>(raw)
    } catch (_: Exception) {
      null
    }
  }

  fun writeBiometricWrap(record: BiometricWrapRecord) {
    writeAtomic(biometricFile, json.encodeToString(record))
  }

  fun clearBiometricWrap() {
    if (biometricFile.exists()) {
      biometricFile.delete()
    }
  }

  fun readPreferences(): SecurityPreferences {
    if (!prefsFile.exists()) return SecurityPreferences()
    return try {
      val raw = String(AtomicFile(prefsFile).readFully(), StandardCharsets.UTF_8)
      json.decodeFromString<SecurityPreferences>(raw)
    } catch (_: Exception) {
      SecurityPreferences()
    }
  }

  fun writePreferences(prefs: SecurityPreferences) {
    writeAtomic(prefsFile, json.encodeToString(prefs))
  }

  fun updatePreferences(transform: (SecurityPreferences) -> SecurityPreferences): SecurityPreferences {
    val updated = transform(readPreferences())
    writePreferences(updated)
    return updated
  }

  fun deleteHeader(vaultType: VaultType) {
    val file = headerFileFor(vaultType)
    if (file.exists()) {
      file.delete()
    }
  }

  fun wipeAll() {
    listOf(normalHeaderFile, hiddenHeaderFile, biometricFile, prefsFile).forEach { file ->
      if (file.exists()) file.delete()
    }
  }

  private fun headerFileFor(vaultType: VaultType): File {
    return when (vaultType) {
      VaultType.NORMAL -> normalHeaderFile
      VaultType.HIDDEN -> hiddenHeaderFile
    }
  }

  private fun writeAtomic(file: File, content: String) {
    val atomic = AtomicFile(file)
    val stream = atomic.startWrite()
    try {
      stream.write(content.toByteArray(StandardCharsets.UTF_8))
      atomic.finishWrite(stream)
    } catch (e: Exception) {
      atomic.failWrite(stream)
      throw e
    }
  }

  companion object {
    fun b64Encode(bytes: ByteArray): String = Base64.encodeToString(bytes, Base64.NO_WRAP)

    fun b64Decode(value: String): ByteArray = Base64.decode(value, Base64.NO_WRAP)
  }
}
