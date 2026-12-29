package com.example.ui.navigation

import kotlinx.serialization.Serializable

@Serializable
object WelcomeRoute

@Serializable
object VaultSetupRoute

@Serializable
object MasterPasswordRoute

@Serializable
object BiometricAuthRoute

@Serializable
object MainDashboardRoute

@Serializable
data class NotesListRoute(
  val initialTab: String = "ALL",
  val initialFolder: String? = null,
)

@Serializable
object VaultWorkspaceRoute

@Serializable
object CreateNoteRoute

@Serializable
data class EditNoteRoute(val noteId: String)

@Serializable
data class IndividualNoteLockRoute(
  val noteId: String,
  val mode: String = "UNLOCK",
)

@Serializable
object HiddenVaultRoute

@Serializable
object SecureBackupRoute

@Serializable
object SecuritySettingsRoute

@Serializable
object SettingsRoute

@Serializable
object PrivacySettingsRoute

@Serializable
object AboutRoute

@Serializable
object SelfUpdateRoute
