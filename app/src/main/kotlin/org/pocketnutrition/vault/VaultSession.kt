// SPDX-License-Identifier: MPL-2.0
package org.pocketnutrition.vault

// Session expiry rules, a port of the "Session timeout" part of iOS `VaultSecurity.swift`. No Android
// types here, so the rules are unit-tested on the JVM; [VaultSessionGuard] applies them.

/** How long the app may stay in the background before the vault session expires. */
enum class VaultSessionTimeout(
    /** The stored value, the same names iOS stores. */
    val rawValue: String,
    /** Null for the two choices that are not a duration. */
    val seconds: Long?,
) {
    IMMEDIATELY("immediately", 0),
    ONE_MINUTE("oneMinute", 60),
    FIVE_MINUTES("fiveMinutes", 5 * 60),
    FIFTEEN_MINUTES("fifteenMinutes", 15 * 60),
    THIRTY_MINUTES("thirtyMinutes", 30 * 60),
    ONE_HOUR("oneHour", 60 * 60),
    FOUR_HOURS("fourHours", 4 * 60 * 60),
    ON_RESTART("onRestart", null),
    NEVER("never", null),
    ;

    companion object {
        fun fromRaw(raw: String?): VaultSessionTimeout? = entries.firstOrNull { it.rawValue == raw }
    }
}

/**
 * What happens when the session expires. [LOCK] only exists with the biometric lock turned on: without it
 * there is nothing to unlock with but the passphrase, and logging in again is exactly that.
 */
enum class VaultTimeoutAction(val rawValue: String) {
    LOCK("lock"),
    LOG_OUT("logOut"),
    ;

    companion object {
        fun fromRaw(raw: String?): VaultTimeoutAction? = entries.firstOrNull { it.rawValue == raw }
    }
}

/**
 * Whether the session expired while the app was away.
 *
 * - [backgroundedAtMs]: when the app last left the foreground, null if never recorded.
 * - [isColdLaunch]: the process was started (not just brought back). A restart always expires an
 *   [VaultSessionTimeout.ON_RESTART] session; for timed ones, a launch with no recorded time expires too,
 *   since nothing says how long the app was gone.
 */
fun isVaultSessionExpired(timeout: VaultSessionTimeout, backgroundedAtMs: Long?, nowMs: Long, isColdLaunch: Boolean): Boolean =
    when (timeout) {
        VaultSessionTimeout.NEVER -> false
        VaultSessionTimeout.ON_RESTART -> isColdLaunch
        else -> if (backgroundedAtMs == null) isColdLaunch else nowMs - backgroundedAtMs >= (timeout.seconds ?: 0) * 1000
    }

/**
 * The action that actually applies: a lock without the biometric lock does nothing (the screen never
 * offers it, but a setting saved before the lock was turned off must not turn into a surprise logout).
 */
fun effectiveVaultTimeoutAction(timeout: VaultSessionTimeout, action: VaultTimeoutAction, isBiometricLockEnabled: Boolean): VaultTimeoutAction? =
    when {
        timeout == VaultSessionTimeout.NEVER -> null
        action == VaultTimeoutAction.LOCK && !isBiometricLockEnabled -> null
        else -> action
    }
