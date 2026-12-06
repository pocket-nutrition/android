// SPDX-License-Identifier: MPL-2.0
package org.pocketnutrition.core

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The report sheet is shown in English to English users, so every French label and placeholder of
 * [FEEDBACK_CATEGORIES] needs its English twin in [FEEDBACK_ENGLISH] (the deck's `en` / `placeholderEn`).
 */
class FeedbackCatalogEnglishTest {

    @Test
    fun `every label and placeholder shown in the sheet has an English version`() {
        val shown = FEEDBACK_CATEGORIES.flatMap { category ->
            listOf(category.fr) + category.errors.flatMap { error ->
                listOf(error.fr) + when (val input = error.input) {
                    is FeedbackInput.Select -> input.options.map { it.fr }
                    is FeedbackInput.Text -> listOfNotNull(input.placeholder)
                    is FeedbackInput.Number, is FeedbackInput.NumberUnit -> emptyList()
                }
            }
        }
        val missing = shown.filter { it !in FEEDBACK_ENGLISH }
        assertTrue("no English for: $missing", missing.isEmpty())
    }

    @Test
    fun `feedbackText picks the language`() {
        assertEquals("Identity", feedbackText("Identité", "en"))
        assertEquals("Identité", feedbackText("Identité", "fr"))
        assertEquals("not in the catalog", feedbackText("not in the catalog", "en"))
    }

    @Test
    fun `the English table is the deck's, entry for entry`() {
        val text = checkNotNull(javaClass.getResourceAsStream("/strings/fr.json")).bufferedReader().readText()
        val catalog = Json.parseToJsonElement(text).jsonObject.getValue("feedback").jsonObject.getValue("catalog")
        val pairs = mutableMapOf<String, String>()
        // The deck writes French elisions with a straight apostrophe and an ordinary space before a
        // colon; the app uses ’ and a no-break space (see FrenchSpacingTest), so the deck's French is
        // compared in that form.
        fun typographic(fr: String) = fr.replace("'", "\u2019").replace(" :", "\u00A0:")
        fun string(node: JsonObject, key: String) = (node[key] as? JsonPrimitive)?.takeIf { it.isString }?.content
        fun walk(node: JsonElement) {
            when (node) {
                is JsonObject -> {
                    val fr = string(node, "fr")
                    val en = string(node, "en")
                    if (fr != null && en != null) pairs[typographic(fr)] = en
                    val placeholder = string(node, "placeholder")
                    val placeholderEn = string(node, "placeholderEn")
                    if (placeholder != null && placeholderEn != null) pairs[typographic(placeholder)] = placeholderEn
                    node.filterKeys { it != "\$comment" }.values.forEach(::walk)
                }
                is JsonArray -> node.forEach(::walk)
                else -> Unit
            }
        }
        walk(catalog)
        assertFalse("the deck's feedback catalog carries no English", pairs.isEmpty())
        assertEquals(pairs, FEEDBACK_ENGLISH)
    }
}
