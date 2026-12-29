package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface EncryptedNoteDao {
  @Query("SELECT * FROM encrypted_notes ORDER BY isPinned DESC, updatedAt DESC")
  fun observeAll(): Flow<List<EncryptedNoteEntity>>

  @Query("SELECT * FROM encrypted_notes ORDER BY isPinned DESC, updatedAt DESC")
  suspend fun getAllOnce(): List<EncryptedNoteEntity>

  @Query("SELECT * FROM encrypted_notes WHERE id = :id LIMIT 1")
  suspend fun getById(id: String): EncryptedNoteEntity?

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun upsert(entity: EncryptedNoteEntity)

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun upsertAll(entities: List<EncryptedNoteEntity>)

  @Query("DELETE FROM encrypted_notes WHERE id = :id")
  suspend fun deleteById(id: String)

  @Query("DELETE FROM encrypted_notes WHERE isTrashed = 1")
  suspend fun deleteAllTrashed()

  @Query("DELETE FROM encrypted_notes")
  suspend fun deleteAll()
}
