// SPDX-License-Identifier: MPL-2.0
package org.pocketnutrition.recognition

import java.net.URI
import java.net.URISyntaxException
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.longOrNull

// What a recognition server says about itself and to its users, from `GET /notices`: its card (name, operator,
// description, privacy policy, version) and its short messages. Everything here is written by whoever runs the
// server, so it is read defensively: plain text only, every field capped, links kept only when they are https,
// and anything malformed simply dropped. Pure, so every rule is a JVM unit test. As iOS `ServerNotices`.

/**
 * How often the add-meal screen may ask the server again. Adding or turning on a server asks at once,
 * whatever the age of the last answer.
 */
const val NOTICES_REFRESH_INTERVAL_MS = 24L * 60 * 60 * 1000

/** The server's description of itself. Every field is optional; a missing one drops its line. */
@Serializable
data class ServerCard(
    val name: String? = null,
    val operator: String? = null,
    val description: String? = null,
    @SerialName("privacy_url") val privacyUrl: String? = null,
    val version: String? = null,
) {
    /** A card with nothing to say is not shown at all, rather than as a bare title. */
    val isEmpty: Boolean get() = name == null && operator == null && description == null && privacyUrl == null && version == null
}

/** One message. [id] grows with every new message of a server; [url] is kept only when https. */
@Serializable
data class ServerNotice(
    val id: Long,
    val date: String? = null,
    val title: String,
    val body: String,
    val url: String? = null,
)

/** What one successful read of `/notices` held, after sanitising. */
@Serializable
data class NoticesResponse(
    val server: ServerCard? = null,
    val notices: List<ServerNotice> = emptyList(),
)

// Defensive caps. The server has its own, smaller ones; these only stop a misbehaving server from filling the
// screen or the disk.
internal const val MAX_NOTICE_TITLE_CHARS = 200
internal const val MAX_NOTICE_BODY_CHARS = 2_000
internal const val MAX_CARD_LINE_CHARS = 200
internal const val MAX_CARD_DESCRIPTION_CHARS = 1_000
internal const val MAX_VERSION_CHARS = 50
internal const val MAX_URL_CHARS = 2_048
/** Only the newest unseen message is ever shown, so older ones beyond this are not worth keeping. */
internal const val MAX_NOTICES_KEPT = 50

/**
 * The body of a 200 from `/notices`, or null when it is not the expected JSON object. Unknown fields are ignored;
 * a notice without a usable id, title or body is dropped on its own, without taking the others with it.
 */
fun parseNoticesResponse(body: String): NoticesResponse? {
    val root = try {
        recognitionJson.parseToJsonElement(body) as? JsonObject
    } catch (e: kotlinx.serialization.SerializationException) {
        null
    } catch (e: IllegalArgumentException) {
        null
    } ?: return null
    val server = (root["server"] as? JsonObject)?.let(::parseServerCard)?.takeUnless { it.isEmpty }
    val notices = (root["notices"] as? JsonArray).orEmpty()
        .mapNotNull { (it as? JsonObject)?.let(::parseNotice) }
        .distinctBy { it.id }
        .sortedByDescending { it.id }
        .take(MAX_NOTICES_KEPT)
    return NoticesResponse(server, notices)
}

private fun parseServerCard(card: JsonObject) = ServerCard(
    name = card.text("name", MAX_CARD_LINE_CHARS),
    operator = card.text("operator", MAX_CARD_LINE_CHARS),
    description = card.text("description", MAX_CARD_DESCRIPTION_CHARS),
    privacyUrl = httpsUrlOrNull(card.string("privacy_url")),
    version = card.text("version", MAX_VERSION_CHARS),
)

private fun parseNotice(notice: JsonObject): ServerNotice? {
    val idPrimitive = notice["id"] as? JsonPrimitive ?: return null
    if (idPrimitive.isString) return null
    val id = idPrimitive.longOrNull?.takeIf { it >= 0 } ?: return null
    val title = notice.text("title", MAX_NOTICE_TITLE_CHARS) ?: return null
    val body = notice.text("body", MAX_NOTICE_BODY_CHARS) ?: return null
    return ServerNotice(
        id = id,
        date = notice.text("date", MAX_VERSION_CHARS),
        title = title,
        body = body,
        url = httpsUrlOrNull(notice.string("url")),
    )
}

private fun JsonObject.string(key: String): String? =
    (this[key] as? JsonPrimitive)?.takeIf { it.isString }?.content

private fun JsonObject.text(key: String, maxChars: Int): String? = string(key)?.let { plainText(it, maxChars) }

/**
 * Plain text for display: control characters other than line breaks removed (no markup is ever interpreted, so
 * nothing else needs escaping), outer blank space trimmed, and at most [maxChars] characters. Null when nothing is
 * left.
 */
fun plainText(raw: String, maxChars: Int): String? {
    val cleaned = raw.replace("\r\n", "\n")
        .filter { it == '\n' || !it.isISOControl() }
        .trim()
    if (cleaned.isEmpty()) return null
    if (cleaned.length <= maxChars) return cleaned
    // Never cut a surrogate pair in half.
    val end = if (Character.isHighSurrogate(cleaned[maxChars - 1])) maxChars - 1 else maxChars
    return cleaned.substring(0, end).trimEnd() + "…"
}

/**
 * [raw] when it is an absolute https address with a host and no embedded credentials, else null: a link from a
 * server is only ever opened in the browser, and only over https.
 */
fun httpsUrlOrNull(raw: String?): String? {
    val trimmed = raw?.trim() ?: return null
    if (trimmed.isEmpty() || trimmed.length > MAX_URL_CHARS || trimmed.any { it.isWhitespace() || it.isISOControl() }) return null
    val uri = try { URI(trimmed) } catch (e: URISyntaxException) { return null }
    val isHttps = uri.scheme?.lowercase() == "https" && !uri.host.isNullOrBlank() && uri.rawUserInfo == null
    return if (isHttps) trimmed else null
}

/** The newest message not yet dismissed, if any: the one with the highest id above [seenId]. */
fun noticeToShow(notices: List<ServerNotice>, seenId: Long?): ServerNotice? =
    notices.filter { seenId == null || it.id > seenId }.maxByOrNull { it.id }

/** "J'ai compris" on [dismissedId] marks it and every lower id as seen; the seen id never goes back down. */
fun seenIdAfterDismiss(seenId: Long?, dismissedId: Long): Long = maxOf(seenId ?: dismissedId, dismissedId)

/**
 * Whether the add-meal screen should ask again: never asked, asked in another language (the answer is translated
 * by the server), at least [NOTICES_REFRESH_INTERVAL_MS] ago, or the clock has gone back since.
 */
fun isNoticesFetchDue(lastFetchMs: Long?, lastLanguage: String?, nowMs: Long, language: String): Boolean {
    if (lastFetchMs == null || lastLanguage != language) return true
    val age = nowMs - lastFetchMs
    return age < 0 || age >= NOTICES_REFRESH_INTERVAL_MS
}

/** The key the cache and the seen id are kept under: the server address, as the settings normalise it. */
fun noticesServerKey(baseUrl: String): String = normalizeRecognitionUrl(baseUrl)

/** What one ask of `/notices` came back with. */
sealed interface NoticesFetch {
    /** A 200 with the expected JSON. [etag] is sent back next time, so an unchanged answer costs a 304. */
    data class Fresh(val response: NoticesResponse, val etag: String?) : NoticesFetch

    /** 304: what is cached is still current. */
    data object NotModified : NoticesFetch

    /** Anything else (404 on a server without the route, an error, no answer, bad JSON): nothing to show. */
    data object Nothing : NoticesFetch
}

/** The answer to `GET /notices`, classified. Only a 200 with the expected JSON object carries anything. */
fun classifyNoticesResponse(status: Int, body: String, etag: String?): NoticesFetch = when (status) {
    HTTP_OK -> parseNoticesResponse(body)?.let { NoticesFetch.Fresh(it, etag?.takeIf { tag -> tag.isNotBlank() }) } ?: NoticesFetch.Nothing
    HTTP_NOT_MODIFIED -> NoticesFetch.NotModified
    else -> NoticesFetch.Nothing
}

/** Everything the phone keeps for one server address. */
@Serializable
data class ServerNoticesEntry(
    val response: NoticesResponse? = null,
    val etag: String? = null,
    val language: String? = null,
    @SerialName("fetched_at_ms") val fetchedAtMs: Long? = null,
    @SerialName("seen_id") val seenId: Long? = null,
) {
    /** The card under the tiles: the newest message not dismissed on this phone. */
    val noticeToShow: ServerNotice? get() = noticeToShow(response?.notices.orEmpty(), seenId)

    /** The "About this server" card, when the server gave one. */
    val card: ServerCard? get() = response?.server

    /** The ETag to send: only for an answer in the same language, since the server translates it. */
    fun etagFor(language: String): String? = etag?.takeIf { response != null && this.language == language }

    /**
     * After an ask at [nowMs] in [language]. A 304 keeps what is cached; a failure of any kind leaves nothing to
     * show (a server that stopped answering must not keep showing an old message) but keeps the seen id, so a
     * dismissed message does not come back when the server does.
     */
    fun after(fetch: NoticesFetch, nowMs: Long, language: String): ServerNoticesEntry = when (fetch) {
        is NoticesFetch.Fresh -> copy(response = fetch.response, etag = fetch.etag, language = language, fetchedAtMs = nowMs)
        NoticesFetch.NotModified -> copy(fetchedAtMs = nowMs, language = language)
        NoticesFetch.Nothing -> copy(response = null, etag = null, language = language, fetchedAtMs = nowMs)
    }

    fun dismissing(id: Long): ServerNoticesEntry = copy(seenId = seenIdAfterDismiss(seenId, id))
}

private const val HTTP_OK = 200
private const val HTTP_NOT_MODIFIED = 304
