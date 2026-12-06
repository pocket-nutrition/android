// SPDX-License-Identifier: MPL-2.0
package org.pocketnutrition.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.pocketnutrition.ui.LaunchIconArt.Group

/**
 * The loader's 1.8 s loop, against the loader composition in pocket-nutrition-design
 * (foundations/logo/loader/index.html): lines written one by one in reading order, held, faded out
 * together, and the carrot swaying from -3° to +3° and back.
 */
class LogoLoaderTest {

    private val eps = 1e-4f

    @Test
    fun `the loop restarts every 1_8 s`() {
        assertEquals(0f, loaderTime(0), eps)
        assertEquals(0.9f, loaderTime(900_000_000), eps)
        assertEquals(0f, loaderTime(1_800_000_000), eps)
        assertEquals(0.2f, loaderTime(2_000_000_000), eps)
        assertEquals(0.05f, loaderTime(3_650_000_000), eps)
    }

    @Test
    fun `each line is written in 0_16 s, 0_17 s after the one before, cubic out`() {
        for (i in 0 until 5) {
            val start = 0.1f + i * 0.17f
            assertEquals("line $i before its turn", 0f, lineWritten(i, start - 0.01f), eps)
            assertEquals("line $i halfway", 0.875f, lineWritten(i, start + 0.08f), eps)
            assertEquals("line $i written", 1f, lineWritten(i, start + 0.16f), eps)
            assertEquals("line $i stays written", 1f, lineWritten(i, LOADER_CYCLE - 0.01f), eps)
        }
        // One at a time: a line has finished before the next one starts.
        assertEquals(1f, lineWritten(0, 0.1f + 0.17f), eps)
        assertEquals(0f, lineWritten(1, 0.1f + 0.17f), eps)
    }

    @Test
    fun `every line is written before they fade out together, quad in`() {
        assertEquals(1f, lineWritten(4, LINES_FADE_START), eps)
        assertEquals(1f, linesOpacity(0f), eps)
        assertEquals(1f, linesOpacity(LINES_FADE_START), eps)
        assertEquals(0.75f, linesOpacity(LINES_FADE_START + 0.125f), eps)
        assertEquals(0f, linesOpacity(LINES_FADE_START + 0.25f), eps)
        assertEquals(0f, linesOpacity(LOADER_CYCLE - 0.01f), eps)
    }

    @Test
    fun `the carrot sways from -3 to +3 degrees and back, sine in-out`() {
        assertEquals(-3f, carrotAngle(0f), eps)
        assertEquals(0f, carrotAngle(0.45f), eps)
        assertEquals(3f, carrotAngle(0.9f), eps)
        assertEquals(0f, carrotAngle(1.35f), eps)
        assertEquals(-3f, carrotAngle(LOADER_CYCLE), eps)
        // Sine in-out: slow at either end of the swing, fastest through the middle.
        assertTrue(carrotAngle(0.1f) - carrotAngle(0f) < carrotAngle(0.5f) - carrotAngle(0.4f))
        // Seamless across the loop: it ends where it starts.
        assertEquals(carrotAngle(0f), carrotAngle(loaderTime(1_799_999_999)), 1e-3f)
    }

    @Test
    fun `the art has the five lines the loop writes, three on the left page then two on the right`() {
        val lines = LaunchIconArt.pieces.map { it.group }.filter { it == Group.LINE_LEFT || it == Group.LINE_RIGHT }
        assertEquals(listOf(Group.LINE_LEFT, Group.LINE_LEFT, Group.LINE_LEFT, Group.LINE_RIGHT, Group.LINE_RIGHT), lines)
        assertTrue(LaunchIconArt.pieces.any { it.group == Group.CARROT })
        assertTrue(LaunchIconArt.pieces.all { it.fill != null || it.stroke != null })
    }
}
