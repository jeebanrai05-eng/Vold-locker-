package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import com.example.BuildConfig
import com.example.domain.model.PanicShortcutMode
import com.example.domain.model.VaultType
import com.example.security.SelfUpdateManager
import com.example.ui.components.AnimatedBorderCard
import com.example.ui.components.BlackVaultTopBar
import com.example.ui.components.BorderIntensity
import com.example.ui.components.PremiumVaultCard
import com.example.ui.components.SecurityBadgeChip
import com.example.ui.components.StatusBanner
import com.example.ui.icons.VaultIcons
import com.example.ui.theme.VaultBackground
import com.example.ui.theme.VaultCyan
import com.example.ui.theme.VaultDanger
import com.example.ui.theme.VaultElectricBlue
import com.example.ui.theme.VaultGlassBorder
import com.example.ui.theme.VaultSuccess
import com.example.ui.theme.VaultTextMuted
import com.example.ui.theme.VaultTextPrimary
import com.example.ui.theme.VaultTextSecondary
import com.example.ui.theme.VaultViolet
import com.example.ui.theme.VaultWarning
import kotlinx.coroutines.launch

/**
 * Offline Verified Self-Update Center.
 *
 * Allows users to import a locally downloaded, signed BLACKVAULT `.apk` update package via SAF,
 * verifies package name, version progression, SHA-256 checksum, and signing certificate match,
 * and hands off directly to Android's system Package Installer without adding network permissions.
 */
@Composable
fun SelfUpdateScreen(
  activeVaultType: VaultType,
  panicShortcutMode: PanicShortcutMode,
  onSetExternalPromptActive: (Boolean) -> Unit,
  onPanicLock: () -> Unit,
  onBack: () -> Unit,
) {
  val context = LocalContext.current
  val clipboardManager = LocalClipboardManager.current
  val scope = rememberCoroutineScope()
  val accent = if (activeVaultType == VaultType.HIDDEN) VaultCyan else VaultViolet

  val installedCert = remember { SelfUpdateManager.getInstalledCertSha256(context) }
  var isInspecting by remember { mutableStateOf(false) }
  var inspection by remember { mutableStateOf<SelfUpdateManager.SelfUpdateInspection?>(null) }
  var loadedManifest by remember { mutableStateOf<SelfUpdateManager.VersionManifest?>(null) }
  var feedbackMessage by remember { mutableStateOf<Pair<String, Boolean>?>(null) }
  var pendingPermissionIntent by remember { mutableStateOf<android.content.Intent?>(null) }

  val manifestPickerLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
      onSetExternalPromptActive(false)
      if (uri != null) {
        scope.launch {
          val parsed = SelfUpdateManager.parseVersionManifestFromUri(context, uri)
          parsed
            .onSuccess { manifest ->
              loadedManifest = manifest
              feedbackMessage = "Loaded version.json (${manifest.tag}, Build ${manifest.versionCode})." to false
            }
            .onFailure { err ->
              feedbackMessage = (err.message ?: "Invalid version.json file.") to true
            }
        }
      }
    }

  val apkPickerLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
      onSetExternalPromptActive(false)
      if (uri != null) {
        scope.launch {
          isInspecting = true
          feedbackMessage = null
          pendingPermissionIntent = null
          val result = SelfUpdateManager.inspectApkFromUri(context, uri)
          inspection = result
          isInspecting = false
        }
      }
    }

  val unknownSourcesLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) {
      onSetExternalPromptActive(false)
      pendingPermissionIntent = null
      val currentInspection = inspection
      if (currentInspection?.stagedFilePath != null) {
        when (val launch = SelfUpdateManager.launchSystemInstaller(context, currentInspection.stagedFilePath)) {
          is SelfUpdateManager.InstallLaunchResult.Launched -> {
            feedbackMessage = "System installer opened for verified update." to false
          }
          is SelfUpdateManager.InstallLaunchResult.UnknownSourcesPermissionRequired -> {
            pendingPermissionIntent = launch.settingsIntent
            feedbackMessage =
              "Enable \"Install unknown apps\" for BLACKVAULT to continue." to true
          }
          is SelfUpdateManager.InstallLaunchResult.Error -> {
            feedbackMessage = launch.message to true
          }
        }
      }
    }

  Scaffold(
    containerColor = VaultBackground,
    topBar = {
      BlackVaultTopBar(
        title = "Self-Update",
        onBack = onBack,
        onPanicLock = onPanicLock,
        activeVaultType = activeVaultType,
        panicShortcutMode = panicShortcutMode,
      )
    },
  ) { innerPadding ->
    Box(
      modifier = Modifier.fillMaxSize().padding(innerPadding).navigationBarsPadding(),
      contentAlignment = Alignment.TopCenter,
    ) {
      Column(
        modifier =
          Modifier.widthIn(max = 680.dp)
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
      ) {
        // Installed App Version & Signing Identity Hero Card
        AnimatedBorderCard(
          intensity = BorderIntensity.HERO,
          cornerRadius = 24.dp,
          primaryBeamColor = accent,
          secondaryBeamColor = VaultElectricBlue,
          modifier = Modifier.fillMaxWidth().testTag("self_update_status_card"),
        ) {
          Column(modifier = Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Column(modifier = Modifier.weight(1f)) {
                Text(
                  text = "BLACKVAULT v${BuildConfig.VERSION_NAME}",
                  style = MaterialTheme.typography.headlineSmall,
                  color = VaultTextPrimary,
                )
                Text(
                  text = "Build ${BuildConfig.VERSION_CODE} • ${context.packageName}",
                  style = MaterialTheme.typography.bodySmall,
                  color = VaultTextSecondary,
                )
              }
              SecurityBadgeChip("OFFLINE VERIFIED", accentColor = VaultSuccess)
            }

            Text(
              text = "Installed Signing Certificate (SHA-256)",
              style = MaterialTheme.typography.labelSmall,
              color = VaultTextMuted,
            )
            Text(
              text = installedCert ?: "Unavailable",
              style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
              color = VaultCyan,
            )

            OutlinedButton(
              onClick = {
                val value = installedCert ?: return@OutlinedButton
                clipboardManager.setText(AnnotatedString(value))
                feedbackMessage = "Signing SHA-256 copied to clipboard." to false
              },
              enabled = installedCert != null,
              border = BorderStroke(1.dp, VaultGlassBorder),
              shape = RoundedCornerShape(14.dp),
              modifier = Modifier.fillMaxWidth().height(48.dp).testTag("copy_signing_sha_button"),
            ) {
              Icon(VaultIcons.Copy, contentDescription = null, tint = accent, modifier = Modifier.size(16.dp))
              Spacer(modifier = Modifier.width(8.dp))
              Text("Copy Signing Fingerprint", color = VaultTextPrimary)
            }
          }
        }

        // Select APK Action Card
        PremiumVaultCard(modifier = Modifier.fillMaxWidth()) {
          Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(
              text = "Verify & Install Local Update",
              style = MaterialTheme.typography.titleMedium,
              color = VaultTextPrimary,
            )
            Text(
              text =
                "Because BLACKVAULT stays 100% offline with zero internet permissions, updates are verified locally from a signed .apk file before handing off to Android's package installer.",
              style = MaterialTheme.typography.bodySmall,
              color = VaultTextSecondary,
            )
            Button(
              onClick = {
                onSetExternalPromptActive(true)
                apkPickerLauncher.launch(arrayOf("application/vnd.android.package-archive", "*/*"))
              },
              enabled = !isInspecting,
              colors = ButtonDefaults.buttonColors(containerColor = accent),
              shape = RoundedCornerShape(16.dp),
              modifier = Modifier.fillMaxWidth().height(54.dp).testTag("select_update_apk_button"),
            ) {
              if (isInspecting) {
                CircularProgressIndicator(
                  modifier = Modifier.size(20.dp),
                  color = VaultBackground,
                  strokeWidth = 2.dp,
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text("Verifying Signature & Hash...", color = VaultBackground)
              } else {
                Icon(VaultIcons.Download, contentDescription = null, tint = VaultBackground, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text("Select Signed APK Update", color = VaultBackground, style = MaterialTheme.typography.titleSmall)
              }
            }

            OutlinedButton(
              onClick = {
                onSetExternalPromptActive(true)
                manifestPickerLauncher.launch(arrayOf("application/json", "text/plain", "*/*"))
              },
              border = BorderStroke(1.dp, VaultGlassBorder),
              shape = RoundedCornerShape(14.dp),
              modifier = Modifier.fillMaxWidth().height(48.dp).testTag("select_version_json_button"),
            ) {
              Icon(VaultIcons.FileText, contentDescription = null, tint = VaultCyan, modifier = Modifier.size(16.dp))
              Spacer(modifier = Modifier.width(8.dp))
              Text(
                text =
                  if (loadedManifest != null) "Replace version.json (${loadedManifest?.tag})"
                  else "Import version.json (Optional Checksum)",
                color = VaultTextPrimary,
              )
            }
          }
        }

        loadedManifest?.let { manifest ->
          val isNewer = manifest.versionCode > BuildConfig.VERSION_CODE.toLong()
          PremiumVaultCard(
            borderColor = if (isNewer) VaultCyan.copy(alpha = 0.55f) else VaultGlassBorder,
            modifier = Modifier.fillMaxWidth().testTag("version_manifest_card"),
          ) {
            Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
              ) {
                Text(
                  text = "Release Manifest (${manifest.tag})",
                  style = MaterialTheme.typography.titleSmall,
                  color = VaultTextPrimary,
                )
                SecurityBadgeChip(
                  text = if (isNewer) "NEWER BUILD" else "CURRENT",
                  accentColor = if (isNewer) VaultCyan else VaultSuccess,
                )
              }
              Text(
                text = "v${manifest.versionName} • Build ${manifest.versionCode}" +
                  if (manifest.releaseDate.isNotBlank()) " • ${manifest.releaseDate}" else "",
                style = MaterialTheme.typography.bodySmall,
                color = VaultTextSecondary,
              )
              if (manifest.releaseNotes.isNotEmpty()) {
                manifest.releaseNotes.forEach { note ->
                  Text(
                    text = "• $note",
                    style = MaterialTheme.typography.bodySmall,
                    color = VaultTextSecondary,
                  )
                }
              }
            }
          }
        }

        feedbackMessage?.let { (msg, isError) ->
          StatusBanner(message = msg, isError = isError)
        }

        // Inspection Report
        inspection?.let { report ->
          val badgeColor =
            when (report.status) {
              SelfUpdateManager.UpdateStatus.UPDATE_AVAILABLE -> VaultSuccess
              SelfUpdateManager.UpdateStatus.SAME_VERSION_REINSTALL -> VaultCyan
              SelfUpdateManager.UpdateStatus.DOWNGRADE_BLOCKED -> VaultWarning
              SelfUpdateManager.UpdateStatus.SIGNATURE_MISMATCH,
              SelfUpdateManager.UpdateStatus.PACKAGE_MISMATCH,
              SelfUpdateManager.UpdateStatus.INVALID_APK -> VaultDanger
            }
          val badgeLabel =
            when (report.status) {
              SelfUpdateManager.UpdateStatus.UPDATE_AVAILABLE -> "UPDATE READY"
              SelfUpdateManager.UpdateStatus.SAME_VERSION_REINSTALL -> "SAME VERSION"
              SelfUpdateManager.UpdateStatus.DOWNGRADE_BLOCKED -> "DOWNGRADE BLOCKED"
              SelfUpdateManager.UpdateStatus.SIGNATURE_MISMATCH -> "SIGNATURE MISMATCH"
              SelfUpdateManager.UpdateStatus.PACKAGE_MISMATCH -> "WRONG PACKAGE"
              SelfUpdateManager.UpdateStatus.INVALID_APK -> "INVALID APK"
            }

          AnimatedBorderCard(
            intensity = BorderIntensity.SUBTLE,
            cornerRadius = 20.dp,
            primaryBeamColor = badgeColor,
            secondaryBeamColor = accent,
            modifier = Modifier.fillMaxWidth().testTag("self_update_report_card"),
          ) {
            Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
              ) {
                Text(
                  text = report.fileName,
                  style = MaterialTheme.typography.titleSmall,
                  color = VaultTextPrimary,
                  modifier = Modifier.weight(1f).padding(end = 8.dp),
                )
                SecurityBadgeChip(badgeLabel, accentColor = badgeColor)
              }

              Text(
                text = report.statusMessage,
                style = MaterialTheme.typography.bodySmall,
                color = if (report.canInstall) VaultTextPrimary else badgeColor,
              )

              Text(
                text =
                  "Version: v${report.installedVersionName} (Build ${report.installedVersionCode}) → v${report.archiveVersionName} (Build ${report.archiveVersionCode})",
                style = MaterialTheme.typography.bodySmall,
                color = VaultTextSecondary,
              )

              Text(
                text = "File Size: ${(report.fileSizeBytes / 1024L).coerceAtLeast(1L)} KB",
                style = MaterialTheme.typography.bodySmall,
                color = VaultTextSecondary,
              )

              Text(
                text = "APK SHA-256 Checksum:",
                style = MaterialTheme.typography.labelSmall,
                color = VaultTextMuted,
              )
              Text(
                text = report.fileSha256,
                style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
                color = VaultTextSecondary,
              )

              if (report.archiveCertSha256 != null) {
                Text(
                  text = "APK Signer SHA-256:",
                  style = MaterialTheme.typography.labelSmall,
                  color = VaultTextMuted,
                )
                Text(
                  text = report.archiveCertSha256,
                  style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
                  color = badgeColor,
                )
              }

              val manifestCheck =
                loadedManifest?.let {
                  SelfUpdateManager.verifyInspectionAgainstManifest(report, it)
                }
              val manifestPassed = manifestCheck !is SelfUpdateManager.ManifestCheckResult.Mismatch

              if (manifestCheck != null) {
                StatusBanner(
                  message =
                    when (manifestCheck) {
                      is SelfUpdateManager.ManifestCheckResult.Verified -> manifestCheck.message
                      is SelfUpdateManager.ManifestCheckResult.Mismatch -> manifestCheck.message
                    },
                  isError = !manifestPassed,
                )
              }

              if (report.canInstall && manifestPassed && report.stagedFilePath != null) {
                Button(
                  onClick = {
                    val launch =
                      SelfUpdateManager.launchSystemInstaller(context, report.stagedFilePath)
                    when (launch) {
                      is SelfUpdateManager.InstallLaunchResult.Launched -> {
                        pendingPermissionIntent = null
                        feedbackMessage = "System installer opened for verified APK." to false
                      }
                      is SelfUpdateManager.InstallLaunchResult.UnknownSourcesPermissionRequired -> {
                        pendingPermissionIntent = launch.settingsIntent
                        feedbackMessage =
                          "Grant \"Install unknown apps\" permission for BLACKVAULT to install updates." to true
                      }
                      is SelfUpdateManager.InstallLaunchResult.Error -> {
                        feedbackMessage = launch.message to true
                      }
                    }
                  },
                  colors = ButtonDefaults.buttonColors(containerColor = VaultSuccess),
                  shape = RoundedCornerShape(14.dp),
                  modifier = Modifier.fillMaxWidth().height(52.dp).testTag("install_verified_apk_button"),
                ) {
                  Icon(VaultIcons.ShieldCheck, contentDescription = null, tint = VaultBackground, modifier = Modifier.size(18.dp))
                  Spacer(modifier = Modifier.width(8.dp))
                  Text(
                    text =
                      if (report.status == SelfUpdateManager.UpdateStatus.UPDATE_AVAILABLE)
                        "Install Verified Update"
                      else "Reinstall Verified Build",
                    color = VaultBackground,
                    style = MaterialTheme.typography.titleSmall,
                  )
                }
              }

              pendingPermissionIntent?.let { settingsIntent ->
                OutlinedButton(
                  onClick = {
                    onSetExternalPromptActive(true)
                    unknownSourcesLauncher.launch(settingsIntent)
                  },
                  border = BorderStroke(1.dp, VaultWarning),
                  shape = RoundedCornerShape(14.dp),
                  modifier = Modifier.fillMaxWidth().height(48.dp),
                ) {
                  Text("Open Install Permission Settings", color = VaultWarning)
                }
              }

              OutlinedButton(
                onClick = {
                  SelfUpdateManager.clearStagedUpdate(context)
                  inspection = null
                  pendingPermissionIntent = null
                  feedbackMessage = "Staged update cache cleared." to false
                },
                border = BorderStroke(1.dp, VaultGlassBorder),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth().height(48.dp),
              ) {
                Icon(VaultIcons.Trash, contentDescription = null, tint = VaultTextSecondary, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text("Clear Cached Update File", color = VaultTextSecondary)
              }
            }
          }
        }

        // Phone-Friendly Upload Keystore Workflow Info
        PremiumVaultCard(modifier = Modifier.fillMaxWidth()) {
          Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
              Icon(VaultIcons.KeyRound, contentDescription = null, tint = VaultElectricBlue, modifier = Modifier.size(18.dp))
              Spacer(modifier = Modifier.width(8.dp))
              Text(
                text = "Signing Key Workflow Included",
                style = MaterialTheme.typography.titleSmall,
                color = VaultTextPrimary,
              )
            }
            Text(
              text =
                "GitHub Actions workflows included:\n" +
                  "• \"Generate Upload Keystore (Phone Friendly)\" (.github/workflows/generate-upload-keystore.yml)\n" +
                  "• \"Build & Release APK (v1.0.0)\" (.github/workflows/release-apk.yml) — builds the APK, computes SHA-256 checksums, updates version.json, and publishes the GitHub Release.\n" +
                  "Always sign future APK updates with the same upload keystore so Self-Update verifies the SHA-256 signature and preserves your encrypted vault.",
              style = MaterialTheme.typography.bodySmall,
              color = VaultTextSecondary,
            )
          }
        }
      }
    }
  }
}
