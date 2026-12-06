// SPDX-License-Identifier: MPL-2.0
package org.pocketnutrition.recognition

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** The dictation meter's level: silence is flat, full scale is the top, and quiet speech still shows. */
class InputLevelTest {
    @Test
    fun `silence and nothing read are flat, full scale is the top`() {
        assertEquals(0f, inputLevel(0))
        assertEquals(0f, inputLevel(-5))
        assertEquals(1f, inputLevel(32_767))
        assertEquals(1f, inputLevel(40_000))
    }

    @Test
    fun `the scale is in decibels from 50 dB below full scale`() {
        // 20·log10(1036 / 32767) ≈ -30 dB → (50 - 30) / 50.
        assertEquals(0.4f, inputLevel(1_036), 0.01f)
        assertEquals(0f, inputLevel(100))
        assertTrue(inputLevel(300) > 0f)
    }
}
