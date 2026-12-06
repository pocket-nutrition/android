// SPDX-License-Identifier: MPL-2.0
package org.pocketnutrition.model

import org.pocketnutrition.api.ApiException

/** Why a food saved without its figures still waits for them (website#212): the line under its slot says which. */
enum class PendingReason {
    /** The phone has no connection: "Hors ligne · nouvel essai dans 24 s". */
    OFFLINE,

    /** The phone is online, the API is not answering: "Serveur injoignable · nouvel essai dans 24 s". */
    UNREACHABLE,
}

/** What a failed `POST /nutrition` for a pending record means for that record. */
sealed interface PendingOutcome {
    /** Worth asking again: the record stays pending, and the next attempt comes 30 s later. */
    data class Retry(val reason: PendingReason) : PendingOutcome

    /**
     * The server answered that the request itself is wrong (a 4xx other than 408 and 429): a data problem that
     * asking again cannot fix. The record is written with every requested food unavailable (no figures, the
     * journal's "unavailable" row), its `pending` mark cleared, and nothing more is asked for it.
     */
    data object Unavailable : PendingOutcome
}

/**
 * What [failure] means for a pending record. No connection is [PendingReason.OFFLINE]; a server that refused,
 * timed out, answered 5xx, 408 or 429, or sent a body that is not ours (a captive portal or a proxy page answers
 * 200 with its own page) is [PendingReason.UNREACHABLE]; any other status is [PendingOutcome.Unavailable]. A
 * failure that is not an [ApiException] counts as unreachable at the call site. As iOS Core `pendingOutcome`,
 * with the same test cases.
 */
fun pendingOutcome(failure: ApiException): PendingOutcome = when (failure) {
    ApiException.Offline -> PendingOutcome.Retry(PendingReason.OFFLINE)
    ApiException.TimedOut, ApiException.Unreachable, ApiException.Malformed -> PendingOutcome.Retry(PendingReason.UNREACHABLE)
    is ApiException.BadStatus ->
        if (failure.code in 500..599 || failure.code in RETRIED_STATUSES) {
            PendingOutcome.Retry(PendingReason.UNREACHABLE)
        } else {
            PendingOutcome.Unavailable
        }
}

/** 408 Request Timeout and 429 Too Many Requests: the server is there but did not take the request now. */
private val RETRIED_STATUSES = setOf(408, 429)
