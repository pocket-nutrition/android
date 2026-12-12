// SPDX-License-Identifier: MPL-2.0
package org.pocketnutrition.ui.servers

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.pocketnutrition.api.PocketNutritionApi
import org.pocketnutrition.recognition.DEFAULT_RECOGNITION_URL
import org.pocketnutrition.ui.showsCaptureVaultLock

class ServersStatusTest {

    @Test
    fun `the official addresses are official, whatever their trailing slash or case`() {
        assertEquals(ServerStatus.OFFICIAL, nutritionStatus(PocketNutritionApi.DEFAULT_BASE_URL))
        assertEquals(ServerStatus.OFFICIAL, nutritionStatus("https://API.pocketnutrition.org/"))
        assertEquals(ServerStatus.OFFICIAL, recognitionStatus(DEFAULT_RECOGNITION_URL))
        assertEquals(ServerStatus.OFFICIAL, recognitionStatus("$DEFAULT_RECOGNITION_URL/"))
    }

    @Test
    fun `any other address is custom`() {
        assertEquals(ServerStatus.CUSTOM, nutritionStatus("http://192.168.1.5:8080"))
        assertEquals(ServerStatus.CUSTOM, recognitionStatus("https://reco.example.org"))
        // Each server is compared with its own official address, not the other's.
        assertEquals(ServerStatus.CUSTOM, nutritionStatus(DEFAULT_RECOGNITION_URL))
        assertEquals(ServerStatus.CUSTOM, recognitionStatus(PocketNutritionApi.DEFAULT_BASE_URL))
    }

    @Test
    fun `the root card says official only while both addresses are official`() {
        assertTrue(usesOnlyOfficialServers(PocketNutritionApi.DEFAULT_BASE_URL, DEFAULT_RECOGNITION_URL))
        assertFalse(usesOnlyOfficialServers("https://api.example.org", DEFAULT_RECOGNITION_URL))
        assertFalse(usesOnlyOfficialServers(PocketNutritionApi.DEFAULT_BASE_URL, "https://reco.example.org"))
        assertFalse(usesOnlyOfficialServers("https://api.example.org", "https://reco.example.org"))
    }

    @Test
    fun `the vault row is off without a session, locked behind biometrics, else on`() {
        assertEquals(VaultRowStatus.OFF, vaultRowStatus(linked = false, screensLocked = false))
        // The lock only applies to a session: none, and the row is off.
        assertEquals(VaultRowStatus.OFF, vaultRowStatus(linked = false, screensLocked = true))
        assertEquals(VaultRowStatus.ON, vaultRowStatus(linked = true, screensLocked = false))
        assertEquals(VaultRowStatus.LOCKED, vaultRowStatus(linked = true, screensLocked = true))
    }

    @Test
    fun `recognition needs the vault whatever its server, by the add screen's own test`() {
        // No vault: the add screen locks its tiles, and the row says so in place of its status.
        val noVault = showsCaptureVaultLock(false)
        assertEquals(RecognitionRowStatus.NeedsVault, recognitionRowStatus(noVault, DEFAULT_RECOGNITION_URL))
        assertEquals(RecognitionRowStatus.NeedsVault, recognitionRowStatus(noVault, "https://reco.example.org"))
        // A vault: the address status.
        val linked = showsCaptureVaultLock(true)
        assertEquals(RecognitionRowStatus.Address(ServerStatus.OFFICIAL), recognitionRowStatus(linked, DEFAULT_RECOGNITION_URL))
        assertEquals(RecognitionRowStatus.Address(ServerStatus.CUSTOM), recognitionRowStatus(linked, "https://reco.example.org"))
        // Still reading the session: never the lock, so it does not flash for a person with an account.
        assertEquals(RecognitionRowStatus.Address(ServerStatus.OFFICIAL), recognitionRowStatus(showsCaptureVaultLock(null), DEFAULT_RECOGNITION_URL))
    }

    @Test
    fun `the vault row shows the linked vault's host, else the official vault's`() {
        assertEquals("vault.pocketnutrition.org", vaultRowHost(null))
        assertEquals("vault.example.org", vaultRowHost("https://vault.example.org"))
        assertEquals("vault.example.org", vaultRowHost("https://vault.example.org:8443/v1"))
    }

    @Test
    fun `an address shows as its host`() {
        assertEquals("api.pocketnutrition.org", displayHost(PocketNutritionApi.DEFAULT_BASE_URL))
        assertEquals("reco.example.org", displayHost("https://reco.example.org:8443/base"))
    }
}
