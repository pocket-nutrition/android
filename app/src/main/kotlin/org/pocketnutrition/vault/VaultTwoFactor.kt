// SPDX-License-Identifier: MPL-2.0
package org.pocketnutrition.vault

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/** `GET /v1/account/two-factor`. */
@Serializable
data class VaultTwoFactorStatus(
    val enabled: Boolean,
    @SerialName("recovery_codes_left") val recoveryCodesLeft: Int,
)

/**
 * A TOTP secret waiting for its first code (`POST /v1/account/two-factor/setup`). The secret is shown so
 * it can be typed into an authenticator by hand; the URI opens one directly or becomes the QR code.
 */
@Serializable
data class VaultTwoFactorSetup(
    val secret: String,
    @SerialName("otpauth_uri") val otpauthUri: String,
) {
    /** The secret in groups of four, easier to copy by eye. */
    val groupedSecret: String get() = secret.chunked(4).joinToString(" ")

    override fun toString(): String = "VaultTwoFactorSetup(…)"
}

/** `POST /v1/account/two-factor/enable`: shown once. */
@Serializable
data class VaultRecoveryCodes(@SerialName("recovery_codes") val recoveryCodes: List<String>) {
    override fun toString(): String = "VaultRecoveryCodes(${recoveryCodes.size})"
}
