package com.example.ui.viewmodel

import android.app.Application
import android.net.Uri
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.BlackVaultApplication
import com.example.data.local.BlackVaultDatabaseFactory
import com.example.data.repository.BackupRepository
import com.example.data.repository.VaultSessionManager
import com.example.domain.model.AnimationIntensity
import com.example.domain.model.AutoLockTimeout
import com.example.domain.model.FontScalePreset
import com.example.domain.model.PanicShortcutMode
import com.example.domain.model.PasswordStrength
import com.example.domain.model.SecurityPosture
import com.example.domain.model.VaultType
import com.example.security.BiometricAuthHelper
import com.example.security.CryptoEngine
import com.example.security.KeystoreManager
import com.example.security.SecurityEnvironmentInspector
import com.example.security.VaultHeaderStore
import javax.crypto.Cipher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class VaultUiState(
  val isBusy: Boolean = false,
  val errorMessage: String? = null,
  val infoMessage: String? = null,
  val lockoutRemainingSeconds: Long = 0L,
  val failedAttempts: Int = 0,
  val passwordStrength: PasswordStrength = CryptoEngine.evaluatePasswordStrength(""),
  val securityPosture: SecurityPosture? = null,
  val biometricAvailability: BiometricAuthHelper.BiometricAvailability? = null,
)

class VaultViewModel(application: Application) : AndroidViewModel(application) {

  private val app = application as BlackVaultApplication
  val sessionManager: VaultSessionManager = app.sessionManager
  private val backupRepository: BackupRepository = app.backupRepository

  val isVaultInitialized: StateFlow<Boolean> = sessionManager.isVaultInitialized
  val isHiddenVaultConfigured: StateFlow<Boolean> = sessionManager.isHiddenVaultConfigured
  val activeVaultType: StateFlow<VaultType?> = sessionManager.activeVaultType
  val preferences: StateFlow<VaultHeaderStore.SecurityPreferences> = sessionManager.preferences

  private val _uiState = MutableStateFlow(VaultUiState())
  val uiState: StateFlow<VaultUiState> = _uiState.asStateFlow()

  private val _showPrivacyOverlay = MutableStateFlow(false)
  val showPrivacyOverlay: StateFlow<Boolean> = _showPrivacyOverlay.asStateFlow()

  private var tickerJob: Job? = null

  init {
    refreshLockoutCountdown()
    refreshSecurityPosture()
  }

  fun setPrivacyOverlayVisible(visible: Boolean) {
    if (preferences.value.privacyOverlayEnabled) {
      _showPrivacyOverlay.value = visible
    } else {
      _showPrivacyOverlay.value = false
    }
  }

  fun setExternalSystemPromptActive(active: Boolean) {
    app.isExternalSystemPromptActive = active
  }

  fun recordActivity() {
    sessionManager.recordUserActivity()
  }

  fun clearMessages() {
    _uiState.update { it.copy(errorMessage = null, infoMessage = null) }
  }

  fun evaluatePassword(password: String) {
    _uiState.update { it.copy(passwordStrength = CryptoEngine.evaluatePasswordStrength(password)) }
  }

  fun refreshLockoutCountdown() {
    val status = sessionManager.bruteForceProtector.getStatus()
    _uiState.update {
      it.copy(
        lockoutRemainingSeconds = ((status.remainingMillis + 999L) / 1000L).coerceAtLeast(0L),
        failedAttempts = status.failedAttempts,
      )
    }
    ensureTickerRunningIfNeeded()
  }

  fun refreshSecurityPosture() {
    viewModelScope.launch(Dispatchers.Default) {
      val env = SecurityEnvironmentInspector.inspect(app)
      val bio = BiometricAuthHelper.checkAvailability(app)
      val prefs = preferences.value
      val sqlCipherActive = BlackVaultDatabaseFactory.isSqlCipherActive()

      val warnings = mutableListOf<String>()
      if (!env.keystoreCapabilities.isAvailable) {
        warnings.add("Android Keystore is unavailable; biometric hardware binding is disabled.")
      } else if (
        env.keystoreCapabilities.keyHardwareLevel ==
          KeystoreManager.KeystoreSecurityLevel.SOFTWARE_ONLY
      ) {
        warnings.add("Device Keystore is software-backed (no TEE/StrongBox hardware detected).")
      }
      if (!bio.isStrongBiometricAvailable) {
        warnings.add(bio.statusMessage)
      }
      if (prefs.lastBackupTimestamp == null) {
        warnings.add("No local encrypted backup has been exported yet.")
      }
      if (env.rootIndicatorsDetected) {
        warnings.add("Root/privileged indicators detected on device; memory & OS isolation reduced.")
      }
      if (env.debuggerAttached) {
        warnings.add("Active debugger attachment detected.")
      }
      if (env.isDebuggableBuild) {
        warnings.add("Running a debuggable build configuration.")
      }
      if (!sqlCipherActive) {
        warnings.add("SQLCipher native library unavailable in current host environment.")
      }
      if (!prefs.screenshotProtectionEnabled) {
        warnings.add(
          if (env.isEmulator) {
            "FLAG_SECURE screenshot protection is paused for emulator display streaming; enable it in Privacy Settings on physical hardware."
          } else {
            "FLAG_SECURE screenshot protection is disabled in Privacy Settings."
          }
        )
      }

      val posture =
        SecurityPosture(
          aesGcmActive = true,
          sqlCipherEnabled = sqlCipherActive,
          keystoreCapabilities = env.keystoreCapabilities,
          biometricHardwareSupported = bio.isStrongBiometricAvailable,
          biometricEnabled = prefs.biometricEnabled && KeystoreManager.hasBiometricKey(),
          biometricStatusDetail = bio.statusMessage,
          deviceCredentialFallbackEnabled = prefs.deviceCredentialFallback,
          autoLockTimeout = prefs.autoLockTimeout,
          flagSecureEnforced = prefs.screenshotProtectionEnabled,
          privacyOverlayEnabled = prefs.privacyOverlayEnabled,
          offlineModeVerified = env.offlineManifestVerified,
          allowBackupDisabled = env.allowBackupDisabled,
          lastBackupTimestamp = prefs.lastBackupTimestamp,
          hiddenVaultConfigured = isHiddenVaultConfigured.value,
          rootIndicatorsDetected = env.rootIndicatorsDetected,
          rootReasons = env.rootReasons,
          debuggerAttached = env.debuggerAttached,
          isDebuggableBuild = env.isDebuggableBuild,
          isEmulator = env.isEmulator,
          signingCertSha256 = env.signingCertSha256,
          warnings = warnings,
        )
      _uiState.update { it.copy(securityPosture = posture, biometricAvailability = bio) }
    }
  }

  fun setupPrimaryVault(password: String, confirmPassword: String, acknowledgedLoss: Boolean) {
    if (password.length < CryptoEngine.MIN_MASTER_PASSWORD_LENGTH) {
      _uiState.update {
        it.copy(
          errorMessage =
            "Master password must be at least ${CryptoEngine.MIN_MASTER_PASSWORD_LENGTH} characters."
        )
      }
      return
    }
    if (password != confirmPassword) {
      _uiState.update { it.copy(errorMessage = "Passwords do not match.") }
      return
    }
    if (!acknowledgedLoss) {
      _uiState.update {
        it.copy(
          errorMessage =
            "Please confirm that you understand lost master passwords cannot be recovered."
        )
      }
      return
    }

    viewModelScope.launch {
      _uiState.update { it.copy(isBusy = true, errorMessage = null, infoMessage = null) }
      val result = sessionManager.createPrimaryVault(password.toCharArray())
      if (result.isSuccess) {
        _uiState.update { it.copy(isBusy = false, errorMessage = null) }
        ensureTickerRunningIfNeeded()
        refreshSecurityPosture()
      } else {
        _uiState.update {
          it.copy(
            isBusy = false,
            errorMessage = result.exceptionOrNull()?.message ?: "Vault initialization failed.",
          )
        }
      }
    }
  }

  fun unlockWithPassword(password: String) {
    if (password.isEmpty()) {
      _uiState.update { it.copy(errorMessage = "Enter your master password.") }
      return
    }
    viewModelScope.launch {
      _uiState.update { it.copy(isBusy = true, errorMessage = null, infoMessage = null) }
      when (val outcome = sessionManager.unlockWithPassword(password.toCharArray())) {
        is VaultSessionManager.UnlockOutcome.Success -> {
          _uiState.update {
            it.copy(
              isBusy = false,
              errorMessage = null,
              lockoutRemainingSeconds = 0L,
              failedAttempts = 0,
            )
          }
          ensureTickerRunningIfNeeded()
          refreshSecurityPosture()
        }
        is VaultSessionManager.UnlockOutcome.Throttled -> {
          val secs = ((outcome.remainingMillis + 999L) / 1000L).coerceAtLeast(1L)
          _uiState.update {
            it.copy(
              isBusy = false,
              lockoutRemainingSeconds = secs,
              failedAttempts = outcome.failedAttempts,
              errorMessage = "Too many failed attempts. Wait ${secs}s before trying again.",
            )
          }
          ensureTickerRunningIfNeeded()
        }
        is VaultSessionManager.UnlockOutcome.InvalidCredentials -> {
          val secs =
            if (outcome.lockoutMillis > 0L) ((outcome.lockoutMillis + 999L) / 1000L) else 0L
          val msg =
            if (secs > 0L) {
              "Authentication failed. Rate limit active for ${secs}s."
            } else {
              "Authentication failed. Verify your password and try again."
            }
          _uiState.update {
            it.copy(
              isBusy = false,
              lockoutRemainingSeconds = secs,
              failedAttempts = outcome.failedAttempts,
              errorMessage = msg,
            )
          }
          ensureTickerRunningIfNeeded()
        }
        is VaultSessionManager.UnlockOutcome.IntegrityFailure -> {
          _uiState.update {
            it.copy(isBusy = false, errorMessage = outcome.message)
          }
        }
      }
    }
  }

  fun triggerBiometricUnlock(activity: FragmentActivity) {
    val bioRecord = sessionManager.headerStore.readBiometricWrap()
    if (bioRecord == null || !preferences.value.biometricEnabled) {
      _uiState.update {
        it.copy(errorMessage = "Biometric unlock is not configured. Use your master password.")
      }
      return
    }
    val status = sessionManager.bruteForceProtector.getStatus()
    if (status.isLockedOut) {
      val secs = ((status.remainingMillis + 999L) / 1000L).coerceAtLeast(1L)
      _uiState.update {
        it.copy(
          lockoutRemainingSeconds = secs,
          errorMessage = "Rate limit active. Wait ${secs}s before trying again.",
        )
      }
      return
    }

    val cipher: Cipher? =
      try {
        KeystoreManager.createDecryptCipherForBiometric(VaultHeaderStore.b64Decode(bioRecord.ivB64))
      } catch (e: Exception) {
        null
      }

    if (cipher == null) {
      sessionManager.disableBiometricUnlock()
      _uiState.update {
        it.copy(
          errorMessage =
            "Biometric key was invalidated (for example after biometric enrollment changes). Unlock with your master password and re-enable biometrics."
        )
      }
      refreshSecurityPosture()
      return
    }

    setExternalSystemPromptActive(true)
    BiometricAuthHelper.authenticateWithCryptoObject(
      activity = activity,
      title = "Unlock BLACKVAULT",
      subtitle = "Authenticate to release hardware-sealed vault key",
      negativeButtonText = "Use Master Password",
      cipher = cipher,
      allowDeviceCredential = bioRecord.allowDeviceCredential,
      onSuccess = { authedCipher ->
        setExternalSystemPromptActive(false)
        viewModelScope.launch {
          when (val outcome = sessionManager.unlockWithBiometricCipher(authedCipher)) {
            is VaultSessionManager.UnlockOutcome.Success -> {
              _uiState.update { it.copy(errorMessage = null, failedAttempts = 0) }
              ensureTickerRunningIfNeeded()
              refreshSecurityPosture()
            }
            is VaultSessionManager.UnlockOutcome.IntegrityFailure -> {
              _uiState.update { it.copy(errorMessage = outcome.message) }
            }
            is VaultSessionManager.UnlockOutcome.Throttled -> {
              val secs = ((outcome.remainingMillis + 999L) / 1000L).coerceAtLeast(1L)
              _uiState.update {
                it.copy(lockoutRemainingSeconds = secs, errorMessage = "Wait ${secs}s.")
              }
              ensureTickerRunningIfNeeded()
            }
            is VaultSessionManager.UnlockOutcome.InvalidCredentials -> {
              _uiState.update { it.copy(errorMessage = "Biometric verification failed.") }
            }
          }
        }
      },
      onError = { message, isCancelled ->
        setExternalSystemPromptActive(false)
        if (!isCancelled) {
          _uiState.update { it.copy(errorMessage = message) }
        }
      },
    )
  }

  fun enableBiometricUnlock(activity: FragmentActivity, allowDeviceCredential: Boolean) {
    if (!sessionManager.isUnlocked() || activeVaultType.value != VaultType.NORMAL) {
      _uiState.update {
        it.copy(errorMessage = "Biometric unlock can only be configured inside the primary vault.")
      }
      return
    }
    val availability = BiometricAuthHelper.checkAvailability(app)
    if (!availability.isStrongBiometricAvailable) {
      _uiState.update { it.copy(errorMessage = availability.statusMessage) }
      return
    }

    try {
      KeystoreManager.generateBiometricKey(app, allowDeviceCredential)
      val encryptCipher =
        KeystoreManager.createEncryptCipherForBiometric()
          ?: run {
            _uiState.update {
              it.copy(errorMessage = "Could not initialize Keystore biometric cipher.")
            }
            return
          }

      setExternalSystemPromptActive(true)
      BiometricAuthHelper.authenticateWithCryptoObject(
        activity = activity,
        title = "Enable Hardware Biometric Seal",
        subtitle = "Confirm biometric to seal vault encryption key in Android Keystore",
        negativeButtonText = "Cancel",
        cipher = encryptCipher,
        allowDeviceCredential = allowDeviceCredential,
        onSuccess = { authedCipher ->
          setExternalSystemPromptActive(false)
          val ok = sessionManager.sealBiometricWrapWithCipher(authedCipher, allowDeviceCredential)
          if (ok) {
            _uiState.update {
              it.copy(infoMessage = "Biometric hardware key binding enabled.", errorMessage = null)
            }
          } else {
            _uiState.update { it.copy(errorMessage = "Failed to seal vault key with biometric.") }
          }
          refreshSecurityPosture()
        },
        onError = { message, isCancelled ->
          setExternalSystemPromptActive(false)
          KeystoreManager.deleteBiometricKey()
          if (!isCancelled) {
            _uiState.update { it.copy(errorMessage = message) }
          }
        },
      )
    } catch (e: Exception) {
      setExternalSystemPromptActive(false)
      KeystoreManager.deleteBiometricKey()
      _uiState.update {
        it.copy(errorMessage = "Biometric hardware setup unsupported: ${e.message ?: "Error"}")
      }
    }
  }

  fun disableBiometricUnlock() {
    sessionManager.disableBiometricUnlock()
    _uiState.update { it.copy(infoMessage = "Biometric unlock disabled and Keystore key removed.") }
    refreshSecurityPosture()
  }

  fun changeMasterPassword(
    currentPassword: String,
    newPassword: String,
    confirmNewPassword: String,
  ) {
    if (newPassword.length < CryptoEngine.MIN_MASTER_PASSWORD_LENGTH) {
      _uiState.update {
        it.copy(
          errorMessage =
            "New password must be at least ${CryptoEngine.MIN_MASTER_PASSWORD_LENGTH} characters."
        )
      }
      return
    }
    if (newPassword != confirmNewPassword) {
      _uiState.update { it.copy(errorMessage = "New passwords do not match.") }
      return
    }
    val target = activeVaultType.value ?: VaultType.NORMAL
    viewModelScope.launch {
      _uiState.update { it.copy(isBusy = true, errorMessage = null, infoMessage = null) }
      val result =
        sessionManager.changeMasterPassword(
          currentPassword = currentPassword.toCharArray(),
          newPassword = newPassword.toCharArray(),
          targetVault = target,
        )
      if (result.isSuccess) {
        if (target == VaultType.NORMAL && preferences.value.biometricEnabled) {
          // Biometric wrap still points to same VMK, which remains valid!
        }
        _uiState.update {
          it.copy(
            isBusy = false,
            infoMessage = "Password updated and vault header re-wrapped with fresh random salt.",
          )
        }
      } else {
        _uiState.update {
          it.copy(
            isBusy = false,
            errorMessage = result.exceptionOrNull()?.message ?: "Could not update password.",
          )
        }
      }
    }
  }

  fun setupHiddenVault(
    currentMasterPassword: String,
    hiddenPassword: String,
    confirmHiddenPassword: String,
  ) {
    if (hiddenPassword.length < CryptoEngine.MIN_MASTER_PASSWORD_LENGTH) {
      _uiState.update {
        it.copy(
          errorMessage =
            "Hidden vault password must be at least ${CryptoEngine.MIN_MASTER_PASSWORD_LENGTH} characters."
        )
      }
      return
    }
    if (hiddenPassword != confirmHiddenPassword) {
      _uiState.update { it.copy(errorMessage = "Hidden passwords do not match.") }
      return
    }
    viewModelScope.launch {
      _uiState.update { it.copy(isBusy = true, errorMessage = null, infoMessage = null) }
      val res =
        sessionManager.createHiddenVault(
          hiddenPassword = hiddenPassword.toCharArray(),
          currentMasterPasswordCheck = currentMasterPassword.toCharArray(),
        )
      if (res.isSuccess) {
        _uiState.update {
          it.copy(
            isBusy = false,
            infoMessage =
              "Separate encrypted Hidden Vault initialized. Enter its password at lock screen to access it.",
          )
        }
        refreshSecurityPosture()
      } else {
        _uiState.update {
          it.copy(
            isBusy = false,
            errorMessage = res.exceptionOrNull()?.message ?: "Failed to create hidden vault.",
          )
        }
      }
    }
  }

  fun deleteHiddenVault() {
    viewModelScope.launch {
      val res = sessionManager.deleteHiddenVault()
      if (res.isSuccess) {
        _uiState.update { it.copy(infoMessage = "Hidden vault erased.") }
        refreshSecurityPosture()
      } else {
        _uiState.update { it.copy(errorMessage = "Failed to delete hidden vault.") }
      }
    }
  }

  fun exportBackupToUri(uri: Uri, backupPassword: String, confirmPassword: String) {
    if (backupPassword.length < CryptoEngine.MIN_MASTER_PASSWORD_LENGTH) {
      _uiState.update {
        it.copy(
          errorMessage =
            "Backup password must be at least ${CryptoEngine.MIN_MASTER_PASSWORD_LENGTH} characters."
        )
      }
      return
    }
    if (backupPassword != confirmPassword) {
      _uiState.update { it.copy(errorMessage = "Backup passwords do not match.") }
      return
    }
    viewModelScope.launch {
      _uiState.update { it.copy(isBusy = true, errorMessage = null, infoMessage = null) }
      val bytesResult = backupRepository.exportEncryptedBackupBytes(backupPassword.toCharArray())
      if (bytesResult.isFailure) {
        _uiState.update {
          it.copy(
            isBusy = false,
            errorMessage = bytesResult.exceptionOrNull()?.message ?: "Backup export failed.",
          )
        }
        return@launch
      }
      val writeResult =
        withContext(Dispatchers.IO) {
          runCatching {
            val out = app.contentResolver.openOutputStream(uri)
              ?: throw IllegalStateException("Unable to open destination file.")
            out.use { it.write(bytesResult.getOrThrow()) }
          }
        }
      if (writeResult.isSuccess) {
        _uiState.update {
          it.copy(
            isBusy = false,
            infoMessage = "Encrypted AES-256-GCM backup exported locally.",
          )
        }
        refreshSecurityPosture()
      } else {
        _uiState.update {
          it.copy(
            isBusy = false,
            errorMessage = writeResult.exceptionOrNull()?.message ?: "Failed writing backup file.",
          )
        }
      }
    }
  }

  fun restoreBackupFromUri(uri: Uri, backupPassword: String) {
    if (backupPassword.isEmpty()) {
      _uiState.update { it.copy(errorMessage = "Enter the backup decryption password.") }
      return
    }
    viewModelScope.launch {
      _uiState.update { it.copy(isBusy = true, errorMessage = null, infoMessage = null) }
      val readResult =
        withContext(Dispatchers.IO) {
          runCatching {
            val input = app.contentResolver.openInputStream(uri)
              ?: throw IllegalStateException("Unable to read selected backup file.")
            input.use { it.readBytes() }
          }
        }
      if (readResult.isFailure) {
        _uiState.update {
          it.copy(
            isBusy = false,
            errorMessage = readResult.exceptionOrNull()?.message ?: "Cannot read backup file.",
          )
        }
        return@launch
      }

      val restoreResult =
        backupRepository.restoreEncryptedBackupBytes(
          backupBytes = readResult.getOrThrow(),
          backupPassword = backupPassword.toCharArray(),
        )
      if (restoreResult.isSuccess) {
        val summary = restoreResult.getOrThrow()
        _uiState.update {
          it.copy(
            isBusy = false,
            infoMessage =
              "Restored ${summary.restoredNotesCount} encrypted note(s) with verified integrity.",
          )
        }
      } else {
        _uiState.update {
          it.copy(
            isBusy = false,
            errorMessage =
              restoreResult.exceptionOrNull()?.message
                ?: "Backup decryption or integrity verification failed.",
          )
        }
      }
    }
  }

  fun setAutoLockTimeout(timeout: AutoLockTimeout) {
    sessionManager.setAutoLockTimeout(timeout)
    refreshSecurityPosture()
  }

  fun setPrivacyOverlayEnabled(enabled: Boolean) {
    sessionManager.updatePreferences { it.copy(privacyOverlayEnabled = enabled) }
    refreshSecurityPosture()
  }

  fun setScreenshotProtectionEnabled(enabled: Boolean) {
    sessionManager.updatePreferences { it.copy(screenshotProtectionEnabled = enabled) }
    refreshSecurityPosture()
  }

  fun setClearClipboardOnPanic(enabled: Boolean) {
    sessionManager.updatePreferences { it.copy(clearClipboardOnPanic = enabled) }
  }

  fun setPanicShortcutMode(mode: PanicShortcutMode) {
    sessionManager.setPanicShortcutMode(mode)
  }

  fun setNotificationPrivacyEnabled(enabled: Boolean) {
    sessionManager.updatePreferences { it.copy(notificationPrivacyEnabled = enabled) }
  }

  fun setAnimationIntensity(intensity: AnimationIntensity) {
    sessionManager.updatePreferences { it.copy(animationIntensity = intensity) }
  }

  fun setReducedMotionEnabled(enabled: Boolean) {
    sessionManager.updatePreferences { it.copy(reducedMotionEnabled = enabled) }
  }

  fun setFontScalePreset(preset: FontScalePreset) {
    sessionManager.updatePreferences { it.copy(fontScalePreset = preset) }
  }

  fun setAutoSaveNotesEnabled(enabled: Boolean) {
    sessionManager.updatePreferences { it.copy(autoSaveNotesEnabled = enabled) }
  }

  fun lockNow() {
    sessionManager.lockVault()
    _uiState.update { it.copy(errorMessage = null, infoMessage = null) }
    ensureTickerRunningIfNeeded()
  }

  fun triggerPanicLock() {
    sessionManager.panicLock()
    _uiState.update {
      it.copy(
        errorMessage = null,
        infoMessage = "Panic Lock activated. Sensitive memory & clipboard cleared.",
      )
    }
    ensureTickerRunningIfNeeded()
  }

  fun emergencyWipe(confirmationText: String) {
    if (confirmationText.trim() != "WIPE VAULT") {
      _uiState.update {
        it.copy(errorMessage = "Type \"WIPE VAULT\" exactly to confirm emergency wipe.")
      }
      return
    }
    sessionManager.emergencyWipeAll()
    _uiState.update {
      it.copy(errorMessage = null, infoMessage = "All vault data and keys wiped.")
    }
    ensureTickerRunningIfNeeded()
  }

  private fun ensureTickerRunningIfNeeded() {
    val needsTicker = sessionManager.isUnlocked() || _uiState.value.lockoutRemainingSeconds > 0L
    if (!needsTicker) {
      tickerJob?.cancel()
      tickerJob = null
      return
    }
    if (tickerJob?.isActive == true) return
    tickerJob =
      viewModelScope.launch(Dispatchers.Default) {
        while (isActive) {
          delay(1000L)
          val status = sessionManager.bruteForceProtector.getStatus()
          val secs = ((status.remainingMillis + 999L) / 1000L).coerceAtLeast(0L)
          if (_uiState.value.lockoutRemainingSeconds != secs ||
            _uiState.value.failedAttempts != status.failedAttempts
          ) {
            _uiState.update {
              it.copy(lockoutRemainingSeconds = secs, failedAttempts = status.failedAttempts)
            }
          }

          if (sessionManager.isUnlocked()) {
            val timeout = preferences.value.autoLockTimeout
            if (timeout != AutoLockTimeout.IMMEDIATE) {
              val elapsed = System.currentTimeMillis() - sessionManager.getLastActivityMs()
              if (elapsed >= timeout.durationMillis) {
                sessionManager.lockVault()
                _uiState.update {
                  it.copy(infoMessage = "Vault locked automatically after inactivity.")
                }
              }
            }
          }

          if (!sessionManager.isUnlocked() && secs == 0L) {
            break
          }
        }
        tickerJob = null
      }
  }

  override fun onCleared() {
    tickerJob?.cancel()
    super.onCleared()
  }
}
