package com.example.security

import android.content.Context
import android.os.Build
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricManager.Authenticators.BIOMETRIC_STRONG
import androidx.biometric.BiometricManager.Authenticators.DEVICE_CREDENTIAL
import androidx.biometric.BiometricPrompt
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import javax.crypto.Cipher

/**
 * Genuine cryptographic BiometricPrompt helper.
 * Always binds authentication to a hardware-backed AndroidKeyStore Cipher via CryptoObject.
 */
object BiometricAuthHelper {

  data class BiometricAvailability(
    val isStrongBiometricAvailable: Boolean,
    val isDeviceCredentialSupported: Boolean,
    val statusMessage: String,
  )

  fun checkAvailability(context: Context): BiometricAvailability {
    val manager = BiometricManager.from(context)
    val strongStatus = manager.canAuthenticate(BIOMETRIC_STRONG)
    val strongAvailable = strongStatus == BiometricManager.BIOMETRIC_SUCCESS

    val deviceCredSupported =
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
        manager.canAuthenticate(BIOMETRIC_STRONG or DEVICE_CREDENTIAL) ==
          BiometricManager.BIOMETRIC_SUCCESS
      } else {
        false
      }

    val message =
      when (strongStatus) {
        BiometricManager.BIOMETRIC_SUCCESS ->
          "Strong biometric hardware enrolled and ready (Fingerprint / Face)."
        BiometricManager.BIOMETRIC_ERROR_NONE_ENROLLED ->
          "Biometric hardware detected, but no biometrics are enrolled in Android Settings."
        BiometricManager.BIOMETRIC_ERROR_NO_HARDWARE ->
          "No Class 3 (Strong) biometric hardware available on this device."
        BiometricManager.BIOMETRIC_ERROR_HW_UNAVAILABLE ->
          "Biometric hardware is temporarily unavailable."
        BiometricManager.BIOMETRIC_ERROR_SECURITY_UPDATE_REQUIRED ->
          "System security update required before biometric hardware can be used."
        else -> "Biometric authentication unavailable on this device."
      }

    return BiometricAvailability(
      isStrongBiometricAvailable = strongAvailable,
      isDeviceCredentialSupported = deviceCredSupported,
      statusMessage = message,
    )
  }

  fun authenticateWithCryptoObject(
    activity: FragmentActivity,
    title: String,
    subtitle: String,
    negativeButtonText: String,
    cipher: Cipher,
    allowDeviceCredential: Boolean,
    onSuccess: (Cipher) -> Unit,
    onError: (String, Boolean) -> Unit,
  ) {
    val executor = ContextCompat.getMainExecutor(activity)
    val callback =
      object : BiometricPrompt.AuthenticationCallback() {
        override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
          val authedCipher = result.cryptoObject?.cipher
          if (authedCipher != null) {
            onSuccess(authedCipher)
          } else {
            onError("Cryptographic biometric binding was not returned.", false)
          }
        }

        override fun onAuthenticationError(errorCode: Int, errString: CharSequence) {
          val isCancelled =
            errorCode == BiometricPrompt.ERROR_NEGATIVE_BUTTON ||
              errorCode == BiometricPrompt.ERROR_USER_CANCELED ||
              errorCode == BiometricPrompt.ERROR_CANCELED
          onError(errString.toString(), isCancelled)
        }

        override fun onAuthenticationFailed() {
          // BiometricPrompt handles retry UI internally; no sensitive logs
        }
      }

    val prompt = BiometricPrompt(activity, executor, callback)
    val promptInfoBuilder =
      BiometricPrompt.PromptInfo.Builder()
        .setTitle(title)
        .setSubtitle(subtitle)
        .setConfirmationRequired(true)

    if (allowDeviceCredential && Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
      promptInfoBuilder.setAllowedAuthenticators(BIOMETRIC_STRONG or DEVICE_CREDENTIAL)
    } else {
      promptInfoBuilder.setAllowedAuthenticators(BIOMETRIC_STRONG)
      promptInfoBuilder.setNegativeButtonText(negativeButtonText)
    }

    prompt.authenticate(promptInfoBuilder.build(), BiometricPrompt.CryptoObject(cipher))
  }
}
