package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.domain.model.NotesFilterTab
import com.example.domain.model.PanicShortcutMode
import com.example.domain.model.SecurityPosture
import com.example.domain.model.VaultStats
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
import com.example.ui.theme.VaultDanger
import com.example.ui.theme.VaultElectricBlue
import com.example.ui.theme.VaultGlassBorder
import com.example.ui.theme.VaultTextMuted
import com.example.ui.theme.VaultTextPrimary
import com.example.ui.theme.VaultTextSecondary
import com.example.ui.theme.VaultViolet

/**
 * Vault Workspace Tab (3rd tab of PremiumBottomNavigation):
 * Centralizes active vault custody controls, hidden vault setup/plausible deniability,
 * compartments (Folders, Archive, Trash), and local encrypted backups.
 */
@Composable
fun VaultWorkspaceScreen(
  activeVaultType: VaultType,
  stats: VaultStats,
  securityPosture: SecurityPosture?,
  panicShortcutMode: PanicShortcutMode,
  bottomNavInset: Dp = 92.dp,
  onOpenNotesTab: (NotesFilterTab) -> Unit,
  onOpenHiddenVault: () -> Unit,
  onOpenBackup: () -> Unit,
  onLockNow: () -> Unit,
  onPanicLock: () -> Unit,
) {
  val accent = if (activeVaultType == VaultType.HIDDEN) VaultCyan else VaultViolet

  Scaffold(
    containerColor = VaultBackground,
    topBar = {
      BlackVaultTopBar(
        title = "Vault Custody",
        onBack = null,
        onPanicLock = onPanicLock,
        activeVaultType = activeVaultType,
        panicShortcutMode = panicShortcutMode,
      )
    },
  ) { innerPadding ->
    Box(
      modifier = Modifier.fillMaxSize().padding(top = innerPadding.calculateTopPadding()),
      contentAlignment = Alignment.TopCenter,
    ) {
      LazyColumn(
        modifier = Modifier.widthIn(max = 720.dp).fillMaxSize(),
        contentPadding =
          PaddingValues(
            start = 16.dp,
            end = 16.dp,
            top = 12.dp,
            bottom = bottomNavInset + 24.dp,
          ),
        verticalArrangement = Arrangement.spacedBy(14.dp),
      ) {
        // Active Custody Card
        item {
          AnimatedBorderCard(
            intensity = BorderIntensity.HERO,
            cornerRadius = 24.dp,
            primaryBeamColor = accent,
            secondaryBeamColor = VaultElectricBlue,
            modifier = Modifier.fillMaxWidth().testTag("vault_workspace_custody_card"),
          ) {
            Column(modifier = Modifier.padding(20.dp)) {
              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
              ) {
                Column(modifier = Modifier.weight(1f)) {
                  SecurityBadgeChip(
                    text =
                      if (activeVaultType == VaultType.HIDDEN) "SECONDARY HIDDEN VAULT"
                      else "PRIMARY VAULT MOUNTED",
                    accentColor = accent,
                  )
                  Spacer(modifier = Modifier.height(10.dp))
                  Text(
                    text =
                      if (activeVaultType == VaultType.HIDDEN) "Isolated Hidden Storage"
                      else "Zero-Knowledge Custody",
                    style = MaterialTheme.typography.headlineSmall,
                    color = VaultTextPrimary,
                  )
                  Spacer(modifier = Modifier.height(4.dp))
                  Text(
                    text =
                      if (securityPosture?.sqlCipherEnabled == true)
                        "SQLCipher AES-256 + per-record AES-GCM active"
                      else "Per-record AES-256-GCM authenticated encryption active",
                    style = MaterialTheme.typography.bodySmall,
                    color = VaultTextSecondary,
                  )
                }
                Spacer(modifier = Modifier.width(12.dp))
                AnimatedShield(
                  size = 72.dp,
                  icon = VaultIcons.VaultBox,
                  primaryColor = accent,
                )
              }

              Spacer(modifier = Modifier.height(18.dp))

              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
              ) {
                OutlinedButton(
                  onClick = onLockNow,
                  border = BorderStroke(1.dp, VaultGlassBorder),
                  shape = RoundedCornerShape(14.dp),
                  modifier = Modifier.weight(1f).height(48.dp).testTag("vault_tab_lock_now"),
                ) {
                  Icon(
                    imageVector = VaultIcons.Lock,
                    contentDescription = null,
                    tint = VaultTextPrimary,
                    modifier = Modifier.size(17.dp),
                  )
                  Spacer(modifier = Modifier.width(6.dp))
                  Text("Lock Now", color = VaultTextPrimary)
                }
                Button(
                  onClick = onPanicLock,
                  colors = ButtonDefaults.buttonColors(containerColor = VaultDanger),
                  shape = RoundedCornerShape(14.dp),
                  modifier = Modifier.weight(1f).height(48.dp).testTag("vault_tab_panic_lock"),
                ) {
                  Icon(
                    imageVector = VaultIcons.ShieldAlert,
                    contentDescription = null,
                    tint = VaultTextPrimary,
                    modifier = Modifier.size(17.dp),
                  )
                  Spacer(modifier = Modifier.width(6.dp))
                  Text("Panic Lock", color = VaultTextPrimary)
                }
              }
            }
          }
        }

        // Hidden Vault Card
        item {
          AnimatedBorderCard(
            intensity = BorderIntensity.SUBTLE,
            cornerRadius = 22.dp,
            primaryBeamColor = VaultCyan,
            secondaryBeamColor = VaultViolet,
            onClick = onOpenHiddenVault,
            modifier = Modifier.fillMaxWidth().testTag("vault_tab_hidden_vault_card"),
          ) {
            Row(
              modifier = Modifier.fillMaxWidth().padding(18.dp),
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Surface(
                color = VaultCyan.copy(alpha = 0.14f),
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.dp, VaultCyan.copy(alpha = 0.35f)),
                modifier = Modifier.size(46.dp),
              ) {
                Box(contentAlignment = Alignment.Center) {
                  Icon(
                    imageVector = VaultIcons.KeyRound,
                    contentDescription = null,
                    tint = VaultCyan,
                    modifier = Modifier.size(22.dp),
                  )
                }
              }
              Spacer(modifier = Modifier.width(14.dp))
              Column(modifier = Modifier.weight(1f)) {
                Text(
                  text = "Hidden Vault",
                  style = MaterialTheme.typography.titleMedium,
                  color = VaultTextPrimary,
                )
                Spacer(modifier = Modifier.height(3.dp))
                Text(
                  text =
                    "Secondary password-separated encrypted vault with isolated database and plausible deniability.",
                  style = MaterialTheme.typography.bodySmall,
                  color = VaultTextSecondary,
                )
              }
            }
          }
        }

        // Compartments Header
        item {
          Text(
            text = "COMPARTMENTS & RECOVERY",
            style = MaterialTheme.typography.labelMedium,
            color = VaultTextMuted,
            modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp),
          )
        }

        item {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
          ) {
            VaultCompartmentCard(
              icon = VaultIcons.Folder,
              title = "Folders",
              countLabel = "${stats.folders.size} folders",
              accent = VaultViolet,
              modifier = Modifier.weight(1f).testTag("vault_tab_folders"),
              onClick = { onOpenNotesTab(NotesFilterTab.FOLDERS) },
            )
            VaultCompartmentCard(
              icon = VaultIcons.Archive,
              title = "Archive",
              countLabel = "${stats.archivedCount} archived",
              accent = VaultElectricBlue,
              modifier = Modifier.weight(1f).testTag("vault_tab_archive"),
              onClick = { onOpenNotesTab(NotesFilterTab.ARCHIVE) },
            )
          }
        }

        item {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
          ) {
            VaultCompartmentCard(
              icon = VaultIcons.Trash,
              title = "Trash",
              countLabel = "${stats.trashedCount} trashed",
              accent = VaultDanger,
              modifier = Modifier.weight(1f).testTag("vault_tab_trash"),
              onClick = { onOpenNotesTab(NotesFilterTab.TRASH) },
            )
            VaultCompartmentCard(
              icon = VaultIcons.Backup,
              title = "Backups",
              countLabel = "Local .bvbk",
              accent = VaultCyan,
              modifier = Modifier.weight(1f).testTag("vault_tab_backup"),
              onClick = onOpenBackup,
            )
          }
        }
      }
    }
  }
}

@Composable
private fun VaultCompartmentCard(
  icon: ImageVector,
  title: String,
  countLabel: String,
  accent: Color,
  modifier: Modifier = Modifier,
  onClick: () -> Unit,
) {
  PremiumVaultCard(onClick = onClick, modifier = modifier) {
    Column(modifier = Modifier.fillMaxWidth().padding(16.dp)) {
      Surface(
        color = accent.copy(alpha = 0.14f),
        shape = RoundedCornerShape(12.dp),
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
      Spacer(modifier = Modifier.height(12.dp))
      Text(
        text = title,
        style = MaterialTheme.typography.titleMedium,
        color = VaultTextPrimary,
      )
      Spacer(modifier = Modifier.height(2.dp))
      Text(
        text = countLabel,
        style = MaterialTheme.typography.bodySmall,
        color = VaultTextSecondary,
      )
    }
  }
}
