// SPDX-License-Identifier: MPL-2.0
package org.pocketnutrition.ui

import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.Duration
import java.time.Instant

/** The splash hold: the rest of the icon animation, never negative, never longer than the animation. */
class LaunchSplashTest {

    private val start = Instant.parse("2026-11-28T08:00:00Z")
    private val animation = Duration.ofMillis(980)

    @Test
    fun `holds the splash for what is left of the animation`() {
        assertEquals(680L, splashHoldMillis(start, animation, start.plusMillis(300)))
    }

    @Test
    fun `does not hold once the animation has played`() {
        assertEquals(0L, splashHoldMillis(start, animation, start.plusMillis(980)))
        assertEquals(0L, splashHoldMillis(start, animation, start.plusMillis(2_500)))
    }

    @Test
    fun `does not hold when the system reports no animation`() {
        assertEquals(0L, splashHoldMillis(null, animation, start))
        assertEquals(0L, splashHoldMillis(start, null, start))
        assertEquals(0L, splashHoldMillis(start, Duration.ZERO, start))
        // What a view rebuilt from its parcel carries when the animation never started.
        assertEquals(0L, splashHoldMillis(Instant.EPOCH, animation, start))
    }

    @Test
    fun `never holds longer than the whole animation, even if the clock went back`() {
        assertEquals(980L, splashHoldMillis(start, animation, start.minusSeconds(60)))
    }
}
