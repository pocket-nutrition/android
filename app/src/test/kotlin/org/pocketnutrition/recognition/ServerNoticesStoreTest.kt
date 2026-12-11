// SPDX-License-Identifier: MPL-2.0
package org.pocketnutrition.recognition

import java.io.File
import java.nio.file.Files
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ServerNoticesStoreTest {
    private val dir: File = Files.createTempDirectory("notices").toFile()
    private val file = File(dir, ServerNotices.FILE_NAME)
    private val config = RecognitionConfig("https://reco.example.org", null)
    private var now = 1_000_000L
    private val asked = mutableListOf<Pair<String, String?>>()
    private var answer: NoticesFetch = NoticesFetch.Nothing

    private fun store() = ServerNoticesStore(file, clock = { now }) { cfg, language, etag ->
        asked += "${cfg.baseUrl}|$language" to etag
        answer
    }

    private fun fresh(vararg ids: Long, etag: String? = "e1") = NoticesFetch.Fresh(
        NoticesResponse(ServerCard(name = "Reco"), ids.map { ServerNotice(it, title = "t", body = "b") }),
        etag,
    )

    @After
    fun cleanUp() {
        dir.deleteRecursively()
    }

    @Test
    fun `the add screen asks once, then not again within the interval`() = runBlocking {
        val store = store()
        answer = fresh(1)
        store.refresh(config, force = false, language = "fr")
        now += NOTICES_REFRESH_INTERVAL_MS - 1
        store.refresh(config, force = false, language = "fr")
        assertEquals(1, asked.size)
        now += 1
        store.refresh(config, force = false, language = "fr")
        assertEquals(2, asked.size)
        assertEquals("e1", asked.last().second)
    }

    @Test
    fun `adding or turning on a server asks whatever the age`() = runBlocking {
        val store = store()
        answer = fresh(1)
        store.refresh(config, force = true, language = "fr")
        store.refresh(config, force = true, language = "fr")
        assertEquals(2, asked.size)
    }

    @Test
    fun `a dismissal and the cache survive a restart`() = runBlocking {
        val first = store()
        answer = fresh(1, 2)
        first.refresh(config, force = true, language = "fr")
        assertEquals(2L, first.entryFor(config.baseUrl)?.noticeToShow?.id)
        first.dismiss(config.baseUrl, 2)
        assertNull(first.entryFor(config.baseUrl)?.noticeToShow)

        val second = store()
        second.ensureLoaded()
        val entry = second.entryFor("https://reco.example.org/")
        assertEquals("Reco", entry?.card?.name)
        assertNull(entry?.noticeToShow)
        assertEquals(2L, entry?.seenId)
    }

    @Test
    fun `each server address has its own cache and seen id`() = runBlocking {
        val store = store()
        answer = fresh(5)
        store.refresh(config, force = true, language = "fr")
        store.dismiss(config.baseUrl, 5)
        val other = RecognitionConfig("https://other.example.org", null)
        store.refresh(other, force = true, language = "fr")
        assertNull(store.entryFor(config.baseUrl)?.noticeToShow)
        assertEquals(5L, store.entryFor(other.baseUrl)?.noticeToShow?.id)
    }

    @Test
    fun `a server that stops answering shows nothing`() = runBlocking {
        val store = store()
        answer = fresh(1)
        store.refresh(config, force = true, language = "fr")
        answer = NoticesFetch.Nothing
        store.refresh(config, force = true, language = "fr")
        assertNull(store.entryFor(config.baseUrl)?.card)
        assertNull(store.entryFor(config.baseUrl)?.noticeToShow)
    }

    @Test
    fun `an unreadable file is an empty cache`() = runBlocking {
        file.writeText("{ broken")
        val store = store()
        store.ensureLoaded()
        assertNull(store.entryFor(config.baseUrl))
    }
}
