package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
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
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.domain.model.DecryptedNote
import com.example.domain.model.NotesFilterTab
import com.example.domain.model.PanicShortcutMode
import com.example.domain.model.SecurityPosture
import com.example.domain.model.VaultType
import com.example.ui.components.AnimatedBorderCard
import com.example.ui.components.BorderIntensity
import com.example.ui.components.NeonIconButton
import com.example.ui.components.PremiumVaultCard
import com.example.ui.components.SecurityBadgeChip
import com.example.ui.components.SecurityStatusCard
import com.example.ui.components.StaggeredVaultReveal
import com.example.ui.components.StatusBanner
import com.example.ui.icons.VaultIcons
import com.example.ui.theme.VaultBackground
import com.example.ui.theme.VaultCyan
import com.example.ui.theme.VaultDanger
import com.example.ui.theme.VaultElectricBlue
import com.example.ui.theme.VaultSecondaryBackground
import com.example.ui.theme.VaultSuccess
import com.example.ui.theme.VaultTextMuted
import com.example.ui.theme.VaultTextPrimary
import com.example.ui.theme.VaultTextSecondary
import com.example.ui.theme.VaultViolet
import com.example.ui.theme.VaultWarning
import com.example.ui.viewmodel.NotesUiState
import java.text.DateFormat
import java.util.Date

/**
 * Home Dashboard Screen:
 * Top header + SecurityStatusCard (animated border + AnimatedShield) + 2-column action grid +
 * clean recent encrypted notes (never exposing plaintext note bodies).
 * Strictly zero indication of hidden notes in the Normal Vault interface.
 */
@Composable
fun MainVaultDashboardScreen(
  activeVaultType: VaultType,
  notesState: NotesUiState,
  securityPosture: SecurityPosture?,
  panicShortcutMode: PanicShortcutMode,
  bottomNavInset: Dp = 92.dp,
  onPanicLock: () -> Unit,
  onCreateNote: () -> Unit,
  onOpenNotesList: (NotesFilterTab) -> Unit,
  onOpenNote: (DecryptedNote) -> Unit,
  onOpenHiddenVaultWorkspace: () -> Unit,
  onOpenBackup: () -> Unit,
  onOpenSecuritySettings: () -> Unit,
  onOpenSettings: () -> Unit,
) {
  val accent = if (activeVaultType == VaultType.HIDDEN) VaultCyan else VaultViolet
  val pinnedAndRecent =
    remember(notesState.allNotes) {
      notesState.allNotes
        .filter { !it.isTrashed && !it.isArchived }
        .sortedWith(
          compareByDescending<DecryptedNote> { it.isPinned }.thenByDescending { it.updatedAt }
        )
        .take(5)
    }

  Scaffold(
    containerColor = VaultBackground,
    floatingActionButton = {
      FloatingActionButton(
        onClick = onCreateNote,
        containerColor = accent,
        contentColor = VaultBackground,
        shape = RoundedCornerShape(18.dp),
        modifier =
          Modifier.padding(bottom = bottomNavInset).testTag("dashboard_create_note_fab"),
      ) {
        Icon(
          imageVector = VaultIcons.Plus,
          contentDescription = stringResource(R.string.cd_add_note),
          modifier = Modifier.size(24.dp),
        )
      }
    },
  ) { innerPadding ->
    Box(
      modifier =
        Modifier.fillMaxSize()
          .background(
            Brush.verticalGradient(
              listOf(VaultBackground, VaultSecondaryBackground.copy(alpha = 0.7f), VaultBackground)
            )
          )
          .padding(top = innerPadding.calculateTopPadding()),
      contentAlignment = Alignment.TopCenter,
    ) {
      LazyColumn(
        modifier = Modifier.widthIn(max = 720.dp).fillMaxSize(),
        contentPadding =
          PaddingValues(
            start = 16.dp,
            end = 16.dp,
            top = 12.dp,
            bottom = bottomNavInset + 84.dp,
          ),
        verticalArrangement = Arrangement.spacedBy(14.dp),
      ) {
        // Header Row
        item {
          DashboardHeaderBar(
            activeVaultType = activeVaultType,
            panicShortcutMode = panicShortcutMode,
            accent = accent,
            onOpenSettings = onOpenSettings,
            onPanicLock = onPanicLock,
          )
        }

        if (notesState.corruptedRecordCount > 0) {
          item {
            StatusBanner(
              message =
                "${notesState.corruptedRecordCount} encrypted record(s) failed authenticated integrity verification and were rejected.",
              isError = true,
            )
          }
        }

        // Hero Security Status Card with Animated Border + AnimatedShield
        item {
          StaggeredVaultReveal(index = 0) {
            SecurityStatusCard(
              activeVaultType = activeVaultType,
              encryptedNotesCount = notesState.stats.activeCount,
              securityPosture = securityPosture,
              onInspectSecurity = onOpenSecuritySettings,
            )
          }
        }

        // 2-Column Action Grid
        item {
          StaggeredVaultReveal(index = 1) {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
              Text(
                text = "VAULT WORKSPACE",
                style = MaterialTheme.typography.labelMedium,
                color = VaultTextMuted,
                modifier = Modifier.padding(horizontal = 4.dp),
              )
              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
              ) {
                DashboardActionGridTile(
                  icon = VaultIcons.FileText,
                  title = "My Notes",
                  subtitle = "${notesState.stats.activeCount} encrypted",
                  accent = VaultViolet,
                  useAnimatedBorder = true,
                  modifier = Modifier.weight(1f).testTag("dash_all_notes_tile"),
                  onClick = { onOpenNotesList(NotesFilterTab.ALL) },
                )
                DashboardActionGridTile(
                  icon = VaultIcons.KeyRound,
                  title = "Hidden Vault",
                  subtitle =
                    if (activeVaultType == VaultType.HIDDEN) "Active custody"
                    else "Isolated space",
                  accent = VaultCyan,
                  useAnimatedBorder = activeVaultType == VaultType.HIDDEN,
                  modifier = Modifier.weight(1f).testTag("dash_hidden_vault_tile"),
                  onClick = onOpenHiddenVaultWorkspace,
                )
              }
              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
              ) {
                DashboardActionGridTile(
                  icon = VaultIcons.Star,
                  title = "Favorites",
                  subtitle = "${notesState.stats.favoriteCount} starred",
                  accent = VaultWarning,
                  useAnimatedBorder = false,
                  modifier = Modifier.weight(1f).testTag("dash_favorites_tile"),
                  onClick = { onOpenNotesList(NotesFilterTab.FAVORITES) },
                )
                DashboardActionGridTile(
                  icon = VaultIcons.Backup,
                  title = "Secure Backup",
                  subtitle = "Offline .bvbk archive",
                  accent = VaultElectricBlue,
                  useAnimatedBorder = false,
                  modifier = Modifier.weight(1f).testTag("dash_backup_tile"),
                  onClick = onOpenBackup,
                )
              }
            }
          }
        }

        // Recent Notes Section Header
        item {
          Row(
            modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Text(
              text = "RECENT NOTES",
              style = MaterialTheme.typography.labelMedium,
              color = VaultTextMuted,
              modifier = Modifier.padding(horizontal = 4.dp),
            )
            TextButton(
              onClick = { onOpenNotesList(NotesFilterTab.ALL) },
              modifier = Modifier.testTag("dash_view_all_notes_button"),
            ) {
              Text("View All", color = accent)
            }
          }
        }

        if (pinnedAndRecent.isEmpty()) {
          item {
            PremiumVaultCard(modifier = Modifier.fillMaxWidth()) {
              Column(
                modifier = Modifier.fillMaxWidth().padding(28.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
              ) {
                Surface(
                  color = accent.copy(alpha = 0.14f),
                  shape = CircleShape,
                  modifier = Modifier.size(52.dp),
                ) {
                  Box(contentAlignment = Alignment.Center) {
                    Icon(
                      imageVector = VaultIcons.Lock,
                      contentDescription = null,
                      tint = accent,
                      modifier = Modifier.size(24.dp),
                    )
                  }
                }
                Spacer(modifier = Modifier.height(14.dp))
                Text(
                  text = "Vault ready for encrypted notes",
                  style = MaterialTheme.typography.titleMedium,
                  color = VaultTextPrimary,
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                  text = "Tap + to seal your first note with AES-256-GCM.",
                  style = MaterialTheme.typography.bodySmall,
                  color = VaultTextSecondary,
                )
              }
            }
          }
        } else {
          itemsIndexed(pinnedAndRecent, key = { _, note -> note.id }) { idx, note ->
            StaggeredVaultReveal(index = idx + 2) {
              DashboardRecentNoteRow(
                note = note,
                accent = accent,
                onClick = { onOpenNote(note) },
              )
            }
          }
        }
      }
    }
  }
}

@Composable
private fun DashboardHeaderBar(
  activeVaultType: VaultType,
  panicShortcutMode: PanicShortcutMode,
  accent: Color,
  onOpenSettings: () -> Unit,
  onPanicLock: () -> Unit,
) {
  var tapCount by remember { mutableIntStateOf(0) }
  var lastTapTime by remember { mutableLongStateOf(0L) }

  Row(
    modifier =
      Modifier.fillMaxWidth()
        .statusBarsPadding()
        .padding(vertical = 4.dp),
    horizontalArrangement = Arrangement.SpaceBetween,
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Row(
      verticalAlignment = Alignment.CenterVertically,
      modifier =
        Modifier.weight(1f).then(
          if (panicShortcutMode == PanicShortcutMode.TRIPLE_TAP_HEADER) {
            Modifier.pointerInput(Unit) {
              detectTapGestures(
                onTap = {
                  val now = System.currentTimeMillis()
                  tapCount = if (now - lastTapTime < 750L) tapCount + 1 else 1
                  lastTapTime = now
                  if (tapCount >= 3) {
                    tapCount = 0
                    onPanicLock()
                  }
                }
              )
            }
          } else {
            Modifier
          }
        ),
    ) {
      Surface(
        color = accent.copy(alpha = 0.14f),
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.4f)),
        modifier = Modifier.size(44.dp),
      ) {
        Box(contentAlignment = Alignment.Center) {
          Icon(
            imageVector = VaultIcons.ShieldCheck,
            contentDescription = stringResource(R.string.cd_vault_shield),
            tint = accent,
            modifier = Modifier.size(22.dp),
          )
        }
      }
      Spacer(modifier = Modifier.width(12.dp))
      Column {
        Text(
          text = if (activeVaultType == VaultType.HIDDEN) "HIDDEN VAULT" else "BLACKVAULT",
          style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
          color = VaultTextPrimary,
        )
        Row(verticalAlignment = Alignment.CenterVertically) {
          Box(
            modifier =
              Modifier.size(7.dp)
                .clip(CircleShape)
                .background(if (activeVaultType == VaultType.HIDDEN) VaultCyan else VaultSuccess)
          )
          Spacer(modifier = Modifier.width(6.dp))
          Text(
            text =
              if (activeVaultType == VaultType.HIDDEN) "Isolated Session Active"
              else "Hardware Custody Protected",
            style = MaterialTheme.typography.bodySmall,
            color = VaultTextSecondary,
          )
        }
      }
    }

    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
      NeonIconButton(
        icon = VaultIcons.Settings,
        contentDescription = stringResource(R.string.cd_settings),
        accentColor = VaultTextSecondary,
        onClick = onOpenSettings,
        modifier = Modifier.testTag("dashboard_settings_icon"),
      )
      IconButton(
        onClick = onPanicLock,
        modifier = Modifier.minimumInteractiveComponentSize().testTag("panic_lock_button"),
      ) {
        Surface(
          color = VaultDanger.copy(alpha = 0.14f),
          shape = CircleShape,
          border = BorderStroke(1.dp, VaultDanger.copy(alpha = 0.42f)),
          modifier = Modifier.size(44.dp),
        ) {
          Box(contentAlignment = Alignment.Center) {
            Icon(
              imageVector = VaultIcons.Lock,
              contentDescription = stringResource(R.string.cd_panic_lock),
              tint = VaultDanger,
              modifier = Modifier.size(19.dp),
            )
          }
        }
      }
    }
  }
}

@Composable
private fun DashboardActionGridTile(
  icon: ImageVector,
  title: String,
  subtitle: String,
  accent: Color,
  useAnimatedBorder: Boolean,
  modifier: Modifier = Modifier,
  onClick: () -> Unit,
) {
  val inner: @Composable () -> Unit = {
    Column(modifier = Modifier.fillMaxWidth().padding(16.dp)) {
      Surface(
        color = accent.copy(alpha = 0.14f),
        shape = RoundedCornerShape(13.dp),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.34f)),
        modifier = Modifier.size(42.dp),
      ) {
        Box(contentAlignment = Alignment.Center) {
          Icon(
            imageVector = icon,
            contentDescription = null,
            tint = accent,
            modifier = Modifier.size(20.dp),
          )
        }
      }
      Spacer(modifier = Modifier.height(14.dp))
      Text(
        text = title,
        style = MaterialTheme.typography.titleMedium,
        color = VaultTextPrimary,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
      Spacer(modifier = Modifier.height(3.dp))
      Text(
        text = subtitle,
        style = MaterialTheme.typography.bodySmall,
        color = VaultTextSecondary,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
    }
  }

  if (useAnimatedBorder) {
    AnimatedBorderCard(
      intensity = BorderIntensity.SUBTLE,
      cornerRadius = 20.dp,
      primaryBeamColor = accent,
      secondaryBeamColor = VaultElectricBlue,
      onClick = onClick,
      modifier = modifier,
    ) {
      inner()
    }
  } else {
    PremiumVaultCard(
      shape = RoundedCornerShape(20.dp),
      onClick = onClick,
      modifier = modifier,
    ) {
      inner()
    }
  }
}

@Composable
private fun DashboardRecentNoteRow(
  note: DecryptedNote,
  accent: Color,
  onClick: () -> Unit,
) {
  val modifiedLabel = remember(note.updatedAt) {
    DateFormat.getDateInstance(DateFormat.MEDIUM).format(Date(note.updatedAt))
  }

  PremiumVaultCard(
    borderColor = if (note.isPinned) accent.copy(alpha = 0.45f) else VaultSecondaryBackground,
    onClick = onClick,
    modifier = Modifier.fillMaxWidth().testTag("dashboard_note_${note.id}"),
  ) {
    Row(
      modifier = Modifier.fillMaxWidth().padding(14.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Surface(
        color =
          if (note.isIndividuallyLocked) VaultWarning.copy(alpha = 0.14f)
          else accent.copy(alpha = 0.14f),
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier.size(40.dp),
      ) {
        Box(contentAlignment = Alignment.Center) {
          Icon(
            imageVector =
              when {
                note.isIndividuallyLocked -> VaultIcons.Lock
                note.isPinned -> VaultIcons.Pin
                else -> VaultIcons.FileText
              },
            contentDescription = null,
            tint = if (note.isIndividuallyLocked) VaultWarning else accent,
            modifier = Modifier.size(19.dp),
          )
        }
      }
      Spacer(modifier = Modifier.width(12.dp))
      Column(modifier = Modifier.weight(1f)) {
        Text(
          text = note.title,
          style = MaterialTheme.typography.titleMedium,
          color = VaultTextPrimary,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
        Spacer(modifier = Modifier.height(3.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
          Icon(
            imageVector = VaultIcons.Clock,
            contentDescription = null,
            tint = VaultTextMuted,
            modifier = Modifier.size(12.dp),
          )
          Spacer(modifier = Modifier.width(5.dp))
          Text(
            text = modifiedLabel,
            style = MaterialTheme.typography.bodySmall,
            color = VaultTextMuted,
          )
        }
      }
      Spacer(modifier = Modifier.width(8.dp))
      SecurityBadgeChip(
        text = if (note.isIndividuallyLocked) "Locked" else note.category.displayName,
        accentColor = if (note.isIndividuallyLocked) VaultWarning else accent,
      )
    }
  }
}
