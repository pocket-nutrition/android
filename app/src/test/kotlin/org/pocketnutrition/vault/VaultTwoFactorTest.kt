// SPDX-License-Identifier: MPL-2.0
package org.pocketnutrition.vault

import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Turning two-factor login on and off from a linked phone, as iOS's `VaultSecurityModel`. */
class VaultTwoFactorTest {

    private val server = FakeVaultServer()
    private val passphrase = "correct horse battery staple"

    private fun linked(): VaultAccountModel = runBlocking {
        val model = VaultAccountModel(
            deviceLabel = "Pixel test",
            makeServer = { server },
            crypto = { testCrypto },
            sessions = VaultSessionStore(MemorySecretStore()),
        )
        model.checkServer("https://vault.example.org")
        model.prepareAccount("alice", passphrase, passphrase)
        model.registerPreparedAccount()
        model
    }

    @Test
    fun `setting up asks the passphrase, then the first code, then shows the recovery codes once`() = runBlocking {
        val model = linked()
        model.loadTwoFactor()
        assertEquals(VaultTwoFactorStatus(enabled = false, recoveryCodesLeft = 0), model.twoFactor)

        model.startTwoFactorSetup(passphrase)
        val setup = (model.twoFactorStep as VaultAccountModel.TwoFactorStep.Confirming).setup
        assertEquals("JBSW Y3DP EHPK 3PXP JBSW Y3DP EHPK 3PXP", setup.groupedSecret)

        model.confirmTwoFactor(" 123 456 ")
        assertNull(model.error)
        val codes = (model.twoFactorStep as VaultAccountModel.TwoFactorStep.ShowingRecoveryCodes).codes
        assertEquals(3, codes.size)
        assertEquals(VaultTwoFactorStatus(enabled = true, recoveryCodesLeft = 3), model.twoFactor)
        assertEquals(TOTP_CODE, server.accounts.getValue("alice").totpCode)

        model.finishTwoFactorStep()
        assertEquals(VaultAccountModel.TwoFactorStep.Idle, model.twoFactorStep)
    }

    @Test
    fun `a wrong passphrase or a wrong code is said as such`() = runBlocking {
        val model = linked()
        model.startTwoFactorSetup("not the passphrase")
        assertEquals(VaultAccountError.InvalidCredentials, model.error)
        assertEquals(VaultAccountModel.TwoFactorStep.Idle, model.twoFactorStep)

        model.startTwoFactorSetup(passphrase)
        model.confirmTwoFactor("654321")
        assertEquals(VaultAccountError.InvalidTwoFactor, model.error)
        model.confirmTwoFactor("not a code")
        assertEquals(VaultAccountError.InvalidTwoFactor, model.error)
        assertTrue(model.twoFactorStep is VaultAccountModel.TwoFactorStep.Confirming)
    }

    @Test
    fun `turning it off takes the passphrase and a code, or a recovery code`() = runBlocking {
        val model = linked()
        model.startTwoFactorSetup(passphrase)
        model.confirmTwoFactor(TOTP_CODE)
        model.finishTwoFactorStep()

        model.disableTwoFactor(passphrase, "zzzz-zzzz-zzzz")
        assertEquals(VaultAccountError.InvalidTwoFactor, model.error)
        model.disableTwoFactor(passphrase, "AAAA-BBBB-CCCC")
        assertNull(model.error)
        assertEquals(VaultTwoFactorStatus(enabled = false, recoveryCodesLeft = 0), model.twoFactor)
        assertNull(server.accounts.getValue("alice").totpCode)
    }

    @Test
    fun `turned on from another device meanwhile, the screen is said to be out of date`() = runBlocking {
        val model = linked()
        server.accounts.getValue("alice").totpCode = TOTP_CODE

        model.startTwoFactorSetup(passphrase)

        assertEquals(VaultAccountError.TwoFactorStateChanged, model.error)
    }

    @Test
    fun `a revoked phone is told it is no longer logged in`() = runBlocking {
        val model = linked()
        server.keys.clear()

        model.loadTwoFactor()

        assertEquals(VaultAccountError.DeviceRevoked, model.error)
        assertFalse(model.twoFactor?.enabled == true)
    }
}
