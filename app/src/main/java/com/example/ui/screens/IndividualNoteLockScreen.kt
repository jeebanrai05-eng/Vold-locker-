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
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.domain.model.DecryptedNote
import com.example.domain.model.PanicShortcutMode
import com.example.domain.model.VaultType
import com.example.ui.components.AnimatedBorderCard
import com.example.ui.components.AnimatedShield
import com.example.ui.components.BlackVaultTopBar
import com.example.ui.components.BorderIntensity
import com.example.ui.components.SecurePasswordField
import com.example.ui.components.StatusBanner
import com.example.ui.icons.VaultIcons
import com.example.ui.theme.VaultBackground
import com.example.ui.theme.VaultCyan
import com.example.ui.theme.VaultDanger
import com.example.ui.theme.VaultTextPrimary
import com.example.ui.theme.VaultTextSecondary
import com.example.ui.theme.VaultViolet
import com.example.ui.theme.VaultWarning

/**
 * Screen 9: Individual Note Lock
 * Supports unlocking a double-encrypted note OR configuring/removing an individual note's password.
 */
@Composable
fun IndividualNoteLockScreen(
  note: DecryptedNote?,
  mode: String,
  activeVaultType: VaultType,
  errorMessage: String?,
  panicShortcutMode: PanicShortcutMode,
  onUnlockNote: (String) -> Unit,
  onSetOrUpdateLock: (String, String) -> Unit,
  onRemoveLock: () -> Unit,
  onPanicLock: () -> Unit,
  onBack: () -> Unit,
) {
  val accent = if (activeVaultType == VaultType.HIDDEN) VaultCyan else VaultViolet
  var password by remember { mutableStateOf("") }
  var confirmPassword by remember { mutableStateOf("") }

  val isUnlockMode = mode == "UNLOCK" && (note?.isIndividuallyLocked == true && !note.isInnerUnlocked)

  Scaffold(
    containerColor = VaultBackground,
    topBar = {
      BlackVaultTopBar(
        title = if (isUnlockMode) "Unlock Protected Note" else "Note Lock Protection",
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
      contentAlignment = Alignment.Center,
    ) {
      AnimatedBorderCard(
        intensity = BorderIntensity.STANDARD,
        cornerRadius = 24.dp,
        primaryBeamColor = VaultWarning,
        secondaryBeamColor = accent,
        modifier = Modifier.widthIn(max = 500.dp).fillMaxWidth().padding(20.dp),
      ) {
        Column(
          modifier =
            Modifier.fillMaxWidth()
              .verticalScroll(rememberScrollState())
              .padding(22.dp),
          horizontalAlignment = Alignment.CenterHorizontally,
          verticalArrangement = Arrangement.Center,
        ) {
          AnimatedShield(
            size = 86.dp,
            primaryColor = VaultWarning,
            secondaryColor = accent,
            icon = if (isUnlockMode) VaultIcons.Lock else VaultIcons.Unlock,
          )

          Spacer(modifier = Modifier.height(18.dp))
          Text(
            text =
              if (isUnlockMode) "Double-Encrypted Note"
              else "Individual Note Encryption",
            style = MaterialTheme.typography.headlineSmall,
            color = VaultTextPrimary,
            textAlign = TextAlign.Center,
          )
          Spacer(modifier = Modifier.height(8.dp))
          Text(
            text =
              if (isUnlockMode)
                "This note is sealed with its own PBKDF2-derived AES-256-GCM key. Enter the note password to decrypt it in memory."
              else
                "Protect this note with a separate password (minimum 6 characters). Even when the vault is open, the note remains encrypted.",
            style = MaterialTheme.typography.bodyMedium,
            color = VaultTextSecondary,
            textAlign = TextAlign.Center,
          )

          Spacer(modifier = Modifier.height(22.dp))

          if (errorMessage != null) {
            StatusBanner(message = errorMessage, isError = true)
            Spacer(modifier = Modifier.height(14.dp))
          }

          if (isUnlockMode) {
            SecurePasswordField(
              value = password,
              onValueChange = { password = it },
              label = "Note Password",
              testTag = "individual_note_unlock_input",
              imeAction = ImeAction.Done,
              onImeAction = { onUnlockNote(password) },
            )
            Spacer(modifier = Modifier.height(20.dp))
            Button(
              onClick = { onUnlockNote(password) },
              enabled = password.isNotEmpty(),
              colors = ButtonDefaults.buttonColors(containerColor = accent),
              shape = RoundedCornerShape(16.dp),
              modifier =
                Modifier.fillMaxWidth().height(52.dp).testTag("individual_note_unlock_button"),
            ) {
              Text(
                "Decrypt Note",
                color = VaultBackground,
                style = MaterialTheme.typography.titleMedium,
              )
            }
          } else {
            SecurePasswordField(
              value = password,
              onValueChange = { password = it },
              label = "Note Password (min 6 characters)",
              testTag = "individual_note_set_password_input",
              imeAction = ImeAction.Next,
            )
            Spacer(modifier = Modifier.height(12.dp))
            SecurePasswordField(
              value = confirmPassword,
              onValueChange = { confirmPassword = it },
              label = "Confirm Note Password",
              testTag = "individual_note_confirm_password_input",
              imeAction = ImeAction.Done,
            )
            Spacer(modifier = Modifier.height(20.dp))
            Button(
              onClick = { onSetOrUpdateLock(password, confirmPassword) },
              enabled = password.length >= 6 && confirmPassword.isNotEmpty(),
              colors = ButtonDefaults.buttonColors(containerColor = accent),
              shape = RoundedCornerShape(16.dp),
              modifier =
                Modifier.fillMaxWidth().height(52.dp).testTag("individual_note_apply_lock_button"),
            ) {
              Text(
                text =
                  if (note?.isIndividuallyLocked == true) "Update Note Password"
                  else "Enable Note Password",
                color = VaultBackground,
                style = MaterialTheme.typography.titleMedium,
              )
            }

            if (note?.isIndividuallyLocked == true) {
              Spacer(modifier = Modifier.height(12.dp))
              OutlinedButton(
                onClick = onRemoveLock,
                border = BorderStroke(1.dp, VaultDanger.copy(alpha = 0.5f)),
                shape = RoundedCornerShape(16.dp),
                modifier =
                  Modifier.fillMaxWidth().height(48.dp).testTag("individual_note_remove_lock_button"),
              ) {
                Text("Remove Individual Note Lock", color = VaultDanger)
              }
            }
          }
        }
      }
    }
  }
}
