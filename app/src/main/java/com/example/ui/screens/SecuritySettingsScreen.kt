package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.domain.model.AutoLockTimeout
import com.example.domain.model.PanicShortcutMode
import com.example.domain.model.VaultType
import com.example.security.KeystoreManager
import com.example.ui.components.AnimatedBorderCard
import com.example.ui.components.BlackVaultTopBar
import com.example.ui.components.BorderIntensity
import com.example.ui.components.PasswordStrengthBar
import com.example.ui.components.PremiumDialog
import com.example.ui.components.PremiumVaultCard
import com.example.ui.components.SecurePasswordField
import com.example.ui.components.SecurityModuleCard
import com.example.ui.components.StatusBanner
import com.example.ui.icons.VaultIcons
import com.example.ui.theme.VaultBackground
import com.example.ui.theme.VaultCyan
import com.example.ui.theme.VaultDanger
import com.example.ui.theme.VaultElectricBlue
import com.example.ui.theme.VaultSuccess
import com.example.ui.theme.VaultTextMuted
import com.example.ui.theme.VaultTextPrimary
import com.example.ui.theme.VaultTextSecondary
import com.example.ui.theme.VaultViolet
import com.example.ui.theme.VaultWarning
import com.example.ui.viewmodel.VaultUiState
import java.text.DateFormat
import java.util.Date

/**
 * Screen 12: Security Center Dashboard & Security Controls
 * Displays honest real-time cryptographic & hardware modules with AnimatedBorderCards.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SecuritySettingsScreen(
  activeVaultType: VaultType,
  uiState: VaultUiState,
  panicShortcutMode: PanicShortcutMode,
  showBackButton: Boolean = true,
  bottomNavInset: Dp = 92.dp,
  onRefreshPosture: () -> Unit,
  onEvaluatePassword: (String) -> Unit,
  onEnableBiometric: (allowDeviceCredential: Boolean) -> Unit,
  onDisableBiometric: () -> Unit,
  onSelectAutoLock: (AutoLockTimeout) -> Unit,
  onChangePassword: (current: String, newPwd: String, confirm: String) -> Unit,
  onEmergencyWipe: (confirmationText: String) -> Unit,
  onPanicLock: () -> Unit,
  onBack: () -> Unit,
) {
  val accent = if (activeVaultType == VaultType.HIDDEN) VaultCyan else VaultViolet
  val posture = uiState.securityPosture

  var allowDeviceCredFallback by remember(posture?.deviceCredentialFallbackEnabled) {
    mutableStateOf(posture?.deviceCredentialFallbackEnabled ?: false)
  }
  var currentPassword by remember { mutableStateOf("") }
  var newPassword by remember { mutableStateOf("") }
  var confirmNewPassword by remember { mutableStateOf("") }
  var showWipeDialog by remember { mutableStateOf(false) }
  var wipeConfirmInput by remember { mutableStateOf("") }

  LaunchedEffect(Unit) { onRefreshPosture() }
  LaunchedEffect(newPassword) { onEvaluatePassword(newPassword) }

  Scaffold(
    containerColor = VaultBackground,
    topBar = {
      BlackVaultTopBar(
        title = "Security Center",
        onBack = if (showBackButton) onBack else null,
        onPanicLock = onPanicLock,
        activeVaultType = activeVaultType,
        panicShortcutMode = panicShortcutMode,
      )
    },
  ) { innerPadding ->
    Box(
      modifier =
        Modifier.fillMaxSize()
          .padding(top = innerPadding.calculateTopPadding())
          .imePadding(),
      contentAlignment = Alignment.TopCenter,
    ) {
      LazyColumn(
        modifier = Modifier.widthIn(max = 700.dp).fillMaxSize(),
        contentPadding =
          PaddingValues(
            start = 16.dp,
            end = 16.dp,
            top = 10.dp,
            bottom = bottomNavInset + 28.dp,
          ),
        verticalArrangement = Arrangement.spacedBy(12.dp),
      ) {
        if (uiState.errorMessage != null) {
          item { StatusBanner(message = uiState.errorMessage, isError = true) }
        } else if (uiState.infoMessage != null) {
          item { StatusBanner(message = uiState.infoMessage, isError = false) }
        }

        if (posture != null) {
          item {
            Text(
              text = "LIVE PROTECTION MODULES",
              style = MaterialTheme.typography.labelMedium,
              color = VaultTextMuted,
              modifier = Modifier.padding(horizontal = 4.dp),
            )
          }

          item {
            SecurityModuleCard(
              icon = VaultIcons.ShieldCheck,
              title = "Encryption Engine",
              statusLabel = "AES-256-GCM",
              statusColor = VaultSuccess,
              animatedBorder = true,
              description =
                if (posture.sqlCipherEnabled)
                  "Per-record AES-256-GCM with AAD + SQLCipher database encryption active."
                else "Per-record AES-256-GCM with AAD active (host SQLCipher native unavailable).",
              modifier = Modifier.testTag("security_center_card"),
            )
          }

          item {
            val keystoreLabel =
              when (posture.keystoreCapabilities.keyHardwareLevel) {
                KeystoreManager.KeystoreSecurityLevel.STRONGBOX -> "STRONGBOX HSM"
                KeystoreManager.KeystoreSecurityLevel.TEE_HARDWARE -> "TEE HARDWARE"
                KeystoreManager.KeystoreSecurityLevel.SOFTWARE_ONLY -> "SOFTWARE ONLY"
                KeystoreManager.KeystoreSecurityLevel.UNAVAILABLE -> "UNAVAILABLE"
              }
            val keystoreColor =
              when (posture.keystoreCapabilities.keyHardwareLevel) {
                KeystoreManager.KeystoreSecurityLevel.STRONGBOX,
                KeystoreManager.KeystoreSecurityLevel.TEE_HARDWARE -> VaultSuccess
                else -> VaultWarning
              }
            SecurityModuleCard(
              icon = VaultIcons.KeyRound,
              title = "Android Keystore",
              statusLabel = keystoreLabel,
              statusColor = keystoreColor,
              animatedBorder = true,
              description = posture.keystoreCapabilities.detailText,
            )
          }

          item {
            val bioStatus =
              when {
                posture.biometricEnabled -> "SEALED"
                posture.biometricHardwareSupported -> "READY"
                else -> "UNSUPPORTED"
              }
            SecurityModuleCard(
              icon = VaultIcons.Fingerprint,
              title = "Biometric Protection",
              statusLabel = bioStatus,
              statusColor = if (posture.biometricEnabled) VaultSuccess else VaultWarning,
              description = posture.biometricStatusDetail,
            )
          }

          item {
            SecurityModuleCard(
              icon = VaultIcons.Clock,
              title = "Auto Lock",
              statusLabel = posture.autoLockTimeout.label.uppercase(),
              statusColor = accent,
              description =
                "Clears decrypted keys from RAM on inactivity, screen-off, background, or device lock.",
            )
          }

          item {
            SecurityModuleCard(
              icon = VaultIcons.EyeOff,
              title = "Screenshot Protection",
              statusLabel =
                when {
                  posture.flagSecureEnforced -> "FLAG_SECURE ON"
                  posture.isEmulator -> "EMULATOR PAUSED"
                  else -> "DISABLED"
                },
              statusColor = if (posture.flagSecureEnforced) VaultSuccess else VaultWarning,
              description =
                if (posture.flagSecureEnforced)
                  "Window FLAG_SECURE blocks screenshots, screen recording, and task switcher thumbnails."
                else "Enable Screenshot Protection in Settings on physical devices.",
            )
          }

          item {
            SecurityModuleCard(
              icon = VaultIcons.CloudOff,
              title = "Offline Storage",
              statusLabel =
                if (posture.offlineModeVerified && posture.allowBackupDisabled) "AIR-GAPPED"
                else "CHECK MANIFEST",
              statusColor =
                if (posture.offlineModeVerified && posture.allowBackupDisabled) VaultCyan
                else VaultDanger,
              animatedBorder = true,
              description =
                "Zero INTERNET permissions, allowBackup=false, and strictly local file custody. Cert SHA-256: ${posture.signingCertSha256}",
            )
          }

          item {
            val backupText =
              posture.lastBackupTimestamp?.let {
                DateFormat.getDateTimeInstance(DateFormat.SHORT, DateFormat.SHORT).format(Date(it))
              } ?: "NOT EXPORTED"
            SecurityModuleCard(
              icon = VaultIcons.Backup,
              title = "Backup Protection",
              statusLabel = if (posture.lastBackupTimestamp != null) "EXPORTED" else "PENDING",
              statusColor =
                if (posture.lastBackupTimestamp != null) VaultElectricBlue else VaultWarning,
              description = "Last local encrypted .bvbk export: $backupText",
            )
          }

          if (posture.warnings.isNotEmpty()) {
            item {
              PremiumVaultCard(borderColor = VaultWarning.copy(alpha = 0.45f)) {
                Column(
                  modifier = Modifier.fillMaxWidth().padding(16.dp),
                  verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                  Text(
                    text = "ENVIRONMENT ADVISORIES",
                    style = MaterialTheme.typography.labelMedium,
                    color = VaultWarning,
                  )
                  posture.warnings.forEach { warn ->
                    Text(
                      text = "• $warn",
                      style = MaterialTheme.typography.bodySmall,
                      color = VaultTextSecondary,
                    )
                  }
                }
              }
            }
          }
        }

        // Biometric Control (Primary Vault Only)
        if (activeVaultType == VaultType.NORMAL) {
          item {
            PremiumVaultCard(modifier = Modifier.fillMaxWidth()) {
              Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
              ) {
                Row(
                  modifier = Modifier.fillMaxWidth(),
                  horizontalArrangement = Arrangement.SpaceBetween,
                  verticalAlignment = Alignment.CenterVertically,
                ) {
                  Column(modifier = Modifier.weight(1f)) {
                    Text(
                      "Biometric Hardware Unlock",
                      style = MaterialTheme.typography.titleMedium,
                      color = VaultTextPrimary,
                    )
                    Text(
                      text = "Seals VMK with Android Keystore CryptoObject.",
                      style = MaterialTheme.typography.bodySmall,
                      color = VaultTextSecondary,
                    )
                  }
                  Switch(
                    checked = posture?.biometricEnabled == true,
                    enabled = posture?.biometricHardwareSupported == true,
                    onCheckedChange = { enable ->
                      if (enable) onEnableBiometric(allowDeviceCredFallback)
                      else onDisableBiometric()
                    },
                    modifier = Modifier.testTag("biometric_toggle_switch"),
                  )
                }

                Row(
                  modifier = Modifier.fillMaxWidth(),
                  horizontalArrangement = Arrangement.SpaceBetween,
                  verticalAlignment = Alignment.CenterVertically,
                ) {
                  Column(modifier = Modifier.weight(1f)) {
                    Text(
                      "Device Credential Fallback",
                      style = MaterialTheme.typography.titleSmall,
                      color = VaultTextPrimary,
                    )
                    Text(
                      text = "Allow device PIN/pattern fallback when explicitly enabled (API 30+).",
                      style = MaterialTheme.typography.bodySmall,
                      color = VaultTextSecondary,
                    )
                  }
                  Switch(
                    checked = allowDeviceCredFallback,
                    enabled = posture?.biometricHardwareSupported == true,
                    onCheckedChange = { checked ->
                      allowDeviceCredFallback = checked
                      if (posture?.biometricEnabled == true) {
                        onEnableBiometric(checked)
                      }
                    },
                    modifier = Modifier.testTag("device_credential_fallback_switch"),
                  )
                }
              }
            }
          }
        }

        // Auto-Lock Timeout Selector
        item {
          PremiumVaultCard(modifier = Modifier.fillMaxWidth()) {
            Column(
              modifier = Modifier.padding(16.dp),
              verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
              Text(
                "Inactivity Auto-Lock Timeout",
                style = MaterialTheme.typography.titleMedium,
                color = VaultTextPrimary,
              )
              Text(
                text =
                  "Vault also locks automatically on background transition, screen-off, device lock, and process restart.",
                style = MaterialTheme.typography.bodySmall,
                color = VaultTextSecondary,
              )
              FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
              ) {
                AutoLockTimeout.entries.forEach { timeout ->
                  FilterChip(
                    selected = posture?.autoLockTimeout == timeout,
                    onClick = { onSelectAutoLock(timeout) },
                    label = { Text(timeout.label) },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.testTag("autolock_${timeout.name.lowercase()}"),
                  )
                }
              }
            }
          }
        }

        // Change Master Password
        item {
          AnimatedBorderCard(
            intensity = BorderIntensity.SUBTLE,
            cornerRadius = 22.dp,
            primaryBeamColor = accent,
            secondaryBeamColor = VaultElectricBlue,
            modifier = Modifier.fillMaxWidth(),
          ) {
            Column(
              modifier = Modifier.padding(18.dp),
              verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
              Text(
                text =
                  if (activeVaultType == VaultType.HIDDEN) "Change Hidden Vault Password"
                  else "Change Master Password",
                style = MaterialTheme.typography.titleMedium,
                color = VaultTextPrimary,
              )
              SecurePasswordField(
                value = currentPassword,
                onValueChange = { currentPassword = it },
                label = "Current Password",
                testTag = "change_pwd_current_input",
                imeAction = ImeAction.Next,
              )
              SecurePasswordField(
                value = newPassword,
                onValueChange = { newPassword = it },
                label = "New Password (min 12 chars)",
                testTag = "change_pwd_new_input",
                imeAction = ImeAction.Next,
              )
              PasswordStrengthBar(strength = uiState.passwordStrength)
              SecurePasswordField(
                value = confirmNewPassword,
                onValueChange = { confirmNewPassword = it },
                label = "Confirm New Password",
                testTag = "change_pwd_confirm_input",
                imeAction = ImeAction.Done,
              )
              Button(
                onClick = {
                  onChangePassword(currentPassword, newPassword, confirmNewPassword)
                  currentPassword = ""
                  newPassword = ""
                  confirmNewPassword = ""
                },
                enabled =
                  !uiState.isBusy &&
                    currentPassword.isNotEmpty() &&
                    uiState.passwordStrength.meetsMinimum &&
                    newPassword == confirmNewPassword,
                colors = ButtonDefaults.buttonColors(containerColor = accent),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth().height(52.dp).testTag("change_pwd_submit_button"),
              ) {
                Text("Rotate Salt & Update Password", color = VaultBackground)
              }
            }
          }
        }

        // Emergency Wipe
        item {
          OutlinedButton(
            onClick = { showWipeDialog = true },
            border = BorderStroke(1.dp, VaultDanger.copy(alpha = 0.6f)),
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier.fillMaxWidth().height(52.dp).testTag("emergency_wipe_button"),
          ) {
            Text("Emergency Wipe All Vault Data", color = VaultDanger)
          }
        }
      }
    }
  }

  if (showWipeDialog) {
    PremiumDialog(
      onDismissRequest = { showWipeDialog = false },
      title = "Confirm Emergency Wipe",
      accentColor = VaultDanger,
      titleColor = VaultDanger,
      content = {
        Text(
          text =
            "This permanently deletes both Normal and Hidden databases, all encrypted attachments, vault headers, and Keystore keys. Type \"WIPE VAULT\" to proceed.",
          style = MaterialTheme.typography.bodySmall,
          color = VaultTextSecondary,
        )
        Spacer(modifier = Modifier.height(12.dp))
        OutlinedTextField(
          value = wipeConfirmInput,
          onValueChange = { wipeConfirmInput = it },
          label = { Text("Type WIPE VAULT") },
          singleLine = true,
          shape = RoundedCornerShape(14.dp),
          modifier = Modifier.fillMaxWidth().testTag("emergency_wipe_confirm_input"),
        )
      },
      actions = {
        TextButton(onClick = { showWipeDialog = false }) { Text("Cancel") }
        Spacer(modifier = Modifier.width(8.dp))
        TextButton(
          onClick = {
            val text = wipeConfirmInput
            wipeConfirmInput = ""
            showWipeDialog = false
            onEmergencyWipe(text)
          },
          modifier = Modifier.testTag("emergency_wipe_confirm_button"),
        ) {
          Text("WIPE NOW", color = VaultDanger)
        }
      },
    )
  }
}
