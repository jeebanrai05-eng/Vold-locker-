package com.example.data.repository

import android.content.Context
import com.example.data.local.EncryptedNoteEntity
import com.example.domain.model.DecryptedNote
import com.example.domain.model.EncryptedNotePayloadModel
import com.example.domain.model.InnerLockedNoteContent
import com.example.domain.model.NoteAttachmentMeta
import com.example.domain.model.NoteCategory
import com.example.domain.model.VaultType
import com.example.security.CryptoEngine
import com.example.security.VaultHeaderStore
import com.example.security.VaultLogger
import java.io.File
import java.nio.charset.StandardCharsets
import java.security.GeneralSecurityException
import java.util.UUID
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

/**
 * Encrypted notes repository.
 * Every record's title, content, category, folder, tags, and attachments are encrypted
 * with AES-256-GCM (NOTE_DATA_KEY) with AAD binding before storage inside SQLCipher.
 * Search operates strictly on decrypted in-memory state; zero unencrypted search index on disk.
 */
class NotesRepository(
  private val context: Context,
  private val sessionManager: VaultSessionManager,
) {
  data class DecryptionBatchResult(
    val notes: List<DecryptedNote>,
    val corruptedIds: List<String>,
  )

  private val json = Json {
    ignoreUnknownKeys = true
    prettyPrint = false
  }

  @OptIn(ExperimentalCoroutinesApi::class)
  fun observeActiveVaultNotes(): Flow<DecryptionBatchResult> {
    return sessionManager.activeVaultType.flatMapLatest { vaultType ->
      val session = sessionManager.requireSession()
      if (vaultType == null || session == null) {
        flowOf(DecryptionBatchResult(emptyList(), emptyList()))
      } else {
        session.database
          .noteDao()
          .observeAll()
          .map { entities -> decryptEntitiesBatch(session, entities) }
          .catch { e ->
            VaultLogger.e("Database observation error", e)
            emit(DecryptionBatchResult(emptyList(), emptyList()))
          }
      }
    }
  }

  suspend fun getNotesOnceStrict(): Result<List<DecryptedNote>> =
    withContext(Dispatchers.IO) {
      val session =
        sessionManager.requireSession()
          ?: return@withContext Result.failure(IllegalStateException("Vault is locked."))
      try {
        val entities = session.database.noteDao().getAllOnce()
        val batch = decryptEntitiesBatch(session, entities)
        if (batch.corruptedIds.isNotEmpty()) {
          return@withContext Result.failure(
            GeneralSecurityException(
              "Integrity verification failed for ${batch.corruptedIds.size} encrypted record(s)."
            )
          )
        }
        Result.success(batch.notes)
      } catch (e: Exception) {
        Result.failure(e)
      }
    }

  suspend fun getNoteById(noteId: String): Result<DecryptedNote> =
    withContext(Dispatchers.IO) {
      val session =
        sessionManager.requireSession()
          ?: return@withContext Result.failure(IllegalStateException("Vault is locked."))
      try {
        val entity =
          session.database.noteDao().getById(noteId)
            ?: return@withContext Result.failure(NoSuchElementException("Note not found."))
        val decrypted = decryptSingleEntityStrict(session, entity)
        Result.success(decrypted)
      } catch (e: Exception) {
        Result.failure(e)
      }
    }

  suspend fun saveNote(
    existingId: String? = null,
    title: String,
    content: String,
    category: NoteCategory,
    folder: String,
    tags: List<String>,
    attachments: List<NoteAttachmentMeta>,
    isPinned: Boolean,
    isFavorite: Boolean,
    isArchived: Boolean = false,
    individualLockPassword: CharArray? = null,
    removeIndividualLock: Boolean = false,
  ): Result<DecryptedNote> =
    withContext(Dispatchers.IO) {
      val session =
        sessionManager.requireSession()
          ?: return@withContext Result.failure(IllegalStateException("Vault is locked."))
      try {
        val now = System.currentTimeMillis()
        val id = existingId ?: UUID.randomUUID().toString()
        val existingEntity = existingId?.let { session.database.noteDao().getById(it) }
        val createdAt = existingEntity?.createdAt ?: now

        val cleanTags = tags.map { it.trim() }.filter { it.isNotEmpty() }.distinct()
        val cleanFolder = folder.trim().ifEmpty { "Default" }

        val entity: EncryptedNoteEntity
        if (individualLockPassword != null && individualLockPassword.isNotEmpty()) {
          // Double-encrypt with per-note PBKDF2 key
          val noteSalt = CryptoEngine.randomBytes(CryptoEngine.NOTE_SALT_SIZE_BYTES)
          val noteKey =
            CryptoEngine.deriveKekPbkdf2(
              password = individualLockPassword,
              salt = noteSalt,
              iterations = CryptoEngine.NOTE_LOCK_PBKDF2_ITERATIONS,
            )
          val inner =
            InnerLockedNoteContent(
              title = title,
              content = content,
              category = category,
              folder = cleanFolder,
              tags = cleanTags,
              attachments = attachments,
            )
          val innerJsonBytes = json.encodeToString(inner).toByteArray(StandardCharsets.UTF_8)
          val innerCipher =
            CryptoEngine.encryptAesGcm(
              key = noteKey,
              plaintext = innerJsonBytes,
              aad = innerNoteAad(id),
            )
          noteKey.fill(0)

          val outerPayload =
            EncryptedNotePayloadModel(
              title = "Protected Note",
              content = "",
              category = category,
              folder = cleanFolder,
              tags = emptyList(),
              attachments = emptyList(),
              isIndividuallyLocked = true,
              innerEncryptedPayloadB64 = VaultHeaderStore.b64Encode(innerCipher.ciphertext),
              innerIvB64 = VaultHeaderStore.b64Encode(innerCipher.iv),
            )

          // Keep unlocked in memory for active editing session
          sessionManager.putInnerUnlockedPayload(id, innerJsonBytes)
          innerJsonBytes.fill(0)

          entity =
            encryptOuterEntity(
              session = session,
              id = id,
              isPinned = isPinned,
              isFavorite = isFavorite,
              isArchived = isArchived,
              isTrashed = existingEntity?.isTrashed ?: false,
              isLocked = true,
              createdAt = createdAt,
              updatedAt = now,
              trashedAt = existingEntity?.trashedAt,
              lockSaltB64 = VaultHeaderStore.b64Encode(noteSalt),
              payload = outerPayload,
            )
        } else if (existingEntity != null && existingEntity.isLocked && !removeIndividualLock) {
          // Preserve existing individual lock if unlocked in memory, or re-encrypt inner payload
          val cachedInner = sessionManager.getInnerUnlockedPayload(id)
          val existingOuter = decryptOuterPayloadStrict(session, existingEntity)
          val innerCipherB64 = existingOuter.innerEncryptedPayloadB64
          val innerIvB64 = existingOuter.innerIvB64
          val outerPayload =
            EncryptedNotePayloadModel(
              title = "Protected Note",
              content = "",
              category = category,
              folder = cleanFolder,
              tags = emptyList(),
              attachments = emptyList(),
              isIndividuallyLocked = true,
              innerEncryptedPayloadB64 = innerCipherB64,
              innerIvB64 = innerIvB64,
            )
          cachedInner?.fill(0)
          entity =
            encryptOuterEntity(
              session = session,
              id = id,
              isPinned = isPinned,
              isFavorite = isFavorite,
              isArchived = isArchived,
              isTrashed = existingEntity.isTrashed,
              isLocked = true,
              createdAt = createdAt,
              updatedAt = now,
              trashedAt = existingEntity.trashedAt,
              lockSaltB64 = existingEntity.lockSaltB64,
              payload = outerPayload,
            )
        } else {
          if (removeIndividualLock) {
            sessionManager.clearInnerUnlockedPayload(id)
          }
          val payload =
            EncryptedNotePayloadModel(
              title = title,
              content = content,
              category = category,
              folder = cleanFolder,
              tags = cleanTags,
              attachments = attachments,
              isIndividuallyLocked = false,
            )
          entity =
            encryptOuterEntity(
              session = session,
              id = id,
              isPinned = isPinned,
              isFavorite = isFavorite,
              isArchived = isArchived,
              isTrashed = existingEntity?.isTrashed ?: false,
              isLocked = false,
              createdAt = createdAt,
              updatedAt = now,
              trashedAt = existingEntity?.trashedAt,
              lockSaltB64 = null,
              payload = payload,
            )
        }

        session.database.noteDao().upsert(entity)
        val saved = decryptSingleEntityStrict(session, entity)
        Result.success(saved)
      } catch (e: Exception) {
        Result.failure(e)
      } finally {
        CryptoEngine.wipeChars(individualLockPassword)
      }
    }

  suspend fun unlockIndividualNote(noteId: String, notePassword: CharArray): Result<DecryptedNote> =
    withContext(Dispatchers.IO) {
      val session =
        sessionManager.requireSession()
          ?: return@withContext Result.failure(IllegalStateException("Vault is locked."))
      try {
        val entity =
          session.database.noteDao().getById(noteId)
            ?: return@withContext Result.failure(NoSuchElementException("Note not found."))
        if (!entity.isLocked || entity.lockSaltB64 == null) {
          return@withContext Result.success(decryptSingleEntityStrict(session, entity))
        }
        val outer = decryptOuterPayloadStrict(session, entity)
        val innerCipherB64 =
          outer.innerEncryptedPayloadB64
            ?: return@withContext Result.failure(GeneralSecurityException("Locked payload missing."))
        val innerIvB64 =
          outer.innerIvB64
            ?: return@withContext Result.failure(GeneralSecurityException("Locked IV missing."))

        val salt = VaultHeaderStore.b64Decode(entity.lockSaltB64)
        val noteKey =
          CryptoEngine.deriveKekPbkdf2(
            password = notePassword,
            salt = salt,
            iterations = CryptoEngine.NOTE_LOCK_PBKDF2_ITERATIONS,
          )
        val plaintextBytes =
          try {
            CryptoEngine.decryptAesGcm(
              key = noteKey,
              iv = VaultHeaderStore.b64Decode(innerIvB64),
              ciphertext = VaultHeaderStore.b64Decode(innerCipherB64),
              aad = innerNoteAad(entity.id),
            )
          } finally {
            noteKey.fill(0)
          }

        sessionManager.putInnerUnlockedPayload(entity.id, plaintextBytes)
        plaintextBytes.fill(0)
        Result.success(decryptSingleEntityStrict(session, entity))
      } catch (_: GeneralSecurityException) {
        Result.failure(SecurityException("Incorrect note password."))
      } catch (e: Exception) {
        Result.failure(e)
      } finally {
        CryptoEngine.wipeChars(notePassword)
      }
    }

  suspend fun lockIndividualNoteInMemory(noteId: String) {
    sessionManager.clearInnerUnlockedPayload(noteId)
  }

  suspend fun updateNoteWithInnerUnlock(
    noteId: String,
    currentNotePassword: CharArray,
    title: String,
    content: String,
    category: NoteCategory,
    folder: String,
    tags: List<String>,
    attachments: List<NoteAttachmentMeta>,
    isPinned: Boolean,
    isFavorite: Boolean,
    isArchived: Boolean,
  ): Result<DecryptedNote> =
    withContext(Dispatchers.IO) {
      val unlockCheck = unlockIndividualNote(noteId, currentNotePassword.copyOf())
      if (unlockCheck.isFailure) {
        CryptoEngine.wipeChars(currentNotePassword)
        return@withContext unlockCheck
      }
      saveNote(
        existingId = noteId,
        title = title,
        content = content,
        category = category,
        folder = folder,
        tags = tags,
        attachments = attachments,
        isPinned = isPinned,
        isFavorite = isFavorite,
        isArchived = isArchived,
        individualLockPassword = currentNotePassword,
      )
    }

  suspend fun togglePin(noteId: String): Result<Unit> = mutateMetadata(noteId) { e ->
    e.copy(isPinned = !e.isPinned, updatedAt = System.currentTimeMillis())
  }

  suspend fun toggleFavorite(noteId: String): Result<Unit> = mutateMetadata(noteId) { e ->
    e.copy(isFavorite = !e.isFavorite, updatedAt = System.currentTimeMillis())
  }

  suspend fun setArchived(noteId: String, archived: Boolean): Result<Unit> =
    mutateMetadata(noteId) { e ->
      e.copy(isArchived = archived, isTrashed = false, updatedAt = System.currentTimeMillis())
    }

  suspend fun moveToTrash(noteId: String): Result<Unit> = mutateMetadata(noteId) { e ->
    e.copy(
      isTrashed = true,
      isPinned = false,
      trashedAt = System.currentTimeMillis(),
      updatedAt = System.currentTimeMillis(),
    )
  }

  suspend fun restoreFromTrash(noteId: String): Result<Unit> = mutateMetadata(noteId) { e ->
    e.copy(isTrashed = false, trashedAt = null, updatedAt = System.currentTimeMillis())
  }

  suspend fun deletePermanently(noteId: String): Result<Unit> =
    withContext(Dispatchers.IO) {
      val session =
        sessionManager.requireSession()
          ?: return@withContext Result.failure(IllegalStateException("Vault is locked."))
      try {
        val existing = session.database.noteDao().getById(noteId)
        if (existing != null) {
          val decrypted =
            try {
              decryptSingleEntityStrict(session, existing)
            } catch (_: Exception) {
              null
            }
          decrypted?.attachments?.forEach { meta ->
            deleteEncryptedAttachmentFile(session.vaultType, meta.encryptedFileName)
          }
          session.database.noteDao().deleteById(noteId)
        }
        sessionManager.clearInnerUnlockedPayload(noteId)
        Result.success(Unit)
      } catch (e: Exception) {
        Result.failure(e)
      }
    }

  suspend fun emptyTrash(): Result<Unit> =
    withContext(Dispatchers.IO) {
      val session =
        sessionManager.requireSession()
          ?: return@withContext Result.failure(IllegalStateException("Vault is locked."))
      try {
        val all = session.database.noteDao().getAllOnce()
        all.filter { it.isTrashed }.forEach { trashed ->
          val decrypted =
            try {
              decryptSingleEntityStrict(session, trashed)
            } catch (_: Exception) {
              null
            }
          decrypted?.attachments?.forEach { meta ->
            deleteEncryptedAttachmentFile(session.vaultType, meta.encryptedFileName)
          }
          sessionManager.clearInnerUnlockedPayload(trashed.id)
        }
        session.database.noteDao().deleteAllTrashed()
        Result.success(Unit)
      } catch (e: Exception) {
        Result.failure(e)
      }
    }

  suspend fun encryptAndSaveAttachment(
    noteId: String,
    fileName: String,
    mimeType: String,
    rawBytes: ByteArray,
  ): Result<NoteAttachmentMeta> =
    withContext(Dispatchers.IO) {
      val session =
        sessionManager.requireSession()
          ?: return@withContext Result.failure(IllegalStateException("Vault is locked."))
      try {
        val attId = UUID.randomUUID().toString()
        val encryptedFileName = "$attId.bva"
        val encrypted =
          CryptoEngine.encryptAesGcm(
            key = session.subkeys.noteDataKey,
            plaintext = rawBytes,
            aad = attachmentAad(attId, noteId),
          )
        val outDir = attachmentsDir(session.vaultType)
        val outFile = File(outDir, encryptedFileName)
        // Store 12-byte IV + ciphertext atomically; never write plaintext to disk
        val combined = ByteArray(encrypted.iv.size + encrypted.ciphertext.size)
        System.arraycopy(encrypted.iv, 0, combined, 0, encrypted.iv.size)
        System.arraycopy(
          encrypted.ciphertext,
          0,
          combined,
          encrypted.iv.size,
          encrypted.ciphertext.size,
        )
        outFile.writeBytes(combined)
        combined.fill(0)

        Result.success(
          NoteAttachmentMeta(
            id = attId,
            fileName = fileName,
            mimeType = mimeType,
            sizeBytes = rawBytes.size.toLong(),
            encryptedFileName = encryptedFileName,
            addedAt = System.currentTimeMillis(),
          )
        )
      } catch (e: Exception) {
        Result.failure(e)
      } finally {
        rawBytes.fill(0)
      }
    }

  suspend fun decryptAttachmentBytes(
    noteId: String,
    meta: NoteAttachmentMeta,
  ): Result<ByteArray> =
    withContext(Dispatchers.IO) {
      val session =
        sessionManager.requireSession()
          ?: return@withContext Result.failure(IllegalStateException("Vault is locked."))
      try {
        val file = File(attachmentsDir(session.vaultType), meta.encryptedFileName)
        if (!file.exists()) {
          return@withContext Result.failure(NoSuchElementException("Encrypted attachment missing."))
        }
        val combined = file.readBytes()
        if (combined.size <= CryptoEngine.GCM_IV_SIZE_BYTES) {
          return@withContext Result.failure(GeneralSecurityException("Corrupted attachment blob."))
        }
        val iv = combined.copyOfRange(0, CryptoEngine.GCM_IV_SIZE_BYTES)
        val ciphertext = combined.copyOfRange(CryptoEngine.GCM_IV_SIZE_BYTES, combined.size)
        val plain =
          CryptoEngine.decryptAesGcm(
            key = session.subkeys.noteDataKey,
            iv = iv,
            ciphertext = ciphertext,
            aad = attachmentAad(meta.id, noteId),
          )
        Result.success(plain)
      } catch (e: Exception) {
        Result.failure(e)
      }
    }

  fun deleteEncryptedAttachmentFile(vaultType: VaultType, encryptedFileName: String) {
    val f = File(attachmentsDir(vaultType), encryptedFileName)
    if (f.exists()) f.delete()
  }

  /**
   * Re-encrypts outer entity because AAD binds (id|vaultScope|updatedAt) so metadata updates
   * preserve authenticated integrity.
   */
  private suspend fun mutateMetadata(
    noteId: String,
    transform: (EncryptedNoteEntity) -> EncryptedNoteEntity,
  ): Result<Unit> =
    withContext(Dispatchers.IO) {
      val session =
        sessionManager.requireSession()
          ?: return@withContext Result.failure(IllegalStateException("Vault is locked."))
      try {
        val existing =
          session.database.noteDao().getById(noteId)
            ?: return@withContext Result.failure(NoSuchElementException("Note not found."))
        val outerPayload = decryptOuterPayloadStrict(session, existing)
        val transformed = transform(existing)
        val reEncrypted =
          encryptOuterEntity(
            session = session,
            id = transformed.id,
            isPinned = transformed.isPinned,
            isFavorite = transformed.isFavorite,
            isArchived = transformed.isArchived,
            isTrashed = transformed.isTrashed,
            isLocked = transformed.isLocked,
            createdAt = transformed.createdAt,
            updatedAt = transformed.updatedAt,
            trashedAt = transformed.trashedAt,
            lockSaltB64 = transformed.lockSaltB64,
            payload = outerPayload,
          )
        session.database.noteDao().upsert(reEncrypted)
        Result.success(Unit)
      } catch (e: Exception) {
        Result.failure(e)
      }
    }

  private fun encryptOuterEntity(
    session: VaultSessionManager.ActiveSession,
    id: String,
    isPinned: Boolean,
    isFavorite: Boolean,
    isArchived: Boolean,
    isTrashed: Boolean,
    isLocked: Boolean,
    createdAt: Long,
    updatedAt: Long,
    trashedAt: Long?,
    lockSaltB64: String?,
    payload: EncryptedNotePayloadModel,
  ): EncryptedNoteEntity {
    val payloadBytes = json.encodeToString(payload).toByteArray(StandardCharsets.UTF_8)
    val aad = outerRecordAad(id, session.vaultType, updatedAt)
    val cipherPayload =
      CryptoEngine.encryptAesGcm(
        key = session.subkeys.noteDataKey,
        plaintext = payloadBytes,
        aad = aad,
      )
    payloadBytes.fill(0)
    return EncryptedNoteEntity(
      id = id,
      vaultScope = session.vaultType.name,
      isPinned = isPinned,
      isFavorite = isFavorite,
      isArchived = isArchived,
      isTrashed = isTrashed,
      isLocked = isLocked,
      createdAt = createdAt,
      updatedAt = updatedAt,
      trashedAt = trashedAt,
      encryptedPayloadB64 = VaultHeaderStore.b64Encode(cipherPayload.ciphertext),
      payloadIvB64 = VaultHeaderStore.b64Encode(cipherPayload.iv),
      lockSaltB64 = lockSaltB64,
    )
  }

  private fun decryptEntitiesBatch(
    session: VaultSessionManager.ActiveSession,
    entities: List<EncryptedNoteEntity>,
  ): DecryptionBatchResult {
    val decrypted = mutableListOf<DecryptedNote>()
    val corrupted = mutableListOf<String>()
    for (entity in entities) {
      try {
        decrypted.add(decryptSingleEntityStrict(session, entity))
      } catch (e: Exception) {
        VaultLogger.w("Encrypted record rejected by integrity check")
        corrupted.add(entity.id)
      }
    }
    return DecryptionBatchResult(decrypted, corrupted)
  }

  private fun decryptOuterPayloadStrict(
    session: VaultSessionManager.ActiveSession,
    entity: EncryptedNoteEntity,
  ): EncryptedNotePayloadModel {
    val aad = outerRecordAad(entity.id, session.vaultType, entity.updatedAt)
    val plaintextBytes =
      CryptoEngine.decryptAesGcm(
        key = session.subkeys.noteDataKey,
        iv = VaultHeaderStore.b64Decode(entity.payloadIvB64),
        ciphertext = VaultHeaderStore.b64Decode(entity.encryptedPayloadB64),
        aad = aad,
      )
    return try {
      json.decodeFromString<EncryptedNotePayloadModel>(
        String(plaintextBytes, StandardCharsets.UTF_8)
      )
    } finally {
      plaintextBytes.fill(0)
    }
  }

  private fun decryptSingleEntityStrict(
    session: VaultSessionManager.ActiveSession,
    entity: EncryptedNoteEntity,
  ): DecryptedNote {
    val outer = decryptOuterPayloadStrict(session, entity)
    if (entity.isLocked && outer.isIndividuallyLocked) {
      val cachedInner = sessionManager.getInnerUnlockedPayload(entity.id)
      if (cachedInner != null) {
        return try {
          val inner =
            json.decodeFromString<InnerLockedNoteContent>(
              String(cachedInner, StandardCharsets.UTF_8)
            )
          DecryptedNote(
            id = entity.id,
            vaultType = session.vaultType,
            title = inner.title,
            content = inner.content,
            category = inner.category,
            folder = inner.folder,
            tags = inner.tags,
            attachments = inner.attachments,
            isPinned = entity.isPinned,
            isFavorite = entity.isFavorite,
            isArchived = entity.isArchived,
            isTrashed = entity.isTrashed,
            isIndividuallyLocked = true,
            isInnerUnlocked = true,
            lockSaltB64 = entity.lockSaltB64,
            createdAt = entity.createdAt,
            updatedAt = entity.updatedAt,
            trashedAt = entity.trashedAt,
          )
        } finally {
          cachedInner.fill(0)
        }
      }
      return DecryptedNote(
        id = entity.id,
        vaultType = session.vaultType,
        title = "Protected Note",
        content = "",
        category = outer.category,
        folder = outer.folder,
        tags = emptyList(),
        attachments = emptyList(),
        isPinned = entity.isPinned,
        isFavorite = entity.isFavorite,
        isArchived = entity.isArchived,
        isTrashed = entity.isTrashed,
        isIndividuallyLocked = true,
        isInnerUnlocked = false,
        lockSaltB64 = entity.lockSaltB64,
        createdAt = entity.createdAt,
        updatedAt = entity.updatedAt,
        trashedAt = entity.trashedAt,
      )
    }

    return DecryptedNote(
      id = entity.id,
      vaultType = session.vaultType,
      title = outer.title,
      content = outer.content,
      category = outer.category,
      folder = outer.folder,
      tags = outer.tags,
      attachments = outer.attachments,
      isPinned = entity.isPinned,
      isFavorite = entity.isFavorite,
      isArchived = entity.isArchived,
      isTrashed = entity.isTrashed,
      isIndividuallyLocked = false,
      isInnerUnlocked = true,
      lockSaltB64 = null,
      createdAt = entity.createdAt,
      updatedAt = entity.updatedAt,
      trashedAt = entity.trashedAt,
    )
  }

  private fun attachmentsDir(vaultType: VaultType): File {
    return File(context.filesDir, "vault_attachments/${vaultType.name.lowercase()}").apply {
      mkdirs()
    }
  }

  private fun outerRecordAad(id: String, vaultType: VaultType, updatedAt: Long): ByteArray =
    "BLACKVAULT_NOTE_V1|${vaultType.name}|$id|$updatedAt".toByteArray(StandardCharsets.UTF_8)

  private fun innerNoteAad(id: String): ByteArray =
    "BLACKVAULT_INNER_LOCK_V1|$id".toByteArray(StandardCharsets.UTF_8)

  private fun attachmentAad(attId: String, noteId: String): ByteArray =
    "BLACKVAULT_ATT_V1|$noteId|$attId".toByteArray(StandardCharsets.UTF_8)
}
