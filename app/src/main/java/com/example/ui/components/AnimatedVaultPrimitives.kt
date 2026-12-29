package com.example.ui.components

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.domain.model.SecurityPosture
import com.example.domain.model.VaultType
import com.example.ui.icons.VaultIcons
import com.example.ui.theme.VaultBackground
import com.example.ui.theme.VaultBorderSubtle
import com.example.ui.theme.VaultCardBackground
import com.example.ui.theme.VaultCyan
import com.example.ui.theme.VaultElectricBlue
import com.example.ui.theme.VaultElevatedSurface
import com.example.ui.theme.VaultGlassBorder
import com.example.ui.theme.VaultGlassOverlay
import com.example.ui.theme.VaultSecondaryBackground
import com.example.ui.theme.VaultSuccess
import com.example.ui.theme.VaultTextPrimary
import com.example.ui.theme.VaultTextSecondary
import com.example.ui.theme.VaultViolet
import com.example.ui.theme.VaultVioletBright
import com.example.ui.theme.VaultWarning

/**
 * Signature AnimatedBorderCard:
 * Renders a smooth, rotating violet -> electric blue -> cyan neon beam traveling cleanly
 * around all four rounded edges with a subtle glowing trail. Falls back gracefully to a static
 * premium hairline border when reduced motion is active or paused.
 */
@Composable
fun AnimatedBorderCard(
  modifier: Modifier = Modifier,
  intensity: BorderIntensity = BorderIntensity.STANDARD,
  cornerRadius: Dp = 22.dp,
  containerColor: Color = VaultCardBackground,
  onClick: (() -> Unit)? = null,
  primaryBeamColor: Color = VaultViolet,
  secondaryBeamColor: Color = VaultElectricBlue,
  highlightBeamColor: Color = VaultCyan,
  content: @Composable BoxScope.() -> Unit,
) {
  val motion = LocalMotionConfig.current
  val effectiveGlow = intensity.alphaScale * motion.intensity.glowFactor
  val phase by rememberLifecycleAwareLoopProgress(durationMillis = intensity.durationMs)
  val interactionSource = remember { MutableInteractionSource() }
  val shape = RoundedCornerShape(cornerRadius)

  val interactiveModifier =
    if (onClick != null) {
      Modifier.vaultPressScale(interactionSource)
        .clip(shape)
        .clickable(
          interactionSource = interactionSource,
          indication = ripple(color = primaryBeamColor.copy(alpha = 0.25f)),
          onClick = onClick,
        )
    } else {
      Modifier.clip(shape)
    }

  Box(
    modifier =
      modifier
        .then(interactiveModifier)
        .drawWithCache {
          val radiusPx = cornerRadius.toPx()
          val baseStrokePx = 1.15.dp.toPx()
          val beamStrokePx = 2.0.dp.toPx()
          val glowStrokePx = intensity.glowWidthDp.dp.toPx()
          val inset = 1.dp.toPx()
          val rectSize = Size(size.width - inset * 2f, size.height - inset * 2f)
          val topLeft = Offset(inset, inset)
          val cr = CornerRadius(radiusPx, radiusPx)
          val staticGradient =
            Brush.linearGradient(
              colors =
                listOf(
                  primaryBeamColor.copy(alpha = 0.55f),
                  secondaryBeamColor.copy(alpha = 0.42f),
                  highlightBeamColor.copy(alpha = 0.32f),
                )
            )

          onDrawWithContent {
            // Subtle inner dark card container + subtle glass sheen
            drawRoundRect(
              color = containerColor,
              topLeft = topLeft,
              size = rectSize,
              cornerRadius = cr,
            )
            drawRoundRect(
              brush =
                Brush.verticalGradient(
                  colors = listOf(Color.White.copy(alpha = 0.035f), Color.Transparent),
                  startY = 0f,
                  endY = size.height * 0.55f,
                ),
              topLeft = topLeft,
              size = rectSize,
              cornerRadius = cr,
            )

            // Draw inner content cleanly untouched by border glow
            drawContent()

            // Base crisp structural border
            drawRoundRect(
              color = VaultGlassBorder.copy(alpha = 0.85f),
              topLeft = topLeft,
              size = rectSize,
              cornerRadius = cr,
              style = Stroke(width = baseStrokePx),
            )

            if (motion.reducedMotion) {
              drawRoundRect(
                brush = staticGradient,
                topLeft = topLeft,
                size = rectSize,
                cornerRadius = cr,
                style = Stroke(width = 1.35.dp.toPx()),
              )
            } else {
              val angleDeg = phase * 360f
              val beamBrush =
                Brush.sweepGradient(
                  0.00f to Color.Transparent,
                  0.62f to Color.Transparent,
                  0.76f to primaryBeamColor.copy(alpha = (0.35f * effectiveGlow).coerceIn(0f, 1f)),
                  0.86f to primaryBeamColor.copy(alpha = (0.85f * effectiveGlow).coerceIn(0f, 1f)),
                  0.93f to
                    secondaryBeamColor.copy(alpha = (0.95f * effectiveGlow).coerceIn(0f, 1f)),
                  0.97f to highlightBeamColor.copy(alpha = (0.92f * effectiveGlow).coerceIn(0f, 1f)),
                  1.00f to Color.Transparent,
                  center = center,
                )
              val outerGlowBrush =
                Brush.sweepGradient(
                  0.00f to Color.Transparent,
                  0.70f to Color.Transparent,
                  0.85f to primaryBeamColor.copy(alpha = (0.16f * effectiveGlow).coerceIn(0f, 0.35f)),
                  0.95f to
                    secondaryBeamColor.copy(alpha = (0.20f * effectiveGlow).coerceIn(0f, 0.4f)),
                  1.00f to Color.Transparent,
                  center = center,
                )

              rotate(degrees = angleDeg, pivot = center) {
                // Soft border trail halo
                drawRoundRect(
                  brush = outerGlowBrush,
                  topLeft = topLeft,
                  size = rectSize,
                  cornerRadius = cr,
                  style = Stroke(width = glowStrokePx, cap = StrokeCap.Round),
                )
                // Crisp moving light beam
                drawRoundRect(
                  brush = beamBrush,
                  topLeft = topLeft,
                  size = rectSize,
                  cornerRadius = cr,
                  style = Stroke(width = beamStrokePx, cap = StrokeCap.Round),
                )
              }
            }
          }
        }
  ) {
    content()
  }
}

/**
 * Controlled translucent dark-glass container with crisp border and vertical top highlight.
 */
@Composable
fun GlassSurface(
  modifier: Modifier = Modifier,
  shape: Shape = RoundedCornerShape(22.dp),
  containerColor: Color = VaultGlassOverlay,
  borderColor: Color = VaultGlassBorder,
  content: @Composable BoxScope.() -> Unit,
) {
  Surface(
    color = containerColor,
    shape = shape,
    border = BorderStroke(1.dp, borderColor),
    modifier = modifier,
  ) {
    Box(
      modifier =
        Modifier.background(
          Brush.verticalGradient(
            listOf(Color.White.copy(alpha = 0.04f), Color.Transparent)
          )
        )
    ) {
      content()
    }
  }
}

/**
 * Sleek Midnight Navy elevated card with micro-press feedback when clickable.
 */
@Composable
fun PremiumVaultCard(
  modifier: Modifier = Modifier,
  shape: Shape = RoundedCornerShape(20.dp),
  containerColor: Color = VaultCardBackground,
  borderColor: Color = VaultGlassBorder,
  onClick: (() -> Unit)? = null,
  content: @Composable BoxScope.() -> Unit,
) {
  val interactionSource = remember { MutableInteractionSource() }
  val cardModifier =
    if (onClick != null) {
      modifier
        .vaultPressScale(interactionSource)
        .clip(shape)
        .clickable(
          interactionSource = interactionSource,
          indication = ripple(color = VaultViolet.copy(alpha = 0.22f)),
          onClick = onClick,
        )
    } else {
      modifier
    }

  Surface(
    color = containerColor,
    shape = shape,
    border = BorderStroke(1.dp, borderColor),
    modifier = cardModifier,
  ) {
    Box(
      modifier =
        Modifier.background(
          Brush.verticalGradient(
            listOf(Color.White.copy(alpha = 0.025f), Color.Transparent)
          )
        )
    ) {
      content()
    }
  }
}

/**
 * Futuristic layered cybersecurity shield emblem with subtle ambient halo and gentle breathing pulse.
 */
@Composable
fun AnimatedShield(
  modifier: Modifier = Modifier,
  size: Dp = 76.dp,
  primaryColor: Color = VaultViolet,
  secondaryColor: Color = VaultElectricBlue,
  highlightColor: Color = VaultCyan,
  icon: ImageVector = VaultIcons.ShieldCheck,
  contentDescription: String? = stringResource(R.string.cd_vault_shield),
) {
  val motion = LocalMotionConfig.current
  val pulseScale =
    if (motion.reducedMotion) {
      1f
    } else {
      val transition = rememberInfiniteTransition(label = "shieldPulse")
      val animated by
        transition.animateFloat(
          initialValue = 0.94f,
          targetValue = 1.06f,
          animationSpec =
            infiniteRepeatable(
              animation = tween(durationMillis = 3600),
              repeatMode = RepeatMode.Reverse,
            ),
          label = "pulse",
        )
      animated
    }

  val orbitPhase by rememberLifecycleAwareLoopProgress(durationMillis = 12000)

  Box(modifier = modifier.size(size), contentAlignment = Alignment.Center) {
    Canvas(modifier = Modifier.fillMaxSize()) {
      val maxRadius = this.size.minDimension / 2f
      drawCircle(
        brush =
          Brush.radialGradient(
            colors =
              listOf(
                primaryColor.copy(alpha = 0.26f),
                secondaryColor.copy(alpha = 0.10f),
                Color.Transparent,
              ),
            radius = maxRadius * pulseScale,
          ),
        radius = maxRadius * pulseScale,
      )

      rotate(degrees = orbitPhase * 360f) {
        drawCircle(
          brush =
            Brush.sweepGradient(
              listOf(
                primaryColor.copy(alpha = 0.65f),
                secondaryColor.copy(alpha = 0.45f),
                highlightColor.copy(alpha = 0.55f),
                primaryColor.copy(alpha = 0.15f),
                primaryColor.copy(alpha = 0.65f),
              )
            ),
          radius = maxRadius * 0.80f,
          style =
            Stroke(
              width = 1.3.dp.toPx(),
              pathEffect = PathEffect.dashPathEffect(floatArrayOf(12f, 8f), 0f),
            ),
        )
      }

      drawCircle(
        color = VaultSecondaryBackground,
        radius = maxRadius * 0.66f,
      )
      drawCircle(
        brush =
          Brush.linearGradient(
            listOf(primaryColor.copy(alpha = 0.5f), highlightColor.copy(alpha = 0.35f))
          ),
        radius = maxRadius * 0.66f,
        style = Stroke(width = 1.2.dp.toPx()),
      )
    }

    Icon(
      imageVector = icon,
      contentDescription = contentDescription,
      tint = VaultTextPrimary,
      modifier = Modifier.size(size * 0.36f),
    )
  }
}

/**
 * Hero Security Status Card used on Dashboard & Vault Workspace.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SecurityStatusCard(
  activeVaultType: VaultType,
  encryptedNotesCount: Int,
  securityPosture: SecurityPosture?,
  onInspectSecurity: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val isHidden = activeVaultType == VaultType.HIDDEN
  val primaryAccent = if (isHidden) VaultCyan else VaultViolet
  val secondaryAccent = if (isHidden) VaultViolet else VaultElectricBlue
  val warningCount = securityPosture?.warnings?.size ?: 0

  AnimatedBorderCard(
    modifier = modifier.fillMaxWidth().testTag("security_status_card"),
    intensity = BorderIntensity.HERO,
    primaryBeamColor = primaryAccent,
    secondaryBeamColor = secondaryAccent,
    highlightBeamColor = VaultCyan,
    onClick = onInspectSecurity,
  ) {
    Column(modifier = Modifier.padding(20.dp)) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Column(modifier = Modifier.weight(1f)) {
          Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
              text = "VAULT STATUS",
              style = MaterialTheme.typography.labelMedium,
              color = VaultTextSecondary,
            )
            Spacer(modifier = Modifier.width(8.dp))
            SecurityBadgeChip(
              text = if (isHidden) "HIDDEN CUSTODY" else "PROTECTED",
              accentColor = if (isHidden) VaultCyan else VaultSuccess,
            )
          }
          Spacer(modifier = Modifier.height(10.dp))
          Text(
            text = "$encryptedNotesCount Encrypted Notes",
            style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold),
            color = VaultTextPrimary,
          )
          Spacer(modifier = Modifier.height(4.dp))
          Text(
            text =
              if (securityPosture?.sqlCipherEnabled == true)
                "Keys active in isolated memory • SQLCipher locked on disk"
              else "Keys active in isolated memory • Zero cloud transmission",
            style = MaterialTheme.typography.bodySmall,
            color = VaultTextSecondary,
          )
        }

        Spacer(modifier = Modifier.width(12.dp))

        AnimatedShield(
          size = 76.dp,
          primaryColor = primaryAccent,
          secondaryColor = secondaryAccent,
          highlightColor = VaultCyan,
          icon = if (isHidden) VaultIcons.KeyRound else VaultIcons.ShieldCheck,
        )
      }

      Spacer(modifier = Modifier.height(16.dp))

      FlowRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        SecurityBadgeChip("AES-256-GCM", accentColor = VaultVioletBright)
        SecurityBadgeChip("LOCAL STORAGE", accentColor = VaultElectricBlue)
        SecurityBadgeChip(
          text =
            if (securityPosture?.offlineModeVerified == true) "OFFLINE MODE"
            else "LOCAL ISOLATION",
          accentColor = VaultCyan,
        )
      }

      if (warningCount > 0) {
        Spacer(modifier = Modifier.height(14.dp))
        Surface(
          color = VaultElevatedSurface,
          shape = RoundedCornerShape(12.dp),
          border = BorderStroke(1.dp, VaultWarning.copy(alpha = 0.35f)),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Icon(
              imageVector = VaultIcons.ShieldAlert,
              contentDescription = null,
              tint = VaultWarning,
              modifier = Modifier.size(16.dp),
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
              text = "$warningCount advisory notice(s) — Tap to review in Security Center",
              style = MaterialTheme.typography.bodySmall,
              color = VaultWarning,
            )
          }
        }
      }
    }
  }
}

/**
 * Security Module Card used across Security Center.
 */
@Composable
fun SecurityModuleCard(
  icon: ImageVector,
  title: String,
  statusLabel: String,
  statusColor: Color,
  description: String,
  modifier: Modifier = Modifier,
  animatedBorder: Boolean = false,
  onClick: (() -> Unit)? = null,
) {
  val content: @Composable BoxScope.() -> Unit = {
    Row(
      modifier = Modifier.fillMaxWidth().padding(16.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Surface(
        color = statusColor.copy(alpha = 0.14f),
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, statusColor.copy(alpha = 0.35f)),
        modifier = Modifier.size(44.dp),
      ) {
        Box(contentAlignment = Alignment.Center) {
          Icon(
            imageVector = icon,
            contentDescription = null,
            tint = statusColor,
            modifier = Modifier.size(22.dp),
          )
        }
      }
      Spacer(modifier = Modifier.width(14.dp))
      Column(modifier = Modifier.weight(1f)) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            color = VaultTextPrimary,
            modifier = Modifier.weight(1f),
          )
          Spacer(modifier = Modifier.width(8.dp))
          SecurityBadgeChip(text = statusLabel, accentColor = statusColor)
        }
        Spacer(modifier = Modifier.height(5.dp))
        Text(
          text = description,
          style = MaterialTheme.typography.bodySmall,
          color = VaultTextSecondary,
        )
      }
    }
  }

  if (animatedBorder) {
    AnimatedBorderCard(
      modifier = modifier.fillMaxWidth(),
      intensity = BorderIntensity.SUBTLE,
      onClick = onClick,
      primaryBeamColor = statusColor,
      secondaryBeamColor = VaultElectricBlue,
      content = content,
    )
  } else {
    PremiumVaultCard(
      modifier = modifier.fillMaxWidth(),
      borderColor = VaultBorderSubtle,
      onClick = onClick,
      content = content,
    )
  }
}
