// SPDX-License-Identifier: MPL-2.0
package org.pocketnutrition.recognition

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.builtins.MapSerializer
import kotlinx.serialization.builtins.serializer
import org.pocketnutrition.api.LanguageSettings

/**
 * The last answer of each recognition server to `GET /notices`, and the highest message id dismissed on this
 * phone, per server address, on disk. The add-meal screen and the settings read it without any network call;
 * it is refreshed only when a server is added or turned on ([refresh] with `force`) and, at most once per
 * [NOTICES_REFRESH_INTERVAL_MS], when the add-meal screen opens. Never at launch.
 *
 * Backed by Compose state, so a refresh or a dismissal redraws whatever shows the entry.
 */
class ServerNoticesStore(
    private val file: File,
    private val clock: () -> Long = System::currentTimeMillis,
    private val fetch: suspend (RecognitionConfig, language: String, etag: String?) -> NoticesFetch = RecognitionApi::fetchNotices,
) {
    private val serializer = MapSerializer(String.serializer(), ServerNoticesEntry.serializer())
    private val mutex = Mutex()
    private var loaded = false

    var entries: Map<String, ServerNoticesEntry> by mutableStateOf(emptyMap())
        private set

    /** What is kept for [baseUrl], or null before anything was asked or the disk copy was read. */
    fun entryFor(baseUrl: String): ServerNoticesEntry? = entries[noticesServerKey(baseUrl)]

    /** Reads the disk copy once, off the main thread. */
    suspend fun ensureLoaded() = mutex.withLock { loadLocked() }

    /**
     * Asks [config]'s server, in [language], when [force] (a server was just added or turned on) or when the last
     * ask is due again. Never throws for a server or network failure: that leaves nothing to show.
     */
    suspend fun refresh(config: RecognitionConfig, force: Boolean, language: String = LanguageSettings.effective) {
        val key = noticesServerKey(config.baseUrl)
        val before = mutex.withLock {
            loadLocked()
            entries[key] ?: ServerNoticesEntry()
        }
        if (!force && !isNoticesFetchDue(before.fetchedAtMs, before.language, clock(), language)) return
        val outcome = fetch(config, language, before.etagFor(language))
        mutex.withLock {
            // Re-read: a dismissal may have landed while the request was out.
            val current = entries[key] ?: ServerNoticesEntry()
            update(key, current.after(outcome, clock(), language))
        }
    }

    /** "J'ai compris": [id] and every lower id of [baseUrl]'s messages are seen on this phone. */
    suspend fun dismiss(baseUrl: String, id: Long) {
        val key = noticesServerKey(baseUrl)
        mutex.withLock {
            loadLocked()
            update(key, (entries[key] ?: ServerNoticesEntry()).dismissing(id))
        }
    }

    private suspend fun loadLocked() {
        if (loaded) return
        val fromDisk = withContext(Dispatchers.IO) { read() }
        loaded = true
        entries = fromDisk + entries
    }

    private suspend fun update(key: String, entry: ServerNoticesEntry) {
        val next = entries + (key to entry)
        entries = next
        withContext(Dispatchers.IO) { write(next) }
    }

    private fun read(): Map<String, ServerNoticesEntry> =
        if (!file.exists()) emptyMap() else runCatching { recognitionJson.decodeFromString(serializer, file.readText()) }.getOrDefault(emptyMap())

    private fun write(value: Map<String, ServerNoticesEntry>) {
        file.parentFile?.mkdirs()
        val temporary = File(file.parentFile, "${file.name}.tmp")
        val _ = runCatching {
            temporary.writeText(recognitionJson.encodeToString(serializer, value))
            temporary.renameTo(file)
        }
    }
}

/**
 * The app's one [ServerNoticesStore]. [init] must run once from MainActivity.onCreate, the same explicit pattern
 * as [RecognitionSettings]; before it, nothing is kept and nothing is asked.
 */
object ServerNotices {
    const val FILE_NAME = "server_notices.json"

    var store: ServerNoticesStore? = null
        private set

    fun init(filesDir: File) {
        if (store != null) return
        store = ServerNoticesStore(File(filesDir, FILE_NAME))
    }
}
