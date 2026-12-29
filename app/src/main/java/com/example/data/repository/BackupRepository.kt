package com.example.data.repository

import android.content.Context
import com.example.domain.model.EncryptedNotePayloadModel
import com.example.domain.model.NoteAttachmentMeta
import com.example.domain.model.NoteCategory
import com.example.security.CryptoEngine
import com.example.security.VaultHeaderStore
import java.io.File
import java.nio.charset.StandardCharsets
import java.security.GeneralSecurityException
import java.util.UUID
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

/**
 * Offline encrypted backup & restore engine (.bvbk).
 * - User-defined backup password (>= 12 chars)
 * - PBKDF2-HMAC-SHA256 (310,000 iterations) with random 32-byte salt
 * - AES-256-GCM authenticated encryption with AAD header binding
 * - Rejects wrong passwords and any bit-level corruption cleanly
 */
class BackupRepository(
  private val context: Context,
  private val sessionManager: VaultSessionManager,
  private val notesRepository: NotesRepository,
) {

  @Serializable
  data class BackupEnvelope(
    val magic: String = MAGIC_HEADER,
    val version: Int = BACKUP_VERSION,
    val saltB64: String,
    val kdfIterations: Int,
    val ivB64: String,
    val ciphertextB64: String,
  )

  @Serializable
  data class BackupNoteRecord(
    val id: String,
    val title: String,
    val content: String,
    val category: NoteCategory,
    val folder: String,
    val tags: List<String>,
    val isPinned: Boolean,
    val isFavorite: Boolean,
    val isArchived: Boolean,
    val isTrashed: Boolean,
    val isIndividuallyLocked: Boolean,
    val lockSaltB64: String?,
    val lockedOuterPayload: EncryptedNotePayloadModel?,
    val attachments: List<BackupAttachmentBlob>,
    val createdAt: Long,
    val updatedAt: Long,
  )

  @Serializable
  data class BackupAttachmentBlob(
    val meta: NoteAttachmentMeta,
    val dataB64: String,
  )

  @Serializable
  data class BackupPayload(
    val exportedAtMs: Long,
    val vaultType: String,
    val customFolders: List<String>,
    val notes: List<BackupNoteRecord>,
  )

  data class RestoreSummary(
    val restoredNotesCount: Int,
    val skippedLockedNotesCount: Int,
  )

  private val json = Json {
    ignoreUnknownKeys = true
    prettyPrint = false
  }

  suspend fun exportEncryptedBackupBytes(backupPassword: CharArray): Result<ByteArray> =
    withContext(Dispatchers.IO) {
      val session =
        sessionManager.requireSession()
          ?: return@withContext Result.failure(IllegalStateException("Vault must be unlocked."))
      try {
        require(backupPassword.size >= CryptoEngine.MIN_MASTER_PASSWORD_LENGTH) {
          "Backup password must be at least ${CryptoEngine.MIN_MASTER_PASSWORD_LENGTH} characters."
        }

        val notesResult = notesRepository.getNotesOnceStrict()
        if (notesResult.isFailure) {
          return@withContext Result.failure(
            notesResult.exceptionOrNull() ?: IllegalStateException("Cannot read notes.")
          )
        }
        val decryptedNotes = notesResult.getOrThrow()
        val entities = session.database.noteDao().getAllOnce().associateBy { it.id }

        val backupRecords =
          decryptedNotes.map { note ->
            val entity = entities[note.id]
            if (note.isIndividuallyLocked && !note.isInnerUnlocked && entity != null) {
              // Preserve double-encrypted outer payload even if individual note wasn't unlocked
              val aad =
                "BLACKVAULT_NOTE_V1|${session.vaultType.name}|${entity.id}|${entity.updatedAt}"
                  .toByteArray(StandardCharsets.UTF_8)
              val outerPlain =
                CryptoEngine.decryptAesGcm(
                  key = session.subkeys.noteDataKey,
                  iv = VaultHeaderStore.b64Decode(entity.payloadIvB64),
                  ciphertext = VaultHeaderStore.b64Decode(entity.encryptedPayloadB64),
                  aad = aad,
                )
              val outerModel =
                json.decodeFromString<EncryptedNotePayloadModel>(
                  String(outerPlain, StandardCharsets.UTF_8)
                )
              outerPlain.fill(0)
              BackupNoteRecord(
                id = note.id,
                title = note.title,
                content = "",
                category = note.category,
                folder = note.folder,
                tags = emptyList(),
                isPinned = note.isPinned,
                isFavorite = note.isFavorite,
                isArchived = note.isArchived,
                isTrashed = note.isTrashed,
                isIndividuallyLocked = true,
                lockSaltB64 = note.lockSaltB64,
                lockedOuterPayload = outerModel,
                attachments = emptyList(),
                createdAt = note.createdAt,
                updatedAt = note.updatedAt,
              )
            } else {
              val attBlobs =
                note.attachments.mapNotNull { meta ->
                  val bytes = notesRepository.decryptAttachmentBytes(note.id, meta).getOrNull()
                  bytes?.let {
                    val b64 = VaultHeaderStore.b64Encode(it)
                    it.fill(0)
                    BackupAttachmentBlob(meta = meta, dataB64 = b64)
                  }
                }
              BackupNoteRecord(
                id = note.id,
                title = note.title,
                content = note.content,
                category = note.category,
                folder = note.folder,
                tags = note.tags,
                isPinned = note.isPinned,
                isFavorite = note.isFavorite,
                isArchived = note.isArchived,
                isTrashed = note.isTrashed,
                isIndividuallyLocked = false,
                lockSaltB64 = null,
                lockedOuterPayload = null,
                attachments = attBlobs,
                createdAt = note.createdAt,
                updatedAt = note.updatedAt,
              )
            }
          }

        val prefs = sessionManager.preferences.value
        val folders =
          if (session.vaultType == com.example.domain.model.VaultType.HIDDEN) {
            prefs.hiddenCustomFolders
          } else {
            prefs.customFolders
          }
        val payload =
          BackupPayload(
            exportedAtMs = System.currentTimeMillis(),
            vaultType = session.vaultType.name,
            customFolders = folders,
            notes = backupRecords,
          )
        val payloadBytes = json.encodeToString(payload).toByteArray(StandardCharsets.UTF_8)

        val salt = CryptoEngine.randomBytes(CryptoEngine.SALT_SIZE_BYTES)
        val iterations = CryptoEngine.DEFAULT_PBKDF2_ITERATIONS
        val key = CryptoEngine.deriveKekPbkdf2(backupPassword, salt, iterations)
        val saltB64 = VaultHeaderStore.b64Encode(salt)
        val cipherPayload =
          CryptoEngine.encryptAesGcm(
            key = key,
            plaintext = payloadBytes,
            aad = backupAad(saltB64, iterations),
          )
        key.fill(0)
        payloadBytes.fill(0)

        val envelope =
          BackupEnvelope(
            magic = MAGIC_HEADER,
            version = BACKUP_VERSION,
            saltB64 = saltB64,
            kdfIterations = iterations,
            ivB64 = VaultHeaderStore.b64Encode(cipherPayload.iv),
            ciphertextB64 = VaultHeaderStore.b64Encode(cipherPayload.ciphertext),
          )

        sessionManager.updatePreferences {
          it.copy(lastBackupTimestamp = System.currentTimeMillis())
        }

        Result.success(json.encodeToString(envelope).toByteArray(StandardCharsets.UTF_8))
      } catch (e: Exception) {
        Result.failure(e)
      } finally {
        CryptoEngine.wipeChars(backupPassword)
      }
    }

  suspend fun restoreEncryptedBackupBytes(
    backupBytes: ByteArray,
    backupPassword: CharArray,
  ): Result<RestoreSummary> =
    withContext(Dispatchers.IO) {
      val session =
        sessionManager.requireSession()
          ?: return@withContext Result.failure(IllegalStateException("Vault must be unlocked."))
      try {
        val envelope =
          try {
            json.decodeFromString<BackupEnvelope>(String(backupBytes, StandardCharsets.UTF_8))
          } catch (_: Exception) {
            return@withContext Result.failure(
              IllegalArgumentException("Invalid or corrupted backup file format.")
            )
          }

        if (envelope.magic != MAGIC_HEADER || envelope.version != BACKUP_VERSION) {
          return@withContext Result.failure(
            IllegalArgumentException("Unsupported backup version or corrupted header.")
          )
        }

        val salt = VaultHeaderStore.b64Decode(envelope.saltB64)
        val iv = VaultHeaderStore.b64Decode(envelope.ivB64)
        val ciphertext = VaultHeaderStore.b64Decode(envelope.ciphertextB64)
        val key = CryptoEngine.deriveKekPbkdf2(backupPassword, salt, envelope.kdfIterations)

        val plainBytes =
          try {
            CryptoEngine.decryptAesGcm(
              key = key,
              iv = iv,
              ciphertext = ciphertext,
              aad = backupAad(envelope.saltB64, envelope.kdfIterations),
            )
          } catch (_: GeneralSecurityException) {
            return@withContext Result.failure(
              SecurityException("Wrong backup password or corrupted backup integrity tag.")
            )
          } finally {
            key.fill(0)
          }

        val payload =
          try {
            json.decodeFromString<BackupPayload>(String(plainBytes, StandardCharsets.UTF_8))
          } catch (_: Exception) {
            return@withContext Result.failure(
              IllegalArgumentException("Backup payload is corrupted.")
            )
          } finally {
            plainBytes.fill(0)
          }

        // Merge custom folders
        if (payload.customFolders.isNotEmpty()) {
          sessionManager.updatePreferences { prefs ->
            if (session.vaultType == com.example.domain.model.VaultType.HIDDEN) {
              prefs.copy(
                hiddenCustomFolders = (prefs.hiddenCustomFolders + payload.customFolders).distinct()
              )
            } else {
              prefs.copy(customFolders = (prefs.customFolders + payload.customFolders).distinct())
            }
          }
        }

        var restored = 0
        var skippedLocked = 0
        for (record in payload.notes) {
          if (record.isIndividuallyLocked && record.lockedOuterPayload != null) {
            // Re-wrap preserved double-encrypted note under active vault key
            val newId = record.id.ifEmpty { UUID.randomUUID().toString() }
            val outerBytes =
              json.encodeToString(record.lockedOuterPayload).toByteArray(StandardCharsets.UTF_8)
            val aad =
              "BLACKVAULT_NOTE_V1|${session.vaultType.name}|$newId|${record.updatedAt}"
                .toByteArray(StandardCharsets.UTF_8)
            val reCipher =
              CryptoEngine.encryptAesGcm(
                key = session.subkeys.noteDataKey,
                plaintext = outerBytes,
                aad = aad,
              )
            outerBytes.fill(0)
            session.database
              .noteDao()
              .upsert(
                com.example.data.local.EncryptedNoteEntity(
                  id = newId,
                  vaultScope = session.vaultType.name,
                  isPinned = record.isPinned,
                  isFavorite = record.isFavorite,
                  isArchived = record.isArchived,
                  isTrashed = record.isTrashed,
                  isLocked = true,
                  createdAt = record.createdAt,
                  updatedAt = record.updatedAt,
                  trashedAt = if (record.isTrashed) record.updatedAt else null,
                  encryptedPayloadB64 = VaultHeaderStore.b64Encode(reCipher.ciphertext),
                  payloadIvB64 = VaultHeaderStore.b64Encode(reCipher.iv),
                  lockSaltB64 = record.lockSaltB64,
                )
              )
            restored++
          } else if (record.isIndividuallyLocked) {
            skippedLocked++
          } else {
            val restoredAttachments =
              record.attachments.mapNotNull { blob ->
                val raw = VaultHeaderStore.b64Decode(blob.dataB64)
                notesRepository
                  .encryptAndSaveAttachment(
                    noteId = record.id,
                    fileName = blob.meta.fileName,
                    mimeType = blob.meta.mimeType,
                    rawBytes = raw,
                  )
                  .getOrNull()
              }
            val saveRes =
              notesRepository.saveNote(
                existingId = record.id,
                title = record.title,
                content = record.content,
                category = record.category,
                folder = record.folder,
                tags = record.tags,
                attachments = restoredAttachments,
                isPinned = record.isPinned,
                isFavorite = record.isFavorite,
                isArchived = record.isArchived,
              )
            if (saveRes.isSuccess) {
              if (record.isTrashed) {
                notesRepository.moveToTrash(record.id)
              }
              restored++
            }
          }
        }

        Result.success(
          RestoreSummary(
            restoredNotesCount = restored,
            skippedLockedNotesCount = skippedLocked,
          )
        )
      } catch (e: Exception) {
        Result.failure(e)
      } finally {
        CryptoEngine.wipeChars(backupPassword)
      }
    }

  companion object {
    const val MAGIC_HEADER = "BVBK01"
    const val BACKUP_VERSION = 1

    private fun backupAad(saltB64: String, iterations: Int): ByteArray =
      "BLACKVAULT_BACKUP_V1|$iterations|$saltB64".toByteArray(StandardCharsets.UTF_8)
  }
}
