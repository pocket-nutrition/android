// SPDX-License-Identifier: MPL-2.0
package org.pocketnutrition.ui

import org.junit.Assert.assertEquals
import org.junit.Test
import org.pocketnutrition.ui.vault.VaultEn
import org.pocketnutrition.ui.vault.VaultFr

/** The new kit after a passphrase change says what iOS `vaultResetDoneBody` says, by count of devices. */
class VaultResetWordingTest {
    @Test
    fun `the new kit counts the devices that were logged out`() {
        assertEquals(
            "Votre phrase secrète a été remplacée. Aucun autre appareil n’était connecté. Enregistrez ce kit avant de quitter cet écran.",
            VaultFr.resetKitBody(0),
        )
        assertEquals(
            "Votre phrase secrète a été remplacée. 1 autre appareil a été déconnecté. Enregistrez ce kit avant de quitter cet écran.",
            VaultFr.resetKitBody(1),
        )
        assertEquals(
            "Votre phrase secrète a été remplacée. 3 autres appareils ont été déconnectés. Enregistrez ce kit avant de quitter cet écran.",
            VaultFr.resetKitBody(3),
        )
        assertEquals("Your passphrase was replaced. No other device was logged in. Save this kit before you leave this screen.", VaultEn.resetKitBody(0))
        assertEquals("Your passphrase was replaced. 1 other device was logged out. Save this kit before you leave this screen.", VaultEn.resetKitBody(1))
        assertEquals("Your passphrase was replaced. 2 other devices were logged out. Save this kit before you leave this screen.", VaultEn.resetKitBody(2))
    }

    @Test
    fun `the change lists the same four effects as iOS`() {
        assertEquals(4, VaultFr.resetEffects.size)
        assertEquals(4, VaultEn.resetEffects.size)
    }
}
