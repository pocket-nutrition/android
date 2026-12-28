// SPDX-License-Identifier: MPL-2.0
package org.pocketnutrition.ui.vault

import org.pocketnutrition.core.strings.AppTexts
import org.pocketnutrition.vault.VaultAccountError
import org.pocketnutrition.vault.VaultSessionTimeout
import org.pocketnutrition.vault.VaultTimeoutAction

// Which text goes with which case of the app's own types. The words are the deck's: a function here only chooses
// between keys, so that a translator sees each case as its own entry.

fun AppTexts.vaultTimeoutOption(timeout: VaultSessionTimeout): String = when (timeout) {
    VaultSessionTimeout.IMMEDIATELY -> vaultTimeoutImmediately
    VaultSessionTimeout.ONE_MINUTE -> vaultTimeoutMinutes(1)
    VaultSessionTimeout.FIVE_MINUTES -> vaultTimeoutMinutes(5)
    VaultSessionTimeout.FIFTEEN_MINUTES -> vaultTimeoutMinutes(15)
    VaultSessionTimeout.THIRTY_MINUTES -> vaultTimeoutMinutes(30)
    VaultSessionTimeout.ONE_HOUR -> vaultTimeoutHours(1)
    VaultSessionTimeout.FOUR_HOURS -> vaultTimeoutHours(4)
    VaultSessionTimeout.ON_RESTART -> vaultTimeoutOnRestart
    VaultSessionTimeout.NEVER -> vaultTimeoutNever
}

fun AppTexts.vaultTimeoutAction(action: VaultTimeoutAction): String = when (action) {
    VaultTimeoutAction.LOCK -> vaultTimeoutLock
    VaultTimeoutAction.LOG_OUT -> vaultTimeoutLogOut
}

fun AppTexts.vaultLockToggle(kind: DeviceLockKind): String = vaultLockToggle(
    when (kind) {
        DeviceLockKind.FINGERPRINT -> vaultLockFingerprint
        DeviceLockKind.FACE -> vaultLockFace
        DeviceLockKind.BIOMETRICS -> vaultLockBiometrics
        DeviceLockKind.SCREEN_LOCK -> vaultLockScreenLock
    },
)

fun AppTexts.vaultKit(host: String, username: String, passphrase: String?, recoveryKey: String): String =
    if (passphrase == null) {
        vaultKitTextNoPassphrase(host = host, username = username, recoveryKey = recoveryKey)
    } else {
        vaultKitText(host = host, username = username, passphrase = passphrase, recoveryKey = recoveryKey)
    }

/** What changing the passphrase does, one line each. */
val AppTexts.vaultResetEffects: List<String>
    get() = listOf(vaultResetEffectNewKit, vaultResetEffectOtherDevices, vaultResetEffectOldKit, vaultResetEffectThisPhone)

fun AppTexts.vaultError(error: VaultAccountError): String = when (error) {
    VaultAccountError.InvalidServerUrl -> vaultErrInvalidServer
    VaultAccountError.NotAVault -> vaultErrNotAVault
    VaultAccountError.Offline -> vaultErrOffline
    VaultAccountError.InvalidUsername -> vaultErrInvalidUsername
    VaultAccountError.PassphraseTooShort -> vaultErrPassphraseShort
    VaultAccountError.PassphraseMismatch -> vaultErrPassphraseMismatch
    VaultAccountError.UsernameTaken -> vaultErrUsernameTaken
    VaultAccountError.RegistrationClosed -> vaultErrRegistrationClosed
    VaultAccountError.InvalidCredentials -> vaultErrInvalidCredentials
    // The wait is rounded up to a whole minute.
    is VaultAccountError.TooManyAttempts ->
        error.retryAfterSeconds?.let { vaultErrTooManyAttemptsRetry(maxOf(1, (it + 59) / 60)) } ?: vaultErrTooManyAttempts
    VaultAccountError.UnsafeKdf -> vaultErrUnsafeKdf
    VaultAccountError.KeyringUnreadable -> vaultErrKeyring
    VaultAccountError.InvalidTwoFactor -> vaultErrInvalidTwoFactor
    VaultAccountError.ServerError -> vaultErrServer
    VaultAccountError.Storage -> vaultErrKeychain
    VaultAccountError.Crypto -> vaultErrCrypto
    VaultAccountError.TwoFactorStateChanged -> vaultErrTwoFactorChanged
    VaultAccountError.DeviceRevoked -> vaultErrDeviceRevoked
}
