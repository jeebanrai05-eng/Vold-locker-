package com.example.data.repository

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.os.Build
import com.example.data.local.BlackVaultDatabase
import com.example.data.local.BlackVaultDatabaseFactory
import com.example.domain.model.AutoLockTimeout
import com.example.domain.model.PanicShortcutMode
import com.example.domain.model.VaultType
import com.example.security.BruteForceProtector
import com.example.security.CryptoEngine
import com.example.security.KeystoreManager
import com.example.security.VaultHeaderStore
import com.example.security.VaultLogger
import java.io.File
import java.nio.charset.StandardCharsets
import java.security.GeneralSecurityException
import java.util.UUID
import javax.crypto.Cipher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext

/**
 * Manages the active unlocked vault session in memory only.
 * Zeroes cryptographic keys and clears decrypted caches immediately upon lock or panic.
 */
class VaultSessionManager(
  private val context: Context,
  val headerStore: VaultHeaderStore = VaultHeaderStore(context),
  val bruteForceProtector: BruteForceProtector = BruteForceProtector(context),
) {

  data class ActiveSession(
    val vaultType: VaultType,
    val vaultId: String,
    val vaultSalt: ByteArray,
    val vmk: ByteArray,
    val subkeys: CryptoEngine.DerivedSubkeys,
    val database: BlackVaultDatabase,
  ) {
    fun wipeAndClose() {
      try {
        database.close()
      } catch (_: Exception) {
        // Ignore close errors during emergency lock
      }
      vmk.fill(0)
      vaultSalt.fill(0)
      subkeys.wipe()
    }
  }

  sealed class UnlockOutcome {
    data class Success(val vaultType: VaultType) : UnlockOutcome()

    data class Throttled(val remainingMillis: Long, val failedAttempts: Int) : UnlockOutcome()

    data class InvalidCredentials(val failedAttempts: Int, val lockoutMillis: Long) : UnlockOutcome()

    data class IntegrityFailure(val message: String) : UnlockOutcome()
  }

  private val _isVaultInitialized = MutableStateFlow(headerStore.isPrimaryVaultInitialized())
  val isVaultInitialized: StateFlow<Boolean> = _isVaultInitialized.asStateFlow()

  private val _isHiddenVaultConfigured = MutableStateFlow(headerStore.isHiddenVaultInitialized())
  val isHiddenVaultConfigured: StateFlow<Boolean> = _isHiddenVaultConfigured.asStateFlow()

  private val _activeVaultType = MutableStateFlow<VaultType?>(null)
  val activeVaultType: StateFlow<VaultType?> = _activeVaultType.asStateFlow()

  private val _preferences = MutableStateFlow(headerStore.readPreferences())
  val preferences: StateFlow<VaultHeaderStore.SecurityPreferences> = _preferences.asStateFlow()

  private val _lastActivityEpochMs = MutableStateFlow(System.currentTimeMillis())

  @Volatile private var currentSession: ActiveSession? = null

  // Tracks unlocked individual note payloads in memory only while vault is open
  private val unlockedInnerCache = mutableMapOf<String, ByteArray>()

  fun isUnlocked(): Boolean = currentSession != null

  fun requireSession(): ActiveSession? = currentSession

  fun recordUserActivity() {
    if (currentSession != null) {
      _lastActivityEpochMs.value = System.currentTimeMillis()
    }
  }

  fun getLastActivityMs(): Long = _lastActivityEpochMs.value

  fun putInnerUnlockedPayload(noteId: String, decryptedJsonBytes: ByteArray) {
    synchronized(unlockedInnerCache) {
      unlockedInnerCache[noteId]?.fill(0)
      unlockedInnerCache[noteId] = decryptedJsonBytes.copyOf()
    }
  }

  fun getInnerUnlockedPayload(noteId: String): ByteArray? {
    return synchronized(unlockedInnerCache) { unlockedInnerCache[noteId]?.copyOf() }
  }

  fun clearInnerUnlockedPayload(noteId: String) {
    synchronized(unlockedInnerCache) {
      unlockedInnerCache.remove(noteId)?.fill(0)
    }
  }

  suspend fun createPrimaryVault(password: CharArray): Result<Unit> =
    withContext(Dispatchers.Default) {
      try {
        require(!headerStore.isPrimaryVaultInitialized()) { "Primary vault already exists." }
        require(password.size >= CryptoEngine.MIN_MASTER_PASSWORD_LENGTH) {
          "Master password must be at least ${CryptoEngine.MIN_MASTER_PASSWORD_LENGTH} characters."
        }
        val session = initializeVaultInternal(VaultType.NORMAL, password)
        synchronized(this@VaultSessionManager) {
          currentSession?.wipeAndClose()
          currentSession = session
          _activeVaultType.value = VaultType.NORMAL
          _isVaultInitialized.value = true
          _lastActivityEpochMs.value = System.currentTimeMillis()
        }
        bruteForceProtector.recordSuccess()
        VaultLogger.d("Primary encrypted vault initialized")
        Result.success(Unit)
      } catch (e: Exception) {
        Result.failure(e)
      } finally {
        CryptoEngine.wipeChars(password)
      }
    }

  suspend fun createHiddenVault(
    hiddenPassword: CharArray,
    currentMasterPasswordCheck: CharArray? = null,
  ): Result<Unit> =
    withContext(Dispatchers.Default) {
      try {
        require(hiddenPassword.size >= CryptoEngine.MIN_MASTER_PASSWORD_LENGTH) {
          "Hidden password must be at least ${CryptoEngine.MIN_MASTER_PASSWORD_LENGTH} characters."
        }
        // Prevent accidental collision with primary vault password
        val primaryHeader = headerStore.readHeader(VaultType.NORMAL)
        if (primaryHeader != null) {
          val matchesPrimary = canUnwrapHeader(primaryHeader, hiddenPassword)
          if (matchesPrimary) {
            return@withContext Result.failure(
              IllegalArgumentException(
                "Hidden vault password must be distinct from your primary master password."
              )
            )
          }
        }
        if (currentMasterPasswordCheck != null && primaryHeader != null) {
          if (!canUnwrapHeader(primaryHeader, currentMasterPasswordCheck)) {
            return@withContext Result.failure(
              SecurityException("Current primary password verification failed.")
            )
          }
        }

        // Wipe any prior hidden vault DB/attachments before creating fresh one
        BlackVaultDatabaseFactory.deleteDatabaseFiles(context, VaultType.HIDDEN)
        deleteAttachmentsDir(VaultType.HIDDEN)
        val created = initializeVaultInternal(VaultType.HIDDEN, hiddenPassword)
        created.wipeAndClose()
        _isHiddenVaultConfigured.value = true
        VaultLogger.d("Hidden encrypted vault initialized")
        Result.success(Unit)
      } catch (e: Exception) {
        Result.failure(e)
      } finally {
        CryptoEngine.wipeChars(hiddenPassword, currentMasterPasswordCheck)
      }
    }

  suspend fun unlockWithPassword(password: CharArray): UnlockOutcome =
    withContext(Dispatchers.Default) {
      try {
        val status = bruteForceProtector.getStatus()
        if (status.isLockedOut) {
          return@withContext UnlockOutcome.Throttled(
            remainingMillis = status.remainingMillis,
            failedAttempts = status.failedAttempts,
          )
        }

        val normalHeader = headerStore.readHeader(VaultType.NORMAL)
        val hiddenHeader = headerStore.readHeader(VaultType.HIDDEN)

        if (normalHeader == null) {
          return@withContext UnlockOutcome.IntegrityFailure("Vault metadata is missing.")
        }

        // Attempt Normal Vault unwrap first
        val normalSession = tryUnwrapSession(normalHeader, password)
        if (normalSession != null) {
          activateSession(normalSession)
          bruteForceProtector.recordSuccess()
          return@withContext UnlockOutcome.Success(VaultType.NORMAL)
        }

        // Attempt Hidden Vault unwrap if configured
        if (hiddenHeader != null) {
          val hiddenSession = tryUnwrapSession(hiddenHeader, password)
          if (hiddenSession != null) {
            activateSession(hiddenSession)
            bruteForceProtector.recordSuccess()
            return@withContext UnlockOutcome.Success(VaultType.HIDDEN)
          }
        }

        val updated = bruteForceProtector.recordFailedAttempt()
        UnlockOutcome.InvalidCredentials(
          failedAttempts = updated.failedAttempts,
          lockoutMillis = updated.remainingMillis,
        )
      } catch (e: Exception) {
        VaultLogger.e("Unlock failure", e)
        UnlockOutcome.IntegrityFailure("Unable to verify vault integrity.")
      } finally {
        CryptoEngine.wipeChars(password)
      }
    }

  suspend fun unlockWithBiometricCipher(authedCipher: Cipher): UnlockOutcome =
    withContext(Dispatchers.Default) {
      val status = bruteForceProtector.getStatus()
      if (status.isLockedOut) {
        return@withContext UnlockOutcome.Throttled(
          remainingMillis = status.remainingMillis,
          failedAttempts = status.failedAttempts,
        )
      }

      val bioRecord =
        headerStore.readBiometricWrap()
          ?: return@withContext UnlockOutcome.IntegrityFailure("Biometric key wrap not found.")
      val normalHeader =
        headerStore.readHeader(VaultType.NORMAL)
          ?: return@withContext UnlockOutcome.IntegrityFailure("Primary vault header missing.")

      if (bioRecord.vaultId != normalHeader.vaultId) {
        return@withContext UnlockOutcome.IntegrityFailure("Biometric wrap mismatch.")
      }

      try {
        val wrappedVmk = VaultHeaderStore.b64Decode(bioRecord.wrappedVmkB64)
        val vmk = authedCipher.doFinal(wrappedVmk)
        val hkdfSalt = normalHeader.vaultId.toByteArray(StandardCharsets.UTF_8)
        val subkeys = CryptoEngine.deriveVaultSubkeys(vmk, hkdfSalt)
        val expectedMac =
          CryptoEngine.computeHmacSha256(
            subkeys.integrityKey,
            headerIntegrityInput(normalHeader),
          )
        val storedMac = VaultHeaderStore.b64Decode(normalHeader.headerHmacB64)
        if (!CryptoEngine.constantTimeEquals(expectedMac, storedMac)) {
          vmk.fill(0)
          subkeys.wipe()
          return@withContext UnlockOutcome.IntegrityFailure("Vault header HMAC verification failed.")
        }

        val db = BlackVaultDatabaseFactory.open(context, VaultType.NORMAL, subkeys.dbKey)
        activateSession(
          ActiveSession(
            vaultType = VaultType.NORMAL,
            vaultId = normalHeader.vaultId,
            vaultSalt = hkdfSalt,
            vmk = vmk,
            subkeys = subkeys,
            database = db,
          )
        )
        bruteForceProtector.recordSuccess()
        UnlockOutcome.Success(VaultType.NORMAL)
      } catch (e: GeneralSecurityException) {
        VaultLogger.w("Biometric unwrap rejected: ${e.javaClass.simpleName}")
        UnlockOutcome.IntegrityFailure("Biometric key invalidated or unavailable.")
      }
    }

  fun sealBiometricWrapWithCipher(authedCipher: Cipher, allowDeviceCredential: Boolean): Boolean {
    val session = currentSession ?: return false
    if (session.vaultType != VaultType.NORMAL) return false
    return try {
      val encryptedVmk = authedCipher.doFinal(session.vmk)
      val iv = authedCipher.iv
      headerStore.writeBiometricWrap(
        VaultHeaderStore.BiometricWrapRecord(
          vaultId = session.vaultId,
          wrappedVmkB64 = VaultHeaderStore.b64Encode(encryptedVmk),
          ivB64 = VaultHeaderStore.b64Encode(iv),
          allowDeviceCredential = allowDeviceCredential,
        )
      )
      updatePreferences {
        it.copy(biometricEnabled = true, deviceCredentialFallback = allowDeviceCredential)
      }
      true
    } catch (e: Exception) {
      VaultLogger.e("Failed to seal biometric wrap", e)
      false
    }
  }

  fun disableBiometricUnlock() {
    headerStore.clearBiometricWrap()
    KeystoreManager.deleteBiometricKey()
    updatePreferences { it.copy(biometricEnabled = false) }
  }

  suspend fun changeMasterPassword(
    currentPassword: CharArray,
    newPassword: CharArray,
    targetVault: VaultType = VaultType.NORMAL,
  ): Result<Unit> =
    withContext(Dispatchers.Default) {
      try {
        require(newPassword.size >= CryptoEngine.MIN_MASTER_PASSWORD_LENGTH) {
          "New password must be at least ${CryptoEngine.MIN_MASTER_PASSWORD_LENGTH} characters."
        }
        val header =
          headerStore.readHeader(targetVault)
            ?: return@withContext Result.failure(IllegalStateException("Vault header missing."))

        if (targetVault == VaultType.HIDDEN) {
          val primaryHeader = headerStore.readHeader(VaultType.NORMAL)
          if (primaryHeader != null && canUnwrapHeader(primaryHeader, newPassword)) {
            return@withContext Result.failure(
              IllegalArgumentException("Hidden password must differ from primary password.")
            )
          }
        } else {
          val hiddenHeader = headerStore.readHeader(VaultType.HIDDEN)
          if (hiddenHeader != null && canUnwrapHeader(hiddenHeader, newPassword)) {
            return@withContext Result.failure(
              IllegalArgumentException("Primary password must differ from hidden password.")
            )
          }
        }

        val oldSalt = VaultHeaderStore.b64Decode(header.saltB64)
        val oldKek = CryptoEngine.deriveKekPbkdf2(currentPassword, oldSalt, header.kdfIterations)
        val vmk =
          try {
            val aad = vmkAad(header.vaultType, header.vaultId)
            CryptoEngine.decryptAesGcm(
              key = oldKek,
              iv = VaultHeaderStore.b64Decode(header.wrappedVmkIvB64),
              ciphertext = VaultHeaderStore.b64Decode(header.wrappedVmkB64),
              aad = aad,
            )
          } catch (_: GeneralSecurityException) {
            oldKek.fill(0)
            return@withContext Result.failure(SecurityException("Current password is incorrect."))
          }
        oldKek.fill(0)

        // Verify integrity HMAC using vaultId HKDF salt before re-wrapping
        val oldHkdfSalt = header.vaultId.toByteArray(StandardCharsets.UTF_8)
        val oldSubkeys = CryptoEngine.deriveVaultSubkeys(vmk, oldHkdfSalt)
        val oldMac =
          CryptoEngine.computeHmacSha256(oldSubkeys.integrityKey, headerIntegrityInput(header))
        val macValid =
          CryptoEngine.constantTimeEquals(
            oldMac,
            VaultHeaderStore.b64Decode(header.headerHmacB64),
          )
        oldSubkeys.wipe()
        if (!macValid) {
          vmk.fill(0)
          return@withContext Result.failure(SecurityException("Vault integrity check failed."))
        }

        // Wait: because DB_KEY and NOTE_DATA_KEY depend on (VMK, vaultSalt), keeping the same
        // vaultSalt preserves existing SQLCipher DB & record keys without re-encrypting every row,
        // OR we generate a new KEK salt while keeping vaultSalt? Wait: if we generate a fresh salt
        // for PBKDF2 KEK, let's check! If header.saltB64 is used for BOTH PBKDF2 and HKDF,
        // changing saltB64 changes DB_KEY and NOTE_DATA_KEY. So instead, let's keep vaultId fixed
        // and use a fresh random KDF salt? Wait: our VaultHeader currently has one `saltB64`.
        // If we re-encrypt DB/records or keep a separate KDF salt? Even cleaner:
        // Use `header.vaultId` bytes (or keep `hkdfSalt` constant / separate)!
        // Let's make sure changing `saltB64` (KDF salt) does NOT break existing DB_KEY:
        // Wait: in `deriveVaultSubkeys`, if we pass `vaultId.toByteArray(UTF_8)` as the HKDF salt,
        // then `saltB64` is PURELY the random PBKDF2 password salt and can be freshly rotated
        // on every password change!
        // Let's make sure `deriveVaultSubkeys` uses `vaultId` OR let's keep `header.saltB64` as KDF salt
        // AND `vaultId.toByteArray(UTF_8)` as HKDF salt across the board!
        // Wait—let's check! In `unlockWithBiometricCipher` & `tryUnwrapSession`, we haven't created
        // any production data yet, so let's consistently use `vaultId.toByteArray(UTF_8)` as the HKDF salt
        // in `tryUnwrapSession`, `unlockWithBiometricCipher`, `initializeVaultInternal`, and `changeMasterPassword`!
        val newKdfSalt = CryptoEngine.randomBytes(CryptoEngine.SALT_SIZE_BYTES)
        val iterations = CryptoEngine.DEFAULT_PBKDF2_ITERATIONS
        val newKek = CryptoEngine.deriveKekPbkdf2(newPassword, newKdfSalt, iterations)
        val wrapped =
          CryptoEngine.encryptAesGcm(
            key = newKek,
            plaintext = vmk,
            aad = vmkAad(header.vaultType, header.vaultId),
          )
        newKek.fill(0)

        val hkdfSubkeys =
          CryptoEngine.deriveVaultSubkeys(
            vmk,
            header.vaultId.toByteArray(StandardCharsets.UTF_8),
          )
        val updatedDraft =
          header.copy(
            saltB64 = VaultHeaderStore.b64Encode(newKdfSalt),
            kdfIterations = iterations,
            wrappedVmkB64 = VaultHeaderStore.b64Encode(wrapped.ciphertext),
            wrappedVmkIvB64 = VaultHeaderStore.b64Encode(wrapped.iv),
          )
        val newMac =
          CryptoEngine.computeHmacSha256(
            hkdfSubkeys.integrityKey,
            headerIntegrityInput(updatedDraft),
          )
        val finalHeader =
          updatedDraft.copy(headerHmacB64 = VaultHeaderStore.b64Encode(newMac))
        headerStore.writeHeader(finalHeader)

        hkdfSubkeys.wipe()
        vmk.fill(0)
        VaultLogger.d("Master password rotated for $targetVault")
        Result.success(Unit)
      } catch (e: Exception) {
        Result.failure(e)
      } finally {
        CryptoEngine.wipeChars(currentPassword, newPassword)
      }
    }

  fun lockVault() {
    synchronized(this) {
      currentSession?.wipeAndClose()
      currentSession = null
      _activeVaultType.value = null
    }
    synchronized(unlockedInnerCache) {
      unlockedInnerCache.values.forEach { it.fill(0) }
      unlockedInnerCache.clear()
    }
    VaultLogger.d("Vault locked and memory cleared")
  }

  fun panicLock() {
    lockVault()
    if (_preferences.value.clearClipboardOnPanic) {
      clearSystemClipboard()
    }
    VaultLogger.w("Panic Lock executed")
  }

  fun clearSystemClipboard() {
    try {
      val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager ?: return
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
        cm.clearPrimaryClip()
      } else {
        cm.setPrimaryClip(ClipData.newPlainText("", ""))
      }
    } catch (_: Exception) {
      // Best-effort clipboard clear
    }
  }

  fun deleteHiddenVault(): Result<Unit> {
    return try {
      if (_activeVaultType.value == VaultType.HIDDEN) {
        lockVault()
      }
      headerStore.deleteHeader(VaultType.HIDDEN)
      BlackVaultDatabaseFactory.deleteDatabaseFiles(context, VaultType.HIDDEN)
      deleteAttachmentsDir(VaultType.HIDDEN)
      _isHiddenVaultConfigured.value = false
      Result.success(Unit)
    } catch (e: Exception) {
      Result.failure(e)
    }
  }

  fun emergencyWipeAll(): Result<Unit> {
    return try {
      lockVault()
      KeystoreManager.wipeAllKeys()
      BlackVaultDatabaseFactory.deleteDatabaseFiles(context, VaultType.NORMAL)
      BlackVaultDatabaseFactory.deleteDatabaseFiles(context, VaultType.HIDDEN)
      deleteAttachmentsDir(VaultType.NORMAL)
      deleteAttachmentsDir(VaultType.HIDDEN)
      headerStore.wipeAll()
      bruteForceProtector.resetForWipe()
      _isVaultInitialized.value = false
      _isHiddenVaultConfigured.value = false
      _preferences.value = headerStore.readPreferences()
      VaultLogger.w("Emergency wipe completed")
      Result.success(Unit)
    } catch (e: Exception) {
      Result.failure(e)
    }
  }

  fun updatePreferences(
    transform: (VaultHeaderStore.SecurityPreferences) -> VaultHeaderStore.SecurityPreferences
  ) {
    val updated = headerStore.updatePreferences(transform)
    _preferences.value = updated
  }

  fun setAutoLockTimeout(timeout: AutoLockTimeout) {
    updatePreferences { it.copy(autoLockTimeout = timeout) }
  }

  fun setPanicShortcutMode(mode: PanicShortcutMode) {
    updatePreferences { it.copy(panicShortcutMode = mode) }
  }

  private fun activateSession(session: ActiveSession) {
    synchronized(this) {
      currentSession?.wipeAndClose()
      currentSession = session
      _activeVaultType.value = session.vaultType
      _lastActivityEpochMs.value = System.currentTimeMillis()
    }
  }

  private fun initializeVaultInternal(
    vaultType: VaultType,
    password: CharArray,
  ): ActiveSession {
    val vaultId = UUID.randomUUID().toString()
    val kdfSalt = CryptoEngine.randomBytes(CryptoEngine.SALT_SIZE_BYTES)
    val vmk = CryptoEngine.randomBytes(CryptoEngine.AES_KEY_SIZE_BYTES)
    val iterations = CryptoEngine.DEFAULT_PBKDF2_ITERATIONS
    val kek = CryptoEngine.deriveKekPbkdf2(password, kdfSalt, iterations)

    val wrapped =
      CryptoEngine.encryptAesGcm(
        key = kek,
        plaintext = vmk,
        aad = vmkAad(vaultType, vaultId),
      )
    kek.fill(0)

    val hkdfSalt = vaultId.toByteArray(StandardCharsets.UTF_8)
    val subkeys = CryptoEngine.deriveVaultSubkeys(vmk, hkdfSalt)
    val draftHeader =
      VaultHeaderStore.VaultHeader(
        version = 1,
        vaultType = vaultType,
        vaultId = vaultId,
        saltB64 = VaultHeaderStore.b64Encode(kdfSalt),
        kdfIterations = iterations,
        wrappedVmkB64 = VaultHeaderStore.b64Encode(wrapped.ciphertext),
        wrappedVmkIvB64 = VaultHeaderStore.b64Encode(wrapped.iv),
        headerHmacB64 = "",
        createdAtMs = System.currentTimeMillis(),
      )
    val mac =
      CryptoEngine.computeHmacSha256(subkeys.integrityKey, headerIntegrityInput(draftHeader))
    val header = draftHeader.copy(headerHmacB64 = VaultHeaderStore.b64Encode(mac))
    headerStore.writeHeader(header)

    val db = BlackVaultDatabaseFactory.open(context, vaultType, subkeys.dbKey)
    return ActiveSession(
      vaultType = vaultType,
      vaultId = vaultId,
      vaultSalt = hkdfSalt,
      vmk = vmk,
      subkeys = subkeys,
      database = db,
    )
  }

  private fun tryUnwrapSession(
    header: VaultHeaderStore.VaultHeader,
    password: CharArray,
  ): ActiveSession? {
    val kdfSalt = VaultHeaderStore.b64Decode(header.saltB64)
    val kek = CryptoEngine.deriveKekPbkdf2(password, kdfSalt, header.kdfIterations)
    val vmk =
      try {
        CryptoEngine.decryptAesGcm(
          key = kek,
          iv = VaultHeaderStore.b64Decode(header.wrappedVmkIvB64),
          ciphertext = VaultHeaderStore.b64Decode(header.wrappedVmkB64),
          aad = vmkAad(header.vaultType, header.vaultId),
        )
      } catch (_: GeneralSecurityException) {
        kek.fill(0)
        return null
      }
    kek.fill(0)

    val hkdfSalt = header.vaultId.toByteArray(StandardCharsets.UTF_8)
    val subkeys = CryptoEngine.deriveVaultSubkeys(vmk, hkdfSalt)
    val expectedMac =
      CryptoEngine.computeHmacSha256(subkeys.integrityKey, headerIntegrityInput(header))
    val storedMac = VaultHeaderStore.b64Decode(header.headerHmacB64)
    if (!CryptoEngine.constantTimeEquals(expectedMac, storedMac)) {
      vmk.fill(0)
      subkeys.wipe()
      throw GeneralSecurityException("Vault header integrity check failed")
    }

    val db = BlackVaultDatabaseFactory.open(context, header.vaultType, subkeys.dbKey)
    return ActiveSession(
      vaultType = header.vaultType,
      vaultId = header.vaultId,
      vaultSalt = hkdfSalt,
      vmk = vmk,
      subkeys = subkeys,
      database = db,
    )
  }

  private fun canUnwrapHeader(
    header: VaultHeaderStore.VaultHeader,
    password: CharArray,
  ): Boolean {
    val kdfSalt = VaultHeaderStore.b64Decode(header.saltB64)
    val kek = CryptoEngine.deriveKekPbkdf2(password, kdfSalt, header.kdfIterations)
    return try {
      val vmk =
        CryptoEngine.decryptAesGcm(
          key = kek,
          iv = VaultHeaderStore.b64Decode(header.wrappedVmkIvB64),
          ciphertext = VaultHeaderStore.b64Decode(header.wrappedVmkB64),
          aad = vmkAad(header.vaultType, header.vaultId),
        )
      vmk.fill(0)
      true
    } catch (_: GeneralSecurityException) {
      false
    } finally {
      kek.fill(0)
    }
  }

  private fun vmkAad(vaultType: VaultType, vaultId: String): ByteArray =
    "BLACKVAULT_VMK_V1|${vaultType.name}|$vaultId".toByteArray(StandardCharsets.UTF_8)

  private fun headerIntegrityInput(header: VaultHeaderStore.VaultHeader): ByteArray =
    listOf(
        header.version.toString(),
        header.vaultType.name,
        header.vaultId,
        header.saltB64,
        header.kdfIterations.toString(),
        header.wrappedVmkB64,
        header.wrappedVmkIvB64,
        header.createdAtMs.toString(),
      )
      .joinToString("|")
      .toByteArray(StandardCharsets.UTF_8)

  private fun deleteAttachmentsDir(vaultType: VaultType) {
    val dir = File(context.filesDir, "vault_attachments/${vaultType.name.lowercase()}")
    if (dir.exists()) {
      dir.deleteRecursively()
    }
  }
}
