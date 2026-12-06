// SPDX-License-Identifier: MPL-2.0
package org.pocketnutrition.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.pocketnutrition.model.DictationHoldAction.Erase
import org.pocketnutrition.model.DictationHoldAction.Send

/** The dictation panel's clock and the 5 s send hold (website#202). iOS: DictationTests, the same cases. */
class DictationTest {

    @Test
    fun `the clock shows whole seconds within the limit, warns from 50 s and stops at 60 s`() {
        val cases = listOf(
            -1.0 to (0 to DictationPhase.Recording),
            0.0 to (0 to DictationPhase.Recording),
            12.7 to (12 to DictationPhase.Recording),
            49.99 to (49 to DictationPhase.Recording),
            50.0 to (50 to DictationPhase.NearLimit(10)),
            52.4 to (52 to DictationPhase.NearLimit(8)),
            59.9 to (59 to DictationPhase.NearLimit(1)),
            60.0 to (60 to DictationPhase.LimitReached),
            61.0 to (60 to DictationPhase.LimitReached),
        )
        cases.forEach { (elapsed, expected) ->
            assertEquals("shown at $elapsed", expected.first, DictationClock.shownSeconds(elapsed))
            assertEquals("phase at $elapsed", expected.second, DictationClock.phase(elapsed))
        }
    }

    @Test
    fun `erasing asks first from 10 s`() {
        assertFalse(DictationClock.erasingAsksFirst(0.0))
        assertFalse(DictationClock.erasingAsksFirst(9.9))
        assertTrue(DictationClock.erasingAsksFirst(10.0))
        assertTrue(DictationClock.erasingAsksFirst(45.0))
    }

    /** Applies each step in turn and records what it asked for. */
    private class Run {
        var hold = DictationSendHold()
        fun step(next: (DictationSendHold) -> DictationHoldStep): List<DictationHoldAction> {
            val result = next(hold)
            hold = result.next
            return result.actions
        }
    }

    @Test
    fun `a held clip is sent once the window has passed, and nothing is left to undo`() {
        val run = Run()
        assertEquals(emptyList<DictationHoldAction>(), run.step { it.hold("a", 0.0) })
        assertEquals(emptyList<DictationHoldAction>(), run.step { it.tick(4.9) })
        assertEquals(listOf(Send("a")), run.step { it.tick(5.0) })
        assertEquals(emptyList<DictationHoldAction>(), run.step { it.undo() })
        assertNull(run.hold.held)
    }

    @Test
    fun `undo erases the held clip and the window then sends nothing`() {
        val run = Run()
        run.step { it.hold("a", 0.0) }
        assertEquals(listOf(Erase("a")), run.step { it.undo() })
        assertEquals(emptyList<DictationHoldAction>(), run.step { it.tick(5.0) })
    }

    @Test
    fun `flush sends the held clip at once, then there is nothing to undo or flush`() {
        val run = Run()
        run.step { it.hold("a", 0.0) }
        assertEquals(listOf(Send("a")), run.step { it.flush() })
        assertEquals(emptyList<DictationHoldAction>(), run.step { it.undo() })
        assertEquals(emptyList<DictationHoldAction>(), run.step { it.flush() })
    }

    @Test
    fun `a second clip sends the first at once and waits its own window`() {
        val run = Run()
        run.step { it.hold("a", 0.0) }
        assertEquals(listOf(Send("a")), run.step { it.hold("b", 2.0) })
        assertEquals(emptyList<DictationHoldAction>(), run.step { it.tick(5.0) })
        assertEquals(listOf(Send("b")), run.step { it.tick(7.0) })
    }

    @Test
    fun `with nothing held, flush, undo and tick do nothing`() {
        val run = Run()
        assertEquals(emptyList<DictationHoldAction>(), run.step { it.flush() })
        assertEquals(emptyList<DictationHoldAction>(), run.step { it.undo() })
        assertEquals(emptyList<DictationHoldAction>(), run.step { it.tick(100.0) })
    }
}
