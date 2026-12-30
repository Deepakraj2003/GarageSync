package com.garagesync.app.util

import android.content.Context
import android.os.Build
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricManager.Authenticators.BIOMETRIC_WEAK
import androidx.biometric.BiometricManager.Authenticators.DEVICE_CREDENTIAL
import androidx.biometric.BiometricPrompt
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity

private fun Context.canAuthenticate(authenticators: Int) =
    BiometricManager.from(this).canAuthenticate(authenticators) == BiometricManager.BIOMETRIC_SUCCESS

/** True if the device has a fingerprint, face or screen lock to unlock the vault with. */
fun Context.canUseVaultLock(): Boolean = canAuthenticate(BIOMETRIC_WEAK or DEVICE_CREDENTIAL)

fun Context.hasBiometrics(): Boolean = canAuthenticate(BIOMETRIC_WEAK)

fun FragmentActivity.showVaultUnlockPrompt(
    title: String,
    pinOnly: Boolean = false,
    onSuccess: () -> Unit,
    onFailure: (String) -> Unit,
) {
    val prompt = BiometricPrompt(
        this,
        ContextCompat.getMainExecutor(this),
        object : BiometricPrompt.AuthenticationCallback() {
            override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) = onSuccess()

            override fun onAuthenticationError(errorCode: Int, errString: CharSequence) {
                val cancelled = errorCode == BiometricPrompt.ERROR_USER_CANCELED || errorCode == BiometricPrompt.ERROR_CANCELED
                onFailure(if (cancelled) "" else errString.toString())
            }
        },
    )
    // Asking for the screen lock alone is only supported from Android 11.
    val authenticators =
        if (pinOnly && Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) DEVICE_CREDENTIAL else BIOMETRIC_WEAK or DEVICE_CREDENTIAL
    prompt.authenticate(
        BiometricPrompt.PromptInfo.Builder().setTitle(title).setAllowedAuthenticators(authenticators).build(),
    )
}
