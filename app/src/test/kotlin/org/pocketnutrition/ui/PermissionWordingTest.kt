// SPDX-License-Identifier: MPL-2.0
package org.pocketnutrition.ui

import org.junit.Assert.assertEquals
import org.junit.Test
import org.pocketnutrition.EN_TEXTS
import org.pocketnutrition.FR_TEXTS

/**
 * The permission dialogs and the journal's privacy line say what iOS says. Only the place to change a
 * permission differs: iOS names the iPhone's Réglages, Android the app's settings.
 */
class PermissionWordingTest {
    private fun androidPlace(iosSentence: String, iosPlace: String, androidPlace: String) =
        iosSentence.replace(iosPlace, androidPlace)

    @Test
    fun `the microphone refusal reads as on iOS, with Android's place`() {
        assertEquals(
            androidPlace(
                "L’accès au micro est refusé. Autorisez-le dans les Réglages de l’iPhone pour enregistrer un repas.",
                "les Réglages de l’iPhone", "les paramètres de l’application",
            ),
            FR_TEXTS.microphoneDeniedBody,
        )
        assertEquals(
            androidPlace(
                "Microphone access is denied. Allow it in the iPhone Settings to record a meal.",
                "the iPhone Settings", "the app's settings",
            ),
            EN_TEXTS.microphoneDeniedBody,
        )
    }

    @Test
    fun `the camera refusal for a meal photo reads as on iOS, with Android's place`() {
        assertEquals("Accès à l’appareil photo désactivé", FR_TEXTS.photoCameraDeniedTitle)
        assertEquals("Camera access is off", EN_TEXTS.photoCameraDeniedTitle)
        assertEquals(
            androidPlace(
                "Autorisez l’appareil photo pour Pocket Nutrition dans Réglages pour photographier un repas. " +
                    "Vous pouvez toujours choisir une photo dans votre photothèque.",
                "dans Réglages", "dans les paramètres de l’application",
            ),
            FR_TEXTS.photoCameraDeniedBody,
        )
        assertEquals(
            androidPlace(
                "Allow camera access for Pocket Nutrition in Settings to photograph a meal. " +
                    "You can still choose a photo from your library.",
                "in Settings", "in the app's settings",
            ),
            EN_TEXTS.photoCameraDeniedBody,
        )
    }

    @Test
    fun `the barcode scanner's camera refusal reads as on iOS, with Android's name for its settings`() {
        assertEquals(
            androidPlace(
                "L’accès à l’appareil photo a été refusé. Ouvrez les réglages pour l’autoriser.",
                "les réglages", "les paramètres",
            ),
            FR_TEXTS.scanSettingsBody,
        )
        assertEquals("Camera access was denied. Open Settings to allow it.", EN_TEXTS.scanSettingsBody)
    }

    @Test
    fun `every dialog that leads to the system settings names them the way Android does`() {
        // Android's French Settings app is "Paramètres"; iOS's "Réglages" is the iPhone's word.
        assertEquals("Ouvrir les paramètres", FR_TEXTS.scanSettingsOpenSettings)
        assertEquals(FR_TEXTS.scanSettingsOpenSettings, FR_TEXTS.scanSettingsOpenSettings)
        assertEquals("Open settings", EN_TEXTS.scanSettingsOpenSettings)
        assertEquals(EN_TEXTS.scanSettingsOpenSettings, EN_TEXTS.scanSettingsOpenSettings)
    }

    @Test
    fun `the empty journal's privacy line is iOS's, vault or not`() {
        assertEquals(
            "Vos repas sont enregistrés sur cet appareil. Avec un compte coffre-fort, une copie chiffrée y est aussi conservée.",
            FR_TEXTS.journalPrivacy,
        )
        assertEquals(
            "Your meals are stored on this device. With a vault account, an encrypted copy is kept there too.",
            EN_TEXTS.journalPrivacy,
        )
    }
}
