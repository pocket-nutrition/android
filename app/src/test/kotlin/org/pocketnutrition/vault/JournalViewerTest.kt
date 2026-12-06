// SPDX-License-Identifier: MPL-2.0
package org.pocketnutrition.vault

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** Same cases as iOS `JournalViewerTests`. */
class JournalViewerTest {

    @Test
    fun `an account on the official vault gets the official viewer`() {
        val expected = "https://me.pocketnutrition.org"
        assertEquals(expected, journalViewerUrl("https://vault.pocketnutrition.org"))
        assertEquals(expected, journalViewerUrl("https://Vault.PocketNutrition.org/"))
        assertEquals(expected, journalViewerUrl("https://vault.pocketnutrition.org:443"))
    }

    @Test
    fun `a self-hosted vault gets none, the official viewer cannot read it`() {
        assertNull(journalViewerUrl("https://vault.example.org"))
        assertNull(journalViewerUrl("https://localhost:8443"))
        assertNull(journalViewerUrl("https://vault.pocketnutrition.org.example.org"))
        assertNull(journalViewerUrl("https://vault.pocketnutrition.org:8443"))
        assertNull(journalViewerUrl("http://vault.pocketnutrition.org"))
    }

    @Test
    fun `the screen writes the address without its scheme`() {
        assertEquals("me.pocketnutrition.org", journalViewerAddress(OFFICIAL_JOURNAL_VIEWER_URL))
    }

    @Test
    fun `the shared text is the message, then the full URL on its own line`() {
        assertEquals(
            "Mon journal Pocket Nutrition, à ouvrir sur un ordinateur :\nhttps://me.pocketnutrition.org",
            journalViewerShareText("Mon journal Pocket Nutrition, à ouvrir sur un ordinateur :", OFFICIAL_JOURNAL_VIEWER_URL),
        )
        assertEquals(
            "My Pocket Nutrition journal, to open on a computer:\nhttps://me.pocketnutrition.org",
            journalViewerShareText("My Pocket Nutrition journal, to open on a computer:", OFFICIAL_JOURNAL_VIEWER_URL),
        )
    }
}
