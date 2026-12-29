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
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ui.components.AnimatedBorderCard
import com.example.ui.components.AnimatedShield
import com.example.ui.components.BorderIntensity
import com.example.ui.components.PremiumVaultCard
import com.example.ui.components.SecurityBadgeChip
import com.example.ui.components.StaggeredVaultReveal
import com.example.ui.icons.VaultIcons
import com.example.ui.theme.VaultBackground
import com.example.ui.theme.VaultCyan
import com.example.ui.theme.VaultElectricBlue
import com.example.ui.theme.VaultSecondaryBackground
import com.example.ui.theme.VaultTextPrimary
import com.example.ui.theme.VaultTextSecondary
import com.example.ui.theme.VaultViolet
import com.example.ui.theme.VaultVioletBright

/**
 * Screen 1: Welcome / Onboarding Screen
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun WelcomeScreen(
  onInitializeVault: () -> Unit,
  onOpenAbout: () -> Unit,
) {
  BoxWithConstraints(
    modifier =
      Modifier.fillMaxSize()
        .background(
          Brush.verticalGradient(
            listOf(
              VaultBackground,
              VaultSecondaryBackground,
              VaultBackground,
            )
          )
        )
        .statusBarsPadding()
        .navigationBarsPadding(),
    contentAlignment = Alignment.TopCenter,
  ) {
    Column(
      modifier =
        Modifier.widthIn(max = 580.dp)
          .fillMaxWidth()
          .verticalScroll(rememberScrollState())
          .heightIn(min = maxHeight)
          .padding(horizontal = 22.dp, vertical = 20.dp),
      verticalArrangement = Arrangement.SpaceBetween,
    ) {
      Column {
        Spacer(modifier = Modifier.height(10.dp))

        // Futuristic Hero Identity Card with Animated Border
        StaggeredVaultReveal(index = 0) {
          AnimatedBorderCard(
            intensity = BorderIntensity.HERO,
            cornerRadius = 26.dp,
            modifier = Modifier.fillMaxWidth(),
          ) {
            Column(modifier = Modifier.padding(22.dp)) {
              Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
              ) {
                Column(modifier = Modifier.weight(1f)) {
                  Text(
                    text = "BLACKVAULT",
                    style =
                      MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold),
                    color = VaultTextPrimary,
                  )
                  Spacer(modifier = Modifier.height(4.dp))
                  Text(
                    text = stringResource(R.string.vault_subtitle),
                    style = MaterialTheme.typography.labelSmall,
                    color = VaultCyan,
                  )
                }
                Spacer(modifier = Modifier.width(12.dp))
                AnimatedShield(size = 70.dp)
              }

              Spacer(modifier = Modifier.height(18.dp))

              Text(
                text = "Next-generation zero-knowledge vault.",
                style = MaterialTheme.typography.displaySmall,
                color = VaultTextPrimary,
              )
              Spacer(modifier = Modifier.height(10.dp))
              Text(
                text =
                  "Notes, credentials, and files are encrypted offline using AES-256-GCM, PBKDF2-HMAC-SHA256, and SQLCipher. Zero servers. Zero accounts. Zero telemetry.",
                style = MaterialTheme.typography.bodyMedium,
                color = VaultTextSecondary,
              )

              Spacer(modifier = Modifier.height(16.dp))

              FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
              ) {
                SecurityBadgeChip("AES-256-GCM", accentColor = VaultVioletBright)
                SecurityBadgeChip("SQLCIPHER", accentColor = VaultElectricBlue)
                SecurityBadgeChip("100% OFFLINE", accentColor = VaultCyan)
              }
            }
          }
        }

        Spacer(modifier = Modifier.height(18.dp))

        StaggeredVaultReveal(index = 1) {
          WelcomePillarCard(
            icon = VaultIcons.KeyRound,
            accent = VaultVioletBright,
            title = "Zero-Knowledge Master Key",
            body =
              "Your master password is never stored or logged. If forgotten, encrypted records cannot be recovered.",
          )
        }
        Spacer(modifier = Modifier.height(10.dp))
        StaggeredVaultReveal(index = 2) {
          WelcomePillarCard(
            icon = VaultIcons.Fingerprint,
            accent = VaultElectricBlue,
            title = "Hardware Keystore Binding",
            body =
              "Optional biometric unlock seals your vault key inside Android Keystore CryptoObject gates.",
          )
        }
        Spacer(modifier = Modifier.height(10.dp))
        StaggeredVaultReveal(index = 3) {
          WelcomePillarCard(
            icon = VaultIcons.CloudOff,
            accent = VaultCyan,
            title = "Air-Gapped Local Custody",
            body =
              "No network permissions, no cloud backups, and hardware-accelerated privacy display controls.",
          )
        }
      }

      Column(modifier = Modifier.padding(top = 24.dp)) {
        Button(
          onClick = onInitializeVault,
          modifier =
            Modifier.fillMaxWidth().height(56.dp).testTag("welcome_initialize_button"),
          colors = ButtonDefaults.buttonColors(containerColor = VaultViolet),
          shape = RoundedCornerShape(18.dp),
        ) {
          Icon(
            imageVector = VaultIcons.ShieldCheck,
            contentDescription = null,
            tint = VaultTextPrimary,
            modifier = Modifier.size(20.dp),
          )
          Spacer(modifier = Modifier.width(10.dp))
          Text(
            text = "Create Encrypted Vault",
            style = MaterialTheme.typography.titleMedium,
            color = VaultTextPrimary,
          )
        }
        Spacer(modifier = Modifier.height(8.dp))
        TextButton(
          onClick = onOpenAbout,
          modifier = Modifier.fillMaxWidth().height(48.dp).testTag("welcome_about_button"),
        ) {
          Text(
            text = "Inspect Cryptographic Architecture",
            style = MaterialTheme.typography.labelLarge,
            color = VaultTextSecondary,
          )
        }
      }
    }
  }
}

@Composable
private fun WelcomePillarCard(
  icon: ImageVector,
  accent: Color,
  title: String,
  body: String,
) {
  PremiumVaultCard(modifier = Modifier.fillMaxWidth()) {
    Row(
      modifier = Modifier.padding(16.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Surface(
        color = accent.copy(alpha = 0.14f),
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.32f)),
        modifier = Modifier.size(44.dp),
      ) {
        Box(contentAlignment = Alignment.Center) {
          Icon(
            imageVector = icon,
            contentDescription = null,
            tint = accent,
            modifier = Modifier.size(21.dp),
          )
        }
      }
      Spacer(modifier = Modifier.width(14.dp))
      Column(modifier = Modifier.weight(1f)) {
        Text(
          text = title,
          style = MaterialTheme.typography.titleMedium,
          color = VaultTextPrimary,
        )
        Spacer(modifier = Modifier.height(3.dp))
        Text(
          text = body,
          style = MaterialTheme.typography.bodySmall,
          color = VaultTextSecondary,
        )
      }
    }
  }
}
