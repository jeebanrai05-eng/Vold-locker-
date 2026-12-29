package com.example.ui.navigation

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalTextToolbar
import androidx.compose.ui.unit.dp
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import com.example.domain.model.NotesFilterTab
import com.example.ui.components.LocalMotionConfig
import com.example.ui.components.PremiumBottomNavigation
import com.example.ui.components.PrivacyShieldOverlay
import com.example.ui.components.VaultTransitions
import com.example.ui.components.WorkspaceNavTab
import com.example.ui.components.rememberSafeTextToolbar
import com.example.ui.screens.AboutScreen
import com.example.ui.screens.BiometricAuthScreen
import com.example.ui.screens.CreateEditNoteScreen
import com.example.ui.screens.HiddenVaultScreen
import com.example.ui.screens.IndividualNoteLockScreen
import com.example.ui.screens.MainVaultDashboardScreen
import com.example.ui.screens.MasterPasswordScreen
import com.example.ui.screens.NotesListScreen
import com.example.ui.screens.PrivacySettingsScreen
import com.example.ui.screens.SecureBackupScreen
import com.example.ui.screens.SecuritySettingsScreen
import com.example.ui.screens.SelfUpdateScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.VaultSetupScreen
import com.example.ui.screens.VaultWorkspaceScreen
import com.example.ui.screens.WelcomeScreen
import com.example.ui.viewmodel.NotesViewModel
import com.example.ui.viewmodel.VaultViewModel

@Composable
fun BlackVaultNavHost(
  activity: FragmentActivity,
  vaultViewModel: VaultViewModel,
  notesViewModel: NotesViewModel,
) {
  val safeTextToolbar = rememberSafeTextToolbar()
  CompositionLocalProvider(LocalTextToolbar provides safeTextToolbar) {
    BlackVaultNavHostContent(
      activity = activity,
      vaultViewModel = vaultViewModel,
      notesViewModel = notesViewModel,
    )
  }
}

@Composable
private fun BlackVaultNavHostContent(
  activity: FragmentActivity,
  vaultViewModel: VaultViewModel,
  notesViewModel: NotesViewModel,
) {
  val navController = rememberNavController()
  val focusManager = LocalFocusManager.current
  val textToolbar = LocalTextToolbar.current
  val isVaultInitialized by vaultViewModel.isVaultInitialized.collectAsStateWithLifecycle()
  val isHiddenConfigured by vaultViewModel.isHiddenVaultConfigured.collectAsStateWithLifecycle()
  val activeVaultType by vaultViewModel.activeVaultType.collectAsStateWithLifecycle()
  val preferences by vaultViewModel.preferences.collectAsStateWithLifecycle()
  val vaultUiState by vaultViewModel.uiState.collectAsStateWithLifecycle()
  val showPrivacyOverlay by vaultViewModel.showPrivacyOverlay.collectAsStateWithLifecycle()

  val notesUiState by notesViewModel.uiState.collectAsStateWithLifecycle()
  val editorState by notesViewModel.editorState.collectAsStateWithLifecycle()
  val folders by notesViewModel.availableFolders.collectAsStateWithLifecycle()
  val decryptedAttachments by
    notesViewModel.decryptedAttachmentPreviews.collectAsStateWithLifecycle()

  val motion = LocalMotionConfig.current

  val startDestination: Any = remember {
    when {
      !isVaultInitialized -> WelcomeRoute
      activeVaultType == null -> MasterPasswordRoute
      else -> MainDashboardRoute
    }
  }

  var lastAuthSignature by remember { mutableStateOf(Pair(isVaultInitialized, activeVaultType)) }

  LaunchedEffect(showPrivacyOverlay) {
    if (showPrivacyOverlay) {
      textToolbar.hide()
      focusManager.clearFocus(force = true)
    }
  }

  // Enforce automatic backstack clearing whenever vault locks, unlocks, initializes, or wipes
  LaunchedEffect(isVaultInitialized, activeVaultType) {
    val currentSignature = Pair(isVaultInitialized, activeVaultType)
    if (currentSignature == lastAuthSignature) {
      return@LaunchedEffect
    }
    lastAuthSignature = currentSignature
    textToolbar.hide()
    focusManager.clearFocus(force = true)

    val targetRoute: Any =
      when {
        !isVaultInitialized -> {
          notesViewModel.clearAttachmentPreviewMemory()
          WelcomeRoute
        }
        activeVaultType == null -> {
          notesViewModel.clearAttachmentPreviewMemory()
          MasterPasswordRoute
        }
        else -> MainDashboardRoute
      }

    navController.navigate(targetRoute) {
      popUpTo(navController.graph.id) { inclusive = true }
      launchSingleTop = true
    }
  }

  val navBackStackEntry by navController.currentBackStackEntryAsState()
  val currentDest = navBackStackEntry?.destination
  val activeBottomTab: WorkspaceNavTab? =
    when {
      activeVaultType == null || currentDest == null -> null
      currentDest.hasRoute<MainDashboardRoute>() -> WorkspaceNavTab.HOME
      currentDest.hasRoute<NotesListRoute>() -> WorkspaceNavTab.NOTES
      currentDest.hasRoute<VaultWorkspaceRoute>() -> WorkspaceNavTab.VAULT
      currentDest.hasRoute<SecuritySettingsRoute>() -> WorkspaceNavTab.SECURITY
      currentDest.hasRoute<SettingsRoute>() -> WorkspaceNavTab.SETTINGS
      else -> null
    }
  val bottomNavInset = if (activeBottomTab != null) 92.dp else 0.dp

  fun navigateTopTab(tab: WorkspaceNavTab) {
    textToolbar.hide()
    focusManager.clearFocus(force = true)
    vaultViewModel.clearMessages()
    val destination: Any =
      when (tab) {
        WorkspaceNavTab.HOME -> MainDashboardRoute
        WorkspaceNavTab.NOTES -> NotesListRoute(initialTab = NotesFilterTab.ALL.name)
        WorkspaceNavTab.VAULT -> VaultWorkspaceRoute
        WorkspaceNavTab.SECURITY -> SecuritySettingsRoute
        WorkspaceNavTab.SETTINGS -> SettingsRoute
      }
    navController.navigate(destination) {
      popUpTo<MainDashboardRoute> { saveState = true }
      launchSingleTop = true
      restoreState = true
    }
  }

  Box(modifier = Modifier.fillMaxSize()) {
    NavHost(
      navController = navController,
      startDestination = startDestination,
      enterTransition = {
        if (motion.reducedMotion) EnterTransition.None else VaultTransitions.enter()
      },
      exitTransition = {
        if (motion.reducedMotion) ExitTransition.None else VaultTransitions.exit()
      },
      popEnterTransition = {
        if (motion.reducedMotion) EnterTransition.None else VaultTransitions.popEnter()
      },
      popExitTransition = {
        if (motion.reducedMotion) ExitTransition.None else VaultTransitions.popExit()
      },
    ) {
      // 1. Welcome Screen
      composable<WelcomeRoute> {
        WelcomeScreen(
          onInitializeVault = {
            vaultViewModel.clearMessages()
            navController.navigate(VaultSetupRoute)
          },
          onOpenAbout = { navController.navigate(AboutRoute) },
        )
      }

      // 2. Vault Setup Screen
      composable<VaultSetupRoute> {
        VaultSetupScreen(
          uiState = vaultUiState,
          onEvaluatePassword = { vaultViewModel.evaluatePassword(it) },
          onCreateVault = { pwd, confirm, ack ->
            vaultViewModel.setupPrimaryVault(pwd, confirm, ack)
          },
          onBack = { navController.popBackStack() },
        )
      }

      // 3. Master Password Screen
      composable<MasterPasswordRoute> {
        MasterPasswordScreen(
          uiState = vaultUiState,
          biometricEnabled = preferences.biometricEnabled,
          onUnlockWithPassword = { pwd -> vaultViewModel.unlockWithPassword(pwd) },
          onOpenBiometricScreen = {
            vaultViewModel.clearMessages()
            navController.navigate(BiometricAuthRoute)
          },
        )
      }

      // 4. Biometric Authentication Screen
      composable<BiometricAuthRoute> {
        BiometricAuthScreen(
          uiState = vaultUiState,
          onTriggerBiometric = { vaultViewModel.triggerBiometricUnlock(activity) },
          onFallbackPassword = { navController.popBackStack() },
        )
      }

      // 5. Home Dashboard (Tab 1)
      composable<MainDashboardRoute> {
        val vault = activeVaultType ?: return@composable
        MainVaultDashboardScreen(
          activeVaultType = vault,
          notesState = notesUiState,
          securityPosture = vaultUiState.securityPosture,
          panicShortcutMode = preferences.panicShortcutMode,
          bottomNavInset = bottomNavInset,
          onPanicLock = { vaultViewModel.triggerPanicLock() },
          onCreateNote = {
            notesViewModel.startNewNote()
            navController.navigate(CreateNoteRoute)
          },
          onOpenNotesList = { tab ->
            notesViewModel.setFilterTab(tab)
            navController.navigate(NotesListRoute(initialTab = tab.name)) {
              popUpTo<MainDashboardRoute> { saveState = true }
              launchSingleTop = true
            }
          },
          onOpenNote = { note ->
            if (note.isIndividuallyLocked && !note.isInnerUnlocked) {
              notesViewModel.clearMessages()
              navController.navigate(IndividualNoteLockRoute(noteId = note.id, mode = "UNLOCK"))
            } else {
              notesViewModel.loadNoteForEdit(note.id)
              navController.navigate(EditNoteRoute(noteId = note.id))
            }
          },
          onOpenHiddenVaultWorkspace = {
            vaultViewModel.clearMessages()
            navController.navigate(HiddenVaultRoute)
          },
          onOpenBackup = {
            vaultViewModel.clearMessages()
            navController.navigate(SecureBackupRoute)
          },
          onOpenSecuritySettings = { navigateTopTab(WorkspaceNavTab.SECURITY) },
          onOpenSettings = { navigateTopTab(WorkspaceNavTab.SETTINGS) },
        )
      }

      // 6. Notes Library (Tab 2)
      composable<NotesListRoute> { backStackEntry ->
        val route = backStackEntry.toRoute<NotesListRoute>()
        val vault = activeVaultType ?: return@composable

        LaunchedEffect(route.initialTab, route.initialFolder) {
          val tab =
            NotesFilterTab.entries.firstOrNull { it.name == route.initialTab }
              ?: NotesFilterTab.ALL
          notesViewModel.setFilterTab(tab, route.initialFolder)
        }

        NotesListScreen(
          activeVaultType = vault,
          uiState = notesUiState,
          panicShortcutMode = preferences.panicShortcutMode,
          showBackButton = false,
          bottomNavInset = bottomNavInset,
          onBack = { navController.popBackStack() },
          onPanicLock = { vaultViewModel.triggerPanicLock() },
          onSearchChange = { notesViewModel.setSearchQuery(it) },
          onSelectTab = { notesViewModel.setFilterTab(it) },
          onSelectFolder = { notesViewModel.setSelectedFolder(it) },
          onSelectCategory = { notesViewModel.setSelectedCategory(it) },
          onSelectTag = { notesViewModel.setSelectedTag(it) },
          onAddFolder = { notesViewModel.addCustomFolder(it) },
          onCreateNote = {
            notesViewModel.startNewNote()
            navController.navigate(CreateNoteRoute)
          },
          onOpenNote = { note ->
            if (note.isIndividuallyLocked && !note.isInnerUnlocked) {
              notesViewModel.clearMessages()
              navController.navigate(IndividualNoteLockRoute(noteId = note.id, mode = "UNLOCK"))
            } else {
              notesViewModel.loadNoteForEdit(note.id)
              navController.navigate(EditNoteRoute(noteId = note.id))
            }
          },
          onTogglePin = { notesViewModel.togglePin(it) },
          onToggleFavorite = { notesViewModel.toggleFavorite(it) },
          onArchive = { id, archived -> notesViewModel.archiveNote(id, archived) },
          onMoveToTrash = { notesViewModel.moveToTrash(it) },
          onRestoreFromTrash = { notesViewModel.restoreFromTrash(it) },
          onDeletePermanently = { notesViewModel.deletePermanently(it) },
          onEmptyTrash = { notesViewModel.emptyTrash() },
        )
      }

      // 7. Vault Workspace (Tab 3)
      composable<VaultWorkspaceRoute> {
        val vault = activeVaultType ?: return@composable
        VaultWorkspaceScreen(
          activeVaultType = vault,
          stats = notesUiState.stats,
          securityPosture = vaultUiState.securityPosture,
          panicShortcutMode = preferences.panicShortcutMode,
          bottomNavInset = bottomNavInset,
          onOpenNotesTab = { tab ->
            notesViewModel.setFilterTab(tab)
            navController.navigate(NotesListRoute(initialTab = tab.name)) {
              popUpTo<MainDashboardRoute> { saveState = true }
              launchSingleTop = true
            }
          },
          onOpenHiddenVault = {
            vaultViewModel.clearMessages()
            navController.navigate(HiddenVaultRoute)
          },
          onOpenBackup = {
            vaultViewModel.clearMessages()
            navController.navigate(SecureBackupRoute)
          },
          onLockNow = { vaultViewModel.lockNow() },
          onPanicLock = { vaultViewModel.triggerPanicLock() },
        )
      }

      // 8. Create Note
      composable<CreateNoteRoute> {
        val vault = activeVaultType ?: return@composable
        CreateEditNoteScreen(
          isCreateMode = true,
          activeVaultType = vault,
          editorState = editorState,
          folders = folders,
          decryptedAttachments = decryptedAttachments,
          panicShortcutMode = preferences.panicShortcutMode,
          autoSaveEnabled = preferences.autoSaveNotesEnabled,
          onSetExternalPromptActive = { vaultViewModel.setExternalSystemPromptActive(it) },
          onUpdateDraft = { notesViewModel.updateEditorDraft(it) },
          onAutoSaveDraft = { optPwd -> notesViewModel.autoSaveDraftIfEligible(optPwd) },
          onSave = { optPwd -> notesViewModel.saveEditorNote(optPwd) },
          onAttachUri = { notesViewModel.attachFileFromUri(it) },
          onRemoveAttachment = { notesViewModel.removeAttachment(it) },
          onPreviewAttachment = { meta ->
            val id = editorState.noteId ?: return@CreateEditNoteScreen
            notesViewModel.loadAttachmentPreviewInMemory(id, meta)
          },
          onOpenIndividualLockConfig = { id ->
            navController.navigate(IndividualNoteLockRoute(noteId = id, mode = "CONFIGURE"))
          },
          onPanicLock = { vaultViewModel.triggerPanicLock() },
          onBack = {
            notesViewModel.clearAttachmentPreviewMemory()
            navController.popBackStack()
          },
        )
      }

      // 9. Edit Note
      composable<EditNoteRoute> { backStackEntry ->
        val route = backStackEntry.toRoute<EditNoteRoute>()
        val vault = activeVaultType ?: return@composable
        LaunchedEffect(route.noteId) {
          if (editorState.noteId != route.noteId) {
            notesViewModel.loadNoteForEdit(route.noteId)
          }
        }
        CreateEditNoteScreen(
          isCreateMode = false,
          activeVaultType = vault,
          editorState = editorState,
          folders = folders,
          decryptedAttachments = decryptedAttachments,
          panicShortcutMode = preferences.panicShortcutMode,
          autoSaveEnabled = preferences.autoSaveNotesEnabled,
          onSetExternalPromptActive = { vaultViewModel.setExternalSystemPromptActive(it) },
          onUpdateDraft = { notesViewModel.updateEditorDraft(it) },
          onAutoSaveDraft = { optPwd -> notesViewModel.autoSaveDraftIfEligible(optPwd) },
          onSave = { optPwd -> notesViewModel.saveEditorNote(optPwd) },
          onAttachUri = { notesViewModel.attachFileFromUri(it) },
          onRemoveAttachment = { notesViewModel.removeAttachment(it) },
          onPreviewAttachment = { meta ->
            notesViewModel.loadAttachmentPreviewInMemory(route.noteId, meta)
          },
          onOpenIndividualLockConfig = { id ->
            notesViewModel.clearMessages()
            navController.navigate(IndividualNoteLockRoute(noteId = id, mode = "CONFIGURE"))
          },
          onPanicLock = { vaultViewModel.triggerPanicLock() },
          onBack = {
            notesViewModel.clearAttachmentPreviewMemory()
            navController.popBackStack()
          },
        )
      }

      // 10. Individual Note Lock
      composable<IndividualNoteLockRoute> { backStackEntry ->
        val route = backStackEntry.toRoute<IndividualNoteLockRoute>()
        val vault = activeVaultType ?: return@composable
        val note = notesUiState.allNotes.firstOrNull { it.id == route.noteId }
        IndividualNoteLockScreen(
          note = note,
          mode = route.mode,
          activeVaultType = vault,
          errorMessage = notesUiState.errorMessage,
          panicShortcutMode = preferences.panicShortcutMode,
          onUnlockNote = { pwd ->
            notesViewModel.unlockIndividualNote(route.noteId, pwd) {
              navController.navigate(EditNoteRoute(noteId = route.noteId)) {
                popUpTo(IndividualNoteLockRoute(noteId = route.noteId, mode = route.mode)) {
                  inclusive = true
                }
              }
            }
          },
          onSetOrUpdateLock = { pwd, confirm ->
            notesViewModel.setOrUpdateIndividualLock(route.noteId, pwd, confirm) {
              navController.popBackStack()
            }
          },
          onRemoveLock = {
            notesViewModel.removeIndividualLock(route.noteId) {
              navController.popBackStack()
            }
          },
          onPanicLock = { vaultViewModel.triggerPanicLock() },
          onBack = { navController.popBackStack() },
        )
      }

      // 11. Hidden Vault
      composable<HiddenVaultRoute> {
        val vault = activeVaultType ?: return@composable
        HiddenVaultScreen(
          activeVaultType = vault,
          isHiddenConfigured = isHiddenConfigured,
          uiState = vaultUiState,
          panicShortcutMode = preferences.panicShortcutMode,
          onEvaluatePassword = { vaultViewModel.evaluatePassword(it) },
          onSetupHiddenVault = { cur, hid, conf ->
            vaultViewModel.setupHiddenVault(cur, hid, conf)
          },
          onDeleteHiddenVault = { vaultViewModel.deleteHiddenVault() },
          onPanicLock = { vaultViewModel.triggerPanicLock() },
          onBack = { navController.popBackStack() },
        )
      }

      // 12. Secure Backup
      composable<SecureBackupRoute> {
        val vault = activeVaultType ?: return@composable
        SecureBackupScreen(
          activeVaultType = vault,
          uiState = vaultUiState,
          panicShortcutMode = preferences.panicShortcutMode,
          onSetExternalPromptActive = { vaultViewModel.setExternalSystemPromptActive(it) },
          onEvaluatePassword = { vaultViewModel.evaluatePassword(it) },
          onExportBackup = { uri, pwd, conf ->
            vaultViewModel.exportBackupToUri(uri, pwd, conf)
          },
          onRestoreBackup = { uri, pwd -> vaultViewModel.restoreBackupFromUri(uri, pwd) },
          onPanicLock = { vaultViewModel.triggerPanicLock() },
          onBack = { navController.popBackStack() },
        )
      }

      // 13. Security Center (Tab 4)
      composable<SecuritySettingsRoute> {
        val vault = activeVaultType ?: return@composable
        SecuritySettingsScreen(
          activeVaultType = vault,
          uiState = vaultUiState,
          panicShortcutMode = preferences.panicShortcutMode,
          showBackButton = false,
          bottomNavInset = bottomNavInset,
          onRefreshPosture = { vaultViewModel.refreshSecurityPosture() },
          onEvaluatePassword = { vaultViewModel.evaluatePassword(it) },
          onEnableBiometric = { allowDevCred ->
            vaultViewModel.enableBiometricUnlock(activity, allowDevCred)
          },
          onDisableBiometric = { vaultViewModel.disableBiometricUnlock() },
          onSelectAutoLock = { vaultViewModel.setAutoLockTimeout(it) },
          onChangePassword = { cur, newP, conf ->
            vaultViewModel.changeMasterPassword(cur, newP, conf)
          },
          onEmergencyWipe = { vaultViewModel.emergencyWipe(it) },
          onPanicLock = { vaultViewModel.triggerPanicLock() },
          onBack = { navController.popBackStack() },
        )
      }

      // 14. Settings Screen (Tab 5)
      composable<SettingsRoute> {
        val vault = activeVaultType ?: return@composable
        SettingsScreen(
          activeVaultType = vault,
          preferences = preferences,
          securityPosture = vaultUiState.securityPosture,
          bottomNavInset = bottomNavInset,
          onOpenSecurityCenter = { navigateTopTab(WorkspaceNavTab.SECURITY) },
          onOpenHiddenVault = {
            vaultViewModel.clearMessages()
            navController.navigate(HiddenVaultRoute)
          },
          onOpenBackup = {
            vaultViewModel.clearMessages()
            navController.navigate(SecureBackupRoute)
          },
          onOpenAbout = { navController.navigate(AboutRoute) },
          onOpenSelfUpdate = {
            vaultViewModel.clearMessages()
            navController.navigate(SelfUpdateRoute)
          },
          onSelectAutoLock = { vaultViewModel.setAutoLockTimeout(it) },
          onToggleScreenshotProtection = { vaultViewModel.setScreenshotProtectionEnabled(it) },
          onTogglePrivacyOverlay = { vaultViewModel.setPrivacyOverlayEnabled(it) },
          onToggleClearClipboard = { vaultViewModel.setClearClipboardOnPanic(it) },
          onToggleNotificationPrivacy = { vaultViewModel.setNotificationPrivacyEnabled(it) },
          onToggleAutoSaveNotes = { vaultViewModel.setAutoSaveNotesEnabled(it) },
          onSelectPanicShortcut = { vaultViewModel.setPanicShortcutMode(it) },
          onSelectAnimationIntensity = { vaultViewModel.setAnimationIntensity(it) },
          onToggleReducedMotion = { vaultViewModel.setReducedMotionEnabled(it) },
          onSelectFontScalePreset = { vaultViewModel.setFontScalePreset(it) },
          onPanicLock = { vaultViewModel.triggerPanicLock() },
        )
      }

      // 15. Standalone Privacy Settings (kept for deep compatibility)
      composable<PrivacySettingsRoute> {
        val vault = activeVaultType ?: return@composable
        PrivacySettingsScreen(
          activeVaultType = vault,
          preferences = preferences,
          onToggleScreenshotProtection = { vaultViewModel.setScreenshotProtectionEnabled(it) },
          onTogglePrivacyOverlay = { vaultViewModel.setPrivacyOverlayEnabled(it) },
          onToggleClearClipboard = { vaultViewModel.setClearClipboardOnPanic(it) },
          onSelectPanicShortcut = { vaultViewModel.setPanicShortcutMode(it) },
          onOpenHiddenVaultConfig = {
            vaultViewModel.clearMessages()
            navController.navigate(HiddenVaultRoute)
          },
          onLockNow = { vaultViewModel.lockNow() },
          onPanicLock = { vaultViewModel.triggerPanicLock() },
          onBack = { navController.popBackStack() },
        )
      }

      // 16. About BLACKVAULT
      composable<AboutRoute> {
        AboutScreen(
          activeVaultType = activeVaultType,
          panicShortcutMode = preferences.panicShortcutMode,
          onPanicLock =
            if (activeVaultType != null) {
              { vaultViewModel.triggerPanicLock() }
            } else {
              null
            },
          onBack = { navController.popBackStack() },
        )
      }

      // 17. Offline Verified Self-Update Center
      composable<SelfUpdateRoute> {
        val vault = activeVaultType ?: return@composable
        SelfUpdateScreen(
          activeVaultType = vault,
          panicShortcutMode = preferences.panicShortcutMode,
          onSetExternalPromptActive = { vaultViewModel.setExternalSystemPromptActive(it) },
          onPanicLock = { vaultViewModel.triggerPanicLock() },
          onBack = { navController.popBackStack() },
        )
      }
    }

    // Floating 5-Tab Bottom Navigation Bar across main workspace routes
    AnimatedVisibility(
      visible = activeBottomTab != null && !showPrivacyOverlay,
      enter =
        if (motion.reducedMotion) fadeIn()
        else fadeIn() + slideInVertically { it / 2 },
      exit =
        if (motion.reducedMotion) fadeOut()
        else fadeOut() + slideOutVertically { it / 2 },
      modifier = Modifier.align(Alignment.BottomCenter),
    ) {
      activeBottomTab?.let { tab ->
        PremiumBottomNavigation(
          selectedTab = tab,
          activeVaultType = activeVaultType,
          onSelectTab = { navigateTopTab(it) },
        )
      }
    }

    if (showPrivacyOverlay) {
      PrivacyShieldOverlay()
    }
  }
}
