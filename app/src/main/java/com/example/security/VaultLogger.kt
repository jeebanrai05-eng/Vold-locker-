package com.example.security

import android.util.Log
import com.example.BuildConfig

/**
 * Security-hardened logger.
 * - Complete no-op in release builds.
 * - Never accepts or logs passwords, keys, salts, IVs, ciphertexts, or note contents.
 */
object VaultLogger {
  private const val TAG = "BlackVaultSec"

  fun d(message: String) {
    if (BuildConfig.DEBUG) {
      Log.d(TAG, message)
    }
  }

  fun w(message: String) {
    if (BuildConfig.DEBUG) {
      Log.w(TAG, message)
    }
  }

  fun e(message: String, throwable: Throwable? = null) {
    if (BuildConfig.DEBUG) {
      if (throwable != null) {
        Log.e(TAG, message, throwable)
      } else {
        Log.e(TAG, message)
      }
    }
  }
}
