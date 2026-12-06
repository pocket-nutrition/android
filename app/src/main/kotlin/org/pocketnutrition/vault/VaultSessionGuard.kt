// SPDX-License-Identifier: MPL-2.0
package org.pocketnutrition.vault

import android.content.SharedPreferences
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.edit

/** The few plain preferences the guard keeps; none of them is a secret. A seam for the unit tests. */
interface VaultSessionPrefs {
    fun getString(key: String): String?
    fun putString(key: String, value: String)
    fun getLong(key: String): Long?
    fun putLong(key: String, value: Long)
    fun getBoolean(key: String): Boolean
    fun putBoolean(key: String, value: Boolean)
    fun remove(key: String)
}

/** [VaultSessionPrefs] over the vault's own prefs file, which is excluded from backup. */
class SharedVaultSessionPrefs(private val prefs: SharedPreferences) : VaultSessionPrefs {
    override fun getString(key: String): String? = prefs.getString(key, null)
    override fun putString(key: String, value: String) = prefs.edit { putString(key, value) }
    override fun getLong(key: String): Long? = if (prefs.contains(key)) prefs.getLong(key, 0) else null
    override fun putLong(key: String, value: Long) = prefs.edit { putLong(key, value) }
    override fun getBoolean(key: String): Boolean = prefs.getBoolean(key, false)
    override fun putBoolean(key: String, value: Boolean) = prefs.edit { putBoolean(key, value) }
    override fun remove(key: String) = prefs.edit { remove(key) }
}

/**
 * Session expiry for the vault, a port of iOS `VaultSessionGuard`: after the chosen time in the
 * background, either lock the vault screen behind the device's biometrics or screen lock (opt-in, off by
 * default) or log this phone out.
 *
 * The lock is a screen lock only: the keys stay in the Keystore-encrypted session, so journal sync and
 * dictation results keep flowing while the vault screen is locked. Logging out is the real thing.
 *
 * One instance per process ([VaultSettings.sessionGuard]), so an activity recreated for a language change
 * is not taken for a restart. As on iOS (`VaultBackgroundTrips`), a time in the background is used once: a
 * return to the foreground without a new trip to the background (a recreated activity, the system unlock
 * prompt) never expires the session again.
 */
class VaultSessionGuard(private val prefs: VaultSessionPrefs) {

    private object Key {
        const val TIMEOUT = "vaultSessionTimeout"
        const val ACTION = "vaultTimeoutAction"
        const val BIOMETRIC = "vaultBiometricLock"
        const val BACKGROUNDED_AT = "vaultBackgroundedAt"
    }

    private var storedTimeout by mutableStateOf(VaultSessionTimeout.fromRaw(prefs.getString(Key.TIMEOUT)) ?: VaultSessionTimeout.NEVER)
    private var storedAction by mutableStateOf(VaultTimeoutAction.fromRaw(prefs.getString(Key.ACTION)) ?: VaultTimeoutAction.LOG_OUT)

    var timeout: VaultSessionTimeout
        get() = storedTimeout
        set(value) {
            storedTimeout = value
            prefs.putString(Key.TIMEOUT, value.rawValue)
        }

    var action: VaultTimeoutAction
        get() = storedAction
        set(value) {
            storedAction = value
            prefs.putString(Key.ACTION, value.rawValue)
        }

    var isBiometricLockEnabled: Boolean by mutableStateOf(prefs.getBoolean(Key.BIOMETRIC))
        private set

    var isLocked: Boolean by mutableStateOf(false)
        private set

    /** Bumped whenever a timeout logged the phone out. */
    var timeoutLogouts: Int by mutableIntStateOf(0)
        private set

    private var isColdLaunch = true
    /** A system unlock prompt is up: leaving the app for it is not a trip to the background. */
    private var isAuthenticating = false

    /** The actions this phone can offer: locking needs the biometric lock turned on. */
    val availableActions: List<VaultTimeoutAction>
        get() = if (isBiometricLockEnabled) listOf(VaultTimeoutAction.LOCK, VaultTimeoutAction.LOG_OUT) else listOf(VaultTimeoutAction.LOG_OUT)

    // ── App lifecycle ────────────────────────────────────────────────────────

    fun appDidEnterBackground(nowMs: Long) {
        if (isAuthenticating) return
        prefs.putLong(Key.BACKGROUNDED_AT, nowMs)
    }

    /**
     * Expires the session if it is due. [logOut] signs this phone out (server and local session) and
     * forgets the sync bookkeeping; it runs before any sync, so a timeout logout never races one.
     */
    suspend fun appDidBecomeActive(nowMs: Long, isLinked: Boolean, logOut: suspend () -> Unit) {
        val coldLaunch = isColdLaunch
        isColdLaunch = false
        val backgroundedAt = prefs.getLong(Key.BACKGROUNDED_AT)
        prefs.remove(Key.BACKGROUNDED_AT)
        if (!isLinked) return
        if (!isVaultSessionExpired(timeout, backgroundedAt, nowMs, coldLaunch)) return
        when (effectiveVaultTimeoutAction(timeout, action, isBiometricLockEnabled)) {
            VaultTimeoutAction.LOCK -> isLocked = true
            VaultTimeoutAction.LOG_OUT -> {
                logOut()
                isLocked = false
                timeoutLogouts += 1
            }
            null -> Unit
        }
    }

    // ── Biometric lock ───────────────────────────────────────────────────────

    /** Asks for the device owner ([authenticate]) and unlocks the vault screen on success. */
    suspend fun unlock(authenticate: suspend () -> Boolean) {
        if (authenticating(authenticate)) isLocked = false
    }

    /**
     * Turning the lock on needs one successful check, so nobody switches it on without being able to get
     * back in. Turning it off also drops a lock action, so it never becomes a surprise logout.
     */
    suspend fun setBiometricLock(enabled: Boolean, authenticate: suspend () -> Boolean) {
        if (enabled) {
            if (!authenticating(authenticate)) return
            setLockEnabled(true)
            action = VaultTimeoutAction.LOCK
        } else {
            setLockEnabled(false)
            isLocked = false
            if (action == VaultTimeoutAction.LOCK) {
                action = VaultTimeoutAction.LOG_OUT
                timeout = VaultSessionTimeout.NEVER
            }
        }
    }

    /** Wraps a system unlock prompt, for the passphrase change too, so leaving for it is not a trip away. */
    suspend fun <T> authenticating(prompt: suspend () -> T): T {
        isAuthenticating = true
        return try {
            prompt()
        } finally {
            isAuthenticating = false
        }
    }

    /** Forgets the lock along with the session (logout or erase on the vault screen). */
    fun signedOut() {
        isLocked = false
    }

    private fun setLockEnabled(enabled: Boolean) {
        isBiometricLockEnabled = enabled
        prefs.putBoolean(Key.BIOMETRIC, enabled)
    }
}
