// SPDX-License-Identifier: MPL-2.0
package org.pocketnutrition.ui.vault

import android.app.Activity
import android.app.KeyguardManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.hardware.biometrics.BiometricManager
import android.hardware.biometrics.BiometricPrompt
import android.os.Build
import android.os.CancellationSignal
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.RequiresApi
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import kotlin.coroutines.resume
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.suspendCancellableCoroutine
import org.pocketnutrition.ui.findActivity

/** What the device can check its owner with, named on the session card's lock switch. */
enum class DeviceLockKind { FINGERPRINT, FACE, BIOMETRICS, SCREEN_LOCK }

/** What asking the device owner gave: iOS `VaultSessionGuard.OwnerCheck`. */
enum class OwnerCheckResult { PASSED, FAILED, UNAVAILABLE }

/**
 * The device owner's check, iOS's `.deviceOwnerAuthentication`: biometrics with the screen lock (PIN,
 * pattern or password) as fallback, so a failed fingerprint never locks anyone out.
 *
 * The platform's own BiometricPrompt rather than `androidx.biometric`: that library needs a
 * FragmentActivity, and the platform prompt does the same job here with no new dependency. Android 11+
 * offers biometrics and the screen lock in one prompt; Android 10 through the deprecated
 * `setDeviceCredentialAllowed`; Android 8 and 9, which have no prompt taking the screen lock, use the
 * system's confirm-credential screen.
 */
class DeviceOwnerCheck internal constructor(
    private val context: Context,
    private val confirmCredential: suspend (Intent) -> Boolean,
) {
    private val keyguard: KeyguardManager? get() = context.getSystemService(KeyguardManager::class.java)

    /** Null when the device has no secure screen lock, so there is nothing to check the owner with. */
    val lockKind: DeviceLockKind?
        get() {
            if (keyguard?.isDeviceSecure != true) return null
            if (!hasEnrolledBiometrics()) return DeviceLockKind.SCREEN_LOCK
            val packages = context.packageManager
            val fingerprint = packages.hasSystemFeature(PackageManager.FEATURE_FINGERPRINT)
            val face = Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q && packages.hasSystemFeature(PackageManager.FEATURE_FACE)
            return when {
                fingerprint && !face -> DeviceLockKind.FINGERPRINT
                face && !fingerprint -> DeviceLockKind.FACE
                else -> DeviceLockKind.BIOMETRICS
            }
        }

    suspend fun authenticate(title: String, description: String?): OwnerCheckResult {
        val keyguard = keyguard
        if (keyguard?.isDeviceSecure != true) return OwnerCheckResult.UNAVAILABLE
        val passed = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            prompt(title, description)
        } else {
            val intent = confirmCredentialIntent(keyguard, title, description) ?: return OwnerCheckResult.UNAVAILABLE
            confirmCredential(intent)
        }
        return if (passed) OwnerCheckResult.PASSED else OwnerCheckResult.FAILED
    }

    private fun hasEnrolledBiometrics(): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return false
        val manager = context.getSystemService(BiometricManager::class.java) ?: return false
        return canAuthenticate(manager) == BiometricManager.BIOMETRIC_SUCCESS
    }

    @RequiresApi(Build.VERSION_CODES.Q)
    @Suppress("DEPRECATION") // The no-argument form is the only one on Android 10.
    private fun canAuthenticate(manager: BiometricManager): Int =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            manager.canAuthenticate(BiometricManager.Authenticators.BIOMETRIC_WEAK)
        } else {
            manager.canAuthenticate()
        }

    @RequiresApi(Build.VERSION_CODES.Q)
    @Suppress("DEPRECATION") // setDeviceCredentialAllowed is the Android 10 way; 11+ takes the authenticators.
    private suspend fun prompt(title: String, description: String?): Boolean {
        val builder = BiometricPrompt.Builder(context).setTitle(title)
        description?.let(builder::setDescription)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            builder.setAllowedAuthenticators(
                BiometricManager.Authenticators.BIOMETRIC_WEAK or BiometricManager.Authenticators.DEVICE_CREDENTIAL,
            )
        } else {
            builder.setDeviceCredentialAllowed(true)
        }
        val prompt = builder.build()
        return suspendCancellableCoroutine { continuation ->
            val cancel = CancellationSignal()
            continuation.invokeOnCancellation { cancel.cancel() }
            prompt.authenticate(
                cancel,
                context.mainExecutor,
                object : BiometricPrompt.AuthenticationCallback() {
                    override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult?) {
                        if (continuation.isActive) continuation.resume(true)
                    }

                    // A single failed attempt only lets the person retry; an error (cancelled, locked
                    // out, no hardware) ends the prompt.
                    override fun onAuthenticationError(errorCode: Int, errString: CharSequence?) {
                        if (continuation.isActive) continuation.resume(false)
                    }
                },
            )
        }
    }

    @Suppress("DEPRECATION") // The only screen-lock check on Android 8 and 9, still honoured on every release.
    private fun confirmCredentialIntent(keyguard: KeyguardManager, title: String, description: String?): Intent? =
        keyguard.createConfirmDeviceCredentialIntent(title, description)
}

/** A [DeviceOwnerCheck] bound to the current activity. */
@Composable
fun rememberDeviceOwnerCheck(): DeviceOwnerCheck {
    val context = LocalContext.current
    val pending = remember { arrayOfNulls<CompletableDeferred<Boolean>>(1) }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        pending[0]?.complete(result.resultCode == Activity.RESULT_OK)
        pending[0] = null
    }
    return remember(context, launcher) {
        DeviceOwnerCheck(context.findActivity() ?: context) { intent ->
            val done = CompletableDeferred<Boolean>()
            pending[0] = done
            launcher.launch(intent)
            done.await()
        }
    }
}
