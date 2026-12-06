// SPDX-License-Identifier: MPL-2.0
package org.pocketnutrition.ui

import org.junit.Assert.assertEquals
import org.junit.Test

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
            FrStrings.MIC_SETTINGS_BODY,
        )
        assertEquals(
            androidPlace(
                "Microphone access is denied. Allow it in the iPhone Settings to record a meal.",
                "the iPhone Settings", "the app's settings",
            ),
            EnStrings.MIC_SETTINGS_BODY,
        )
    }

    @Test
    fun `the camera refusal for a meal photo reads as on iOS, with Android's place`() {
        assertEquals("Accès à l’appareil photo désactivé", FrStrings.PHOTO_CAMERA_DENIED_TITLE)
        assertEquals("Camera access is off", EnStrings.PHOTO_CAMERA_DENIED_TITLE)
        assertEquals(
            androidPlace(
                "Autorisez l’appareil photo pour Pocket Nutrition dans Réglages pour photographier un repas. " +
                    "Vous pouvez toujours choisir une photo dans votre photothèque.",
                "dans Réglages", "dans les paramètres de l’application",
            ),
            FrStrings.PHOTO_CAMERA_DENIED_BODY,
        )
        assertEquals(
            androidPlace(
                "Allow camera access for Pocket Nutrition in Settings to photograph a meal. " +
                    "You can still choose a photo from your library.",
                "in Settings", "in the app's settings",
            ),
            EnStrings.PHOTO_CAMERA_DENIED_BODY,
        )
    }

    @Test
    fun `the barcode scanner's camera refusal reads as on iOS, with Android's name for its settings`() {
        assertEquals(
            androidPlace(
                "L’accès à l’appareil photo a été refusé. Ouvrez les réglages pour l’autoriser.",
                "les réglages", "les paramètres",
            ),
            FrStrings.SCAN_SETTINGS_BODY,
        )
        assertEquals("Camera access was denied. Open Settings to allow it.", EnStrings.SCAN_SETTINGS_BODY)
    }

    @Test
    fun `every dialog that leads to the system settings names them the way Android does`() {
        // Android's French Settings app is "Paramètres"; iOS's "Réglages" is the iPhone's word.
        assertEquals("Ouvrir les paramètres", FrStrings.SCAN_SETTINGS_OPEN)
        assertEquals(FrStrings.SCAN_SETTINGS_OPEN, FrStrings.MIC_SETTINGS_OPEN)
        assertEquals("Open settings", EnStrings.SCAN_SETTINGS_OPEN)
        assertEquals(EnStrings.SCAN_SETTINGS_OPEN, EnStrings.MIC_SETTINGS_OPEN)
    }

    @Test
    fun `the empty journal's privacy line is iOS's, vault or not`() {
        assertEquals(
            "Vos repas sont enregistrés sur cet appareil. Avec un compte coffre-fort, une copie chiffrée y est aussi conservée.",
            FrStrings.JOURNAL_PRIVACY,
        )
        assertEquals(
            "Your meals are stored on this device. With a vault account, an encrypted copy is kept there too.",
            EnStrings.JOURNAL_PRIVACY,
        )
    }
}
