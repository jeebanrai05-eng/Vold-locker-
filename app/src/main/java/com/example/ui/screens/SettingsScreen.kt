package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.BuildConfig
import com.example.domain.model.AnimationIntensity
import com.example.domain.model.AutoLockTimeout
import com.example.domain.model.FontScalePreset
import com.example.domain.model.PanicShortcutMode
import com.example.domain.model.SecurityPosture
import com.example.domain.model.VaultType
import com.example.security.VaultHeaderStore
import com.example.ui.components.BlackVaultTopBar
import com.example.ui.components.PremiumDialog
import com.example.ui.components.PremiumVaultCard
import com.example.ui.components.SecurityBadgeChip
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

/**
 * Unified Settings Tab (5th tab of PremiumBottomNavigation):
 * Sections: SECURITY, PRIVACY, DATA, APPEARANCE, ABOUT.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(
  activeVaultType: VaultType,
  preferences: VaultHeaderStore.SecurityPreferences,
  securityPosture: SecurityPosture?,
  bottomNavInset: Dp = 92.dp,
  onOpenSecurityCenter: () -> Unit,
  onOpenHiddenVault: () -> Unit,
  onOpenBackup: () -> Unit,
  onOpenAbout: () -> Unit,
  onOpenSelfUpdate: () -> Unit = {},
  onSelectAutoLock: (AutoLockTimeout) -> Unit,
  onToggleScreenshotProtection: (Boolean) -> Unit,
  onTogglePrivacyOverlay: (Boolean) -> Unit,
  onToggleClearClipboard: (Boolean) -> Unit,
  onToggleNotificationPrivacy: (Boolean) -> Unit,
  onToggleAutoSaveNotes: (Boolean) -> Unit,
  onSelectPanicShortcut: (PanicShortcutMode) -> Unit,
  onSelectAnimationIntensity: (AnimationIntensity) -> Unit,
  onToggleReducedMotion: (Boolean) -> Unit,
  onSelectFontScalePreset: (FontScalePreset) -> Unit,
  onPanicLock: () -> Unit,
) {
  val accent = if (activeVaultType == VaultType.HIDDEN) VaultCyan else VaultViolet
  var showPrivacyPolicyDialog by remember { mutableStateOf(false) }
  var showAutoLockPicker by remember { mutableStateOf(false) }

  Scaffold(
    containerColor = VaultBackground,
    topBar = {
      BlackVaultTopBar(
        title = "Settings",
        onBack = null,
        onPanicLock = onPanicLock,
        activeVaultType = activeVaultType,
        panicShortcutMode = preferences.panicShortcutMode,
      )
    },
  ) { innerPadding ->
    Box(
      modifier = Modifier.fillMaxSize().padding(top = innerPadding.calculateTopPadding()),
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
        verticalArrangement = Arrangement.spacedBy(14.dp),
      ) {
        // SECTION: SECURITY
        item {
          SettingsSectionHeader("SECURITY")
          Spacer(modifier = Modifier.height(8.dp))
          PremiumVaultCard(modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
              SettingsActionItem(
                icon = VaultIcons.KeyRound,
                title = "Change Master Password",
                subtitle = "Rotate PBKDF2 salt & re-wrap vault master key",
                accent = accent,
                onClick = onOpenSecurityCenter,
              )
              SettingsActionItem(
                icon = VaultIcons.Fingerprint,
                title = "Biometric Authentication",
                subtitle =
                  if (securityPosture?.biometricEnabled == true) "Hardware CryptoObject active"
                  else "Configure in Security Center",
                accent = VaultElectricBlue,
                badge = if (securityPosture?.biometricEnabled == true) "ON" else "OFF",
                onClick = onOpenSecurityCenter,
              )
              SettingsActionItem(
                icon = VaultIcons.Clock,
                title = "Auto Lock",
                subtitle = "Lock automatically after ${preferences.autoLockTimeout.label}",
                accent = accent,
                badge = preferences.autoLockTimeout.label,
                onClick = { showAutoLockPicker = true },
              )
              SettingsActionItem(
                icon = VaultIcons.ShieldCheck,
                title = "Brute Force Protection",
                subtitle = "Exponential rate-limiting active across master password & hidden unlocks",
                accent = VaultSuccess,
                badge = "ACTIVE",
                onClick = onOpenSecurityCenter,
              )
              SettingsActionItem(
                icon = VaultIcons.VaultBox,
                title = "Hidden Vault",
                subtitle = "Configure secondary isolated vault with separate password",
                accent = VaultCyan,
                onClick = onOpenHiddenVault,
              )
              SettingsActionItem(
                icon = VaultIcons.ShieldAlert,
                title = "Panic Lock",
                subtitle =
                  "${preferences.panicShortcutMode.label} • Tap now to lock & purge memory",
                accent = VaultDanger,
                badge = "TRIGGER",
                onClick = onPanicLock,
              )
            }
          }
        }

        // SECTION: PRIVACY
        item {
          SettingsSectionHeader("PRIVACY")
          Spacer(modifier = Modifier.height(8.dp))
          PremiumVaultCard(modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
              SettingsSwitchItem(
                title = "Screenshot Protection",
                subtitle = "Enforces FLAG_SECURE to prevent screenshots and recents previews.",
                checked = preferences.screenshotProtectionEnabled,
                onCheckedChange = onToggleScreenshotProtection,
                testTag = "privacy_flag_secure_switch",
              )
              SettingsSwitchItem(
                title = "Clipboard Protection",
                subtitle = "Purges clipboard data automatically when Panic Lock triggers.",
                checked = preferences.clearClipboardOnPanic,
                onCheckedChange = onToggleClearClipboard,
                testTag = "privacy_clear_clipboard_switch",
              )
              SettingsSwitchItem(
                title = "Privacy Screen",
                subtitle = "Masks sensitive content immediately when app loses foreground focus.",
                checked = preferences.privacyOverlayEnabled,
                onCheckedChange = onTogglePrivacyOverlay,
                testTag = "privacy_overlay_switch",
              )
              SettingsSwitchItem(
                title = "Notification Privacy",
                subtitle = "Zero background alerts or lock-screen notification content.",
                checked = preferences.notificationPrivacyEnabled,
                onCheckedChange = onToggleNotificationPrivacy,
                testTag = "settings_notification_privacy_switch",
              )

              Text(
                text = "Panic Lock Shortcut Mode",
                style = MaterialTheme.typography.titleSmall,
                color = VaultTextPrimary,
              )
              FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                PanicShortcutMode.entries.forEach { mode ->
                  FilterChip(
                    selected = preferences.panicShortcutMode == mode,
                    onClick = { onSelectPanicShortcut(mode) },
                    label = { Text(mode.label) },
                    shape = RoundedCornerShape(12.dp),
                  )
                }
              }
            }
          }
        }

        // SECTION: DATA
        item {
          SettingsSectionHeader("DATA")
          Spacer(modifier = Modifier.height(8.dp))
          PremiumVaultCard(modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
              SettingsActionItem(
                icon = VaultIcons.Backup,
                title = "Encrypted Backup & Restore Vault",
                subtitle = "Export or restore password-authenticated local .bvbk archives",
                accent = VaultElectricBlue,
                onClick = onOpenBackup,
              )
              SettingsSwitchItem(
                title = "Encrypted Draft Auto-Save",
                subtitle = "Automatically encrypts and persists note edits locally while writing.",
                checked = preferences.autoSaveNotesEnabled,
                onCheckedChange = onToggleAutoSaveNotes,
                testTag = "settings_autosave_switch",
              )
            }
          }
        }

        // SECTION: APPEARANCE
        item {
          SettingsSectionHeader("APPEARANCE")
          Spacer(modifier = Modifier.height(8.dp))
          PremiumVaultCard(modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
              ) {
                Column(modifier = Modifier.weight(1f)) {
                  Text("Dark Theme", style = MaterialTheme.typography.titleSmall, color = VaultTextPrimary)
                  Text(
                    text = "Obsidian & Midnight Navy security surface",
                    style = MaterialTheme.typography.bodySmall,
                    color = VaultTextSecondary,
                  )
                }
                SecurityBadgeChip("OBSIDIAN ON", accentColor = VaultViolet)
              }

              Text("Animation Intensity", style = MaterialTheme.typography.titleSmall, color = VaultTextPrimary)
              FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                AnimationIntensity.entries.forEach { level ->
                  FilterChip(
                    selected = preferences.animationIntensity == level,
                    onClick = { onSelectAnimationIntensity(level) },
                    label = { Text(level.label) },
                    shape = RoundedCornerShape(12.dp),
                  )
                }
              }

              SettingsSwitchItem(
                title = "Reduced Motion",
                subtitle = "Replaces sweeping border animations with static crisp hairlines.",
                checked = preferences.reducedMotionEnabled,
                onCheckedChange = onToggleReducedMotion,
                testTag = "settings_reduced_motion_switch",
              )

              Text("Dynamic Font Size", style = MaterialTheme.typography.titleSmall, color = VaultTextPrimary)
              FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FontScalePreset.entries.forEach { preset ->
                  FilterChip(
                    selected = preferences.fontScalePreset == preset,
                    onClick = { onSelectFontScalePreset(preset) },
                    label = { Text(preset.label) },
                    shape = RoundedCornerShape(12.dp),
                  )
                }
              }
            }
          }
        }

        // SECTION: ABOUT
        item {
          SettingsSectionHeader("ABOUT")
          Spacer(modifier = Modifier.height(8.dp))
          PremiumVaultCard(modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
              SettingsActionItem(
                icon = VaultIcons.Download,
                title = "App Updates (Self-Update)",
                subtitle = "Verify & install signed offline APK updates",
                accent = VaultElectricBlue,
                badge = "VERIFY",
                onClick = onOpenSelfUpdate,
              )
              SettingsActionItem(
                icon = VaultIcons.Database,
                title = "Version",
                subtitle = "BLACKVAULT v${BuildConfig.VERSION_NAME} • Offline Build",
                accent = accent,
                badge = BuildConfig.VERSION_NAME,
                onClick = onOpenAbout,
              )
              SettingsActionItem(
                icon = VaultIcons.ShieldCheck,
                title = "Security Information",
                subtitle = "Key hierarchy, AES-256-GCM, Keystore & honest threat model",
                accent = VaultCyan,
                onClick = onOpenAbout,
              )
              SettingsActionItem(
                icon = VaultIcons.CloudOff,
                title = "Privacy Policy",
                subtitle = "100% offline execution • Zero analytics • Zero cloud sync",
                accent = VaultSuccess,
                onClick = { showPrivacyPolicyDialog = true },
              )
            }
          }
        }
      }
    }
  }

  if (showAutoLockPicker) {
    PremiumDialog(
      onDismissRequest = { showAutoLockPicker = false },
      title = "Inactivity Auto-Lock",
      accentColor = accent,
      content = {
        FlowRow(
          horizontalArrangement = Arrangement.spacedBy(8.dp),
          verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          AutoLockTimeout.entries.forEach { timeout ->
            FilterChip(
              selected = preferences.autoLockTimeout == timeout,
              onClick = {
                onSelectAutoLock(timeout)
                showAutoLockPicker = false
              },
              label = { Text(timeout.label) },
            )
          }
        }
      },
      actions = {
        TextButton(onClick = { showAutoLockPicker = false }) { Text("Close") }
      },
    )
  }

  if (showPrivacyPolicyDialog) {
    PremiumDialog(
      onDismissRequest = { showPrivacyPolicyDialog = false },
      title = "BLACKVAULT Privacy Policy",
      accentColor = VaultSuccess,
      content = {
        Text(
          text =
            "BLACKVAULT operates strictly offline. The application holds zero network permissions, transmits zero telemetry, runs zero analytics or ads, disables Android cloud auto-backup, and encrypts every note and attachment locally using AES-256-GCM.",
          style = MaterialTheme.typography.bodyMedium,
          color = VaultTextSecondary,
        )
      },
      actions = {
        TextButton(onClick = { showPrivacyPolicyDialog = false }) {
          Text("Understood", color = VaultSuccess)
        }
      },
    )
  }
}

@Composable
private fun SettingsSectionHeader(title: String) {
  Text(
    text = title,
    style = MaterialTheme.typography.labelMedium,
    color = VaultTextMuted,
    modifier = Modifier.padding(horizontal = 4.dp),
  )
}

@Composable
private fun SettingsActionItem(
  icon: ImageVector,
  title: String,
  subtitle: String,
  accent: Color,
  badge: String? = null,
  onClick: () -> Unit,
) {
  Row(
    modifier =
      Modifier.fillMaxWidth()
        .minimumInteractiveComponentSize()
        .clickable(onClick = onClick)
        .padding(vertical = 4.dp),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Surface(
      color = accent.copy(alpha = 0.14f),
      shape = RoundedCornerShape(12.dp),
      border = BorderStroke(1.dp, accent.copy(alpha = 0.34f)),
      modifier = Modifier.size(40.dp),
    ) {
      Box(contentAlignment = Alignment.Center) {
        Icon(
          imageVector = icon,
          contentDescription = null,
          tint = accent,
          modifier = Modifier.size(19.dp),
        )
      }
    }
    Spacer(modifier = Modifier.width(12.dp))
    Column(modifier = Modifier.weight(1f)) {
      Text(text = title, style = MaterialTheme.typography.titleSmall, color = VaultTextPrimary)
      Text(text = subtitle, style = MaterialTheme.typography.bodySmall, color = VaultTextSecondary)
    }
    if (badge != null) {
      Spacer(modifier = Modifier.width(8.dp))
      SecurityBadgeChip(text = badge, accentColor = accent)
    }
  }
}

@Composable
private fun SettingsSwitchItem(
  title: String,
  subtitle: String,
  checked: Boolean,
  onCheckedChange: (Boolean) -> Unit,
  testTag: String,
) {
  Row(
    modifier = Modifier.fillMaxWidth(),
    horizontalArrangement = Arrangement.SpaceBetween,
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
      Text(text = title, style = MaterialTheme.typography.titleSmall, color = VaultTextPrimary)
      Text(text = subtitle, style = MaterialTheme.typography.bodySmall, color = VaultTextSecondary)
    }
    Switch(
      checked = checked,
      onCheckedChange = onCheckedChange,
      modifier = Modifier.testTag(testTag),
    )
  }
}
