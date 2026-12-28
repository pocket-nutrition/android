// SPDX-License-Identifier: MPL-2.0
package org.pocketnutrition.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** A food shown in a language that Knowledge or the deck does not cover yet. */
class LocalizedTextTest {
    private val french = LocalizedText(lang = "fr", text = "cuillère")
    private val english = LocalizedText(lang = "en", text = "spoon")
    private val spanish = LocalizedText(lang = "es", text = "cuchara")
    private val german = LocalizedText(lang = "de", text = "Löffel")

    @Test
    fun `the language asked for, then English, then French, then whatever there is`() {
        assertEquals("Löffel", pickLocalized(listOf(french, english, german), "de"))
        assertEquals("spoon", pickLocalized(listOf(french, english), "de"))
        assertEquals("cuillère", pickLocalized(listOf(spanish, french), "de"))
        assertEquals("cuchara", pickLocalized(listOf(spanish), "de"))
        assertNull(pickLocalized(emptyList(), "de"))
        assertEquals("cuillère", pickLocalized(listOf(english, french), "fr"))
    }

    @Test
    fun `a label takes the plural of its own language, not of the app`() {
        assertEquals("spoons", pluralize(english, 1.5))
        assertEquals("cuillère", pluralize(french, 1.5))
        assertEquals("cuillères", pluralize(french, 2.0))
        assertEquals("a language without a rule keeps the label", "Löffel", pluralize(german, 2.0))
    }

    @Test
    fun `a step in a German app, with a label in English or in French`() {
        fun shown(vararg labels: LocalizedText) =
            stepLabel(ScaleStep.UnitStep(ServingUnit(unit = "spoon", labels = labels.toList(), volumeMl = 15.0, grams = 15.0), 2.0), "de")
        assertEquals("2 spoons", shown(english, french))
        assertEquals("2 cuillères", shown(french))
        assertEquals("2 Löffel", shown(german))
    }

    @Test
    fun `the generic portion follows its own language too`() {
        val context = QuantityContext(portionG = 100.0, displayUnit = "g")
        assertEquals("≈ 2,3 servings", describeQuantity(230.0, emptyList(), context, "de").primary)
    }

    @Test
    fun `numbers use the separators of the language`() {
        assertEquals("1,5", formatNumber(1.5, "de"))
        assertEquals("1200", formatNumber(1200.0, "de"))
        assertEquals("1.200", formatGroupedNumber(1200.0, "de"))
        assertEquals("1,200", formatGroupedNumber(1200.0, "en"))
    }
}
