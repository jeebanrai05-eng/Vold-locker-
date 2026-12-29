package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ui.components.AnimatedBorderCard
import com.example.ui.components.AnimatedShield
import com.example.ui.components.BorderIntensity
import com.example.ui.components.GlassSurface
import com.example.ui.components.SecurePasswordField
import com.example.ui.components.SecurityBadgeChip
import com.example.ui.components.StatusBanner
import com.example.ui.icons.VaultIcons
import com.example.ui.theme.VaultBackground
import com.example.ui.theme.VaultCyan
import com.example.ui.theme.VaultDanger
import com.example.ui.theme.VaultDangerSurface
import com.example.ui.theme.VaultElectricBlue
import com.example.ui.theme.VaultGlassBorder
import com.example.ui.theme.VaultSecondaryBackground
import com.example.ui.theme.VaultTextMuted
import com.example.ui.theme.VaultTextPrimary
import com.example.ui.theme.VaultTextSecondary
import com.example.ui.theme.VaultViolet
import com.example.ui.viewmodel.VaultUiState

/**
 * Screen 3: Master Password Lock Screen (supports primary & hidden vault password authentication)
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun MasterPasswordScreen(
  uiState: VaultUiState,
  biometricEnabled: Boolean,
  onUnlockWithPassword: (String) -> Unit,
  onOpenBiometricScreen: () -> Unit,
) {
  var password by remember { mutableStateOf("") }
  val isThrottled = uiState.lockoutRemainingSeconds > 0L
  val focusManager = androidx.compose.ui.platform.LocalFocusManager.current
  val textToolbar = androidx.compose.ui.platform.LocalTextToolbar.current

  BoxWithConstraints(
    modifier =
      Modifier.fillMaxSize()
        .background(
          Brush.verticalGradient(
            listOf(VaultBackground, VaultSecondaryBackground, VaultBackground)
          )
        )
        .statusBarsPadding()
        .navigationBarsPadding()
        .imePadding(),
    contentAlignment = Alignment.TopCenter,
  ) {
    Column(
      modifier =
        Modifier.widthIn(max = 520.dp)
          .fillMaxWidth()
          .verticalScroll(rememberScrollState())
          .heightIn(min = maxHeight)
          .padding(horizontal = 22.dp, vertical = 28.dp),
      verticalArrangement = Arrangement.Center,
      horizontalAlignment = Alignment.CenterHorizontally,
    ) {
      AnimatedShield(
        size = 112.dp,
        icon = VaultIcons.Lock,
        contentDescription = stringResource(R.string.cd_vault_shield),
      )

      Spacer(modifier = Modifier.height(18.dp))

      Text(
        text = "BLACKVAULT LOCKED",
        style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold),
        color = VaultTextPrimary,
        textAlign = TextAlign.Center,
      )
      Spacer(modifier = Modifier.height(6.dp))
      Text(
        text = "Enter master password to derive vault keys and mount local encrypted storage.",
        style = MaterialTheme.typography.bodyMedium,
        color = VaultTextSecondary,
        textAlign = TextAlign.Center,
      )

      Spacer(modifier = Modifier.height(14.dp))

      FlowRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        SecurityBadgeChip("OFFLINE", accentColor = VaultCyan)
        SecurityBadgeChip("AES-256-GCM", accentColor = VaultViolet)
        if (uiState.failedAttempts > 0) {
          SecurityBadgeChip("${uiState.failedAttempts} FAILED", accentColor = VaultDanger)
        }
      }

      Spacer(modifier = Modifier.height(24.dp))

      if (isThrottled) {
        AnimatedBorderCard(
          intensity = BorderIntensity.HERO,
          cornerRadius = 18.dp,
          containerColor = VaultDangerSurface,
          primaryBeamColor = VaultDanger,
          secondaryBeamColor = VaultViolet,
          modifier = Modifier.fillMaxWidth().testTag("rate_limit_card"),
        ) {
          Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Icon(
              imageVector = VaultIcons.Clock,
              contentDescription = null,
              tint = VaultDanger,
              modifier = Modifier.size(22.dp),
            )
            Spacer(modifier = Modifier.width(12.dp))
            Column {
              Text(
                text = "BRUTE-FORCE THROTTLE ACTIVE",
                style = MaterialTheme.typography.labelMedium,
                color = VaultDanger,
              )
              Text(
                text = "Retry available in ${uiState.lockoutRemainingSeconds}s.",
                style = MaterialTheme.typography.bodySmall,
                color = VaultTextPrimary,
              )
            }
          }
        }
        Spacer(modifier = Modifier.height(16.dp))
      }

      GlassSurface(
        shape = RoundedCornerShape(24.dp),
        modifier = Modifier.fillMaxWidth(),
      ) {
        Column(modifier = Modifier.padding(18.dp)) {
          SecurePasswordField(
            value = password,
            onValueChange = { password = it },
            label = "Master Password",
            testTag = "unlock_password_input",
            enabled = !uiState.isBusy && !isThrottled,
            imeAction = ImeAction.Done,
            onImeAction = {
              if (!uiState.isBusy && !isThrottled && password.isNotEmpty()) {
                textToolbar.hide()
                focusManager.clearFocus(force = true)
                val attempt = password
                password = ""
                onUnlockWithPassword(attempt)
              }
            },
          )

          if (uiState.errorMessage != null && !isThrottled) {
            Spacer(modifier = Modifier.height(12.dp))
            StatusBanner(message = uiState.errorMessage, isError = true)
          } else if (uiState.infoMessage != null) {
            Spacer(modifier = Modifier.height(12.dp))
            StatusBanner(message = uiState.infoMessage, isError = false)
          }

          Spacer(modifier = Modifier.height(16.dp))

          Button(
            onClick = {
              textToolbar.hide()
              focusManager.clearFocus(force = true)
              val attempt = password
              password = ""
              onUnlockWithPassword(attempt)
            },
            enabled = !uiState.isBusy && !isThrottled && password.isNotEmpty(),
            colors = ButtonDefaults.buttonColors(containerColor = VaultViolet),
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier.fillMaxWidth().height(54.dp).testTag("unlock_vault_button"),
          ) {
            if (uiState.isBusy) {
              CircularProgressIndicator(
                modifier = Modifier.size(22.dp),
                color = VaultTextPrimary,
                strokeWidth = 2.5.dp,
              )
              Spacer(modifier = Modifier.width(10.dp))
              Text("Deriving & Verifying...", color = VaultTextPrimary)
            } else {
              Icon(
                imageVector = VaultIcons.Unlock,
                contentDescription = null,
                tint = VaultTextPrimary,
                modifier = Modifier.size(19.dp),
              )
              Spacer(modifier = Modifier.width(8.dp))
              Text(
                text = "Unlock Vault",
                style = MaterialTheme.typography.titleMedium,
                color = VaultTextPrimary,
              )
            }
          }

          if (biometricEnabled) {
            Spacer(modifier = Modifier.height(12.dp))
            OutlinedButton(
              onClick = onOpenBiometricScreen,
              enabled = !uiState.isBusy && !isThrottled,
              border = BorderStroke(1.dp, VaultGlassBorder),
              shape = RoundedCornerShape(16.dp),
              modifier =
                Modifier.fillMaxWidth().height(50.dp).testTag("unlock_open_biometric_button"),
            ) {
              Icon(
                imageVector = VaultIcons.Fingerprint,
                contentDescription = stringResource(R.string.cd_biometric_icon),
                tint = VaultElectricBlue,
                modifier = Modifier.size(20.dp),
              )
              Spacer(modifier = Modifier.width(8.dp))
              Text(
                text = "Use Biometric Hardware Key",
                style = MaterialTheme.typography.labelLarge,
                color = VaultTextPrimary,
              )
            }
          }
        }
      }

      Spacer(modifier = Modifier.height(20.dp))

      Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(
          imageVector = VaultIcons.CloudOff,
          contentDescription = null,
          tint = VaultTextMuted,
          modifier = Modifier.size(15.dp),
        )
        Spacer(modifier = Modifier.width(8.dp))
        Text(
          text = "All cryptographic operations execute strictly offline on-device.",
          style = MaterialTheme.typography.bodySmall,
          color = VaultTextMuted,
          textAlign = TextAlign.Center,
        )
      }
    }
  }
}
