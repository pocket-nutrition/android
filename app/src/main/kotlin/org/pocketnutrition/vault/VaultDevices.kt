// SPDX-License-Identifier: MPL-2.0
package org.pocketnutrition.vault

import java.time.Instant
import java.time.LocalDateTime
import java.time.OffsetDateTime
import java.time.ZoneOffset
import java.time.format.DateTimeParseException
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/** One device key of the account, as `GET /v1/keys` lists it (pocket-nutrition-vault `KeyOut`). Revoked keys are listed too. */
@Serializable
data class VaultDevice(
    val id: String,
    val role: String = "owner",
    val label: String,
    /** ISO 8601, as the server wrote it. */
    @SerialName("created_at") val createdAt: String,
    @SerialName("revoked_at") val revokedAt: String? = null,
) {
    val isActive: Boolean get() = revokedAt == null

    val createdInstant: Instant? get() = parseVaultTimestamp(createdAt)
}

/**
 * The server's timestamps: ISO 8601 with or without fractional seconds, with `Z` or `+00:00`, or with no
 * offset at all (a naive datetime, which the server stores in UTC). Null for anything else. iOS's
 * `parseVaultTimestamp`.
 */
fun parseVaultTimestamp(raw: String): Instant? =
    try {
        OffsetDateTime.parse(raw).toInstant()
    } catch (e: DateTimeParseException) {
        try {
            LocalDateTime.parse(raw).toInstant(ZoneOffset.UTC)
        } catch (e: DateTimeParseException) {
            null
        }
    }
