// SPDX-License-Identifier: MPL-2.0
package org.pocketnutrition.vault

import java.time.Instant
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** The linked devices on the vault screen, as iOS's `VaultSecurityModel.loadDevices` / `revokeDevice`. */
class VaultDevicesTest {

    private val server = FakeVaultServer()
    private val sessions = VaultSessionStore(MemorySecretStore())
    private val passphrase = "correct horse battery staple"

    private fun model() = VaultAccountModel(
        deviceLabel = "Pixel test",
        makeServer = { server },
        crypto = { testCrypto },
        sessions = sessions,
    )

    /** This phone, linked; then a second device logs in to the same account. */
    private fun linkedWithAnotherDevice(): VaultAccountModel = runBlocking {
        val model = model()
        model.checkServer("https://vault.example.org")
        model.prepareAccount("alice", passphrase, passphrase)
        model.registerPreparedAccount()
        val account = server.accounts.getValue("alice")
        server.login(VaultLoginRequest.of("alice", account.authHash, "iPhone", null))
        model
    }

    @Test
    fun `the list shows the account's active devices and knows which one is this phone`() = runBlocking {
        val model = linkedWithAnotherDevice()

        model.loadDevices()

        assertNull(model.error)
        assertEquals(listOf("Pixel test", "iPhone"), model.devices.map { it.label })
        assertEquals(model.devices.first().id, model.currentDeviceId)
    }

    @Test
    fun `revoking another device removes it from the list and stops its key`() = runBlocking {
        val model = linkedWithAnotherDevice()
        model.loadDevices()
        val other = model.devices.single { it.id != model.currentDeviceId }

        model.revokeDevice(other.id)

        assertNull(model.error)
        assertEquals(listOf(model.currentDeviceId), model.devices.map { it.id })
        assertFalse(server.devices.getValue(other.id).apiKey in server.keys)
        // Loaded again, the revoked key is left out.
        model.loadDevices()
        assertEquals(1, model.devices.size)
    }

    @Test
    fun `this phone's own key is never revoked from the list`() = runBlocking {
        val model = linkedWithAnotherDevice()
        model.loadDevices()

        model.revokeDevice(checkNotNull(model.currentDeviceId))

        assertTrue(model.linkedSession!!.apiKey in server.keys)
        assertEquals(2, model.devices.size)
    }

    @Test
    fun `offline, the list says so`() = runBlocking {
        val model = linkedWithAnotherDevice()
        server.offline = true

        model.loadDevices()

        assertEquals(VaultAccountError.Offline, model.error)
    }

    @Test
    fun `the server's timestamps are read with or without fraction and offset`() {
        val expected = Instant.parse("2026-11-30T10:00:00Z")
        assertEquals(expected, parseVaultTimestamp("2026-11-30T10:00:00Z"))
        assertEquals(expected, parseVaultTimestamp("2026-11-30T10:00:00+00:00"))
        assertEquals(expected.plusNanos(123_456_000), parseVaultTimestamp("2026-11-30T10:00:00.123456Z"))
        assertEquals(expected.plusNanos(123_456_000), parseVaultTimestamp("2026-11-30T10:00:00.123456"))
        assertNull(parseVaultTimestamp("yesterday"))
    }

    @Test
    fun `a device listed by the server decodes, revoked or not`() {
        val json = """[{"id":"k1","role":"owner","label":"Pixel","created_at":"2026-11-30T10:00:00.5+00:00","revoked_at":null},
            {"id":"k2","role":"owner","label":"","created_at":"2026-11-29T10:00:00","revoked_at":"2026-11-30T10:00:00"}]"""
        val devices = vaultJson.decodeFromString(kotlinx.serialization.builtins.ListSerializer(VaultDevice.serializer()), json)
        assertEquals(listOf(true, false), devices.map { it.isActive })
        assertEquals(Instant.parse("2026-11-29T10:00:00Z"), devices[1].createdInstant)
    }
}
