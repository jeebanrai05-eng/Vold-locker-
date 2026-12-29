package com.example.ui.screens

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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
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
import androidx.compose.ui.unit.dp
import com.example.domain.model.PanicShortcutMode
import com.example.domain.model.VaultType
import com.example.ui.components.AnimatedBorderCard
import com.example.ui.components.BlackVaultTopBar
import com.example.ui.components.BorderIntensity
import com.example.ui.components.PasswordStrengthBar
import com.example.ui.components.PremiumDialog
import com.example.ui.components.PremiumVaultCard
import com.example.ui.components.SecurePasswordField
import com.example.ui.components.SecurityBadgeChip
import com.example.ui.components.StatusBanner
import com.example.ui.theme.VaultBackground
import com.example.ui.theme.VaultCyan
import com.example.ui.theme.VaultDanger
import com.example.ui.theme.VaultTextPrimary
import com.example.ui.theme.VaultTextSecondary
import com.example.ui.theme.VaultViolet
import com.example.ui.viewmodel.VaultUiState

/**
 * Screen 10: Hidden Vault configuration and management
 */
@Composable
fun HiddenVaultScreen(
  activeVaultType: VaultType,
  isHiddenConfigured: Boolean,
  uiState: VaultUiState,
  panicShortcutMode: PanicShortcutMode,
  onEvaluatePassword: (String) -> Unit,
  onSetupHiddenVault: (currentMaster: String, hiddenPwd: String, confirmHidden: String) -> Unit,
  onDeleteHiddenVault: () -> Unit,
  onPanicLock: () -> Unit,
  onBack: () -> Unit,
) {
  var currentMasterPwd by remember { mutableStateOf("") }
  var hiddenPwd by remember { mutableStateOf("") }
  var confirmHiddenPwd by remember { mutableStateOf("") }
  var showWipeConfirm by remember { mutableStateOf(false) }

  LaunchedEffect(hiddenPwd) { onEvaluatePassword(hiddenPwd) }

  Scaffold(
    containerColor = VaultBackground,
    topBar = {
      BlackVaultTopBar(
        title = "Hidden Vault",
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
          intensity = BorderIntensity.HERO,
          cornerRadius = 22.dp,
          primaryBeamColor = VaultCyan,
          secondaryBeamColor = VaultViolet,
          modifier = Modifier.fillMaxWidth(),
        ) {
          Column(modifier = Modifier.padding(18.dp)) {
            SecurityBadgeChip("ISOLATED STORAGE", accentColor = VaultCyan)
            Spacer(modifier = Modifier.height(10.dp))
            Text(
              text = "Cryptographically Separate Hidden Vault",
              style = MaterialTheme.typography.titleMedium,
              color = VaultTextPrimary,
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
              text =
                "Creates an independent encrypted database (blackvault_secondary.db) with its own 256-bit salt, PBKDF2 key, and AES-256-GCM subkeys. Normal Vault shows zero indicators of hidden notes. Unlock by entering the hidden password at the lock screen.",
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
            Text(
              text =
                if (isHiddenConfigured) "Re-Initialize / Replace Hidden Vault"
                else "Initialize Hidden Vault",
              style = MaterialTheme.typography.titleMedium,
              color = VaultTextPrimary,
            )
            SecurePasswordField(
              value = currentMasterPwd,
              onValueChange = { currentMasterPwd = it },
              label = "Current Primary Master Password",
              testTag = "hidden_current_master_input",
              imeAction = ImeAction.Next,
            )
            SecurePasswordField(
              value = hiddenPwd,
              onValueChange = { hiddenPwd = it },
              label = "Hidden Vault Password (min 12 chars, distinct)",
              testTag = "hidden_new_password_input",
              imeAction = ImeAction.Next,
            )
            PasswordStrengthBar(strength = uiState.passwordStrength)
            SecurePasswordField(
              value = confirmHiddenPwd,
              onValueChange = { confirmHiddenPwd = it },
              label = "Confirm Hidden Vault Password",
              testTag = "hidden_confirm_password_input",
              imeAction = ImeAction.Done,
            )
            Button(
              onClick = {
                onSetupHiddenVault(currentMasterPwd, hiddenPwd, confirmHiddenPwd)
                currentMasterPwd = ""
                hiddenPwd = ""
                confirmHiddenPwd = ""
              },
              enabled =
                !uiState.isBusy &&
                  currentMasterPwd.isNotEmpty() &&
                  uiState.passwordStrength.meetsMinimum,
              colors = ButtonDefaults.buttonColors(containerColor = VaultCyan),
              shape = RoundedCornerShape(16.dp),
              modifier =
                Modifier.fillMaxWidth().height(52.dp).testTag("hidden_vault_initialize_button"),
            ) {
              Text(
                text =
                  if (isHiddenConfigured) "Create Fresh Hidden Vault"
                  else "Enable Hidden Vault",
                color = VaultBackground,
              )
            }
          }
        }

        if (isHiddenConfigured) {
          OutlinedButton(
            onClick = { showWipeConfirm = true },
            border = BorderStroke(1.dp, VaultDanger.copy(alpha = 0.55f)),
            shape = RoundedCornerShape(16.dp),
            modifier =
              Modifier.fillMaxWidth().height(50.dp).testTag("hidden_vault_delete_button"),
          ) {
            Text("Erase Hidden Vault Storage", color = VaultDanger)
          }
        }
      }
    }
  }

  if (showWipeConfirm) {
    PremiumDialog(
      onDismissRequest = { showWipeConfirm = false },
      title = "Erase Hidden Vault?",
      accentColor = VaultDanger,
      titleColor = VaultDanger,
      content = {
        Text(
          text =
            "Permanently deletes the hidden encrypted database, header, and encrypted hidden attachments. Normal Vault data is unaffected.",
          style = MaterialTheme.typography.bodySmall,
          color = VaultTextSecondary,
        )
      },
      actions = {
        TextButton(onClick = { showWipeConfirm = false }) { Text("Cancel") }
        Spacer(modifier = Modifier.width(8.dp))
        TextButton(
          onClick = {
            showWipeConfirm = false
            onDeleteHiddenVault()
          }
        ) {
          Text("Erase", color = VaultDanger)
        }
      },
    )
  }
}
