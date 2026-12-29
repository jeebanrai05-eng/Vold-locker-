package com.example

import android.app.Application
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.ProcessLifecycleOwner
import com.example.data.repository.BackupRepository
import com.example.data.repository.NotesRepository
import com.example.data.repository.VaultSessionManager
import com.example.security.VaultLogger

/**
 * Application entry point holding offline-only security container and lifecycle lock observers.
 * Zero Firebase, analytics, or network initialization.
 */
class BlackVaultApplication : Application() {

  lateinit var sessionManager: VaultSessionManager
    private set

  lateinit var notesRepository: NotesRepository
    private set

  lateinit var backupRepository: BackupRepository
    private set

  @Volatile var isExternalSystemPromptActive: Boolean = false

  private val screenOffReceiver =
    object : BroadcastReceiver() {
      override fun onReceive(context: Context?, intent: Intent?) {
        if (intent?.action == Intent.ACTION_SCREEN_OFF) {
          VaultLogger.d("Screen off detected -> locking vault")
          sessionManager.lockVault()
        }
      }
    }

  override fun onCreate() {
    super.onCreate()
    sessionManager = VaultSessionManager(this)
    notesRepository = NotesRepository(this, sessionManager)
    backupRepository = BackupRepository(this, sessionManager, notesRepository)

    registerReceiver(screenOffReceiver, IntentFilter(Intent.ACTION_SCREEN_OFF))

    ProcessLifecycleOwner.get().lifecycle.addObserver(
      object : DefaultLifecycleObserver {
        override fun onStop(owner: LifecycleOwner) {
          if (!isExternalSystemPromptActive && sessionManager.isUnlocked()) {
            VaultLogger.d("App moved to background -> locking vault")
            sessionManager.lockVault()
          }
        }
      }
    )
  }
}
