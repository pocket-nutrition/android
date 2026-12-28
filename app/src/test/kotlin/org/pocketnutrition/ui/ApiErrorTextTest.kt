// SPDX-License-Identifier: MPL-2.0
package org.pocketnutrition.ui

import java.io.IOException
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.pocketnutrition.EN_TEXTS
import org.pocketnutrition.FR_TEXTS
import org.pocketnutrition.api.ApiException
import org.pocketnutrition.api.LanguageSettings
import org.pocketnutrition.core.strings.AppTexts

/**
 * Pins the wording of a failed request to the language of the app.
 *
 * The messages used to live on [ApiException] itself, in French only, so an English user read
 * "Error: pas de connexion internet". They are now chosen by [failureText], like every other
 * piece of copy.
 */
class ApiErrorTextTest {

    @After
    fun followTheDeviceAgain() = LanguageSettings.setOverride(null)

    @Test
    fun `an English user reads API failures in English`() {
        assertEquals("no internet connection", EN_TEXTS.failureText(ApiException.Offline))
        assertEquals("the server is not responding", EN_TEXTS.failureText(ApiException.TimedOut))
        assertEquals("the server cannot be reached", EN_TEXTS.failureText(ApiException.Unreachable))
        assertEquals("the server returned status 503", EN_TEXTS.failureText(ApiException.BadStatus(503)))
        assertEquals("unreadable response from the server", EN_TEXTS.failureText(ApiException.Malformed))
    }

    @Test
    fun `a French user still reads them in French`() {
        assertEquals("pas de connexion internet", FR_TEXTS.failureText(ApiException.Offline))
        assertEquals("le serveur ne répond pas", FR_TEXTS.failureText(ApiException.TimedOut))
        assertEquals("le serveur est injoignable", FR_TEXTS.failureText(ApiException.Unreachable))
        assertEquals("le serveur a répondu 503", FR_TEXTS.failureText(ApiException.BadStatus(503)))
        assertEquals("réponse illisible du serveur", FR_TEXTS.failureText(ApiException.Malformed))
    }

    @Test
    fun `the banner follows the language the app is set to`() {
        LanguageSettings.setOverride("en")
        assertEquals("Error: no internet connection", banner(ApiException.Offline))

        LanguageSettings.setOverride("fr")
        assertEquals("Erreur\u00A0: pas de connexion internet", banner(ApiException.Offline))
    }

    @Test
    fun `no case is worded the same in both languages`() {
        listOf(ApiException.Offline, ApiException.TimedOut, ApiException.Unreachable, ApiException.BadStatus(500), ApiException.Malformed).forEach {
            assertNotEquals("$it reads the same in French and English", FR_TEXTS.failureText(it), EN_TEXTS.failureText(it))
        }
    }

    @Test
    fun `the exception itself carries no French`() {
        assertEquals("offline", ApiException.Offline.message)
        assertEquals("status 404", ApiException.BadStatus(404).message)
    }

    @Test
    fun `a failure that is not an API one keeps its own message`() {
        assertEquals("disk full", EN_TEXTS.failureText(IOException("disk full")))
        assertEquals("disk full", FR_TEXTS.failureText(IOException("disk full")))
        assertNull(EN_TEXTS.failureText(IllegalStateException()))
    }

    /** What the meal builder shows: the prefix from the copy deck, then the reason. */
    private fun banner(failure: Throwable): String =
        Strings.active.errorsPrefix(Strings.active.failureText(failure).orEmpty())
}
