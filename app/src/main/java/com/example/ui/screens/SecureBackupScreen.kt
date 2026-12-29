package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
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
import androidx.compose.ui.unit.dp
import com.example.domain.model.PanicShortcutMode
import com.example.domain.model.VaultType
import com.example.ui.components.AnimatedBorderCard
import com.example.ui.components.BlackVaultTopBar
import com.example.ui.components.BorderIntensity
import com.example.ui.components.PasswordStrengthBar
import com.example.ui.components.PremiumVaultCard
import com.example.ui.components.SecurePasswordField
import com.example.ui.components.SecurityBadgeChip
import com.example.ui.components.StatusBanner
import com.example.ui.icons.VaultIcons
import com.example.ui.theme.VaultBackground
import com.example.ui.theme.VaultCyan
import com.example.ui.theme.VaultElectricBlue
import com.example.ui.theme.VaultTextPrimary
import com.example.ui.theme.VaultTextSecondary
import com.example.ui.theme.VaultViolet
import com.example.ui.viewmodel.VaultUiState
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Screen 11: Secure Backup & Restore
 */
@Composable
fun SecureBackupScreen(
  activeVaultType: VaultType,
  uiState: VaultUiState,
  panicShortcutMode: PanicShortcutMode,
  onSetExternalPromptActive: (Boolean) -> Unit,
  onEvaluatePassword: (String) -> Unit,
  onExportBackup: (uri: Uri, password: String, confirm: String) -> Unit,
  onRestoreBackup: (uri: Uri, password: String) -> Unit,
  onPanicLock: () -> Unit,
  onBack: () -> Unit,
) {
  val accent = if (activeVaultType == VaultType.HIDDEN) VaultCyan else VaultViolet
  var exportPwd by remember { mutableStateOf("") }
  var exportConfirmPwd by remember { mutableStateOf("") }
  var restorePwd by remember { mutableStateOf("") }

  LaunchedEffect(exportPwd) { onEvaluatePassword(exportPwd) }

  val createBackupLauncher =
    rememberLauncherForActivityResult(
      ActivityResultContracts.CreateDocument("application/octet-stream")
    ) { uri ->
      onSetExternalPromptActive(false)
      if (uri != null) {
        val p1 = exportPwd
        val p2 = exportConfirmPwd
        exportPwd = ""
        exportConfirmPwd = ""
        onExportBackup(uri, p1, p2)
      }
    }

  val openBackupLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
      onSetExternalPromptActive(false)
      if (uri != null) {
        val pwd = restorePwd
        restorePwd = ""
        onRestoreBackup(uri, pwd)
      }
    }

  Scaffold(
    containerColor = VaultBackground,
    topBar = {
      BlackVaultTopBar(
        title = "Secure Backup",
        onBack = onBack,
        onPanicLock = onPanicLock,
        activeVaultType = activeVaultType,
        panicShortcutMode = panicShortcutMode,
      )
    },
  ) { innerPadding ->
    Box(
      modifier =
        Modifier.fillMaxSize()
          .padding(innerPadding)
          .navigationBarsPadding()
          .imePadding(),
      contentAlignment = Alignment.TopCenter,
    ) {
      Column(
        modifier =
          Modifier.widthIn(max = 640.dp)
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
      ) {
        AnimatedBorderCard(
          intensity = BorderIntensity.SUBTLE,
          cornerRadius = 22.dp,
          primaryBeamColor = accent,
          secondaryBeamColor = VaultElectricBlue,
          modifier = Modifier.fillMaxWidth(),
        ) {
          Column(modifier = Modifier.padding(18.dp)) {
            SecurityBadgeChip("LOCAL AUTHENTICATED .BVBK", accentColor = accent)
            Spacer(modifier = Modifier.height(8.dp))
            Text(
              text = "Offline Encrypted Archive",
              style = MaterialTheme.typography.titleMedium,
              color = VaultTextPrimary,
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
              text =
                "Backups are encrypted locally using PBKDF2-HMAC-SHA256 (310,000 iterations) and AES-256-GCM. Wrong passwords or modified files are cryptographically rejected. Never uploaded to cloud storage.",
              style = MaterialTheme.typography.bodySmall,
              color = VaultTextSecondary,
            )
          }
        }

        if (uiState.errorMessage != null) {
          StatusBanner(message = uiState.errorMessage, isError = true)
        } else if (uiState.infoMessage != null) {
          StatusBanner(message = uiState.infoMessage, isError = false)
        }

        PremiumVaultCard(modifier = Modifier.fillMaxWidth()) {
          Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
          ) {
            Text("Export Encrypted Backup", style = MaterialTheme.typography.titleMedium, color = VaultTextPrimary)
            SecurePasswordField(
              value = exportPwd,
              onValueChange = { exportPwd = it },
              label = "Backup Encryption Password (min 12 chars)",
              testTag = "backup_export_password_input",
              imeAction = ImeAction.Next,
            )
            PasswordStrengthBar(strength = uiState.passwordStrength)
            SecurePasswordField(
              value = exportConfirmPwd,
              onValueChange = { exportConfirmPwd = it },
              label = "Confirm Backup Password",
              testTag = "backup_export_confirm_input",
              imeAction = ImeAction.Done,
            )
            Button(
              onClick = {
                val stamp = SimpleDateFormat("yyyyMMdd-HHmm", Locale.US).format(Date())
                onSetExternalPromptActive(true)
                createBackupLauncher.launch("blackvault-backup-$stamp.bvbk")
              },
              enabled =
                !uiState.isBusy &&
                  uiState.passwordStrength.meetsMinimum &&
                  exportPwd == exportConfirmPwd,
              colors = ButtonDefaults.buttonColors(containerColor = accent),
              shape = RoundedCornerShape(16.dp),
              modifier = Modifier.fillMaxWidth().height(52.dp).testTag("backup_export_button"),
            ) {
              Icon(
                imageVector = VaultIcons.Backup,
                contentDescription = null,
                tint = VaultBackground,
                modifier = Modifier.size(18.dp),
              )
              Spacer(modifier = Modifier.width(8.dp))
              Text("Choose Local File & Export", color = VaultBackground)
            }
          }
        }

        PremiumVaultCard(modifier = Modifier.fillMaxWidth()) {
          Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
          ) {
            Text("Restore Encrypted Backup", style = MaterialTheme.typography.titleMedium, color = VaultTextPrimary)
            Text(
              text =
                "Select a .bvbk file and enter its backup password. Notes are integrity-verified and re-encrypted under the active vault key.",
              style = MaterialTheme.typography.bodySmall,
              color = VaultTextSecondary,
            )
            SecurePasswordField(
              value = restorePwd,
              onValueChange = { restorePwd = it },
              label = "Backup Decryption Password",
              testTag = "backup_restore_password_input",
              imeAction = ImeAction.Done,
            )
            OutlinedButton(
              onClick = {
                onSetExternalPromptActive(true)
                openBackupLauncher.launch(arrayOf("*/*"))
              },
              enabled = !uiState.isBusy && restorePwd.isNotEmpty(),
              border = BorderStroke(1.dp, accent.copy(alpha = 0.6f)),
              shape = RoundedCornerShape(16.dp),
              modifier = Modifier.fillMaxWidth().height(52.dp).testTag("backup_restore_button"),
            ) {
              Icon(
                imageVector = VaultIcons.Database,
                contentDescription = null,
                tint = accent,
                modifier = Modifier.size(18.dp),
              )
              Spacer(modifier = Modifier.width(8.dp))
              Text("Select .bvbk & Restore", color = accent)
            }
          }
        }
      }
    }
  }
}
