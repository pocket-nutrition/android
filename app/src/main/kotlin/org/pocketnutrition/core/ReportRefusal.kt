// SPDX-License-Identifier: MPL-2.0
package org.pocketnutrition.core

import org.pocketnutrition.vault.VaultHttpOutcome

/**
 * Why a report (`POST /feedback`) was not taken, so the screen can say what to do about it. iOS
 * `ReportRefusal.swift` holds the same rules.
 */
sealed interface ReportRefusal {
    /** The phone is linked to no vault account. */
    data object AccountNeeded : ReportRefusal

    /** This device's key, or the token made from it, is no longer accepted. */
    data object SignedOut : ReportRefusal
    data object Blocked : ReportRefusal

    /** The account sent as many reports as allowed. Seconds to wait, when the server said. */
    data class Quota(val retryAfterSeconds: Int?) : ReportRefusal

    /** The nutrition server does not accept accounts of this vault server. */
    data object VaultNotTrusted : ReportRefusal

    /** The vault server cannot make the token a report needs: too old, or not set up for it. */
    data object VaultTooOld : ReportRefusal

    /** Anything else: worth trying again later. */
    data object Unavailable : ReportRefusal
}

/** A report that was not sent. The message is a fixed word: no key or token is ever put in one. */
class ReportRefusedException(val refusal: ReportRefusal) : Exception("report refused")

/** Reads the nutrition server's refusal. [errorCode] is the body's `error`. */
fun classifyReportRefusal(status: Int, errorCode: String?, retryAfter: String?): ReportRefusal = when {
    status == 401 -> ReportRefusal.SignedOut
    status == 403 && errorCode == "account_blocked" -> ReportRefusal.Blocked
    status == 403 && errorCode == "vault_not_trusted" -> ReportRefusal.VaultNotTrusted
    status == 429 -> ReportRefusal.Quota(retryAfter?.trim()?.toIntOrNull())
    else -> ReportRefusal.Unavailable
}

/** Reads the vault's refusal to make a token for a report. */
fun classifyTokenRefusal(outcome: VaultHttpOutcome): ReportRefusal = when (outcome) {
    VaultHttpOutcome.Unauthorized -> ReportRefusal.SignedOut
    is VaultHttpOutcome.TooManyAttempts -> ReportRefusal.Quota(outcome.retryAfterSeconds)
    // 404: a vault from before reports needed an account. 503: `contributor_tokens_disabled`.
    VaultHttpOutcome.Other(404), VaultHttpOutcome.Other(503) -> ReportRefusal.VaultTooOld
    else -> ReportRefusal.Unavailable
}

/**
 * How long to wait, in the unit a person reads: minutes under an hour, hours above. Rounded up, so trying
 * again at the time given works.
 */
sealed interface ReportWait {
    data class Minutes(val count: Int) : ReportWait
    data class Hours(val count: Int) : ReportWait

    companion object {
        fun of(seconds: Int): ReportWait {
            val minutes = maxOf(1, (seconds + 59) / 60)
            return if (minutes < 60) Minutes(minutes) else Hours((minutes + 59) / 60)
        }
    }
}
