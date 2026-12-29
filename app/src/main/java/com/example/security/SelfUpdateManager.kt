package com.example.security

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.OpenableColumns
import android.provider.Settings
import androidx.core.content.FileProvider
import androidx.core.content.pm.PackageInfoCompat
import com.example.BuildConfig
import java.io.File
import java.io.FileInputStream
import java.nio.charset.StandardCharsets
import java.security.MessageDigest
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/**
 * Offline, cryptographically verified APK self-update engine.
 *
 * Performs zero network calls: users select a signed `.apk` update package via Android's
 * zero-permission Storage Access Framework picker. The package is staged strictly inside
 * `cacheDir/pending_update/`, inspected for package name, version progression, SHA-256 file hash,
 * and signing certificate SHA-256 match against the currently installed BLACKVAULT app before
 * handing off to Android's native system Package Installer via a scoped [FileProvider].
 */
object SelfUpdateManager {

  private const val MAX_APK_BYTES = 150L * 1024L * 1024L
  private const val STAGED_DIR_NAME = "pending_update"
  private const val STAGED_APK_NAME = "blackvault-update.apk"

  enum class UpdateStatus {
    UPDATE_AVAILABLE,
    SAME_VERSION_REINSTALL,
    DOWNGRADE_BLOCKED,
    SIGNATURE_MISMATCH,
    PACKAGE_MISMATCH,
    INVALID_APK,
  }

  data class SelfUpdateInspection(
    val fileName: String,
    val fileSizeBytes: Long,
    val fileSha256: String,
    val archivePackageName: String,
    val archiveVersionName: String,
    val archiveVersionCode: Long,
    val installedVersionName: String,
    val installedVersionCode: Long,
    val archiveCertSha256: String?,
    val installedCertSha256: String?,
    val status: UpdateStatus,
    val stagedFilePath: String?,
    val statusMessage: String,
  ) {
    val canInstall: Boolean
      get() =
        stagedFilePath != null &&
          (status == UpdateStatus.UPDATE_AVAILABLE || status == UpdateStatus.SAME_VERSION_REINSTALL)
  }

  @Serializable
  data class VersionManifest(
    val appName: String = "BLACKVAULT",
    val packageName: String = "com.example",
    val versionCode: Long = 1L,
    val versionName: String = "1.0.0",
    val tag: String = "v1.0.0",
    val releaseDate: String = "",
    val minSdk: Int = 24,
    val apkFileName: String = "",
    val apkSha256: String = "",
    val signingCertSha256: String = "",
    val releaseNotes: List<String> = emptyList(),
  )

  private val manifestJson = Json {
    ignoreUnknownKeys = true
    isLenient = true
  }

  sealed class ManifestCheckResult {
    data class Verified(val message: String) : ManifestCheckResult()

    data class Mismatch(val message: String) : ManifestCheckResult()
  }

  sealed class InstallLaunchResult {
    data object Launched : InstallLaunchResult()

    data class UnknownSourcesPermissionRequired(val settingsIntent: Intent) : InstallLaunchResult()

    data class Error(val message: String) : InstallLaunchResult()
  }

  suspend fun parseVersionManifestFromUri(context: Context, uri: Uri): Result<VersionManifest> =
    withContext(Dispatchers.IO) {
      runCatching {
        val rawBytes =
          context.contentResolver.openInputStream(uri)?.use { stream ->
            val data = stream.readBytes()
            if (data.size > 256 * 1024) {
              throw IllegalArgumentException("version.json exceeds maximum allowed size (256 KB).")
            }
            data
          } ?: throw IllegalStateException("Unable to open version.json file.")
        val rawText = String(rawBytes, StandardCharsets.UTF_8)
        manifestJson.decodeFromString<VersionManifest>(rawText)
      }
    }

  fun verifyInspectionAgainstManifest(
    inspection: SelfUpdateInspection,
    manifest: VersionManifest,
  ): ManifestCheckResult {
    if (manifest.packageName.isNotBlank() && manifest.packageName != inspection.archivePackageName) {
      return ManifestCheckResult.Mismatch(
        "Manifest package (${manifest.packageName}) does not match APK (${inspection.archivePackageName})."
      )
    }
    if (manifest.versionCode > 0L && manifest.versionCode != inspection.archiveVersionCode) {
      return ManifestCheckResult.Mismatch(
        "Manifest build (${manifest.versionCode}) does not match APK build (${inspection.archiveVersionCode})."
      )
    }
    if (manifest.apkSha256.isNotBlank() && !manifest.apkSha256.equals(inspection.fileSha256, ignoreCase = true)) {
      return ManifestCheckResult.Mismatch(
        "APK SHA-256 checksum does not match version.json! Do not install this file."
      )
    }
    if (
      manifest.signingCertSha256.isNotBlank() &&
        inspection.archiveCertSha256 != null &&
        !manifest.signingCertSha256.equals(inspection.archiveCertSha256, ignoreCase = true)
    ) {
      return ManifestCheckResult.Mismatch(
        "APK signing certificate does not match version.json!"
      )
    }
    return ManifestCheckResult.Verified(
      "Matches version.json (${manifest.tag}, Build ${manifest.versionCode})."
    )
  }

  fun getInstalledCertSha256(context: Context): String? {
    return SecurityEnvironmentInspector.getSigningCertSha256(context)
  }

  suspend fun inspectApkFromUri(context: Context, uri: Uri): SelfUpdateInspection =
    withContext(Dispatchers.IO) {
      val fileName = queryDisplayName(context, uri) ?: "selected-update.apk"
      val installedCode = BuildConfig.VERSION_CODE.toLong()
      val installedName = BuildConfig.VERSION_NAME
      val installedCert = getInstalledCertSha256(context)

      val stagedDir = File(context.cacheDir, STAGED_DIR_NAME).apply { mkdirs() }
      val stagedFile = File(stagedDir, STAGED_APK_NAME)
      if (stagedFile.exists()) stagedFile.delete()

      val copiedBytes =
        try {
          val input = context.contentResolver.openInputStream(uri)
            ?: return@withContext invalidResult(
              fileName,
              installedName,
              installedCode,
              installedCert,
              "Unable to open the selected file.",
            )
          input.use { src ->
            stagedFile.outputStream().use { dst ->
              val buffer = ByteArray(8192)
              var total = 0L
              while (true) {
                val read = src.read(buffer)
                if (read <= 0) break
                total += read
                if (total > MAX_APK_BYTES) {
                  throw IllegalStateException("APK exceeds maximum supported size (150 MB).")
                }
                dst.write(buffer, 0, read)
              }
              total
            }
          }
        } catch (e: Exception) {
          stagedFile.delete()
          return@withContext invalidResult(
            fileName,
            installedName,
            installedCode,
            installedCert,
            e.message ?: "Failed reading selected APK file.",
          )
        }

      val fileSha256 = computeFileSha256(stagedFile)
      val pm = context.packageManager

      @Suppress("DEPRECATION")
      val flags =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
          PackageManager.GET_SIGNING_CERTIFICATES
        } else {
          PackageManager.GET_SIGNATURES
        }

      @Suppress("DEPRECATION")
      val archiveInfo =
        try {
          if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            pm.getPackageArchiveInfo(
              stagedFile.absolutePath,
              PackageManager.PackageInfoFlags.of(flags.toLong()),
            )
          } else {
            pm.getPackageArchiveInfo(stagedFile.absolutePath, flags)
          }
        } catch (_: Exception) {
          null
        }

      if (archiveInfo == null) {
        stagedFile.delete()
        return@withContext invalidResult(
          fileName = fileName,
          installedName = installedName,
          installedCode = installedCode,
          installedCert = installedCert,
          message = "Selected file is not a valid Android APK package.",
          fileSizeBytes = copiedBytes,
          fileSha256 = fileSha256,
        )
      }

      val archivePkg = archiveInfo.packageName ?: ""
      val archiveVerName = archiveInfo.versionName ?: "Unknown"
      val archiveVerCode = PackageInfoCompat.getLongVersionCode(archiveInfo)
      val archiveCert = extractSigningCertSha256(archiveInfo)

      val (status, message) =
        when {
          archivePkg != context.packageName -> {
            UpdateStatus.PACKAGE_MISMATCH to
              "Package mismatch ($archivePkg). Expected ${context.packageName}."
          }
          installedCert != null && archiveCert != null && archiveCert != installedCert -> {
            UpdateStatus.SIGNATURE_MISMATCH to
              "Signing certificate does not match the installed app. Update blocked to prevent tampering."
          }
          installedCert != null && archiveCert == null -> {
            UpdateStatus.SIGNATURE_MISMATCH to
              "Could not verify the APK signing certificate. Update blocked."
          }
          archiveVerCode < installedCode -> {
            UpdateStatus.DOWNGRADE_BLOCKED to
              "Selected APK (Build $archiveVerCode) is older than installed Build $installedCode."
          }
          archiveVerCode == installedCode -> {
            UpdateStatus.SAME_VERSION_REINSTALL to
              "Signature verified. Selected APK matches the currently installed build (v$archiveVerName)."
          }
          else -> {
            UpdateStatus.UPDATE_AVAILABLE to
              "Signature verified! Ready to update from v$installedName to v$archiveVerName (Build $archiveVerCode)."
          }
        }

      val keepFile =
        status == UpdateStatus.UPDATE_AVAILABLE || status == UpdateStatus.SAME_VERSION_REINSTALL
      if (!keepFile) {
        stagedFile.delete()
      }

      SelfUpdateInspection(
        fileName = fileName,
        fileSizeBytes = copiedBytes,
        fileSha256 = fileSha256,
        archivePackageName = archivePkg,
        archiveVersionName = archiveVerName,
        archiveVersionCode = archiveVerCode,
        installedVersionName = installedName,
        installedVersionCode = installedCode,
        archiveCertSha256 = archiveCert,
        installedCertSha256 = installedCert,
        status = status,
        stagedFilePath = if (keepFile) stagedFile.absolutePath else null,
        statusMessage = message,
      )
    }

  fun launchSystemInstaller(context: Context, stagedFilePath: String): InstallLaunchResult {
    val apkFile = File(stagedFilePath)
    if (!apkFile.exists()) {
      return InstallLaunchResult.Error("Staged update APK no longer exists. Select it again.")
    }

    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && !context.packageManager.canRequestPackageInstalls()) {
      val settingsIntent =
        Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES).apply {
          data = Uri.parse("package:${context.packageName}")
          addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
      return InstallLaunchResult.UnknownSourcesPermissionRequired(settingsIntent)
    }

    return try {
      val authority = "${context.packageName}.updateprovider"
      val contentUri = FileProvider.getUriForFile(context, authority, apkFile)
      val installIntent =
        Intent(Intent.ACTION_VIEW).apply {
          setDataAndType(contentUri, "application/vnd.android.package-archive")
          addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
          addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
      context.startActivity(installIntent)
      InstallLaunchResult.Launched
    } catch (e: Exception) {
      InstallLaunchResult.Error(e.message ?: "Unable to launch system package installer.")
    }
  }

  fun clearStagedUpdate(context: Context): Boolean {
    return try {
      val dir = File(context.cacheDir, STAGED_DIR_NAME)
      if (!dir.exists()) return true
      dir.deleteRecursively()
    } catch (_: Exception) {
      false
    }
  }

  private fun invalidResult(
    fileName: String,
    installedName: String,
    installedCode: Long,
    installedCert: String?,
    message: String,
    fileSizeBytes: Long = 0L,
    fileSha256: String = "Unavailable",
  ): SelfUpdateInspection {
    return SelfUpdateInspection(
      fileName = fileName,
      fileSizeBytes = fileSizeBytes,
      fileSha256 = fileSha256,
      archivePackageName = "Unknown",
      archiveVersionName = "Unknown",
      archiveVersionCode = 0L,
      installedVersionName = installedName,
      installedVersionCode = installedCode,
      archiveCertSha256 = null,
      installedCertSha256 = installedCert,
      status = UpdateStatus.INVALID_APK,
      stagedFilePath = null,
      statusMessage = message,
    )
  }

  @Suppress("DEPRECATION")
  private fun extractSigningCertSha256(info: android.content.pm.PackageInfo): String? {
    return try {
      val signatures =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
          val signingInfo = info.signingInfo ?: return null
          if (signingInfo.hasMultipleSigners()) {
            signingInfo.apkContentsSigners
          } else {
            signingInfo.signingCertificateHistory
          }
        } else {
          info.signatures
        }
      val first = signatures?.firstOrNull() ?: return null
      val digest = MessageDigest.getInstance("SHA-256").digest(first.toByteArray())
      digest.joinToString(":") { "%02X".format(it) }
    } catch (_: Exception) {
      null
    }
  }

  private fun computeFileSha256(file: File): String {
    val md = MessageDigest.getInstance("SHA-256")
    FileInputStream(file).use { input ->
      val buffer = ByteArray(8192)
      while (true) {
        val read = input.read(buffer)
        if (read <= 0) break
        md.update(buffer, 0, read)
      }
    }
    return md.digest().joinToString("") { "%02x".format(it) }
  }

  private fun queryDisplayName(context: Context, uri: Uri): String? {
    return try {
      context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
        ?.use { cursor ->
          if (cursor.moveToFirst()) cursor.getString(0) else null
        }
    } catch (_: Exception) {
      null
    }
  }
}
