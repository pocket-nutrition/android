// SPDX-License-Identifier: MPL-2.0
package org.pocketnutrition.model

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

// Left mid-meal and reopened hours later, the app comes back on Aujourd'hui. iOS asserts the same cases
// (`LongAbsenceTests`).
class LongAbsenceTest {

    private val leftAt = 1_766_430_000_000L

    @Test
    fun `five hours away on today or journal returns to today`() {
        val now = leftAt + LONG_ABSENCE_MS
        assertTrue(returnsToToday(leftAt, now, AppTab.TODAY))
        assertTrue(returnsToToday(leftAt, now, AppTab.JOURNAL))
    }

    @Test
    fun `a shorter absence keeps the screen`() {
        assertFalse(returnsToToday(leftAt, leftAt + LONG_ABSENCE_MS - 1, AppTab.TODAY))
    }

    @Test
    fun `dishes and settings stay as left`() {
        val now = leftAt + 2 * LONG_ABSENCE_MS
        assertFalse(returnsToToday(leftAt, now, AppTab.DISHES))
        assertFalse(returnsToToday(leftAt, now, AppTab.SETTINGS))
    }

    @Test
    fun `never left never returns`() {
        assertFalse(returnsToToday(null, leftAt, AppTab.TODAY))
        assertFalse(returnsToToday(0L, leftAt, AppTab.TODAY))
    }
}
