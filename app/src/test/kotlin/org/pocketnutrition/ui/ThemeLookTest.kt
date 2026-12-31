// SPDX-License-Identifier: MPL-2.0
package org.pocketnutrition.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.pocketnutrition.EN_TEXTS
import org.pocketnutrition.FR_TEXTS
import org.pocketnutrition.core.design.PnTheme

/** What the app derives from a theme outside the generated roles: its name in Settings, a card's shadow. */
class ThemeLookTest {

    @Test
    fun `every theme has a name in Settings, in each language`() {
        PnTheme.All.forEach { theme ->
            assertNotNull("${theme.id} has no English name: it would be missing from Settings", EN_TEXTS.themeName(theme))
            assertNotNull("${theme.id} has no French name: it would be missing from Settings", FR_TEXTS.themeName(theme))
        }
    }

    @Test
    fun `no two themes share a name`() {
        val names = PnTheme.All.map { EN_TEXTS.themeName(it) }

        assertEquals(names.size, names.toSet().size)
    }

    @Test
    fun `the shadow radius gives the blur the design tool draws`() {
        // CSS and the design tool blur by a Gaussian of sigma = blur / 2; the platform's mask blurs by
        // sigma = 0.57735 x radius + 0.5. A 10 px blur is sigma 5, so a radius of 4.5 / 0.57735.
        val radius = maskBlurRadius(10f)

        assertEquals(7.794f, radius, 0.001f)
        assertEquals(5f, 0.57735f * radius + 0.5f, 0.0001f)
    }

    @Test
    fun `no blur is no radius, never a negative one`() {
        // The theme without a shadow has a blur of 0: the conversion alone would go below zero.
        assertEquals(0f, maskBlurRadius(0f), 0f)
        assertTrue(maskBlurRadius(0.5f) >= 0f)
    }
}
