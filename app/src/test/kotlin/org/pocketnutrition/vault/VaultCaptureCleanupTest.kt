// SPDX-License-Identifier: MPL-2.0
package org.pocketnutrition.vault

import java.io.File
import java.nio.file.Files
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.pocketnutrition.recognition.CaptureCleanupState
import org.pocketnutrition.recognition.RETENTION_MS
import org.pocketnutrition.recognition.vaultTimestampMs

/**
 * The capture-record cleanup against a fake vault: which records go, from the start of the feed,
 * and how a pass survives offline, a write race and a record already gone. iOS `VaultCaptureCleanup` cases.
 */
class VaultCaptureCleanupTest {

    private val server = FakeVaultServer(pageSize = 2)
    private val keys = testCrypto.createAccount("correct horse battery staple").keys
    private val session: VaultStoredSession = runBlocking {
        val reply = server.register(VaultRegisterRequest("alice", testCrypto.newKdf(), "aGFzaA==", "{}", "test"))
        VaultStoredSession.of("https://v.example", "alice", reply.accountId, reply.apiKey, reply.keyId, testCrypto.newKdf(), keys)
    }
    private val account get() = session.accountId
    private val stored get() = server.accounts.getValue("alice").records

    private val now = checkNotNull(vaultTimestampMs("2026-12-05T22:41:46Z"))
    private val freshStamp = "2026-12-05T20:00:00.123456Z"

    private val mealId = "11111111-1111-4111-8111-111111111111"
    private val collectedId = "22222222-2222-4222-8222-222222222222"
    private val sealedId = "33333333-3333-4333-8333-333333333333"
    private val readyId = "44444444-4444-4444-8444-444444444444"

    private fun pass(state: CaptureCleanupState, awaiting: Set<String> = emptySet()) =
        runBlocking { VaultCaptureCleanup(session, server).run(state, awaiting, now) }

    private fun isTombstone(id: String) = stored.getValue(id).deleted

    @Test
    fun `a collected record is deleted on the first pass, read from the start of the feed, and meals are untouched`() {
        server.writeAsOtherDevice(account, keys.userKey, mealId, "meal", """{"v":2}""")
        server.writeCapture(account, collectedId, VaultProtocol.USER_KEY_ID, freshStamp)
        server.writeCapture(account, sealedId, VaultProtocol.INBOX_KEY_ID, freshStamp)
        val mealBefore = stored.getValue(mealId)

        val result = pass(CaptureCleanupState(account))

        assertNull(result.failure)
        assertEquals(setOf(collectedId), result.deleted)
        assertTrue(isTombstone(collectedId))
        assertEquals(2, stored.getValue(collectedId).revision)
        // A sealed, fresh record unknown here may be another phone's: kept.
        assertFalse(isTombstone(sealedId))
        assertEquals(setOf(sealedId), result.state.seen.keys)
        assertEquals(mealBefore, stored.getValue(mealId))
        assertEquals(3L, result.state.cursor)
    }

    @Test
    fun `the record of an entry still waiting to be imported is kept`() {
        server.writeCapture(account, readyId, VaultProtocol.USER_KEY_ID, freshStamp)
        val result = pass(CaptureCleanupState(account), awaiting = setOf(readyId))
        assertTrue(result.deleted.isEmpty())
        assertFalse(isTombstone(readyId))
        // Imported later: discarded, it goes at the next pass.
        val next = pass(result.state.discard(readyId, now), awaiting = emptySet())
        assertEquals(setOf(readyId), next.deleted)
        assertTrue(isTombstone(readyId))
    }

    @Test
    fun `a sealed record whose capture was discarded here is deleted`() {
        server.writeCapture(account, sealedId, VaultProtocol.INBOX_KEY_ID, freshStamp)
        val result = pass(CaptureCleanupState(account).discard(sealedId, now))
        assertEquals(setOf(sealedId), result.deleted)
        assertTrue(isTombstone(sealedId))
        assertTrue(result.state.discarded.isEmpty())
        assertTrue(result.state.seen.isEmpty())
    }

    @Test
    fun `a sealed record older than the window is deleted, by the server's timestamp`() {
        server.writeCapture(account, sealedId, VaultProtocol.INBOX_KEY_ID, "2026-11-27T22:41:45+00:00")
        assertTrue(now - checkNotNull(vaultTimestampMs("2026-11-27T22:41:45+00:00")) > RETENTION_MS)
        assertEquals(setOf(sealedId), pass(CaptureCleanupState(account)).deleted)
    }

    @Test
    fun `offline, a discard is kept for the next pass`() {
        server.writeCapture(account, sealedId, VaultProtocol.INBOX_KEY_ID, freshStamp)
        val file = File(Files.createTempDirectory("capture-cleanup").toFile(), "captures_vault_sync.json")
        val cleaner = CaptureRecordCleaner(CaptureCleanupStateFile(file), { session }, { emptySet() }, { now })
        cleaner.discard(sealedId)

        server.offline = true
        runBlocking { cleaner.afterSync(session, server) }
        assertFalse(isTombstone(sealedId))
        // Kept on disk too: a relaunch still knows.
        assertEquals(setOf(sealedId), CaptureCleanupStateFile(file).load()?.discarded?.keys)

        server.offline = false
        runBlocking { cleaner.afterSync(session, server) }
        assertTrue(isTombstone(sealedId))
        assertEquals(emptyMap<String, Long>(), CaptureCleanupStateFile(file).load()?.discarded)
    }

    @Test
    fun `a record written meanwhile (409) is left for the next pass, which deletes its new revision`() {
        server.writeCapture(account, sealedId, VaultProtocol.INBOX_KEY_ID, freshStamp)
        var raced = false
        server.beforeWrite = { id ->
            if (!raced && id == sealedId) {
                raced = true
                server.writeCapture(account, sealedId, VaultProtocol.USER_KEY_ID, freshStamp) // another phone collects it
            }
        }
        val first = pass(CaptureCleanupState(account).discard(sealedId, now))
        assertNull(first.failure)
        assertTrue(first.deleted.isEmpty())
        assertFalse(isTombstone(sealedId))
        assertEquals(setOf(sealedId), first.state.discarded.keys)

        val second = pass(first.state)
        assertEquals(setOf(sealedId), second.deleted)
        assertTrue(isTombstone(sealedId))
        assertEquals(3, stored.getValue(sealedId).revision)
    }

    @Test
    fun `a record already gone (404) counts as deleted`() {
        server.writeCapture(account, collectedId, VaultProtocol.USER_KEY_ID, freshStamp)
        server.beforeWrite = { id -> stored.remove(id) }
        val result = pass(CaptureCleanupState(account))
        assertNull(result.failure)
        assertEquals(setOf(collectedId), result.deleted)
        assertTrue(result.state.seen.isEmpty())
    }

    @Test
    fun `a tombstone in the feed forgets the record and its discard`() {
        server.writeCapture(account, sealedId, VaultProtocol.INBOX_KEY_ID, freshStamp)
        server.deleteAsOtherDevice(account, sealedId)
        val result = pass(CaptureCleanupState(account).discard(sealedId, now))
        assertTrue(result.deleted.isEmpty())
        assertTrue(result.state.seen.isEmpty())
        assertTrue(result.state.discarded.isEmpty())
    }

    @Test
    fun `a discard made while a pass ran survives the merge`() {
        server.writeCapture(account, collectedId, VaultProtocol.USER_KEY_ID, freshStamp)
        val snapshot = CaptureCleanupState(account).discard(collectedId, now)
        val result = pass(snapshot)
        val current = snapshot.discard(sealedId, now + 1)
        val merged = current.merging(result, snapshot)
        assertEquals(mapOf(sealedId to now + 1), merged.discarded)
        assertEquals(result.state.cursor, merged.cursor)
    }

    @Test
    fun `unlinking forgets the state, and another account starts from the beginning`() {
        server.writeCapture(account, collectedId, VaultProtocol.USER_KEY_ID, freshStamp)
        val file = File(Files.createTempDirectory("capture-cleanup").toFile(), "captures_vault_sync.json")
        val cleaner = CaptureRecordCleaner(CaptureCleanupStateFile(file), { session }, { emptySet() }, { now })
        runBlocking { cleaner.afterSync(session, server) }
        assertEquals(account, CaptureCleanupStateFile(file).load()?.accountId)
        cleaner.unlinked()
        assertFalse(file.exists())
    }

    @Test
    fun `nothing is deleted while the captures are not reliably loaded`() {
        server.writeCapture(account, collectedId, VaultProtocol.USER_KEY_ID, freshStamp)
        val file = File(Files.createTempDirectory("capture-cleanup").toFile(), "captures_vault_sync.json")
        val cleaner = CaptureRecordCleaner(CaptureCleanupStateFile(file), { session }, { null }, { now })
        runBlocking { cleaner.afterSync(session, server) }
        assertFalse(isTombstone(collectedId))
    }
}
