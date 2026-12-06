// SPDX-License-Identifier: MPL-2.0
package org.pocketnutrition.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** The microphone and the camera of the meal builder, with and without a vault account. */
class CaptureTapTest {

    @Test
    fun `without a vault account a tap explains the vault, and the buttons show a lock`() {
        assertEquals(CaptureTap.EXPLAIN_VAULT, captureTap(vaultLinked = false))
        assertTrue(showsCaptureVaultLock(vaultLinked = false))
    }

    @Test
    fun `with a vault account a tap captures, with no lock`() {
        assertEquals(CaptureTap.CAPTURE, captureTap(vaultLinked = true))
        assertFalse(showsCaptureVaultLock(vaultLinked = true))
    }

    @Test
    fun `nothing happens and no lock shows until the session has been read`() {
        // Explaining the vault to a person who has an account, because the tap came early, would be
        // wrong; so would recording a clip that may have nowhere to go.
        assertEquals(CaptureTap.WAIT, captureTap(vaultLinked = null))
        assertFalse(showsCaptureVaultLock(vaultLinked = null))
    }
}

/** The camera of the meal builder: the vault first, then the explainer once, then camera or library. */
class PhotoTapTest {

    @Test
    fun `the first photo is explained before the source menu`() {
        assertEquals(PhotoTap.EXPLAIN, photoTap(vaultLinked = true, explained = false))
    }

    @Test
    fun `once explained the source menu opens straight away`() {
        assertEquals(PhotoTap.CHOOSE_SOURCE, photoTap(vaultLinked = true, explained = true))
    }

    @Test
    fun `without a vault account the vault is explained, photo explained or not`() {
        assertEquals(PhotoTap.EXPLAIN_VAULT, photoTap(vaultLinked = false, explained = false))
        assertEquals(PhotoTap.EXPLAIN_VAULT, photoTap(vaultLinked = false, explained = true))
    }

    @Test
    fun `a tap does nothing until the session has been read`() {
        assertEquals(PhotoTap.WAIT, photoTap(vaultLinked = null, explained = false))
    }
}
