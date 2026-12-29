package com.example.data.local

import android.content.Context
import android.os.Build
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.sqlite.db.SupportSQLiteDatabase
import com.example.domain.model.VaultType
import com.example.security.VaultLogger
import java.io.File
import net.zetetic.database.sqlcipher.SupportOpenHelperFactory

@Database(entities = [EncryptedNoteEntity::class], version = 1, exportSchema = false)
abstract class BlackVaultDatabase : RoomDatabase() {
  abstract fun noteDao(): EncryptedNoteDao
}

object BlackVaultDatabaseFactory {

  @Volatile private var sqlCipherLoaded: Boolean? = null

  fun dbFileName(vaultType: VaultType): String =
    when (vaultType) {
      VaultType.NORMAL -> "blackvault_primary.db"
      VaultType.HIDDEN -> "blackvault_secondary.db"
    }

  fun isSqlCipherActive(): Boolean = ensureSqlCipherLoaded()

  private fun ensureSqlCipherLoaded(): Boolean {
    sqlCipherLoaded?.let { return it }
    synchronized(this) {
      sqlCipherLoaded?.let { return it }
      if (Build.FINGERPRINT.equals("robolectric", ignoreCase = true)) {
        sqlCipherLoaded = false
        return false
      }
      val loaded =
        try {
          System.loadLibrary("sqlcipher")
          true
        } catch (t: UnsatisfiedLinkError) {
          VaultLogger.w("SQLCipher native library unavailable in current host runtime")
          false
        }
      sqlCipherLoaded = loaded
      return loaded
    }
  }

  fun open(
    context: Context,
    vaultType: VaultType,
    dbKey: ByteArray,
  ): BlackVaultDatabase {
    val dbName = dbFileName(vaultType)
    val builder =
      Room.databaseBuilder(
          context.applicationContext,
          BlackVaultDatabase::class.java,
          dbName,
        )
        .setJournalMode(RoomDatabase.JournalMode.TRUNCATE)
        .addCallback(
          object : RoomDatabase.Callback() {
            override fun onOpen(db: SupportSQLiteDatabase) {
              super.onOpen(db)
              try {
                db.execSQL("PRAGMA secure_delete = ON;")
              } catch (_: Exception) {
                // Best-effort PRAGMA
              }
            }
          }
        )

    if (ensureSqlCipherLoaded()) {
      // Pass a copy of the 256-bit HKDF-derived DB_KEY to SQLCipher
      val passphraseCopy = dbKey.copyOf()
      builder.openHelperFactory(SupportOpenHelperFactory(passphraseCopy))
    }

    return builder.build()
  }

  fun deleteDatabaseFiles(context: Context, vaultType: VaultType) {
    val dbName = dbFileName(vaultType)
    context.deleteDatabase(dbName)
    listOf("", "-journal", "-wal", "-shm").forEach { suffix ->
      val f = File(context.getDatabasePath(dbName).absolutePath + suffix)
      if (f.exists()) f.delete()
    }
  }
}
