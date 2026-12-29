package com.example.security

import android.content.Context
import android.util.AtomicFile
import java.io.File
import java.nio.charset.StandardCharsets
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

/**
 * Persistent authentication rate limiter and failure tracker.
 * Enforces exponential backoff delays across app restarts without destructive auto-wipe.
 */
class BruteForceProtector(
  context: Context,
  private val clock: () -> Long = { System.currentTimeMillis() },
) {
  @Serializable
  data class ThrottleState(
    val failedAttempts: Int = 0,
    val lockedUntilMs: Long = 0L,
    val lastFailureMs: Long = 0L,
  )

  data class LockoutStatus(
    val isLockedOut: Boolean,
    val remainingMillis: Long,
    val failedAttempts: Int,
  )

  private val json = Json { ignoreUnknownKeys = true }
  private val stateFile: File =
    File(File(context.filesDir, "vault_meta").apply { mkdirs() }, "auth_throttle.json")

  @Synchronized
  fun getStatus(): LockoutStatus {
    val state = readState()
    val now = clock()
    val remaining = (state.lockedUntilMs - now).coerceAtLeast(0L)
    return LockoutStatus(
      isLockedOut = remaining > 0L,
      remainingMillis = remaining,
      failedAttempts = state.failedAttempts,
    )
  }

  @Synchronized
  fun recordFailedAttempt(): LockoutStatus {
    val current = readState()
    val nextAttempts = current.failedAttempts + 1
    val delayMs = computeDelayMillis(nextAttempts)
    val now = clock()
    val lockedUntil = if (delayMs > 0L) now + delayMs else 0L
    val updated =
      ThrottleState(
        failedAttempts = nextAttempts,
        lockedUntilMs = lockedUntil,
        lastFailureMs = now,
      )
    writeState(updated)
    VaultLogger.w("Authentication attempt rejected; throttle count=$nextAttempts")
    return LockoutStatus(
      isLockedOut = delayMs > 0L,
      remainingMillis = delayMs,
      failedAttempts = nextAttempts,
    )
  }

  @Synchronized
  fun recordSuccess() {
    writeState(ThrottleState())
  }

  @Synchronized
  fun resetForWipe() {
    if (stateFile.exists()) {
      stateFile.delete()
    }
  }

  fun computeDelayMillis(attempts: Int): Long {
    return when {
      attempts <= 2 -> 0L
      attempts == 3 -> 5_000L
      attempts == 4 -> 15_000L
      attempts == 5 -> 30_000L
      attempts == 6 -> 60_000L
      attempts == 7 -> 300_000L
      else -> 900_000L
    }
  }

  private fun readState(): ThrottleState {
    if (!stateFile.exists()) return ThrottleState()
    return try {
      val atomic = AtomicFile(stateFile)
      val raw = String(atomic.readFully(), StandardCharsets.UTF_8)
      json.decodeFromString<ThrottleState>(raw)
    } catch (_: Exception) {
      ThrottleState()
    }
  }

  private fun writeState(state: ThrottleState) {
    val atomic = AtomicFile(stateFile)
    val stream = atomic.startWrite()
    try {
      stream.write(json.encodeToString(state).toByteArray(StandardCharsets.UTF_8))
      atomic.finishWrite(stream)
    } catch (e: Exception) {
      atomic.failWrite(stream)
      throw e
    }
  }
}
