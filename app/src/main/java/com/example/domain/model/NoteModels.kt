package com.example.domain.model

import com.example.security.KeystoreManager
import kotlinx.serialization.Serializable

@Serializable
enum class NoteCategory(val displayName: String) {
  GENERAL("General"),
  CREDENTIALS("Credentials"),
  FINANCIAL("Financial"),
  IDENTITY("Identity"),
  LEGAL("Legal"),
  PERSONAL("Personal"),
  WORK("Work"),
}

@Serializable
data class NoteAttachmentMeta(
  val id: String,
  val fileName: String,
  val mimeType: String,
  val sizeBytes: Long,
  val encryptedFileName: String,
  val addedAt: Long,
)

/**
 * Serialized and encrypted with AES-256-GCM (NOTE_DATA_KEY) before database persistence.
 * When [isIndividuallyLocked] is true, sensitive fields live inside [innerEncryptedPayloadB64]
 * encrypted with a per-note PBKDF2-derived key.
 */
@Serializable
data class EncryptedNotePayloadModel(
  val title: String,
  val content: String,
  val category: NoteCategory = NoteCategory.GENERAL,
  val folder: String = "Default",
  val tags: List<String> = emptyList(),
  val attachments: List<NoteAttachmentMeta> = emptyList(),
  val isIndividuallyLocked: Boolean = false,
  val innerEncryptedPayloadB64: String? = null,
  val innerIvB64: String? = null,
)

@Serializable
data class InnerLockedNoteContent(
  val title: String,
  val content: String,
  val category: NoteCategory,
  val folder: String,
  val tags: List<String>,
  val attachments: List<NoteAttachmentMeta>,
)

data class DecryptedNote(
  val id: String,
  val vaultType: VaultType,
  val title: String,
  val content: String,
  val category: NoteCategory,
  val folder: String,
  val tags: List<String>,
  val attachments: List<NoteAttachmentMeta>,
  val isPinned: Boolean,
  val isFavorite: Boolean,
  val isArchived: Boolean,
  val isTrashed: Boolean,
  val isIndividuallyLocked: Boolean,
  val isInnerUnlocked: Boolean,
  val lockSaltB64: String?,
  val createdAt: Long,
  val updatedAt: Long,
  val trashedAt: Long?,
)

enum class PasswordStrengthLevel(val label: String) {
  EMPTY("Not entered"),
  TOO_SHORT("Too Short"),
  WEAK("Weak"),
  FAIR("Fair"),
  STRONG("Strong"),
  EXCELLENT("Very Strong"),
}

data class PasswordStrength(
  val score: Float,
  val level: PasswordStrengthLevel,
  val meetsMinimum: Boolean,
  val feedback: String,
)

data class VaultStats(
  val activeCount: Int = 0,
  val pinnedCount: Int = 0,
  val favoriteCount: Int = 0,
  val archivedCount: Int = 0,
  val trashedCount: Int = 0,
  val lockedNotesCount: Int = 0,
  val folders: List<String> = listOf("Default"),
  val tags: List<String> = emptyList(),
)

data class SecurityPosture(
  val aesGcmActive: Boolean,
  val sqlCipherEnabled: Boolean,
  val keystoreCapabilities: KeystoreManager.KeystoreCapabilities,
  val biometricHardwareSupported: Boolean,
  val biometricEnabled: Boolean,
  val biometricStatusDetail: String,
  val deviceCredentialFallbackEnabled: Boolean,
  val autoLockTimeout: AutoLockTimeout,
  val flagSecureEnforced: Boolean,
  val privacyOverlayEnabled: Boolean,
  val offlineModeVerified: Boolean,
  val allowBackupDisabled: Boolean,
  val lastBackupTimestamp: Long?,
  val hiddenVaultConfigured: Boolean,
  val rootIndicatorsDetected: Boolean,
  val rootReasons: List<String>,
  val debuggerAttached: Boolean,
  val isDebuggableBuild: Boolean,
  val isEmulator: Boolean,
  val signingCertSha256: String,
  val warnings: List<String>,
)

enum class NotesFilterTab(val label: String) {
  ALL("All"),
  PINNED("Pinned"),
  FAVORITES("Favorites"),
  FOLDERS("Folders"),
  ARCHIVE("Archive"),
  TRASH("Trash"),
}
