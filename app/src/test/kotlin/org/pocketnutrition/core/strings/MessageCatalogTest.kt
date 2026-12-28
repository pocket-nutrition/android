// SPDX-License-Identifier: MPL-2.0
package org.pocketnutrition.core.strings

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.int
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** The messages of the copy deck, against the shared cases of the contract (`strings/test`). */
class MessageCatalogTest {
    private fun read(path: String): JsonObject =
        Json.parseToJsonElement(checkNotNull(javaClass.getResourceAsStream("/strings/$path")).bufferedReader().readText()).jsonObject

    private fun texts(node: JsonObject): Map<String, String> = node.mapValues { it.value.jsonPrimitive.content }

    /** The shipped catalogue plus the contract's test language, as it would ship: partial, never complete. */
    private fun catalogWithGerman(hasBeenComplete: Boolean = false) = MessageCatalog(
        SHIPPED_CATALOG.languages + MessageLanguage(
            code = "de", name = "Deutsch", isComplete = false, hasBeenComplete = hasBeenComplete,
            plural = { if (it == 1) PluralCategory.ONE else PluralCategory.OTHER }, texts = texts(read("test/de.json")),
        ),
    )

    @Test
    fun `every shared case reads as the contract says`() {
        val shared = read("test/messages.json")
        val catalog = MessageCatalog(
            shared.getValue("languages").jsonObject.map { (code, node) ->
                MessageLanguage(
                    code = code, name = code, isComplete = true, hasBeenComplete = true,
                    plural = checkNotNull(SHIPPED_CATALOG.language(code)).plural, texts = texts(node.jsonObject),
                )
            },
        )
        val cases = shared.getValue("messages").jsonArray.map { it.jsonObject }
        assertTrue(cases.size >= 16)
        for (case in cases) {
            val arguments = case.getValue("args").jsonObject.mapValues { (_, value) ->
                value.jsonPrimitive.let { if (it.isString) it.content else checkNotNull(it.intOrNull) }
            }
            fun field(name: String) = case.getValue(name).jsonPrimitive.content
            assertEquals(field("id"), field("expected"), catalog.text(field("key"), field("language"), arguments))
        }
    }

    @Test
    fun `the generated plural rules agree with the shared samples`() {
        for (sample in read("test/messages.json").getValue("plurals").jsonArray.map { it.jsonObject }) {
            val code = sample.getValue("language").jsonPrimitive.content
            val language = SHIPPED_CATALOG.language(code) ?: continue
            for ((name, category) in listOf("one" to PluralCategory.ONE, "many" to PluralCategory.MANY, "other" to PluralCategory.OTHER)) {
                for (n in (sample[name] as? JsonArray).orEmpty()) {
                    assertEquals("$code $n", category, language.plural(n.jsonPrimitive.int))
                }
            }
        }
    }

    @Test
    fun `a text that is not a message is not read as one`() {
        for (source in listOf("{", "{name", "a}", "{count, plural, other {#}", "'{never closed", "{a, select, other {x}}")) {
            assertNull(source, Message.parse(source))
        }
    }

    @Test
    fun `every shipped text can be read, in every language`() {
        for (language in SHIPPED_CATALOG.languages) {
            for ((key, text) in language.texts) assertNotNull("${language.code} $key", Message.parse(text))
        }
    }

    @Test
    fun `English and French ship complete`() {
        val languages = SHIPPED_CATALOG.languages.take(2)
        assertEquals(listOf("English", "Français"), languages.map { it.name })
        assertTrue(languages.all { it.isComplete && it.hasBeenComplete })
    }

    @Test
    fun `a partial language shows its own texts, and English for the others`() {
        val german = AppTexts("de", catalogWithGerman())
        assertEquals("Heute", german.tabsToday)
        assertEquals("1 Zutat", german.dishesIngredients(1))
        assertEquals("2 Zutaten", german.dishesIngredients(2))
        assertEquals(AppTexts("en").tabsDishes, german.tabsDishes)
        assertEquals("0 portions", german.dishesServings(0))
        assertEquals("de", german.catalog.languageOfText("tabs.today", "de"))
        assertEquals("en", german.catalog.languageOfText("tabs.dishes", "de"))
    }

    @Test
    fun `Automatic stays in English on a phone in a language that was never complete`() {
        val beta = catalogWithGerman()
        assertEquals("en", beta.effectiveLanguage(chosen = null, device = "de"))
        assertEquals("de", beta.effectiveLanguage(chosen = "de", device = "de"))
        assertEquals("de", beta.effectiveLanguage(chosen = "de", device = "fr"))
        assertEquals("fr", beta.effectiveLanguage(chosen = null, device = "fr"))
        assertEquals("fr", beta.effectiveLanguage(chosen = null, device = "fr-CH"))
        assertEquals("en", beta.effectiveLanguage(chosen = null, device = "de-AT"))
        assertEquals("en", beta.effectiveLanguage(chosen = null, device = "en"))
        assertEquals("en", beta.effectiveLanguage(chosen = null, device = "ja"))
        assertEquals("en", beta.effectiveLanguage(chosen = null, device = null))
        assertEquals("fr", beta.effectiveLanguage(chosen = "ja", device = "fr"))
    }

    @Test
    fun `Automatic keeps a language that was complete once, with its beta badge back`() {
        val catalog = catalogWithGerman(hasBeenComplete = true)
        assertEquals("de", catalog.effectiveLanguage(chosen = null, device = "de"))
        assertFalse(checkNotNull(catalog.language("de")).isComplete)
    }
}
