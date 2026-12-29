package com.example

import android.app.KeyguardManager
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.ui.navigation.BlackVaultNavHost
import com.example.ui.theme.BlackVaultTheme
import com.example.ui.viewmodel.NotesViewModel
import com.example.ui.viewmodel.VaultViewModel

/**
 * MainActivity enforces FLAG_SECURE display protection (on physical devices and when enabled in
 * Privacy/Settings), keyguard lock checks, background privacy overlay, and inactivity tracking.
 */
class MainActivity : FragmentActivity() {

  private val vaultViewModel: VaultViewModel by viewModels()
  private val notesViewModel: NotesViewModel by viewModels()

  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    applyScreenshotProtectionFlag(vaultViewModel.preferences.value.screenshotProtectionEnabled)
    enableEdgeToEdge()

    setContent {
      val activeVaultType by vaultViewModel.activeVaultType.collectAsStateWithLifecycle()
      val preferences by vaultViewModel.preferences.collectAsStateWithLifecycle()

      LaunchedEffect(preferences.screenshotProtectionEnabled) {
        applyScreenshotProtectionFlag(preferences.screenshotProtectionEnabled)
      }

      BlackVaultTheme(
        activeVaultType = activeVaultType,
        animationIntensity = preferences.animationIntensity,
        reducedMotionEnabled = preferences.reducedMotionEnabled,
        fontScalePreset = preferences.fontScalePreset,
      ) {
        BlackVaultNavHost(
          activity = this,
          vaultViewModel = vaultViewModel,
          notesViewModel = notesViewModel,
        )
      }
    }
  }

  private fun applyScreenshotProtectionFlag(enabled: Boolean) {
    if (enabled) {
      window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
    } else {
      window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
    }
  }

  override fun onResume() {
    super.onResume()
    val app = application as BlackVaultApplication
    val keyguard = getSystemService(KEYGUARD_SERVICE) as? KeyguardManager
    if (keyguard?.isDeviceLocked == true) {
      vaultViewModel.lockNow()
    }
    if (!app.isExternalSystemPromptActive) {
      vaultViewModel.setPrivacyOverlayVisible(false)
    }
  }

  override fun onPause() {
    super.onPause()
    val app = application as BlackVaultApplication
    if (!app.isExternalSystemPromptActive) {
      vaultViewModel.setPrivacyOverlayVisible(true)
    }
  }

  override fun onUserInteraction() {
    super.onUserInteraction()
    vaultViewModel.recordActivity()
  }
}
