package com.example

import android.Manifest
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.view.WindowManager
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.BlackVaultDatabaseFactory
import com.example.data.repository.BackupRepository
import com.example.data.repository.NotesRepository
import com.example.data.repository.VaultSessionManager
import com.example.domain.model.NoteCategory
import com.example.domain.model.VaultType
import com.example.security.BruteForceProtector
import java.io.File
import java.nio.charset.StandardCharsets
import java.security.GeneralSecurityException
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowLog

/**
 * End-to-end integration tests verifying Security Scenarios TEST 1 through TEST 12,
 * plus Hidden Vault isolation, Individual Note Lock, and Panic Lock.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class BlackVaultSecurityIntegrationTest {

  private lateinit var context: Context
  private val masterPwd = "Obsidian!Master#Passphrase2026"
  private val hiddenPwd = "Amethyst!Hidden#Passphrase9988"

  @Before
  fun setUp() {
    context = ApplicationProvider.getApplicationContext()
    VaultSessionManager(context).emergencyWipeAll()
    ShadowLog.clear()
  }

  @Test
  fun `TEST 1 and TEST 3 - note creation requires auth after restart and wrong password stays locked`() : Unit =
    runBlocking {
      val session1 = VaultSessionManager(context)
      assertTrue(session1.createPrimaryVault(masterPwd.toCharArray()).isSuccess)
      val repo1 = NotesRepository(context, session1)
      val saved =
        repo1.saveNote(
          title = "Secret Banking Note",
          content = "Account Seed Phrase Alpha Bravo",
          category = NoteCategory.FINANCIAL,
          folder = "Finance",
          tags = listOf("bank", "private"),
          attachments = emptyList(),
          isPinned = true,
          isFavorite = false,
        )
      assertTrue(saved.isSuccess)
      session1.lockVault()

      // Simulate cold process restart with fresh VaultSessionManager
      val session2 = VaultSessionManager(context)
      assertTrue(session2.isVaultInitialized.value)
      assertFalse(session2.isUnlocked())

      // TEST 3: Incorrect password rejected & vault stays locked
      val badOutcome = session2.unlockWithPassword("WrongPasswordAttempt123!".toCharArray())
      assertTrue(badOutcome is VaultSessionManager.UnlockOutcome.InvalidCredentials)
      assertFalse(session2.isUnlocked())

      // Correct password unlocks and decrypts persisted note
      val goodOutcome = session2.unlockWithPassword(masterPwd.toCharArray())
      assertEquals(VaultSessionManager.UnlockOutcome.Success(VaultType.NORMAL), goodOutcome)
      val loaded = NotesRepository(context, session2).getNotesOnceStrict().getOrThrow()
      assertEquals(1, loaded.size)
      assertEquals("Secret Banking Note", loaded.first().title)
      assertEquals("Account Seed Phrase Alpha Bravo", loaded.first().content)
      session2.lockVault()
    }

  @Test
  fun `TEST 2 - local database files contain zero plaintext note titles or contents`() : Unit =
    runBlocking {
      val session = VaultSessionManager(context)
      session.createPrimaryVault(masterPwd.toCharArray()).getOrThrow()
      val repo = NotesRepository(context, session)
      val secretTitle = "UNIQUE_PLAINTEXT_TITLE_MARKER_9911"
      val secretBody = "UNIQUE_PLAINTEXT_BODY_MARKER_8822"
      repo
        .saveNote(
          title = secretTitle,
          content = secretBody,
          category = NoteCategory.CREDENTIALS,
          folder = "Default",
          tags = listOf("secret_tag_marker"),
          attachments = emptyList(),
          isPinned = false,
          isFavorite = false,
        )
        .getOrThrow()
      session.lockVault()

      val dbFile = context.getDatabasePath(BlackVaultDatabaseFactory.dbFileName(VaultType.NORMAL))
      assertTrue(dbFile.exists())
      val rawBytes = dbFile.readBytes()
      val rawUtf8 = String(rawBytes, StandardCharsets.ISO_8859_1)

      assertFalse("Plaintext title leaked in DB file!", rawUtf8.contains(secretTitle))
      assertFalse("Plaintext body leaked in DB file!", rawUtf8.contains(secretBody))
      assertFalse("Plaintext tag leaked in DB file!", rawUtf8.contains("secret_tag_marker"))
    }

  @Test
  fun `TEST 4 - repeated incorrect auth triggers persistent rate limiting`() : Unit = runBlocking {
    var fakeClock = 1_000_000L
    val protector = BruteForceProtector(context) { fakeClock }
    val session = VaultSessionManager(context, bruteForceProtector = protector)
    session.createPrimaryVault(masterPwd.toCharArray()).getOrThrow()
    session.lockVault()

    // 3 consecutive wrong passwords trigger a 5-second lockout
    repeat(2) {
      val res = session.unlockWithPassword("IncorrectPassword!123".toCharArray())
      assertTrue(res is VaultSessionManager.UnlockOutcome.InvalidCredentials)
    }
    val third = session.unlockWithPassword("IncorrectPassword!123".toCharArray())
    assertTrue(third is VaultSessionManager.UnlockOutcome.InvalidCredentials)
    assertTrue((third as VaultSessionManager.UnlockOutcome.InvalidCredentials).lockoutMillis >= 5_000L)

    // Subsequent attempt (even with correct password) is blocked while locked out
    val freshSession =
      VaultSessionManager(context, bruteForceProtector = BruteForceProtector(context) { fakeClock })
    val throttled = freshSession.unlockWithPassword(masterPwd.toCharArray())
    assertTrue(throttled is VaultSessionManager.UnlockOutcome.Throttled)

    // Advance time past 5s lockout -> correct password succeeds
    fakeClock += 6_000L
    val unlocked = freshSession.unlockWithPassword(masterPwd.toCharArray())
    assertEquals(VaultSessionManager.UnlockOutcome.Success(VaultType.NORMAL), unlocked)
    freshSession.lockVault()
  }

  @Test
  fun `TEST 5 and TEST 12 - offline manifest has zero network permissions and allowBackup is disabled`() {
    val pkgInfo =
      context.packageManager.getPackageInfo(
        context.packageName,
        PackageManager.GET_PERMISSIONS,
      )
    val perms = pkgInfo.requestedPermissions?.toSet().orEmpty()
    assertFalse(perms.contains(Manifest.permission.INTERNET))
    assertFalse(perms.contains(Manifest.permission.ACCESS_NETWORK_STATE))
    assertFalse(perms.contains(Manifest.permission.READ_EXTERNAL_STORAGE))

    val allowBackupDisabled = (context.applicationInfo.flags and ApplicationInfo.FLAG_ALLOW_BACKUP) == 0
    assertTrue("android:allowBackup must be false", allowBackupDisabled)
  }

  @Test
  fun `TEST 6 - MainActivity window enforces FLAG_SECURE`() {
    androidx.test.core.app.ActivityScenario.launch(MainActivity::class.java).use { scenario ->
      scenario.onActivity { activity ->
        val flags = activity.window.attributes.flags
        assertTrue(
          "FLAG_SECURE must be set on MainActivity window",
          (flags and WindowManager.LayoutParams.FLAG_SECURE) != 0,
        )
      }
    }
    org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
  }

  @Test
  fun `TEST 7 - screen off broadcast locks active vault immediately`() : Unit = runBlocking {
    val app = context.applicationContext as BlackVaultApplication
    app.sessionManager.createPrimaryVault(masterPwd.toCharArray()).getOrThrow()
    assertTrue(app.sessionManager.isUnlocked())

    context.sendBroadcast(Intent(Intent.ACTION_SCREEN_OFF))
    // Execute posted receiver tasks on main looper
    org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()

    assertFalse("Vault must lock on ACTION_SCREEN_OFF", app.sessionManager.isUnlocked())
  }

  @Test
  fun `TEST 8 - encrypted backup export and restore preserves integrity and rejects wrong password or corruption`() : Unit =
    runBlocking {
      val session1 = VaultSessionManager(context)
      session1.createPrimaryVault(masterPwd.toCharArray()).getOrThrow()
      val notesRepo1 = NotesRepository(context, session1)
      val backupRepo1 = BackupRepository(context, session1, notesRepo1)

      val attBytes = byteArrayOf(0x01, 0x02, 0x03, 0x7F, 0x55)
      val attMeta =
        notesRepo1
          .encryptAndSaveAttachment("note-backup-1", "keyfile.bin", "application/octet-stream", attBytes.copyOf())
          .getOrThrow()
      notesRepo1
        .saveNote(
          existingId = "note-backup-1",
          title = "Backup Verified Title",
          content = "Backup Verified Secret Content",
          category = NoteCategory.IDENTITY,
          folder = "Passport",
          tags = listOf("backup-tag"),
          attachments = listOf(attMeta),
          isPinned = true,
          isFavorite = true,
        )
        .getOrThrow()

      val backupPass = "BackupPassphrase#2026!"
      val exported = backupRepo1.exportEncryptedBackupBytes(backupPass.toCharArray()).getOrThrow()
      val exportedUtf8 = String(exported, StandardCharsets.UTF_8)
      assertFalse(exportedUtf8.contains("Backup Verified Title"))
      assertFalse(exportedUtf8.contains("Backup Verified Secret Content"))

      // Wipe installation and initialize new vault
      session1.emergencyWipeAll().getOrThrow()
      val session2 = VaultSessionManager(context)
      session2.createPrimaryVault("BrandNewMasterPass#999".toCharArray()).getOrThrow()
      val notesRepo2 = NotesRepository(context, session2)
      val backupRepo2 = BackupRepository(context, session2, notesRepo2)

      // Wrong password rejected
      val wrongPwdRes =
        backupRepo2.restoreEncryptedBackupBytes(exported, "WrongBackupPassword!123".toCharArray())
      assertTrue(wrongPwdRes.isFailure)

      // Corrupted backup rejected
      val corrupted = exported.copyOf()
      corrupted[corrupted.size - 15] = (corrupted[corrupted.size - 15].toInt() xor 0x01).toByte()
      val corruptRes = backupRepo2.restoreEncryptedBackupBytes(corrupted, backupPass.toCharArray())
      assertTrue(corruptRes.isFailure)

      // Valid restore succeeds
      val restoreRes = backupRepo2.restoreEncryptedBackupBytes(exported, backupPass.toCharArray())
      assertTrue(restoreRes.isSuccess)
      assertEquals(1, restoreRes.getOrThrow().restoredNotesCount)

      val restoredNotes = notesRepo2.getNotesOnceStrict().getOrThrow()
      assertEquals(1, restoredNotes.size)
      val restored = restoredNotes.first()
      assertEquals("Backup Verified Title", restored.title)
      assertEquals("Backup Verified Secret Content", restored.content)
      assertEquals("Passport", restored.folder)
      assertEquals(1, restored.attachments.size)

      val restoredAttBytes =
        notesRepo2.decryptAttachmentBytes(restored.id, restored.attachments.first()).getOrThrow()
      assertArrayEquals(attBytes, restoredAttBytes)
      session2.lockVault()
    }

  @Test
  fun `TEST 9 - modifying encrypted database record is rejected by GCM integrity check`() : Unit =
    runBlocking {
      val session = VaultSessionManager(context)
      session.createPrimaryVault(masterPwd.toCharArray()).getOrThrow()
      val repo = NotesRepository(context, session)
      val note =
        repo
          .saveNote(
            title = "Integrity Guarded",
            content = "Do not tamper",
            category = NoteCategory.LEGAL,
            folder = "Default",
            tags = emptyList(),
            attachments = emptyList(),
            isPinned = false,
            isFavorite = false,
          )
          .getOrThrow()

      val dao = session.requireSession()!!.database.noteDao()
      val entity = dao.getById(note.id)!!
      // Tamper with updatedAt (breaks AAD binding) or ciphertext
      val tampered = entity.copy(updatedAt = entity.updatedAt + 1)
      dao.upsert(tampered)

      val strictResult = repo.getNotesOnceStrict()
      assertTrue("Tampered record must fail integrity check", strictResult.isFailure)
      assertTrue(strictResult.exceptionOrNull() is GeneralSecurityException)
      session.lockVault()
    }

  @Test
  fun `TEST 10 - changing master password invalidates old password and preserves vault access`() : Unit =
    runBlocking {
      val session = VaultSessionManager(context)
      session.createPrimaryVault(masterPwd.toCharArray()).getOrThrow()
      val repo = NotesRepository(context, session)
      repo
        .saveNote(
          title = "Rotation Persistence",
          content = "Still readable after password change",
          category = NoteCategory.GENERAL,
          folder = "Default",
          tags = emptyList(),
          attachments = emptyList(),
          isPinned = false,
          isFavorite = false,
        )
        .getOrThrow()

      val newMasterPwd = "Rotated!Stronger#Master2027"
      val changeRes =
        session.changeMasterPassword(masterPwd.toCharArray(), newMasterPwd.toCharArray())
      assertTrue(changeRes.isSuccess)
      session.lockVault()

      // Old password must fail
      val oldOutcome = session.unlockWithPassword(masterPwd.toCharArray())
      assertTrue(oldOutcome is VaultSessionManager.UnlockOutcome.InvalidCredentials)

      // New password must unlock and decrypt note
      val newOutcome = session.unlockWithPassword(newMasterPwd.toCharArray())
      assertEquals(VaultSessionManager.UnlockOutcome.Success(VaultType.NORMAL), newOutcome)
      val notes = repo.getNotesOnceStrict().getOrThrow()
      assertEquals("Rotation Persistence", notes.first().title)
      session.lockVault()
    }

  @Test
  fun `TEST 11 and TEST 12 - no sensitive passwords or note contents appear in logs or header files`() : Unit =
    runBlocking {
      ShadowLog.clear()
      val session = VaultSessionManager(context)
      session.createPrimaryVault(masterPwd.toCharArray()).getOrThrow()
      val repo = NotesRepository(context, session)
      val secretContent = "SENSITIVE_NOTE_BODY_XYZ_987"
      repo
        .saveNote(
          title = "SENSITIVE_TITLE_ABC_123",
          content = secretContent,
          category = NoteCategory.PERSONAL,
          folder = "Default",
          tags = emptyList(),
          attachments = emptyList(),
          isPinned = false,
          isFavorite = false,
        )
        .getOrThrow()
      session.lockVault()
      session.unlockWithPassword("WrongPwdAttemptSecret!".toCharArray())

      val allLogs = ShadowLog.getLogs().joinToString("\n") { "${it.tag}:${it.msg}" }
      assertFalse(allLogs.contains(masterPwd))
      assertFalse(allLogs.contains("WrongPwdAttemptSecret!"))
      assertFalse(allLogs.contains("SENSITIVE_TITLE_ABC_123"))
      assertFalse(allLogs.contains(secretContent))

      val metaDir = File(context.filesDir, "vault_meta")
      metaDir.listFiles()?.forEach { file ->
        val txt = file.readText()
        assertFalse("Master password must never be stored in metadata", txt.contains(masterPwd))
      }
    }

  @Test
  fun `hidden vault isolation, individual note lock, and panic lock work end to end`() : Unit =
    runBlocking {
      val session = VaultSessionManager(context)
      session.createPrimaryVault(masterPwd.toCharArray()).getOrThrow()
      val repo = NotesRepository(context, session)

      // Create normal note with individual lock
      val lockedNote =
        repo
          .saveNote(
            title = "Double Locked Note",
            content = "Inner secret body",
            category = NoteCategory.CREDENTIALS,
            folder = "Vault",
            tags = emptyList(),
            attachments = emptyList(),
            isPinned = false,
            isFavorite = false,
            individualLockPassword = "NoteSecret99".toCharArray(),
          )
          .getOrThrow()
      repo.lockIndividualNoteInMemory(lockedNote.id)
      val masked = repo.getNoteById(lockedNote.id).getOrThrow()
      assertEquals("Protected Note", masked.title)
      assertEquals("", masked.content)
      assertFalse(masked.isInnerUnlocked)

      // Wrong note password rejected
      assertTrue(repo.unlockIndividualNote(lockedNote.id, "WrongNotePwd".toCharArray()).isFailure)
      // Correct note password unlocks inner payload
      val unlockedInner =
        repo.unlockIndividualNote(lockedNote.id, "NoteSecret99".toCharArray()).getOrThrow()
      assertEquals("Double Locked Note", unlockedInner.title)
      assertEquals("Inner secret body", unlockedInner.content)

      // Setup hidden vault
      session.createHiddenVault(hiddenPwd.toCharArray(), masterPwd.toCharArray()).getOrThrow()
      // Normal vault still only has 1 note and zero hidden indicators
      assertEquals(1, repo.getNotesOnceStrict().getOrThrow().size)
      session.lockVault()

      // Unlock hidden vault using hidden password
      val hiddenUnlock = session.unlockWithPassword(hiddenPwd.toCharArray())
      assertEquals(VaultSessionManager.UnlockOutcome.Success(VaultType.HIDDEN), hiddenUnlock)
      assertEquals(0, repo.getNotesOnceStrict().getOrThrow().size)

      repo
        .saveNote(
          title = "Hidden Only Note",
          content = "Isolated in hidden DB",
          category = NoteCategory.GENERAL,
          folder = "Default",
          tags = emptyList(),
          attachments = emptyList(),
          isPinned = false,
          isFavorite = false,
        )
        .getOrThrow()
      assertEquals(1, repo.getNotesOnceStrict().getOrThrow().size)

      // Panic lock clears session and clipboard
      val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
      cm.setPrimaryClip(android.content.ClipData.newPlainText("secret", "copied-secret-token"))
      session.panicLock()
      assertFalse(session.isUnlocked())
      assertFalse(cm.hasPrimaryClip() && cm.primaryClip?.getItemAt(0)?.text == "copied-secret-token")
    }
}
