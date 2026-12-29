package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ui.components.AnimatedBorderCard
import com.example.ui.components.AnimatedShield
import com.example.ui.components.BlackVaultTopBar
import com.example.ui.components.BorderIntensity
import com.example.ui.components.SecurityBadgeChip
import com.example.ui.components.StatusBanner
import com.example.ui.icons.VaultIcons
import com.example.ui.theme.VaultBackground
import com.example.ui.theme.VaultCyan
import com.example.ui.theme.VaultElectricBlue
import com.example.ui.theme.VaultGlassBorder
import com.example.ui.theme.VaultTextPrimary
import com.example.ui.theme.VaultTextSecondary
import com.example.ui.theme.VaultViolet
import com.example.ui.viewmodel.VaultUiState

/**
 * Screen 4: Biometric Authentication Screen
 */
@Composable
fun BiometricAuthScreen(
  uiState: VaultUiState,
  onTriggerBiometric: () -> Unit,
  onFallbackPassword: () -> Unit,
) {
  LaunchedEffect(Unit) {
    if (uiState.lockoutRemainingSeconds == 0L) {
      onTriggerBiometric()
    }
  }

  Scaffold(
    containerColor = VaultBackground,
    topBar = {
      BlackVaultTopBar(
        title = "Biometric Unlock",
        onBack = onFallbackPassword,
        showPanicLock = false,
      )
    },
  ) { innerPadding ->
    Box(
      modifier =
        Modifier.fillMaxSize()
          .padding(innerPadding)
          .navigationBarsPadding(),
      contentAlignment = Alignment.Center,
    ) {
      AnimatedBorderCard(
        intensity = BorderIntensity.HERO,
        cornerRadius = 26.dp,
        modifier = Modifier.widthIn(max = 480.dp).fillMaxWidth().padding(22.dp),
      ) {
        Column(
          modifier = Modifier.fillMaxWidth().padding(24.dp),
          horizontalAlignment = Alignment.CenterHorizontally,
          verticalArrangement = Arrangement.Center,
        ) {
          AnimatedShield(
            size = 104.dp,
            primaryColor = VaultElectricBlue,
            secondaryColor = VaultViolet,
            highlightColor = VaultCyan,
            icon = VaultIcons.Fingerprint,
            contentDescription = stringResource(R.string.cd_biometric_icon),
          )

          Spacer(modifier = Modifier.height(20.dp))
          Text(
            text = "Hardware Key Release",
            style = MaterialTheme.typography.headlineMedium,
            color = VaultTextPrimary,
            textAlign = TextAlign.Center,
          )
          Spacer(modifier = Modifier.height(8.dp))
          Text(
            text =
              "Biometric verification releases the Android Keystore CryptoObject Cipher required to unwrap your vault master key.",
            style = MaterialTheme.typography.bodyMedium,
            color = VaultTextSecondary,
            textAlign = TextAlign.Center,
          )

          Spacer(modifier = Modifier.height(14.dp))
          SecurityBadgeChip("CRYPTOOBJECT BOUND", accentColor = VaultCyan)

          if (uiState.errorMessage != null) {
            Spacer(modifier = Modifier.height(18.dp))
            StatusBanner(message = uiState.errorMessage, isError = true)
          }

          Spacer(modifier = Modifier.height(26.dp))

          Button(
            onClick = onTriggerBiometric,
            enabled = uiState.lockoutRemainingSeconds == 0L,
            colors = ButtonDefaults.buttonColors(containerColor = VaultViolet),
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier.fillMaxWidth().height(54.dp).testTag("biometric_prompt_button"),
          ) {
            Icon(
              imageVector = VaultIcons.Fingerprint,
              contentDescription = null,
              tint = VaultTextPrimary,
              modifier = Modifier.size(20.dp),
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
              text = "Authenticate with Biometrics",
              style = MaterialTheme.typography.titleMedium,
              color = VaultTextPrimary,
            )
          }

          Spacer(modifier = Modifier.height(12.dp))

          OutlinedButton(
            onClick = onFallbackPassword,
            border = BorderStroke(1.dp, VaultGlassBorder),
            shape = RoundedCornerShape(16.dp),
            modifier =
              Modifier.fillMaxWidth().height(50.dp).testTag("biometric_use_password_button"),
          ) {
            Icon(
              imageVector = VaultIcons.KeyRound,
              contentDescription = null,
              tint = VaultTextSecondary,
              modifier = Modifier.size(18.dp),
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text("Enter Master Password", color = VaultTextPrimary)
          }
        }
      }
    }
  }
}
