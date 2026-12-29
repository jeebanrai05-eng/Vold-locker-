package com.example.ui.theme

import android.provider.Settings
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import com.example.domain.model.AnimationIntensity
import com.example.domain.model.FontScalePreset
import com.example.domain.model.VaultType
import com.example.ui.components.LocalMotionConfig
import com.example.ui.components.MotionConfig

private val PrimaryVaultColorScheme =
  darkColorScheme(
    primary = VaultViolet,
    onPrimary = VaultTextPrimary,
    primaryContainer = VaultVioletSurface,
    onPrimaryContainer = VaultVioletBright,
    secondary = VaultElectricBlue,
    onSecondary = VaultTextPrimary,
    secondaryContainer = VaultElectricBlueSurface,
    onSecondaryContainer = VaultElectricBlueBright,
    tertiary = VaultCyan,
    onTertiary = VaultBackground,
    tertiaryContainer = VaultCyanSurface,
    onTertiaryContainer = VaultCyan,
    background = VaultBackground,
    onBackground = VaultTextPrimary,
    surface = VaultCardBackground,
    onSurface = VaultTextPrimary,
    surfaceVariant = VaultSecondaryBackground,
    onSurfaceVariant = VaultTextSecondary,
    surfaceContainerLow = VaultSecondaryBackground,
    surfaceContainer = VaultCardBackground,
    surfaceContainerHigh = VaultElevatedSurface,
    outline = VaultGlassBorder,
    outlineVariant = VaultBorderSubtle,
    error = VaultDanger,
    onError = VaultTextPrimary,
    errorContainer = VaultDangerSurface,
    onErrorContainer = VaultDanger,
  )

private val HiddenVaultColorScheme =
  PrimaryVaultColorScheme.copy(
    primary = VaultCyan,
    onPrimary = VaultBackground,
    primaryContainer = VaultCyanSurface,
    onPrimaryContainer = VaultCyan,
    secondary = VaultViolet,
    secondaryContainer = VaultVioletSurface,
    onSecondaryContainer = VaultVioletBright,
  )

val BlackVaultShapes =
  Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp),
  )

@Composable
fun BlackVaultTheme(
  activeVaultType: VaultType? = null,
  animationIntensity: AnimationIntensity = AnimationIntensity.BALANCED,
  reducedMotionEnabled: Boolean = false,
  fontScalePreset: FontScalePreset = FontScalePreset.STANDARD,
  content: @Composable () -> Unit,
) {
  val context = LocalContext.current
  val currentDensity = LocalDensity.current

  val systemReducedMotion = remember(context) {
    try {
      Settings.Global.getFloat(
        context.contentResolver,
        Settings.Global.ANIMATOR_DURATION_SCALE,
        1f,
      ) == 0f
    } catch (_: Exception) {
      false
    }
  }

  val motionConfig = remember(animationIntensity, reducedMotionEnabled, systemReducedMotion) {
    MotionConfig(
      reducedMotion = reducedMotionEnabled || systemReducedMotion,
      intensity = animationIntensity,
    )
  }

  val scaledDensity = remember(currentDensity, fontScalePreset) {
    Density(
      density = currentDensity.density,
      fontScale = (currentDensity.fontScale * fontScalePreset.scaleMultiplier).coerceIn(0.85f, 2.0f),
    )
  }

  val scheme =
    if (activeVaultType == VaultType.HIDDEN) {
      HiddenVaultColorScheme
    } else {
      PrimaryVaultColorScheme
    }

  CompositionLocalProvider(
    LocalMotionConfig provides motionConfig,
    LocalDensity provides scaledDensity,
  ) {
    MaterialTheme(
      colorScheme = scheme,
      typography = BlackVaultTypography,
      shapes = BlackVaultShapes,
      content = content,
    )
  }
}
