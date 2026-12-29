package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

/**
 * Encrypted note row stored inside SQLCipher database.
 * Even within SQLCipher, all sensitive fields (title, content, category, folder, tags, attachments)
 * are authenticated-encrypted with AES-256-GCM using NOTE_DATA_KEY + AAD binding
 * (id|vaultScope|updatedAt) so any row-level tampering is immediately rejected.
 */
@Entity(tableName = "encrypted_notes")
data class EncryptedNoteEntity(
  @PrimaryKey val id: String,
  val vaultScope: String,
  val isPinned: Boolean,
  val isFavorite: Boolean,
  val isArchived: Boolean,
  val isTrashed: Boolean,
  val isLocked: Boolean,
  val createdAt: Long,
  val updatedAt: Long,
  val trashedAt: Long?,
  val encryptedPayloadB64: String,
  val payloadIvB64: String,
  val lockSaltB64: String?,
)
