// SPDX-License-Identifier: MPL-2.0
package org.pocketnutrition.model

import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Test

// The app left open on today and reopened the next day must show the new today.
// iOS asserts the same cases (`FollowingTodayTests`).
class FollowingTodayTest {

    private val dec17 = LocalDate.of(2026, 12, 17)
    private val dec18 = LocalDate.of(2026, 12, 18)

    @Test
    fun `a screen on today follows to the new today`() {
        assertEquals(dec18, followingToday(selected = dec17, previousToday = dec17, now = dec18))
    }

    @Test
    fun `a day picked by hand stays put`() {
        val picked = LocalDate.of(2026, 12, 12)
        assertEquals(picked, followingToday(selected = picked, previousToday = dec17, now = dec18))
    }

    @Test
    fun `nothing moves within the same day`() {
        val picked = LocalDate.of(2026, 12, 12)
        assertEquals(picked, followingToday(selected = picked, previousToday = dec17, now = dec17))
        assertEquals(dec17, followingToday(selected = dec17, previousToday = dec17, now = dec17))
    }
}
