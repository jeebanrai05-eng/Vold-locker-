package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.domain.model.AnimationIntensity
import kotlinx.coroutines.delay

@Immutable
data class MotionConfig(
  val reducedMotion: Boolean = false,
  val intensity: AnimationIntensity = AnimationIntensity.BALANCED,
)

val LocalMotionConfig = compositionLocalOf { MotionConfig() }

enum class BorderIntensity(val durationMs: Int, val alphaScale: Float, val glowWidthDp: Float) {
  SUBTLE(durationMs = 9500, alphaScale = 0.65f, glowWidthDp = 4f),
  STANDARD(durationMs = 8000, alphaScale = 0.90f, glowWidthDp = 6f),
  HERO(durationMs = 6800, alphaScale = 1.10f, glowWidthDp = 8f),
}

/**
 * Lifecycle-aware and accessibility-aware infinite phase driver (0f..1f) that pauses cleanly
 * when the host lifecycle is not active or when reduced motion is enabled.
 */
@Composable
fun rememberLifecycleAwareLoopProgress(
  durationMillis: Int,
  enabled: Boolean = true,
  reverse: Boolean = false,
): State<Float> {
  val motion = LocalMotionConfig.current
  val inspection = LocalInspectionMode.current
  val lifecycleOwner = LocalLifecycleOwner.current
  var isLifecycleActive by remember {
    mutableStateOf(lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED))
  }

  androidx.compose.runtime.DisposableEffect(lifecycleOwner) {
    val observer =
      androidx.lifecycle.LifecycleEventObserver { _, _ ->
        isLifecycleActive = lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED)
      }
    lifecycleOwner.lifecycle.addObserver(observer)
    onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
  }

  val shouldAnimate = enabled && !motion.reducedMotion && !inspection && isLifecycleActive
  if (!shouldAnimate) {
    return remember { mutableStateOf(0.18f) }
  }

  val transition = rememberInfiniteTransition(label = "vaultLoop")
  return transition.animateFloat(
    initialValue = 0f,
    targetValue = 1f,
    animationSpec =
      infiniteRepeatable(
        animation = tween(durationMillis = durationMillis, easing = LinearEasing),
        repeatMode = if (reverse) RepeatMode.Reverse else RepeatMode.Restart,
      ),
    label = "vaultPhase",
  )
}

/**
 * Tactile press scale animation for buttons and interactive cards.
 */
fun Modifier.vaultPressScale(
  interactionSource: MutableInteractionSource,
  pressedScale: Float = 0.975f,
): Modifier = composed {
  val motion = LocalMotionConfig.current
  val isPressed by interactionSource.collectIsPressedAsState()
  val targetScale = if (isPressed && !motion.reducedMotion) pressedScale else 1f
  val scale by
    animateFloatAsState(
      targetValue = targetScale,
      animationSpec = spring(dampingRatio = 0.72f, stiffness = 550f),
      label = "pressScale",
    )
  graphicsLayer {
    scaleX = scale
    scaleY = scale
  }
}

/**
 * Subtle staggered entrance reveal for cards & sections.
 */
@Composable
fun StaggeredVaultReveal(
  index: Int,
  modifier: Modifier = Modifier,
  content: @Composable () -> Unit,
) {
  val motion = LocalMotionConfig.current
  if (motion.reducedMotion) {
    androidx.compose.foundation.layout.Box(modifier = modifier) { content() }
    return
  }

  var visible by remember { mutableStateOf(false) }
  LaunchedEffect(Unit) {
    val delayMs = (index.coerceAtMost(8) * 35L)
    if (delayMs > 0L) delay(delayMs)
    visible = true
  }

  AnimatedVisibility(
    visible = visible,
    modifier = modifier,
    enter =
      fadeIn(tween(durationMillis = 260, easing = FastOutSlowInEasing)) +
        slideInVertically(
          animationSpec = tween(durationMillis = 280, easing = FastOutSlowInEasing),
          initialOffsetY = { (it / 8).coerceAtMost(44) },
        ),
    exit = ExitTransition.None,
  ) {
    content()
  }
}

object VaultTransitions {
  fun enter(): EnterTransition =
    fadeIn(tween(240, easing = FastOutSlowInEasing)) +
      slideInHorizontally(tween(260, easing = FastOutSlowInEasing)) { it / 16 }

  fun exit(): ExitTransition =
    fadeOut(tween(180, easing = FastOutSlowInEasing)) +
      slideOutHorizontally(tween(220, easing = FastOutSlowInEasing)) { -it / 24 }

  fun popEnter(): EnterTransition =
    fadeIn(tween(240, easing = FastOutSlowInEasing)) +
      slideInHorizontally(tween(260, easing = FastOutSlowInEasing)) { -it / 18 }

  fun popExit(): ExitTransition =
    fadeOut(tween(180, easing = FastOutSlowInEasing)) +
      slideOutHorizontally(tween(220, easing = FastOutSlowInEasing)) { it / 14 }
}
