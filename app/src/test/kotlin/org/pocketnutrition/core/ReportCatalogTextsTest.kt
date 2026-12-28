// SPDX-License-Identifier: MPL-2.0
package org.pocketnutrition.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.pocketnutrition.EN_TEXTS
import org.pocketnutrition.FR_TEXTS
import org.pocketnutrition.core.strings.AppTexts

/**
 * The report sheet takes its words from the deck: a few of them, to prove each kind of label is wired to its own
 * entry. That every entry exists is the compiler's work.
 */
class ReportCatalogTextsTest {

    private fun shown(texts: AppTexts): List<String> = FEEDBACK_CATEGORIES.flatMap { category ->
        listOf(category.label(texts)) + category.errors.flatMap { error ->
            listOf(error.label(texts)) + when (val input = error.input) {
                is FeedbackInput.Select -> input.options.map { it.label(texts) }
                is FeedbackInput.Text -> listOfNotNull(input.placeholder?.invoke(texts))
                is FeedbackInput.Number, is FeedbackInput.NumberUnit -> emptyList()
            }
        }
    }

    @Test
    fun `French and English each show their own words`() {
        val french = shown(FR_TEXTS)
        val english = shown(EN_TEXTS)
        assertTrue("ex\u00A0: poivre, poivre moulu" in french)
        assertFalse("ex\u00A0: poivre, poivre moulu" in english)
        assertEquals(french.size, english.size)
    }

    @Test
    fun `a category's errors do not share a label`() {
        for (category in FEEDBACK_CATEGORIES) {
            assertEquals(category.code, category.errors.size, category.errors.map { it.label(FR_TEXTS) }.toSet().size)
        }
    }
}
