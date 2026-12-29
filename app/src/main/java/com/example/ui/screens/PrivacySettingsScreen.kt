package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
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
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.domain.model.PanicShortcutMode
import com.example.domain.model.VaultType
import com.example.security.VaultHeaderStore
import com.example.ui.components.AnimatedBorderCard
import com.example.ui.components.BlackVaultTopBar
import com.example.ui.components.BorderIntensity
import com.example.ui.components.PremiumVaultCard
import com.example.ui.theme.VaultBackground
import com.example.ui.theme.VaultCyan
import com.example.ui.theme.VaultDanger
import com.example.ui.theme.VaultGlassBorder
import com.example.ui.theme.VaultTextPrimary
import com.example.ui.theme.VaultTextSecondary
import com.example.ui.theme.VaultViolet

/**
 * Screen 13: Standalone Privacy Settings route
 */
@Composable
fun PrivacySettingsScreen(
  activeVaultType: VaultType,
  preferences: VaultHeaderStore.SecurityPreferences,
  onToggleScreenshotProtection: (Boolean) -> Unit,
  onTogglePrivacyOverlay: (Boolean) -> Unit,
  onToggleClearClipboard: (Boolean) -> Unit,
  onSelectPanicShortcut: (PanicShortcutMode) -> Unit,
  onOpenHiddenVaultConfig: () -> Unit,
  onLockNow: () -> Unit,
  onPanicLock: () -> Unit,
  onBack: () -> Unit,
) {
  Scaffold(
    containerColor = VaultBackground,
    topBar = {
      BlackVaultTopBar(
        title = "Privacy Settings",
        onBack = onBack,
        onPanicLock = onPanicLock,
        activeVaultType = activeVaultType,
        panicShortcutMode = preferences.panicShortcutMode,
      )
    },
  ) { innerPadding ->
    Box(
      modifier = Modifier.fillMaxSize().padding(innerPadding).navigationBarsPadding(),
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
                  "Display & Screenshot Shield",
                  style = MaterialTheme.typography.titleMedium,
                  color = VaultTextPrimary,
                )
                Text(
                  text =
                    "Enforces FLAG_SECURE to block screenshots, screen recording, and recent-app previews (auto-paused on streaming emulators so preview stays visible).",
                  style = MaterialTheme.typography.bodySmall,
                  color = VaultTextSecondary,
                )
              }
              Switch(
                checked = preferences.screenshotProtectionEnabled,
                onCheckedChange = onToggleScreenshotProtection,
                modifier = Modifier.testTag("privacy_flag_secure_switch"),
              )
            }

            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Column(modifier = Modifier.weight(1f)) {
                Text(
                  "Background Privacy Overlay",
                  style = MaterialTheme.typography.titleSmall,
                  color = VaultTextPrimary,
                )
                Text(
                  text = "Masks screen contents when switching apps or losing window focus.",
                  style = MaterialTheme.typography.bodySmall,
                  color = VaultTextSecondary,
                )
              }
              Switch(
                checked = preferences.privacyOverlayEnabled,
                onCheckedChange = onTogglePrivacyOverlay,
                modifier = Modifier.testTag("privacy_overlay_switch"),
              )
            }

            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Column(modifier = Modifier.weight(1f)) {
                Text(
                  "Clear Clipboard on Panic Lock",
                  style = MaterialTheme.typography.titleSmall,
                  color = VaultTextPrimary,
                )
                Text(
                  text = "Purges copied text from system clipboard when Panic Lock triggers.",
                  style = MaterialTheme.typography.bodySmall,
                  color = VaultTextSecondary,
                )
              }
              Switch(
                checked = preferences.clearClipboardOnPanic,
                onCheckedChange = onToggleClearClipboard,
                modifier = Modifier.testTag("privacy_clear_clipboard_switch"),
              )
            }
          }
        }

        PremiumVaultCard(modifier = Modifier.fillMaxWidth()) {
          Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            Text(
              "Panic Lock Activation Shortcut",
              style = MaterialTheme.typography.titleMedium,
              color = VaultTextPrimary,
            )
            PanicShortcutMode.entries.forEach { mode ->
              Row(
                modifier = Modifier.fillMaxWidth().minimumInteractiveComponentSize(),
                verticalAlignment = Alignment.CenterVertically,
              ) {
                RadioButton(
                  selected = preferences.panicShortcutMode == mode,
                  onClick = { onSelectPanicShortcut(mode) },
                )
                Column(modifier = Modifier.weight(1f)) {
                  Text(mode.label, style = MaterialTheme.typography.titleSmall, color = VaultTextPrimary)
                  Text(
                    text = mode.description,
                    style = MaterialTheme.typography.bodySmall,
                    color = VaultTextSecondary,
                  )
                }
              }
            }
          }
        }

        AnimatedBorderCard(
          intensity = BorderIntensity.SUBTLE,
          cornerRadius = 20.dp,
          primaryBeamColor = VaultCyan,
          secondaryBeamColor = VaultViolet,
          modifier = Modifier.fillMaxWidth(),
        ) {
          Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
          ) {
            Text("Hidden Vault Mode", style = MaterialTheme.typography.titleMedium, color = VaultTextPrimary)
            Text(
              text =
                "Configure a separate hidden password with isolated encrypted storage and zero visibility inside the normal vault.",
              style = MaterialTheme.typography.bodySmall,
              color = VaultTextSecondary,
            )
            OutlinedButton(
              onClick = onOpenHiddenVaultConfig,
              border = BorderStroke(1.dp, VaultCyan.copy(alpha = 0.6f)),
              shape = RoundedCornerShape(14.dp),
              modifier = Modifier.fillMaxWidth().height(48.dp).testTag("privacy_open_hidden_vault"),
            ) {
              Text("Configure Hidden Vault", color = VaultCyan)
            }
          }
        }

        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          OutlinedButton(
            onClick = onLockNow,
            border = BorderStroke(1.dp, VaultGlassBorder),
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.weight(1f).height(50.dp).testTag("privacy_lock_now_button"),
          ) {
            Text("Lock Vault", color = VaultTextPrimary)
          }
          Button(
            onClick = onPanicLock,
            colors = ButtonDefaults.buttonColors(containerColor = VaultDanger),
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.weight(1f).height(50.dp).testTag("privacy_panic_lock_button"),
          ) {
            Text("Panic Lock", color = VaultTextPrimary)
          }
        }
      }
    }
  }
}
