// SPDX-License-Identifier: MPL-2.0
package org.pocketnutrition.vault

import org.junit.Assert.assertEquals
import org.junit.Test

/** The emergency kit's server line must lead back to the same server, port and path included. */
class VaultAddressLabelTest {
    @Test
    fun `a self-hosted address keeps its port`() {
        assertEquals("192.168.1.84:8444", vaultAddressLabel("https://192.168.1.84:8444"))
        assertEquals("192.168.1.84:8444", vaultAddressLabel(" https://192.168.1.84:8444/ "))
        assertEquals("[::1]:8444", vaultAddressLabel("https://[::1]:8444"))
    }

    @Test
    fun `the official vault and the default port read as the host alone`() {
        assertEquals("vault.pocketnutrition.org", vaultAddressLabel(VaultProtocol.DEFAULT_SERVER_URL))
        assertEquals("example.org", vaultAddressLabel("https://example.org:443/"))
    }

    @Test
    fun `a vault under a path keeps the path`() {
        assertEquals("example.org:8444/vault", vaultAddressLabel("https://example.org:8444/vault/"))
    }

    @Test
    fun `an address with no host is shown as typed`() {
        assertEquals("not a url", vaultAddressLabel("not a url"))
    }
}
