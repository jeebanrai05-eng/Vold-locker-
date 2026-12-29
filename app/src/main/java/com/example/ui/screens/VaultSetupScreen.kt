package com.example.ui.screens

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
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
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalTextToolbar
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import com.example.ui.components.AnimatedBorderCard
import com.example.ui.components.BlackVaultTopBar
import com.example.ui.components.BorderIntensity
import com.example.ui.components.PasswordStrengthBar
import com.example.ui.components.PremiumVaultCard
import com.example.ui.components.SecurePasswordField
import com.example.ui.components.StatusBanner
import com.example.ui.icons.VaultIcons
import com.example.ui.theme.VaultBackground
import com.example.ui.theme.VaultElectricBlue
import com.example.ui.theme.VaultTextPrimary
import com.example.ui.theme.VaultTextSecondary
import com.example.ui.theme.VaultViolet
import com.example.ui.theme.VaultWarning
import com.example.ui.theme.VaultWarningSurface
import com.example.ui.viewmodel.VaultUiState

/**
 * Screen 2: Vault Setup Screen
 */
@Composable
fun VaultSetupScreen(
  uiState: VaultUiState,
  onEvaluatePassword: (String) -> Unit,
  onCreateVault: (password: String, confirm: String, acknowledged: Boolean) -> Unit,
  onBack: () -> Unit,
) {
  val focusManager = LocalFocusManager.current
  val textToolbar = LocalTextToolbar.current
  var password by remember { mutableStateOf("") }
  var confirmPassword by remember { mutableStateOf("") }
  var acknowledgedLoss by remember { mutableStateOf(false) }

  LaunchedEffect(password) { onEvaluatePassword(password) }

  Scaffold(
    containerColor = VaultBackground,
    topBar = {
      BlackVaultTopBar(
        title = "Initialize Vault",
        onBack = {
          textToolbar.hide()
          focusManager.clearFocus(force = true)
          onBack()
        },
        showPanicLock = false,
      )
    },
  ) { innerPadding ->
    Column(
      modifier =
        Modifier.fillMaxSize()
          .padding(innerPadding)
          .navigationBarsPadding()
          .imePadding()
          .verticalScroll(rememberScrollState())
          .padding(horizontal = 22.dp, vertical = 16.dp),
      horizontalAlignment = Alignment.CenterHorizontally,
    ) {
      Column(modifier = Modifier.widthIn(max = 560.dp).fillMaxWidth()) {
        Text(
          text = "Create Master Password",
          style = MaterialTheme.typography.headlineMedium,
          color = VaultTextPrimary,
        )
        Spacer(modifier = Modifier.height(6.dp))
        Text(
          text =
            "Derives a 256-bit key via PBKDF2-HMAC-SHA256 (310,000 iterations) with a unique 256-bit random salt.",
          style = MaterialTheme.typography.bodyMedium,
          color = VaultTextSecondary,
        )

        Spacer(modifier = Modifier.height(20.dp))

        PremiumVaultCard(modifier = Modifier.fillMaxWidth()) {
          Column(modifier = Modifier.padding(18.dp)) {
            SecurePasswordField(
              value = password,
              onValueChange = { password = it },
              label = "Master Password (min 12 characters)",
              testTag = "setup_password_input",
              enabled = !uiState.isBusy,
              imeAction = ImeAction.Next,
              supportingText = "Supports long passphrases, Unicode, symbols, and numbers.",
            )

            Spacer(modifier = Modifier.height(14.dp))

            PasswordStrengthBar(strength = uiState.passwordStrength)

            Spacer(modifier = Modifier.height(16.dp))

            SecurePasswordField(
              value = confirmPassword,
              onValueChange = { confirmPassword = it },
              label = "Confirm Master Password",
              testTag = "setup_confirm_password_input",
              enabled = !uiState.isBusy,
              imeAction = ImeAction.Done,
              onImeAction = {
                if (!uiState.isBusy) {
                  textToolbar.hide()
                  focusManager.clearFocus(force = true)
                  onCreateVault(password, confirmPassword, acknowledgedLoss)
                }
              },
            )
          }
        }

        Spacer(modifier = Modifier.height(18.dp))

        AnimatedBorderCard(
          intensity = BorderIntensity.SUBTLE,
          cornerRadius = 20.dp,
          containerColor = VaultWarningSurface,
          primaryBeamColor = VaultWarning,
          secondaryBeamColor = VaultViolet,
          highlightBeamColor = VaultElectricBlue,
          modifier = Modifier.fillMaxWidth(),
        ) {
          Column(modifier = Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
              Icon(
                imageVector = VaultIcons.ShieldAlert,
                contentDescription = null,
                tint = VaultWarning,
                modifier = Modifier.size(20.dp),
              )
              Spacer(modifier = Modifier.width(8.dp))
              Text(
                text = "NO RECOVERY BACKDOOR",
                style = MaterialTheme.typography.labelMedium,
                color = VaultWarning,
              )
            }
            Spacer(modifier = Modifier.height(8.dp))
            Text(
              text =
                "BLACKVAULT does not store your password and has no server or reset mechanism. If you forget your master password, your encrypted notes and attachments will be permanently inaccessible.",
              style = MaterialTheme.typography.bodySmall,
              color = VaultTextPrimary,
            )
            Spacer(modifier = Modifier.height(10.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
              Checkbox(
                checked = acknowledgedLoss,
                onCheckedChange = { acknowledgedLoss = it },
                colors =
                  CheckboxDefaults.colors(
                    checkedColor = VaultWarning,
                    checkmarkColor = VaultBackground,
                  ),
                modifier =
                  Modifier.minimumInteractiveComponentSize().testTag("setup_acknowledge_checkbox"),
              )
              Spacer(modifier = Modifier.width(6.dp))
              Text(
                text = "I understand lost master passwords cannot be recovered.",
                style = MaterialTheme.typography.bodySmall,
                color = VaultTextPrimary,
              )
            }
          }
        }

        if (uiState.errorMessage != null) {
          Spacer(modifier = Modifier.height(16.dp))
          StatusBanner(message = uiState.errorMessage, isError = true)
        }

        Spacer(modifier = Modifier.height(22.dp))

        Button(
          onClick = {
            textToolbar.hide()
            focusManager.clearFocus(force = true)
            onCreateVault(password, confirmPassword, acknowledgedLoss)
          },
          enabled = !uiState.isBusy && uiState.passwordStrength.meetsMinimum && acknowledgedLoss,
          colors = ButtonDefaults.buttonColors(containerColor = VaultViolet),
          shape = RoundedCornerShape(18.dp),
          modifier =
            Modifier.fillMaxWidth().height(56.dp).testTag("setup_create_vault_button"),
        ) {
          if (uiState.isBusy) {
            CircularProgressIndicator(
              modifier = Modifier.size(22.dp),
              color = VaultTextPrimary,
              strokeWidth = 2.5.dp,
            )
            Spacer(modifier = Modifier.width(10.dp))
            Text("Deriving Keys & Sealing Vault...", color = VaultTextPrimary)
          } else {
            Icon(
              imageVector = VaultIcons.CheckCircle,
              contentDescription = null,
              tint = VaultTextPrimary,
              modifier = Modifier.size(20.dp),
            )
            Spacer(modifier = Modifier.width(10.dp))
            Text(
              text = "Initialize Encrypted Vault",
              style = MaterialTheme.typography.titleMedium,
              color = VaultTextPrimary,
            )
          }
        }
      }
    }
  }
}
