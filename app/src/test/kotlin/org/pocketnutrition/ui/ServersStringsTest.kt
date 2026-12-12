// SPDX-License-Identifier: MPL-2.0
package org.pocketnutrition.ui

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * Paramètres › Serveurs says the deck's words (contract 2.26.0, group `servers`, and vault.title). Every key of the
 * group is listed here: a key added upstream without its string in the app fails the last test.
 */
class ServersStringsTest {
    private val root: JsonObject by lazy {
        val text = checkNotNull(javaClass.getResourceAsStream("/strings/fr.json")).bufferedReader().readText()
        Json.parseToJsonElement(text).jsonObject
    }
    private val servers: JsonObject by lazy { root.getValue("servers").jsonObject }

    /** The Android value where the deck has one (`platforms.android`), else the shared one. */
    private fun deckValue(group: JsonObject, key: String, language: String): String {
        val entry = group.getValue(key).jsonObject
        val android = entry["platforms"]?.jsonObject?.get("android")?.jsonObject
        return (android ?: entry).getValue(language).jsonPrimitive.content
    }

    private fun appValues(strings: AppStrings): Map<String, String> = mapOf(
        "title" to strings.SERVERS_TITLE,
        "summaryOfficial" to strings.SERVERS_SUMMARY_OFFICIAL,
        "summaryCustom" to strings.SERVERS_SUMMARY_CUSTOM,
        "summaryWhat" to strings.SERVERS_SUMMARY_WHAT,
        "nutritionTitle" to strings.SERVERS_NUTRITION_TITLE,
        "nutritionSubtitle" to strings.SERVERS_NUTRITION_SUBTITLE,
        "nutritionBody" to strings.SERVERS_NUTRITION_BODY,
        "recognitionTitle" to strings.SERVERS_RECOGNITION_TITLE,
        "recognitionSubtitle" to strings.SERVERS_RECOGNITION_SUBTITLE,
        "vaultSubtitle" to strings.SERVERS_VAULT_SUBTITLE,
        "statusOfficial" to strings.SERVERS_STATUS_OFFICIAL,
        "statusCustom" to strings.SERVERS_STATUS_CUSTOM,
        "statusVaultOff" to strings.SERVERS_STATUS_VAULT_OFF,
        "statusVaultOn" to strings.SERVERS_STATUS_VAULT_ON,
        "statusVaultLocked" to strings.SERVERS_STATUS_VAULT_LOCKED,
        "activateVault" to strings.SERVERS_ACTIVATE_VAULT,
        "howTitle" to strings.SERVERS_HOW_TITLE,
        "howStep1" to strings.SERVERS_HOW_STEP1,
        "howStep2" to strings.SERVERS_HOW_STEP2,
        "howStep3" to strings.SERVERS_HOW_STEP3,
        "cardFrom" to strings.serversCardFrom("{server}"),
        "otherServer" to strings.SERVERS_OTHER_SERVER,
        "otherServerHint" to strings.SERVERS_OTHER_SERVER_HINT,
        "otherServerHintNutrition" to strings.SERVERS_OTHER_SERVER_HINT_NUTRITION,
        "ownServerTrustHint" to strings.SERVERS_OWN_SERVER_TRUST_HINT,
        "addressLabel" to strings.SERVERS_ADDRESS_LABEL,
        "apiKeyLabel" to strings.SERVERS_API_KEY_LABEL,
        "keyKeepHint" to strings.SERVERS_KEY_KEEP_HINT,
        "save" to strings.SERVERS_SAVE,
        "useAddress" to strings.SERVERS_USE_ADDRESS,
        "backToOfficial" to strings.SERVERS_BACK_TO_OFFICIAL,
        "addressInvalid" to strings.SERVERS_ADDRESS_INVALID,
        "addressInvalidNutrition" to strings.SERVERS_ADDRESS_INVALID_NUTRITION,
        "keySaveFailed" to strings.SERVERS_KEY_SAVE_FAILED,
    )

    @Test
    fun `every servers string is the deck's, in both languages`() {
        for ((language, strings) in listOf("fr" to FrStrings, "en" to EnStrings)) {
            for ((key, value) in appValues(strings)) {
                assertEquals("servers.$key ($language)", deckValue(servers, key, language), value)
            }
        }
    }

    @Test
    fun `the key storage error is the deck's Android variant`() {
        val android = servers.getValue("keySaveFailed").jsonObject.getValue("platforms").jsonObject.getValue("android").jsonObject
        assertEquals(android.getValue("fr").jsonPrimitive.content, FrStrings.SERVERS_KEY_SAVE_FAILED)
        assertEquals(android.getValue("en").jsonPrimitive.content, EnStrings.SERVERS_KEY_SAVE_FAILED)
    }

    @Test
    fun `the vault's name is the deck's`() {
        val vault = root.getValue("vault").jsonObject
        assertEquals(deckValue(vault, "title", "fr"), FrStrings.VAULT_TITLE)
        assertEquals(deckValue(vault, "title", "en"), EnStrings.VAULT_TITLE)
    }

    @Test
    fun `the app has a string for every key of the group`() {
        // keyRequiredForNewHost stays in the deck but is unused since contract 2.26.1: a save to another host drops
        // the stored key instead of asking for it again (recognitionKeyOnSave), as iOS.
        val unused = setOf("keyRequiredForNewHost")
        val deckKeys = servers.keys.filterNot { it.startsWith("$") || it in unused }.toSet()
        assertEquals(deckKeys, appValues(FrStrings).keys)
    }

    @Test
    fun `a saved server says only that it is saved, as iOS, never where a key goes`() {
        // App-only (the deck has no such key): with no key typed, "the key will be sent to ..." was untrue.
        assertEquals("Enregistré.", FrStrings.SERVERS_SAVED)
        assertEquals("Saved.", EnStrings.SERVERS_SAVED)
    }
}
