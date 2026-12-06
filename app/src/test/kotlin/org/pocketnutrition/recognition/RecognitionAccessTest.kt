// SPDX-License-Identifier: MPL-2.0
package org.pocketnutrition.recognition

import java.io.File
import java.nio.file.Files
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The recognition server's allow-list (website#232): the advisory `GET /access` closes only on an explicit "no",
 * and a capture refused at upload with 403 `account_not_allowed` ends for good, its file released.
 */
class RecognitionAccessTest {

    // ---- GET /access ----

    @Test
    fun `only a 200 saying allowed false closes`() {
        assertEquals(RecognitionAccess.CLOSED, classifyAccessCheck(200, """{"allowed": false}"""))
        assertEquals(RecognitionAccess.CLOSED, classifyAccessCheck(200, """{"allowed":false,"extra":1}"""))
    }

    @Test
    fun `allowed true goes ahead`() {
        assertEquals(RecognitionAccess.OPEN, classifyAccessCheck(200, """{"allowed": true}"""))
    }

    @Test
    fun `every other status goes ahead, whatever the body says`() {
        listOf(401, 404, 405, 422, 429, 500, 502, 503, 301, 403).forEach { status ->
            assertEquals("$status", RecognitionAccess.OPEN, classifyAccessCheck(status, """{"allowed": false}"""))
        }
    }

    @Test
    fun `a body that is not the expected JSON goes ahead`() {
        listOf("", "not json", "[]", "null", "{}", """{"allowed": "false"}""", """{"allowed": null}""",
            """{"allowed": 0}""", """{"allowed": {"x": false}}""", "<html>closed</html>").forEach { body ->
            assertEquals(body, RecognitionAccess.OPEN, classifyAccessCheck(200, body))
        }
    }

    @Test
    fun `a server with a shared key is never asked`() {
        assertFalse(needsAccessCheck(RecognitionConfig("https://self.example", "k3y")))
        assertTrue(needsAccessCheck(RecognitionConfig(DEFAULT_RECOGNITION_URL, null)))
    }

    // ---- POST /captures refused ----

    @Test
    fun `the refusal is the 403 with its code, never the text`() {
        val refusal = """{"detail": "recognition is not open to this account", "code": "account_not_allowed"}"""
        assertTrue(isAccountNotAllowed(403, refusal))
        assertTrue(isAccountNotAllowed(403, """{"code": "account_not_allowed"}"""))
        assertFalse("another status", isAccountNotAllowed(401, refusal))
        assertFalse("no code", isAccountNotAllowed(403, """{"detail": "recognition is not open to this account"}"""))
        assertFalse("another code", isAccountNotAllowed(403, """{"code": "forbidden"}"""))
        assertFalse("not JSON", isAccountNotAllowed(403, "account_not_allowed"))
        assertFalse("empty", isAccountNotAllowed(403, ""))
    }

    @Test
    fun `the refusal classifies as not allowed, any other 403 stays rejected`() {
        assertEquals(UploadFailure.NOT_ALLOWED, classifyUploadFailure(RecognitionException.AccountNotAllowed))
        assertEquals(UploadFailure.REJECTED, classifyUploadFailure(RecognitionException.BadStatus(403)))
        assertFalse(UploadFailure.NOT_ALLOWED.retriesAutomatically)
    }

    @Test
    fun `a refused capture ends for good with its file released`() {
        val refused = Entry.pendingUpload("e1", 1_000L, "e1.jpg").uploadFailed(UploadFailure.NOT_ALLOWED)
        assertEquals(EntryState.UNRECOVERABLE, refused.state)
        assertEquals(EntryIssue.NOT_ALLOWED, refused.issue)
        assertNull(refused.audioFile)
        assertNull(refused.ticketId)
        assertNull(refused.vaultRecordId)
        assertTrue("still a photo once the file is gone", refused.isPhoto)
    }

    @Test
    fun `a refused capture can never be sent again and needs nothing from the network`() {
        val refused = Entry.pendingUpload("e1", 1_000L, "e1.m4a").notAllowed()
        assertEquals(refused, refused.retryRequested())
        assertFalse(refused.needsNetwork)
        assertEquals(EntryIssue.NOT_ALLOWED, refused.audioLost().issue)
    }

    @Test
    fun `the driver ends a refused upload at once, without retrying`() {
        val updates = mutableListOf<Entry>()
        var uploads = 0
        var pauses = 0
        runBlocking {
            driveEntry(
                start = Entry.pendingUpload("e1", 1_000L, "e1.m4a"),
                upload = {
                    uploads++
                    throw RecognitionException.AccountNotAllowed
                },
                fetch = { _, _, _ -> error("a refused capture has no ticket to follow") },
                afterReady = {},
                onUpdate = { updates += it; true },
                onOffline = {},
                onUnauthorized = {},
                reload = { updates.lastOrNull() ?: it },
                pause = { pauses++ },
            )
        }
        assertEquals(1, uploads)
        assertEquals(0, pauses)
        val last = updates.last()
        assertEquals(EntryState.UNRECOVERABLE, last.state)
        assertEquals(EntryIssue.NOT_ALLOWED, last.issue)
        assertNull(last.audioFile)
    }

    @Test
    fun `saving a refused capture deletes its file from the phone`() {
        val dir = Files.createTempDirectory("refused").toFile()
        val audio = File(dir, "audio")
        val store = EntryStore(File(dir, "recognition_entries.json"), audio)
        val pending = Entry.pendingUpload("e1", 1_000L, "e1.jpg")
        File(audio, "e1.jpg").writeBytes(ByteArray(10))
        assertTrue(store.upsert(pending))
        assertTrue(store.upsert(pending.notAllowed()))
        assertFalse(File(audio, "e1.jpg").exists())
        assertEquals(EntryIssue.NOT_ALLOWED, store.find("e1")?.issue)
        dir.deleteRecursively()
    }
}
