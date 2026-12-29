package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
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
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.R
import com.example.domain.model.DecryptedNote
import com.example.domain.model.PanicShortcutMode
import com.example.domain.model.PasswordStrength
import com.example.domain.model.PasswordStrengthLevel
import com.example.domain.model.VaultType
import com.example.ui.icons.VaultIcons
import com.example.ui.theme.VaultBackground
import com.example.ui.theme.VaultCardBackground
import com.example.ui.theme.VaultCyan
import com.example.ui.theme.VaultDanger
import com.example.ui.theme.VaultElectricBlue
import com.example.ui.theme.VaultElevatedSurface
import com.example.ui.theme.VaultGlassBorder
import com.example.ui.theme.VaultSecondaryBackground
import com.example.ui.theme.VaultSuccess
import com.example.ui.theme.VaultTextMuted
import com.example.ui.theme.VaultTextPrimary
import com.example.ui.theme.VaultTextSecondary
import com.example.ui.theme.VaultViolet
import com.example.ui.theme.VaultVioletBright
import com.example.ui.theme.VaultWarning
import java.text.DateFormat
import java.util.Date

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BlackVaultTopBar(
  title: String,
  onBack: (() -> Unit)? = null,
  showPanicLock: Boolean = true,
  onPanicLock: (() -> Unit)? = null,
  activeVaultType: VaultType? = null,
  panicShortcutMode: PanicShortcutMode = PanicShortcutMode.TOP_BAR_ONLY,
  extraActions: @Composable () -> Unit = {},
) {
  var tapCount by remember { mutableIntStateOf(0) }
  var lastTapTime by remember { mutableLongStateOf(0L) }

  CenterAlignedTopAppBar(
    colors =
      TopAppBarDefaults.centerAlignedTopAppBarColors(
        containerColor = VaultBackground.copy(alpha = 0.94f),
        titleContentColor = VaultTextPrimary,
        navigationIconContentColor = VaultTextPrimary,
        actionIconContentColor = VaultTextPrimary,
      ),
    navigationIcon = {
      if (onBack != null) {
        IconButton(
          onClick = onBack,
          modifier = Modifier.minimumInteractiveComponentSize().testTag("top_bar_back_button"),
        ) {
          Icon(
            imageVector = VaultIcons.ArrowLeft,
            contentDescription = stringResource(R.string.cd_back),
            modifier = Modifier.size(22.dp),
          )
        }
      }
    },
    title = {
      Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier =
          if (onPanicLock != null && panicShortcutMode == PanicShortcutMode.TRIPLE_TAP_HEADER) {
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
          },
      ) {
        Text(
          text = title,
          style = MaterialTheme.typography.titleLarge,
          color = VaultTextPrimary,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
        if (activeVaultType == VaultType.HIDDEN) {
          Text(
            text = "HIDDEN VAULT SESSION",
            style = MaterialTheme.typography.labelSmall,
            color = VaultCyan,
          )
        }
      }
    },
    actions = {
      extraActions()
      if (showPanicLock && onPanicLock != null) {
        IconButton(
          onClick = onPanicLock,
          modifier = Modifier.minimumInteractiveComponentSize().testTag("panic_lock_button"),
        ) {
          Icon(
            imageVector = VaultIcons.Lock,
            contentDescription = stringResource(R.string.cd_panic_lock),
            tint = VaultDanger,
            modifier = Modifier.size(21.dp),
          )
        }
      }
    },
  )
}

/**
 * Tactile glowing icon action button with 48dp minimum touch target.
 */
@Composable
fun NeonIconButton(
  icon: ImageVector,
  contentDescription: String,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
  accentColor: Color = VaultViolet,
  containerColor: Color = VaultCardBackground,
  size: Dp = 48.dp,
) {
  val interactionSource = remember { MutableInteractionSource() }
  Surface(
    color = containerColor,
    shape = CircleShape,
    border = BorderStroke(1.dp, accentColor.copy(alpha = 0.42f)),
    modifier =
      modifier
        .size(size)
        .minimumInteractiveComponentSize()
        .vaultPressScale(interactionSource)
        .clip(CircleShape)
        .clickable(
          interactionSource = interactionSource,
          indication = ripple(color = accentColor.copy(alpha = 0.25f)),
          onClick = onClick,
        ),
  ) {
    Box(contentAlignment = Alignment.Center) {
      Icon(
        imageVector = icon,
        contentDescription = contentDescription,
        tint = accentColor,
        modifier = Modifier.size(20.dp),
      )
    }
  }
}

/**
 * Clean, high-contrast password input field (explicitly non-animated for security clarity).
 */
@Composable
fun SecurePasswordField(
  value: String,
  onValueChange: (String) -> Unit,
  label: String,
  modifier: Modifier = Modifier,
  testTag: String = "password_field",
  enabled: Boolean = true,
  imeAction: ImeAction = ImeAction.Done,
  onImeAction: () -> Unit = {},
  supportingText: String? = null,
) {
  var visible by remember { mutableStateOf(false) }

  OutlinedTextField(
    value = value,
    onValueChange = onValueChange,
    label = { Text(label) },
    enabled = enabled,
    singleLine = true,
    visualTransformation =
      if (visible) VisualTransformation.None else PasswordVisualTransformation(),
    keyboardOptions =
      KeyboardOptions(
        keyboardType = KeyboardType.Password,
        autoCorrectEnabled = false,
        imeAction = imeAction,
      ),
    keyboardActions = KeyboardActions(onAny = { onImeAction() }),
    leadingIcon = {
      Icon(
        imageVector = VaultIcons.KeyRound,
        contentDescription = null,
        tint = VaultTextMuted,
        modifier = Modifier.size(18.dp),
      )
    },
    trailingIcon = {
      IconButton(
        onClick = { visible = !visible },
        modifier =
          Modifier.minimumInteractiveComponentSize().testTag("${testTag}_visibility_toggle"),
      ) {
        Icon(
          imageVector = if (visible) VaultIcons.EyeOff else VaultIcons.Eye,
          contentDescription = stringResource(R.string.cd_toggle_password_visibility),
          tint = VaultTextSecondary,
          modifier = Modifier.size(20.dp),
        )
      }
    },
    supportingText = supportingText?.let { { Text(it, style = MaterialTheme.typography.bodySmall) } },
    colors =
      OutlinedTextFieldDefaults.colors(
        focusedBorderColor = VaultViolet,
        unfocusedBorderColor = VaultGlassBorder,
        focusedContainerColor = VaultCardBackground,
        unfocusedContainerColor = VaultCardBackground,
        focusedLabelColor = VaultVioletBright,
        unfocusedLabelColor = VaultTextSecondary,
        focusedTextColor = VaultTextPrimary,
        unfocusedTextColor = VaultTextPrimary,
        cursorColor = VaultCyan,
      ),
    shape = RoundedCornerShape(16.dp),
    modifier = modifier.fillMaxWidth().testTag(testTag),
  )
}

/**
 * Modern Note Card: clean typography, icon, title, timestamp, category/folder badges,
 * favorite toggle, and context actions without exposing decrypted body text unnecessarily.
 */
@Composable
fun ModernNoteCard(
  note: DecryptedNote,
  accent: Color,
  onClick: () -> Unit,
  onTogglePin: () -> Unit,
  onToggleFavorite: () -> Unit,
  onArchive: () -> Unit,
  onMoveToTrash: () -> Unit,
  onRestore: () -> Unit,
  onDeletePermanent: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val dateStr = remember(note.updatedAt) {
    DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT).format(Date(note.updatedAt))
  }
  var menuExpanded by remember { mutableStateOf(false) }

  PremiumVaultCard(
    borderColor =
      if (note.isPinned) accent.copy(alpha = 0.55f) else VaultGlassBorder,
    onClick = onClick,
    modifier = modifier.fillMaxWidth().testTag("note_card_${note.id}"),
  ) {
    Column(modifier = Modifier.padding(16.dp)) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Surface(
          color =
            if (note.isIndividuallyLocked) VaultWarning.copy(alpha = 0.14f)
            else accent.copy(alpha = 0.14f),
          shape = RoundedCornerShape(12.dp),
          border =
            BorderStroke(
              1.dp,
              if (note.isIndividuallyLocked) VaultWarning.copy(alpha = 0.4f)
              else accent.copy(alpha = 0.35f),
            ),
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
              text = dateStr,
              style = MaterialTheme.typography.bodySmall,
              color = VaultTextMuted,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
          }
        }

        if (!note.isTrashed) {
          IconButton(
            onClick = onToggleFavorite,
            modifier = Modifier.minimumInteractiveComponentSize(),
          ) {
            Icon(
              imageVector = VaultIcons.Star,
              contentDescription = stringResource(R.string.cd_favorite_note),
              tint = if (note.isFavorite) VaultWarning else VaultTextMuted,
              modifier = Modifier.size(19.dp),
            )
          }
        }

        Box {
          IconButton(
            onClick = { menuExpanded = true },
            modifier = Modifier.minimumInteractiveComponentSize(),
          ) {
            Icon(
              imageVector = VaultIcons.MoreVertical,
              contentDescription = stringResource(R.string.cd_more_options),
              tint = VaultTextSecondary,
              modifier = Modifier.size(19.dp),
            )
          }
          DropdownMenu(
            expanded = menuExpanded,
            onDismissRequest = { menuExpanded = false },
            containerColor = VaultElevatedSurface,
          ) {
            if (note.isTrashed) {
              DropdownMenuItem(
                text = { Text("Restore Note", color = VaultTextPrimary) },
                leadingIcon = {
                  Icon(VaultIcons.CheckCircle, contentDescription = null, tint = VaultSuccess, modifier = Modifier.size(18.dp))
                },
                onClick = {
                  menuExpanded = false
                  onRestore()
                },
              )
              DropdownMenuItem(
                text = { Text("Delete Permanently", color = VaultDanger) },
                leadingIcon = {
                  Icon(VaultIcons.Trash, contentDescription = null, tint = VaultDanger, modifier = Modifier.size(18.dp))
                },
                onClick = {
                  menuExpanded = false
                  onDeletePermanent()
                },
              )
            } else {
              DropdownMenuItem(
                text = {
                  Text(if (note.isPinned) "Unpin Note" else "Pin to Top", color = VaultTextPrimary)
                },
                leadingIcon = {
                  Icon(VaultIcons.Pin, contentDescription = null, tint = accent, modifier = Modifier.size(18.dp))
                },
                onClick = {
                  menuExpanded = false
                  onTogglePin()
                },
              )
              DropdownMenuItem(
                text = {
                  Text(
                    if (note.isArchived) "Unarchive" else "Archive Note",
                    color = VaultTextPrimary,
                  )
                },
                leadingIcon = {
                  Icon(VaultIcons.Archive, contentDescription = null, tint = VaultTextSecondary, modifier = Modifier.size(18.dp))
                },
                onClick = {
                  menuExpanded = false
                  onArchive()
                },
              )
              DropdownMenuItem(
                text = { Text("Move to Trash", color = VaultDanger) },
                leadingIcon = {
                  Icon(VaultIcons.Trash, contentDescription = null, tint = VaultDanger, modifier = Modifier.size(18.dp))
                },
                onClick = {
                  menuExpanded = false
                  onMoveToTrash()
                },
              )
            }
          }
        }
      }

      Spacer(modifier = Modifier.height(10.dp))

      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        SecurityBadgeChip(note.category.displayName, accentColor = accent)
        if (note.folder != "Default") {
          SecurityBadgeChip(note.folder, accentColor = VaultElectricBlue)
        }
        if (note.isIndividuallyLocked) {
          SecurityBadgeChip("LOCKED", accentColor = VaultWarning)
        }
        if (note.attachments.isNotEmpty()) {
          SecurityBadgeChip("${note.attachments.size} FILE(S)", accentColor = VaultCyan)
        }
      }
    }
  }
}

/**
 * Animated scale + fade glass dialog container.
 */
@Composable
fun PremiumDialog(
  onDismissRequest: () -> Unit,
  title: String,
  accentColor: Color = VaultViolet,
  titleColor: Color = VaultTextPrimary,
  content: @Composable ColumnScope.() -> Unit,
  actions: @Composable () -> Unit,
) {
  val motion = LocalMotionConfig.current
  var visible by remember { mutableStateOf(false) }
  LaunchedEffect(Unit) { visible = true }

  Dialog(
    onDismissRequest = onDismissRequest,
    properties = DialogProperties(usePlatformDefaultWidth = false),
  ) {
    Box(
      modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp),
      contentAlignment = Alignment.Center,
    ) {
      AnimatedVisibility(
        visible = visible || motion.reducedMotion,
        enter =
          fadeIn(tween(180, easing = FastOutSlowInEasing)) +
            scaleIn(
              initialScale = 0.94f,
              animationSpec = tween(220, easing = FastOutSlowInEasing),
            ),
        exit = fadeOut(tween(120)) + scaleOut(targetScale = 0.95f),
      ) {
        AnimatedBorderCard(
          intensity = BorderIntensity.SUBTLE,
          cornerRadius = 24.dp,
          containerColor = VaultCardBackground,
          primaryBeamColor = accentColor,
          secondaryBeamColor = VaultElectricBlue,
          modifier = Modifier.widthIn(max = 460.dp).fillMaxWidth(),
        ) {
          Column(modifier = Modifier.padding(22.dp)) {
            Text(
              text = title,
              style = MaterialTheme.typography.titleLarge,
              color = titleColor,
            )
            Spacer(modifier = Modifier.height(12.dp))
            content()
            Spacer(modifier = Modifier.height(18.dp))
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.End,
              verticalAlignment = Alignment.CenterVertically,
            ) {
              actions()
            }
          }
        }
      }
    }
  }
}

@Composable
fun PasswordStrengthBar(
  strength: PasswordStrength,
  modifier: Modifier = Modifier,
) {
  val targetColor =
    when (strength.level) {
      PasswordStrengthLevel.EMPTY -> VaultGlassBorder
      PasswordStrengthLevel.TOO_SHORT -> VaultDanger
      PasswordStrengthLevel.WEAK -> VaultWarning
      PasswordStrengthLevel.FAIR -> VaultElectricBlue
      PasswordStrengthLevel.STRONG -> VaultViolet
      PasswordStrengthLevel.EXCELLENT -> VaultSuccess
    }
  val barColor by animateColorAsState(targetColor, label = "strengthColor")
  val progress by animateFloatAsState(strength.score, label = "strengthScore")

  Column(modifier = modifier.fillMaxWidth()) {
    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Text(
        text = "STRENGTH",
        style = MaterialTheme.typography.labelSmall,
        color = VaultTextMuted,
      )
      Text(
        text = strength.level.label.uppercase(),
        style = MaterialTheme.typography.labelMedium,
        color = barColor,
      )
    }
    Spacer(modifier = Modifier.height(6.dp))
    LinearProgressIndicator(
      progress = { progress },
      color = barColor,
      trackColor = VaultSecondaryBackground,
      modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(3.dp)),
    )
    Spacer(modifier = Modifier.height(6.dp))
    Text(
      text = strength.feedback,
      style = MaterialTheme.typography.bodySmall,
      color = VaultTextSecondary,
    )
  }
}

@Composable
fun SecurityBadgeChip(
  text: String,
  accentColor: Color = VaultVioletBright,
  modifier: Modifier = Modifier,
  onClick: (() -> Unit)? = null,
) {
  Surface(
    color = accentColor.copy(alpha = 0.13f),
    shape = RoundedCornerShape(999.dp),
    border = BorderStroke(1.dp, accentColor.copy(alpha = 0.34f)),
    modifier =
      modifier.then(
        if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier
      ),
  ) {
    Text(
      text = text,
      style = MaterialTheme.typography.labelSmall,
      color = accentColor,
      maxLines = 1,
      overflow = TextOverflow.Ellipsis,
      modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
    )
  }
}

@Composable
fun StatusBanner(
  message: String,
  isError: Boolean,
  modifier: Modifier = Modifier,
) {
  val accent = if (isError) VaultDanger else VaultSuccess
  val bg =
    if (isError) MaterialTheme.colorScheme.errorContainer
    else VaultSuccess.copy(alpha = 0.12f)

  Surface(
    color = bg,
    shape = RoundedCornerShape(16.dp),
    border = BorderStroke(1.dp, accent.copy(alpha = 0.4f)),
    modifier = modifier.fillMaxWidth().testTag(if (isError) "error_banner" else "info_banner"),
  ) {
    Row(
      modifier = Modifier.padding(14.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Icon(
        imageVector = if (isError) VaultIcons.ShieldAlert else VaultIcons.CheckCircle,
        contentDescription = null,
        tint = accent,
        modifier = Modifier.size(20.dp),
      )
      Spacer(modifier = Modifier.width(10.dp))
      Text(
        text = message,
        style = MaterialTheme.typography.bodyMedium,
        color = VaultTextPrimary,
      )
    }
  }
}

@Composable
fun PrivacyShieldOverlay() {
  Box(
    modifier =
      Modifier.fillMaxSize()
        .background(
          Brush.verticalGradient(
            listOf(VaultBackground, VaultSecondaryBackground, VaultBackground)
          )
        )
        .testTag("privacy_shield_overlay"),
    contentAlignment = Alignment.Center,
  ) {
    Column(
      horizontalAlignment = Alignment.CenterHorizontally,
      modifier = Modifier.padding(32.dp),
    ) {
      AnimatedShield(
        size = 108.dp,
        icon = VaultIcons.ShieldCheck,
      )
      Spacer(modifier = Modifier.height(22.dp))
      Text(
        text = "BLACKVAULT",
        style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold),
        color = VaultTextPrimary,
      )
      Spacer(modifier = Modifier.height(8.dp))
      SecurityBadgeChip("DISPLAY PROTECTED", accentColor = VaultCyan)
    }
  }
}
