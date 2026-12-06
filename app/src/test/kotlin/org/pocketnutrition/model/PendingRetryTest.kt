// SPDX-License-Identifier: MPL-2.0
package org.pocketnutrition.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.pocketnutrition.model.PendingReason.OFFLINE
import org.pocketnutrition.model.PendingReason.UNREACHABLE
import org.pocketnutrition.model.PendingRetry.Phase.Attempting
import org.pocketnutrition.model.PendingRetry.Phase.Idle
import org.pocketnutrition.model.PendingRetry.Phase.Waiting

/** When pending foods are asked again (website#212). The same cases as iOS `PendingRetryTests`; times in ms. */
class PendingRetryTest {

    private val retry = PendingRetry()

    private fun s(seconds: Double): Long = (seconds * 1_000).toLong()
    private fun s(seconds: Int): Long = seconds * 1_000L

    @Test
    fun `starts idle`() {
        assertEquals(Idle, retry.phase)
        assertNull(retry.secondsLeft(0))
        assertFalse(retry.isDue(0))
    }

    @Test
    fun `a failure outside an attempt schedules the next attempt 30 s later`() {
        retry.failed(OFFLINE, s(100))
        assertEquals(Waiting(OFFLINE, s(130)), retry.phase)
        assertEquals(30, retry.secondsLeft(s(100)))
        assertEquals(24, retry.secondsLeft(s(106)))
        assertEquals(1, retry.secondsLeft(s(129.2)))
        assertEquals(0, retry.secondsLeft(s(130)))
        assertFalse(retry.isDue(s(129.9)))
        assertTrue(retry.isDue(s(130)))
    }

    @Test
    fun `attempts never overlap`() {
        assertTrue(retry.begin())
        assertFalse(retry.begin())
    }

    @Test
    fun `a successful attempt goes back to idle`() {
        retry.failed(OFFLINE, 0)
        retry.begin()
        retry.end(s(31))
        assertEquals(Idle, retry.phase)
    }

    @Test
    fun `a failed attempt waits 30 s from its end`() {
        retry.begin()
        retry.failed(UNREACHABLE, s(5))
        retry.end(s(12))
        assertEquals(Waiting(UNREACHABLE, s(42)), retry.phase)
    }

    @Test
    fun `offline wins within an attempt, in both orders`() {
        retry.begin()
        retry.failed(UNREACHABLE, s(1))
        retry.failed(OFFLINE, s(2))
        retry.end(s(3))
        assertEquals(Waiting(OFFLINE, s(33)), retry.phase)

        val other = PendingRetry()
        other.begin()
        other.failed(OFFLINE, s(1))
        other.failed(UNREACHABLE, s(2))
        other.end(s(3))
        assertEquals(Waiting(OFFLINE, s(33)), other.phase)
    }

    @Test
    fun `a failure while waiting keeps the countdown and takes the newer reason`() {
        retry.failed(OFFLINE, 0)
        retry.failed(UNREACHABLE, s(10))
        assertEquals(Waiting(UNREACHABLE, s(30)), retry.phase)
    }

    @Test
    fun `Reessayer restarts the countdown`() {
        retry.failed(OFFLINE, 0)
        assertTrue(retry.begin())
        assertEquals(Attempting, retry.phase)
        assertNull(retry.secondsLeft(s(10)))
        retry.failed(OFFLINE, s(11))
        retry.end(s(11))
        assertEquals(Waiting(OFFLINE, s(41)), retry.phase)
    }

    @Test
    fun `nothing pending stops the countdown, not an attempt in flight`() {
        retry.failed(OFFLINE, 0)
        retry.cleared()
        assertEquals(Idle, retry.phase)

        retry.begin()
        retry.cleared()
        assertEquals(Attempting, retry.phase)
    }

    @Test
    fun `end without an attempt changes nothing`() {
        retry.failed(OFFLINE, 0)
        retry.end(s(5))
        assertEquals(Waiting(OFFLINE, s(30)), retry.phase)
    }

    @Test
    fun `secondsLeft stays within 0 to 30 when the clock jumps`() {
        retry.failed(OFFLINE, s(100))
        assertEquals(30, retry.secondsLeft(s(90)))
        assertEquals(0, retry.secondsLeft(s(200)))
    }
}
