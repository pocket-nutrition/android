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
 * The recognition strings are the deck's words. The closed notice's last sentence names a real place in the app:
 * the settings tab, then the recognition server section, joined by a no-break space and "›". Renaming either label
 * without changing it would send people to a place that does not exist.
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
    fun `the title of the closed dialog is the deck's`() {
        for ((language, strings) in listOf("fr" to FrStrings, "en" to EnStrings)) {
            assertEquals(deckValue("title", language), strings.RECOGNITION_NOTICE_TITLE)
        }
    }

    @Test
    fun `the server card, the server message and the link confirmation are the deck's`() {
        fun entry(group: String, key: String, language: String) =
            root.getValue(group).jsonObject.getValue(key).jsonObject.getValue(language).jsonPrimitive.content
        for ((language, strings) in listOf("fr" to FrStrings, "en" to EnStrings)) {
            val value = { group: String, key: String -> entry(group, key, language) }
            assertEquals(value("recognitionServer", "aboutTitle"), strings.RECOGNITION_SERVER_ABOUT_TITLE)
            assertEquals(value("recognitionServer", "privacyPolicy"), strings.RECOGNITION_SERVER_PRIVACY_POLICY)
            assertEquals(value("recognitionServer", "version").replace("{version}", "2026.12.3"), strings.recognitionServerVersion("2026.12.3"))
            assertEquals(value("serverNotice", "from").replace("{server}", "reco.example.org"), strings.serverNoticeFrom("reco.example.org"))
            assertEquals(value("serverNotice", "readMore"), strings.SERVER_NOTICE_READ_MORE)
            assertEquals(value("serverNotice", "showLess"), strings.SERVER_NOTICE_SHOW_LESS)
            assertEquals(value("serverNotice", "dismiss"), strings.SERVER_NOTICE_DISMISS)
            assertEquals(value("serverNotice", "learnMore"), strings.SERVER_NOTICE_LEARN_MORE)
            assertEquals(value("openLink", "title"), strings.OPEN_LINK_TITLE)
            assertEquals(value("openLink", "body").replace("{server}", "reco.example.org"), strings.openLinkBody("reco.example.org"))
            assertEquals(value("openLink", "cancel"), strings.OPEN_LINK_CANCEL)
            assertEquals(value("openLink", "open"), strings.OPEN_LINK_OPEN)
        }
    }
}
