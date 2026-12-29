package com.example.security

import android.Manifest
import android.content.Context
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.os.Build
import android.os.Debug
import java.io.File
import java.security.MessageDigest

/**
 * Inspects device and runtime security signals honestly.
 * Never crashes or wipes user data on detection; treats signals as advisories.
 */
object SecurityEnvironmentInspector {

  data class EnvironmentReport(
    val rootIndicatorsDetected: Boolean,
    val rootReasons: List<String>,
    val debuggerAttached: Boolean,
    val isDebuggableBuild: Boolean,
    val isEmulator: Boolean,
    val signingCertSha256: String,
    val signingCertVerified: Boolean,
    val offlineManifestVerified: Boolean,
    val allowBackupDisabled: Boolean,
    val keystoreCapabilities: KeystoreManager.KeystoreCapabilities,
  )

  private val suPaths =
    listOf(
      "/system/bin/su",
      "/system/xbin/su",
      "/sbin/su",
      "/su/bin/su",
      "/data/local/su",
      "/data/local/bin/su",
      "/data/local/xbin/su",
      "/system/sd/xbin/su",
      "/system/bin/failsafe/su",
      "/vendor/bin/su",
      "/system/app/Superuser.apk",
      "/system/etc/init.d/99SuperSUDaemon",
      "/sbin/.magisk",
    )

  fun inspect(context: Context): EnvironmentReport {
    val rootReasons = detectRootIndicators()
    val debugger = Debug.isDebuggerConnected() || Debug.waitingForDebugger()
    val isDebuggable = (context.applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE) != 0
    val allowBackupDisabled = (context.applicationInfo.flags and ApplicationInfo.FLAG_ALLOW_BACKUP) == 0
    val isEmulator = detectEmulator()
    val certHash = getSigningCertSha256(context)
    val offlineVerified = verifyNoNetworkPermissions(context)
    val keystoreCaps = KeystoreManager.inspectCapabilities(context)

    return EnvironmentReport(
      rootIndicatorsDetected = rootReasons.isNotEmpty(),
      rootReasons = rootReasons,
      debuggerAttached = debugger,
      isDebuggableBuild = isDebuggable,
      isEmulator = isEmulator,
      signingCertSha256 = certHash ?: "Unavailable",
      signingCertVerified = certHash != null,
      offlineManifestVerified = offlineVerified,
      allowBackupDisabled = allowBackupDisabled,
      keystoreCapabilities = keystoreCaps,
    )
  }

  private fun detectRootIndicators(): List<String> {
    val reasons = mutableListOf<String>()
    val tags = Build.TAGS
    if (tags != null && tags.contains("test-keys")) {
      reasons.add("Build signed with test-keys")
    }
    for (path in suPaths) {
      try {
        if (File(path).exists()) {
          reasons.add("Privileged binary/artifact found: $path")
        }
      } catch (_: Exception) {
        // Ignore access errors
      }
    }
    return reasons
  }

  fun isEmulatorEnvironment(): Boolean {
    if (Build.FINGERPRINT.equals("robolectric", ignoreCase = true)) {
      return false
    }
    return (Build.BRAND.startsWith("generic") && Build.DEVICE.startsWith("generic")) ||
      Build.FINGERPRINT.startsWith("generic") ||
      Build.FINGERPRINT.startsWith("unknown") ||
      Build.FINGERPRINT.contains("emulator", ignoreCase = true) ||
      Build.FINGERPRINT.contains("sdk_gphone", ignoreCase = true) ||
      Build.FINGERPRINT.contains("vsoc", ignoreCase = true) ||
      Build.FINGERPRINT.contains("aosp_cf", ignoreCase = true) ||
      Build.HARDWARE.contains("goldfish", ignoreCase = true) ||
      Build.HARDWARE.contains("ranchu", ignoreCase = true) ||
      Build.HARDWARE.contains("cutf", ignoreCase = true) ||
      Build.HARDWARE.contains("virtio", ignoreCase = true) ||
      Build.HARDWARE.contains("qemu", ignoreCase = true) ||
      Build.BOARD.contains("cutf", ignoreCase = true) ||
      Build.BOARD.contains("goldfish", ignoreCase = true) ||
      Build.DEVICE.contains("vsoc", ignoreCase = true) ||
      Build.DEVICE.startsWith("emu", ignoreCase = true) ||
      Build.MODEL.contains("google_sdk", ignoreCase = true) ||
      Build.MODEL.contains("Emulator", ignoreCase = true) ||
      Build.MODEL.contains("Cuttlefish", ignoreCase = true) ||
      Build.MODEL.contains("Android SDK built for", ignoreCase = true) ||
      Build.MANUFACTURER.contains("Genymotion", ignoreCase = true) ||
      Build.PRODUCT.contains("sdk_gphone", ignoreCase = true) ||
      Build.PRODUCT.contains("cf_", ignoreCase = true) ||
      Build.PRODUCT.contains("emulator", ignoreCase = true) ||
      Build.PRODUCT.contains("simulator", ignoreCase = true) ||
      hasQemuDeviceNodes()
  }

  private fun hasQemuDeviceNodes(): Boolean {
    return try {
      File("/dev/qemu_pipe").exists() ||
        File("/dev/goldfish_pipe").exists() ||
        File("/dev/socket/qemud").exists()
    } catch (_: Exception) {
      false
    }
  }

  private fun detectEmulator(): Boolean = isEmulatorEnvironment()

  @Suppress("DEPRECATION")
  internal fun getSigningCertSha256(context: Context): String? {
    return try {
      val pm = context.packageManager
      val pkgName = context.packageName
      val signatures =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
          val info = pm.getPackageInfo(pkgName, PackageManager.GET_SIGNING_CERTIFICATES)
          val signingInfo = info.signingInfo ?: return null
          if (signingInfo.hasMultipleSigners()) {
            signingInfo.apkContentsSigners
          } else {
            signingInfo.signingCertificateHistory
          }
        } else {
          pm.getPackageInfo(pkgName, PackageManager.GET_SIGNATURES).signatures
        }

      val first = signatures?.firstOrNull() ?: return null
      val digest = MessageDigest.getInstance("SHA-256").digest(first.toByteArray())
      digest.joinToString(":") { "%02X".format(it) }
    } catch (_: Exception) {
      null
    }
  }

  private fun verifyNoNetworkPermissions(context: Context): Boolean {
    return try {
      val pkgInfo =
        context.packageManager.getPackageInfo(
          context.packageName,
          PackageManager.GET_PERMISSIONS,
        )
      val requested = pkgInfo.requestedPermissions?.toSet().orEmpty()
      !requested.contains(Manifest.permission.INTERNET) &&
        !requested.contains(Manifest.permission.ACCESS_NETWORK_STATE)
    } catch (_: Exception) {
      false
    }
  }
}
