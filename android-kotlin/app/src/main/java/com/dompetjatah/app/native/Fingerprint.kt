package com.dompetjatah.app.native

import android.app.Activity
import android.app.KeyguardManager
import android.content.Context
import android.content.pm.PackageManager
import android.hardware.biometrics.BiometricManager
import android.hardware.biometrics.BiometricPrompt
import android.os.Build
import android.os.CancellationSignal
import com.dompetjatah.app.t

/** The platform's own prompt, so Android 7 and 8 use the PIN only. */
object Fingerprint {

    fun available(context: Context): Boolean {
        if (Build.VERSION.SDK_INT < 28 || !context.packageManager.hasSystemFeature(PackageManager.FEATURE_FINGERPRINT)) return false
        if (Build.VERSION.SDK_INT < 29) return true
        val manager = context.getSystemService(BiometricManager::class.java) ?: return false
        @Suppress("DEPRECATION")
        val result = if (Build.VERSION.SDK_INT >= 30) manager.canAuthenticate(BiometricManager.Authenticators.BIOMETRIC_STRONG) else manager.canAuthenticate()
        return result == BiometricManager.BIOMETRIC_SUCCESS
    }

    /** Refusals and errors need no answer: the PIN pad is already on screen. */
    fun ask(activity: Activity, cancel: CancellationSignal, onSuccess: () -> Unit) {
        if (Build.VERSION.SDK_INT < 28) return
        val prompt = BiometricPrompt.Builder(activity)
            .setTitle(t("Buka Dompet DEN"))
            .setNegativeButton(t("Pakai PIN"), activity.mainExecutor) { _, _ -> }
        if (Build.VERSION.SDK_INT >= 30) prompt.setAllowedAuthenticators(BiometricManager.Authenticators.BIOMETRIC_STRONG)
        prompt.build().authenticate(
            cancel,
            activity.mainExecutor,
            object : BiometricPrompt.AuthenticationCallback() {
                override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult?) = onSuccess()
            },
        )
    }

    /** Lupa PIN leans on this, so it needs one. */
    fun phoneHasLock(context: Context): Boolean =
        context.getSystemService(KeyguardManager::class.java)?.isDeviceSecure == true
}
