// SPDX-License-Identifier: MPL-2.0
package org.pocketnutrition.ui

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The recognition notice (website#229) is the deck's words, and its last sentence names a real place in the app:
 * the settings tab, then the recognition server section, joined by a no-break space and "›". Renaming either label
 * without changing the notice would send people to a place that does not exist.
 */
class RecognitionNoticeTest {
    private val root: JsonObject by lazy {
        val text = checkNotNull(javaClass.getResourceAsStream("/strings/fr.json")).bufferedReader().readText()
        Json.parseToJsonElement(text).jsonObject
    }
    private val deck: JsonObject by lazy { root.getValue("recognitionNotice").jsonObject }
    private val serverDeck: JsonObject by lazy { root.getValue("recognitionServer").jsonObject }

    private fun deckValue(key: String, language: String): String =
        deck.getValue(key).jsonObject.getValue(language).jsonPrimitive.content

    private fun deckAndroidBody(language: String): String =
        deck.getValue("body").jsonObject.getValue("platforms").jsonObject.getValue("android").jsonObject
            .getValue(language).jsonPrimitive.content

    @Test
    fun `the body ends with the path to the app's own recognition server setting`() {
        for (strings in listOf(FrStrings, EnStrings)) {
            val path = "${strings.TAB_SETTINGS} › ${strings.VOICE_SETTINGS_TITLE}."
            assertTrue(
                "\"${strings.RECOGNITION_NOTICE_BODY}\" does not end with \"$path\"",
                strings.RECOGNITION_NOTICE_BODY.endsWith(path),
            )
        }
    }

    @Test
    fun `the body is the deck's Android value`() {
        assertEquals(deckAndroidBody("fr"), FrStrings.RECOGNITION_NOTICE_BODY)
        assertEquals(deckAndroidBody("en"), EnStrings.RECOGNITION_NOTICE_BODY)
    }

    @Test
    fun `the recognition server section is the deck's, since photos and recordings both go there`() {
        for ((language, strings) in listOf("fr" to FrStrings, "en" to EnStrings)) {
            val entry = { key: String -> serverDeck.getValue(key).jsonObject.getValue(language).jsonPrimitive.content }
            assertEquals(entry("title"), strings.VOICE_SETTINGS_TITLE)
            assertEquals(entry("body"), strings.VOICE_SETTINGS_BODY)
        }
    }

    @Test
    fun `the closed notice is the deck's Android value and names the same setting`() {
        val closed = root.getValue("recognitionClosed").jsonObject.getValue("body").jsonObject
            .getValue("platforms").jsonObject.getValue("android").jsonObject
        for ((language, strings) in listOf("fr" to FrStrings, "en" to EnStrings)) {
            assertEquals(closed.getValue(language).jsonPrimitive.content, strings.RECOGNITION_CLOSED_BODY)
            val path = "${strings.TAB_SETTINGS}\u00A0› ${strings.VOICE_SETTINGS_TITLE}."
            assertTrue(strings.RECOGNITION_CLOSED_BODY.endsWith(path))
        }
    }

    @Test
    fun `the title, the short line and the button's label are the deck's`() {
        for ((language, strings) in listOf("fr" to FrStrings, "en" to EnStrings)) {
            assertEquals(deckValue("title", language), strings.RECOGNITION_NOTICE_TITLE)
            assertEquals(deckValue("short", language), strings.RECOGNITION_NOTICE_SHORT)
            assertEquals(deckValue("moreA11y", language), strings.RECOGNITION_NOTICE_MORE_A11Y)
        }
    }
}
