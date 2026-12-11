// SPDX-License-Identifier: MPL-2.0
package org.pocketnutrition.recognition

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ServerNoticesTest {

    private fun notice(id: Long, url: String? = null) = ServerNotice(id = id, title = "T$id", body = "B$id", url = url)

    // ── Parsing ─────────────────────────────────────────────────────────────

    @Test
    fun `a full answer gives the card and the notices, newest first`() {
        val body = """
            {"server": {"name": "Pocket Nutrition", "operator": "Le projet", "description": "Service expérimental",
                        "privacy_url": "https://pocketnutrition.org/privacy", "version": "2026.12.3", "extra": 1},
             "notices": [
               {"id": 1, "date": "2026-12-01", "title": "Ancien", "body": "Vieux message"},
               {"id": 3, "date": "2026-12-11", "title": "Nouveau", "body": "Texte", "url": "https://pocketnutrition.org/docs"}
             ],
             "unknown": true}
        """.trimIndent()
        val parsed = parseNoticesResponse(body)!!
        assertEquals(
            ServerCard("Pocket Nutrition", "Le projet", "Service expérimental", "https://pocketnutrition.org/privacy", "2026.12.3"),
            parsed.server,
        )
        assertEquals(listOf(3L, 1L), parsed.notices.map { it.id })
        assertEquals("https://pocketnutrition.org/docs", parsed.notices.first().url)
        assertEquals("2026-12-11", parsed.notices.first().date)
    }

    @Test
    fun `every server field is optional and a missing one is null`() {
        val parsed = parseNoticesResponse("""{"server": {"name": "Only a name"}, "notices": []}""")!!
        assertEquals(ServerCard(name = "Only a name"), parsed.server)
    }

    @Test
    fun `no server object, or one with nothing usable in it, gives no card`() {
        assertNull(parseNoticesResponse("""{"notices": []}""")!!.server)
        assertNull(parseNoticesResponse("""{"server": {}, "notices": []}""")!!.server)
        assertNull(parseNoticesResponse("""{"server": {"name": "  ", "privacy_url": "http://x.org"}}""")!!.server)
        assertNull(parseNoticesResponse("""{"server": "Pocket"}""")!!.server)
    }

    @Test
    fun `a missing notices list is an empty one`() {
        assertEquals(emptyList<ServerNotice>(), parseNoticesResponse("""{"server": {"name": "A"}}""")!!.notices)
    }

    @Test
    fun `a broken notice is dropped on its own`() {
        val body = """{"notices": [
            {"id": "4", "title": "string id", "body": "x"},
            {"id": 5.5, "title": "fractional id", "body": "x"},
            {"id": -1, "title": "negative id", "body": "x"},
            {"title": "no id", "body": "x"},
            {"id": 6, "body": "no title"},
            {"id": 7, "title": "no body"},
            {"id": 8, "title": "   ", "body": "blank title"},
            "not an object",
            {"id": 2, "title": "Good", "body": "Fine"}
        ]}"""
        assertEquals(listOf(2L), parseNoticesResponse(body)!!.notices.map { it.id })
    }

    @Test
    fun `a duplicate id keeps one notice`() {
        val body = """{"notices": [{"id": 2, "title": "A", "body": "a"}, {"id": 2, "title": "B", "body": "b"}]}"""
        assertEquals(1, parseNoticesResponse(body)!!.notices.size)
    }

    @Test
    fun `what is not a JSON object is no answer`() {
        assertNull(parseNoticesResponse("not json"))
        assertNull(parseNoticesResponse("[]"))
        assertNull(parseNoticesResponse(""))
        assertNull(parseNoticesResponse("<html>404</html>"))
    }

    @Test
    fun `links that are not https are dropped, the notice stays`() {
        val body = """{"notices": [{"id": 1, "title": "T", "body": "B", "url": "http://example.org"}],
                       "server": {"name": "N", "privacy_url": "javascript:alert(1)"}}"""
        val parsed = parseNoticesResponse(body)!!
        assertNull(parsed.notices.single().url)
        assertNull(parsed.server!!.privacyUrl)
    }

    @Test
    fun `only the newest notices are kept`() {
        val many = (1..(MAX_NOTICES_KEPT + 10)).joinToString(",") { """{"id": $it, "title": "t", "body": "b"}""" }
        val kept = parseNoticesResponse("""{"notices": [$many]}""")!!.notices
        assertEquals(MAX_NOTICES_KEPT, kept.size)
        assertEquals((MAX_NOTICES_KEPT + 10).toLong(), kept.first().id)
    }

    // ── Plain text and links ────────────────────────────────────────────────

    @Test
    fun `plain text drops control characters but keeps line breaks`() {
        assertEquals("a\nb c", plainText("  a\r\nb\u0007 c\u0000 ", 100))
    }

    @Test
    fun `plain text is capped with an ellipsis`() {
        assertEquals("abc…", plainText("abcdef", 3))
        assertNull(plainText(" \n\t ", 10))
    }

    @Test
    fun `the cap never splits a surrogate pair`() {
        val text = "ab🍎cd"
        assertEquals("ab…", plainText(text, 3))
    }

    @Test
    fun `title and body are capped`() {
        val long = "x".repeat(MAX_NOTICE_BODY_CHARS + 50)
        val notice = parseNoticesResponse("""{"notices": [{"id": 1, "title": "$long", "body": "$long"}]}""")!!.notices.single()
        assertEquals(MAX_NOTICE_TITLE_CHARS + 1, notice.title.length)
        assertEquals(MAX_NOTICE_BODY_CHARS + 1, notice.body.length)
    }

    @Test
    fun `only absolute https addresses with a host are links`() {
        assertEquals("https://pocketnutrition.org/docs?a=1#b", httpsUrlOrNull(" https://pocketnutrition.org/docs?a=1#b "))
        assertEquals("HTTPS://Example.org", httpsUrlOrNull("HTTPS://Example.org"))
        assertNull(httpsUrlOrNull("http://pocketnutrition.org"))
        assertNull(httpsUrlOrNull("intent://x#Intent;end"))
        assertNull(httpsUrlOrNull("https:///nohost"))
        assertNull(httpsUrlOrNull("https://user:pass@example.org"))
        assertNull(httpsUrlOrNull("https://exa mple.org"))
        assertNull(httpsUrlOrNull("/relative"))
        assertNull(httpsUrlOrNull(""))
        assertNull(httpsUrlOrNull(null))
        assertNull(httpsUrlOrNull("https://example.org/" + "a".repeat(MAX_URL_CHARS)))
    }

    // ── Which notice shows ──────────────────────────────────────────────────

    @Test
    fun `with nothing seen the newest notice shows`() {
        assertEquals(5L, noticeToShow(listOf(notice(2), notice(5), notice(3)), null)?.id)
    }

    @Test
    fun `seen covers its id and every lower one`() {
        val notices = listOf(notice(2), notice(5), notice(3))
        assertNull(noticeToShow(notices, 5))
        assertNull(noticeToShow(notices, 9))
        assertEquals(5L, noticeToShow(notices, 4)?.id)
    }

    @Test
    fun `no notices, nothing to show`() {
        assertNull(noticeToShow(emptyList(), null))
    }

    @Test
    fun `dismissing never lowers the seen id`() {
        assertEquals(4L, seenIdAfterDismiss(null, 4))
        assertEquals(7L, seenIdAfterDismiss(4, 7))
        assertEquals(7L, seenIdAfterDismiss(7, 3))
    }

    // ── When to ask ─────────────────────────────────────────────────────────

    @Test
    fun `the add screen asks at most once per interval`() {
        val t = 1_000_000_000L
        assertTrue(isNoticesFetchDue(null, null, t, "fr"))
        assertFalse(isNoticesFetchDue(t, "fr", t + NOTICES_REFRESH_INTERVAL_MS - 1, "fr"))
        assertTrue(isNoticesFetchDue(t, "fr", t + NOTICES_REFRESH_INTERVAL_MS, "fr"))
    }

    @Test
    fun `a change of language or a clock gone back asks again`() {
        val t = 1_000_000_000L
        assertTrue(isNoticesFetchDue(t, "fr", t + 1, "en"))
        assertTrue(isNoticesFetchDue(t, "fr", t - 1, "fr"))
    }

    @Test
    fun `the interval is a day`() {
        assertEquals(24L * 3_600_000, NOTICES_REFRESH_INTERVAL_MS)
    }

    @Test
    fun `the key is the normalised server address`() {
        assertEquals("https://reco.example.org", noticesServerKey("  https://reco.example.org/ "))
    }

    // ── Answers ─────────────────────────────────────────────────────────────

    @Test
    fun `only a 200 with the expected JSON carries anything`() {
        val ok = classifyNoticesResponse(200, """{"notices": []}""", "\"v1\"")
        assertEquals(NoticesFetch.Fresh(NoticesResponse(), "\"v1\""), ok)
        assertEquals(NoticesFetch.NotModified, classifyNoticesResponse(304, "", null))
        assertEquals(NoticesFetch.Nothing, classifyNoticesResponse(404, """{"notices": []}""", null))
        assertEquals(NoticesFetch.Nothing, classifyNoticesResponse(500, "", null))
        assertEquals(NoticesFetch.Nothing, classifyNoticesResponse(200, "oops", null))
        assertEquals(NoticesFetch.Fresh(NoticesResponse(), null), classifyNoticesResponse(200, "{}", " "))
    }

    @Test
    fun `a fresh answer replaces the cache and keeps the seen id`() {
        val before = ServerNoticesEntry(seenId = 3)
        val response = NoticesResponse(notices = listOf(notice(4)))
        val after = before.after(NoticesFetch.Fresh(response, "e1"), nowMs = 10, language = "fr")
        assertEquals(ServerNoticesEntry(response, "e1", "fr", 10, 3), after)
        assertEquals(4L, after.noticeToShow?.id)
    }

    @Test
    fun `not modified keeps the cache and moves the time`() {
        val response = NoticesResponse(ServerCard(name = "N"), listOf(notice(4)))
        val before = ServerNoticesEntry(response, "e1", "fr", 10, null)
        assertEquals(before.copy(fetchedAtMs = 99), before.after(NoticesFetch.NotModified, 99, "fr"))
    }

    @Test
    fun `a failure leaves nothing to show but remembers what was dismissed`() {
        val before = ServerNoticesEntry(NoticesResponse(ServerCard(name = "N"), listOf(notice(4))), "e1", "fr", 10, 2)
        val after = before.after(NoticesFetch.Nothing, 99, "fr")
        assertNull(after.card)
        assertNull(after.noticeToShow)
        assertNull(after.etag)
        assertEquals(2L, after.seenId)
        assertEquals(99L, after.fetchedAtMs)
    }

    @Test
    fun `the etag is sent back only for an answer in the same language`() {
        val entry = ServerNoticesEntry(NoticesResponse(), "e1", "fr", 10, null)
        assertEquals("e1", entry.etagFor("fr"))
        assertNull(entry.etagFor("en"))
        assertNull(ServerNoticesEntry(etag = "e1", language = "fr").etagFor("fr"))
    }

    @Test
    fun `dismissing hides the notice until a higher id arrives`() {
        val entry = ServerNoticesEntry(NoticesResponse(notices = listOf(notice(1), notice(2))))
        val dismissed = entry.dismissing(2)
        assertNull(dismissed.noticeToShow)
        val newer = dismissed.after(NoticesFetch.Fresh(NoticesResponse(notices = listOf(notice(3), notice(2))), null), 1, "fr")
        assertEquals(3L, newer.noticeToShow?.id)
    }
}
