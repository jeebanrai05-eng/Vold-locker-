package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.BuildConfig
import com.example.domain.model.PanicShortcutMode
import com.example.domain.model.VaultType
import com.example.ui.components.AnimatedBorderCard
import com.example.ui.components.AnimatedShield
import com.example.ui.components.BlackVaultTopBar
import com.example.ui.components.BorderIntensity
import com.example.ui.components.PremiumVaultCard
import com.example.ui.components.SecurityBadgeChip
import com.example.ui.icons.VaultIcons
import com.example.ui.theme.VaultBackground
import com.example.ui.theme.VaultCyan
import com.example.ui.theme.VaultElectricBlue
import com.example.ui.theme.VaultTextPrimary
import com.example.ui.theme.VaultTextSecondary
import com.example.ui.theme.VaultViolet

/**
 * Screen 14: About BLACKVAULT
 */
@Composable
fun AboutScreen(
  activeVaultType: VaultType?,
  panicShortcutMode: PanicShortcutMode,
  onPanicLock: (() -> Unit)?,
  onBack: () -> Unit,
) {
  val accent = if (activeVaultType == VaultType.HIDDEN) VaultCyan else VaultViolet

  Scaffold(
    containerColor = VaultBackground,
    topBar = {
      BlackVaultTopBar(
        title = "About BLACKVAULT",
        onBack = onBack,
        showPanicLock = activeVaultType != null,
        onPanicLock = onPanicLock,
        activeVaultType = activeVaultType,
        panicShortcutMode = panicShortcutMode,
      )
    },
  ) { innerPadding ->
    Box(
      modifier = Modifier.fillMaxSize().padding(innerPadding).navigationBarsPadding(),
      contentAlignment = Alignment.TopCenter,
    ) {
      Column(
        modifier =
          Modifier.widthIn(max = 680.dp)
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
      ) {
        AnimatedBorderCard(
          intensity = BorderIntensity.HERO,
          cornerRadius = 24.dp,
          primaryBeamColor = accent,
          secondaryBeamColor = VaultElectricBlue,
          modifier = Modifier.fillMaxWidth(),
        ) {
          Row(
            modifier = Modifier.fillMaxWidth().padding(20.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
          ) {
            Column(modifier = Modifier.weight(1f)) {
              Text("BLACKVAULT", style = MaterialTheme.typography.headlineMedium, color = VaultTextPrimary)
              Spacer(modifier = Modifier.height(4.dp))
              Text(
                text = "Version ${BuildConfig.VERSION_NAME} • Offline Encrypted Notes Vault",
                style = MaterialTheme.typography.labelMedium,
                color = accent,
              )
              Spacer(modifier = Modifier.height(10.dp))
              SecurityBadgeChip("ZERO CLOUD • ZERO TELEMETRY • ZERO ADS", accentColor = VaultCyan)
            }
            Spacer(modifier = Modifier.width(12.dp))
            AnimatedShield(size = 72.dp, icon = VaultIcons.ShieldCheck)
          }
        }

        AboutSectionCard(
          title = "Key Hierarchy & Cryptography",
          accent = accent,
          body =
            "1. Master Password -> PBKDF2-HMAC-SHA256 (310,000 iterations, 256-bit random salt) derives the Key Encryption Key (KEK).\n" +
              "2. KEK wraps a random 256-bit Vault Master Key (VMK) using AES-256-GCM with AAD.\n" +
              "3. HKDF-SHA256 derives strictly separated subkeys from VMK:\n" +
              "   • DB_KEY -> SQLCipher database page encryption\n" +
              "   • NOTE_DATA_KEY -> Per-record AES-256-GCM note & attachment encryption\n" +
              "   • INTEGRITY_KEY -> Header HMAC-SHA256 verification",
        )

        AboutSectionCard(
          title = "Hardware Biometric Sealing",
          accent = accent,
          body =
            "When enabled, VMK is additionally sealed with an auth-per-use AES-256-GCM key stored inside Android Keystore (StrongBox/TEE when supported). BiometricPrompt releases the Cipher via CryptoObject only after verified biometric authentication.",
        )

        AboutSectionCard(
          title = "Honest Threat Model & Limitations",
          accent = accent,
          body =
            "• Android cannot prevent a user or OS from uninstalling the app.\n" +
              "• Flash storage wear-leveling prevents guaranteed physical block erasure when deleting files.\n" +
              "• On a compromised/rooted OS, active RAM inspection while the vault is unlocked remains possible; use Panic Lock and short Auto-Lock timeouts.",
        )
      }
    }
  }
}

@Composable
private fun AboutSectionCard(title: String, accent: androidx.compose.ui.graphics.Color, body: String) {
  PremiumVaultCard(modifier = Modifier.fillMaxWidth()) {
    Column(modifier = Modifier.padding(18.dp)) {
      Text(text = title, style = MaterialTheme.typography.titleMedium, color = accent)
      Spacer(modifier = Modifier.height(8.dp))
      Text(
        text = body,
        style = MaterialTheme.typography.bodySmall,
        color = VaultTextSecondary,
      )
    }
  }
}
