// SPDX-License-Identifier: MPL-2.0
package org.pocketnutrition.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.pocketnutrition.EN_TEXTS
import org.pocketnutrition.FR_TEXTS

/** The journal's card offering the vault, under iOS's conditions and in its words. */
class JournalVaultCardTest {

    @Test
    fun `shown on a journal with entries, with no vault linked and not dismissed`() {
        assertTrue(showsVaultCard(hasEntries = true, isVaultLinked = false, isDismissed = false))
    }

    @Test
    fun `hidden once a vault is linked, once dismissed, and on an empty journal`() {
        assertFalse(showsVaultCard(hasEntries = true, isVaultLinked = true, isDismissed = false))
        assertFalse(showsVaultCard(hasEntries = true, isVaultLinked = false, isDismissed = true))
        assertFalse(showsVaultCard(hasEntries = false, isVaultLinked = false, isDismissed = false))
    }

    @Test
    fun `the card reads as on iOS`() {
        assertEquals("Activez votre coffre-fort", FR_TEXTS.journalVaultCardTitle)
        assertEquals("Activer", FR_TEXTS.journalVaultCardAction)
        assertEquals("Plus tard", FR_TEXTS.journalVaultCardLater)
        assertEquals("Activate your vault", EN_TEXTS.journalVaultCardTitle)
        assertEquals("Not now", EN_TEXTS.journalVaultCardLater)
    }
}
