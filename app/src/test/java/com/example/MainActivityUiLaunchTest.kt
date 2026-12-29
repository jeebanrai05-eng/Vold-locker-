package com.example

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w411dp-h915dp-xxhdpi")
class MainActivityUiLaunchTest {

  @get:Rule
  val composeTestRule = createEmptyComposeRule()

  @Before
  fun cleanVaultState() {
    ApplicationProvider.getApplicationContext<BlackVaultApplication>()
      .sessionManager
      .emergencyWipeAll()
  }

  @Test
  fun `MainActivity end-to-end redesigned UI flow across all 5 tabs, note creation, and Panic Lock`() {
    ActivityScenario.launch(MainActivity::class.java).use {
      composeTestRule.waitForIdle()
      // 1. Welcome Screen visible
      composeTestRule.onNodeWithText("BLACKVAULT").assertIsDisplayed()
      composeTestRule.onNodeWithTag("welcome_initialize_button").assertIsDisplayed()

      // 2. Navigate to Vault Setup Screen
      composeTestRule.onNodeWithTag("welcome_initialize_button").performClick()
      composeTestRule.waitForIdle()
      composeTestRule.onNodeWithText("Create Master Password").assertIsDisplayed()

      // 3. Create Master Password and initialize vault
      val pwd = "Obsidian!Master#Pass2026"
      composeTestRule.onNodeWithTag("setup_password_input").performTextInput(pwd)
      composeTestRule.onNodeWithTag("setup_confirm_password_input").performTextInput(pwd)
      composeTestRule.onNodeWithTag("setup_acknowledge_checkbox").performScrollTo().performClick()
      composeTestRule.waitForIdle()
      composeTestRule
        .onNodeWithTag("setup_create_vault_button")
        .performScrollTo()
        .performClick()

      // Wait until key derivation completes and Home Dashboard renders
      composeTestRule.waitUntil(timeoutMillis = 15_000L) {
        runCatching {
          composeTestRule.onNodeWithTag("security_status_card").assertIsDisplayed()
          composeTestRule.onNodeWithTag("premium_bottom_nav").assertIsDisplayed()
          true
        }.getOrDefault(false)
      }

      // 4. Create an encrypted note from Dashboard FAB with Copy/Paste toolbar verification
      composeTestRule.onNodeWithTag("dashboard_create_note_fab").performClick()
      composeTestRule.waitForIdle()
      composeTestRule.onNodeWithTag("editor_copy_button").assertIsDisplayed()
      composeTestRule.onNodeWithTag("editor_paste_button").assertIsDisplayed()
      composeTestRule.onNodeWithTag("note_title_input").performTextInput("Zero Trust Keys")
      composeTestRule.onNodeWithTag("note_content_input").performTextInput("Offline AES-256-GCM note.")
      composeTestRule.onNodeWithTag("editor_copy_button").performClick()
      composeTestRule.waitForIdle()
      composeTestRule.onNodeWithTag("note_save_icon_button").performClick()

      // Wait for return to Dashboard
      composeTestRule.waitUntil(timeoutMillis = 10_000L) {
        runCatching {
          composeTestRule.onNodeWithTag("security_status_card").assertIsDisplayed()
          true
        }.getOrDefault(false)
      }
      composeTestRule.onNodeWithText("1 Encrypted Notes").assertIsDisplayed()

      // 5. Switch across Floating Bottom Navigation tabs: Notes -> Vault -> Security -> Settings
      composeTestRule.onNodeWithTag("nav_tab_notes").performClick()
      composeTestRule.waitForIdle()
      composeTestRule.onNodeWithTag("notes_search_input").assertIsDisplayed()
      composeTestRule.onNodeWithText("Zero Trust Keys").assertIsDisplayed()

      composeTestRule.onNodeWithTag("nav_tab_vault").performClick()
      composeTestRule.waitForIdle()
      composeTestRule.onNodeWithTag("vault_workspace_custody_card").assertIsDisplayed()

      composeTestRule.onNodeWithTag("nav_tab_security").performClick()
      composeTestRule.waitForIdle()
      composeTestRule.onNodeWithTag("security_center_card").assertIsDisplayed()

      composeTestRule.onNodeWithTag("nav_tab_settings").performClick()
      composeTestRule.waitForIdle()
      composeTestRule.onNodeWithTag("privacy_flag_secure_switch").assertIsDisplayed()

      // 6. Panic Lock returns cleanly to MasterPasswordScreen
      composeTestRule.onNodeWithTag("panic_lock_button").performClick()
      composeTestRule.waitForIdle()
      composeTestRule.onNodeWithText("BLACKVAULT LOCKED").assertIsDisplayed()
      composeTestRule.onNodeWithTag("unlock_password_input").assertIsDisplayed()
      composeTestRule.onNodeWithTag("unlock_vault_button").assertIsDisplayed()
    }
  }
}
