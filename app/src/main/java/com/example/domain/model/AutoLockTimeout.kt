package com.example.domain.model

import kotlinx.serialization.Serializable

@Serializable
enum class AutoLockTimeout(
  val label: String,
  val durationMillis: Long,
) {
  IMMEDIATE("Immediately", 0L),
  SECONDS_15("15 seconds", 15_000L),
  SECONDS_30("30 seconds", 30_000L),
  MINUTE_1("1 minute", 60_000L),
  MINUTES_5("5 minutes", 300_000L),
  MINUTES_10("10 minutes", 600_000L),
}

@Serializable
enum class PanicShortcutMode(
  val label: String,
  val description: String,
) {
  TOP_BAR_ONLY("Top Bar Button Only", "Activate Panic Lock via the dedicated shield-lock button."),
  TRIPLE_TAP_HEADER(
    "Triple-Tap Vault Header",
    "Tap the BLACKVAULT security header 3 times quickly to trigger Panic Lock.",
  ),
}

@Serializable
enum class AnimationIntensity(val label: String, val glowFactor: Float) {
  SUBTLE("Subtle", 0.55f),
  BALANCED("Balanced", 1.0f),
  VIVID("Vivid", 1.35f),
}

@Serializable
enum class FontScalePreset(val label: String, val scaleMultiplier: Float) {
  STANDARD("Standard", 1.0f),
  COMFORTABLE("Comfortable", 1.08f),
  LARGE("Large", 1.18f),
}
