// SPDX-License-Identifier: MPL-2.0
package org.pocketnutrition.model

import org.junit.Assert.assertEquals
import org.junit.Test
import org.pocketnutrition.api.ApiException
import org.pocketnutrition.model.PendingOutcome.Retry
import org.pocketnutrition.model.PendingOutcome.Unavailable
import org.pocketnutrition.model.PendingReason.OFFLINE
import org.pocketnutrition.model.PendingReason.UNREACHABLE

/** What a failed request means for a pending record (website#212). The same table as iOS `PendingOutcomeTests`. */
class PendingOutcomeTest {

    @Test
    fun `each failure is retried for its reason, or written unavailable`() {
        val cases = listOf(
            ApiException.Offline to Retry(OFFLINE),
            ApiException.TimedOut to Retry(UNREACHABLE),
            ApiException.Unreachable to Retry(UNREACHABLE),
            ApiException.BadStatus(500) to Retry(UNREACHABLE),
            ApiException.BadStatus(502) to Retry(UNREACHABLE),
            ApiException.BadStatus(503) to Retry(UNREACHABLE),
            ApiException.BadStatus(504) to Retry(UNREACHABLE),
            ApiException.BadStatus(408) to Retry(UNREACHABLE),
            ApiException.BadStatus(429) to Retry(UNREACHABLE),
            ApiException.BadStatus(400) to Unavailable,
            ApiException.BadStatus(404) to Unavailable,
            ApiException.BadStatus(422) to Unavailable,
            ApiException.Malformed to Retry(UNREACHABLE),
        )
        cases.forEach { (failure, expected) -> assertEquals(failure.message, expected, pendingOutcome(failure)) }
    }
}
