// SPDX-License-Identifier: MPL-2.0
package org.pocketnutrition.api

import com.sun.net.httpserver.HttpServer
import java.net.InetSocketAddress
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.fail
import org.junit.Test
import org.pocketnutrition.core.ReportRefusal
import org.pocketnutrition.core.ReportRefusedException
import org.pocketnutrition.vault.VaultKdf
import org.pocketnutrition.vault.VaultStoredSession

/** A report from tap to server, against one local server that plays both the vault and the nutrition API. */
class ReportSenderTest {

    private class Seen(val path: String, val auth: String?, val vaultUrl: String?, val body: String)

    private val seen = mutableListOf<Seen>()
    private var tokenStatus = 201
    private var tokenBody = """{"token":"pnc_token","expires_at":"2026-12-27T12:00:00Z"}"""
    private var reportStatus = 201
    private var reportBody = """{"status":"received"}"""
    private var retryAfter: String? = null
    private val http = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0).apply {
        createContext("/") { exchange ->
            seen += Seen(
                exchange.requestURI.path, exchange.requestHeaders.getFirst("Authorization"),
                exchange.requestHeaders.getFirst("X-Vault-Url"), exchange.requestBody.readBytes().decodeToString(),
            )
            val isReport = exchange.requestURI.path == "/feedback"
            val body = (if (isReport) reportBody else tokenBody).toByteArray()
            retryAfter?.let { exchange.responseHeaders.add("Retry-After", it) }
            exchange.sendResponseHeaders(if (isReport) reportStatus else tokenStatus, body.size.toLong())
            exchange.responseBody.use { it.write(body) }
        }
        start()
    }
    private val base = "http://127.0.0.1:${http.address.port}"
    private var session: VaultStoredSession? = VaultStoredSession(
        serverUrl = base, username = "someone", accountId = "account-1", apiKey = "pnv_device_key", keyId = "k",
        kdf = KDF, userKeyB64 = "", inboxPublicKeyB64 = "", inboxSecretKeyB64 = "",
    )
    private val sender = ReportSender(
        loadSession = { session },
        nutritionServer = { base },
        post = { report, token, vaultUrl ->
            PocketNutritionApi.postReport("$base/feedback", PocketNutritionApi.encodeFeedback(report), token, vaultUrl)
        },
    )
    private val report = FeedbackRequest(name = "riz", corrections = emptyList(), comment = "trop sec")

    @After
    fun stop() = http.stop(0)

    private fun refusal(): ReportRefusal {
        try {
            runBlocking { sender.send(report) }
        } catch (refused: ReportRefusedException) {
            return refused.refusal
        }
        fail("expected a refusal")
        error("unreachable")
    }

    @Test
    fun `the server gets the vault's token, never the device key, username or account id`() {
        runBlocking { sender.send(report) }

        assertEquals(listOf("/v1/contributor-tokens", "/feedback"), seen.map { it.path })
        assertEquals("Bearer pnv_device_key", seen[0].auth)
        assertEquals("""{"audience":"127.0.0.1:${http.address.port}"}""", seen[0].body)
        assertEquals("Bearer pnc_token", seen[1].auth)
        assertEquals(base, seen[1].vaultUrl)
        for (secret in listOf("pnv_device_key", "someone", "account-1")) assertFalse(seen[1].body.contains(secret))
    }

    @Test
    fun `without an account nothing is sent`() {
        session = null
        assertEquals(ReportRefusal.AccountNeeded, refusal())
        assertEquals(0, seen.size)
    }

    @Test
    fun `the server's refusal is told apart`() {
        reportStatus = 429
        reportBody = """{"error":"quota_exceeded","message":"x"}"""
        retryAfter = "3600"
        assertEquals(ReportRefusal.Quota(3600), refusal())

        reportStatus = 403
        reportBody = """{"error":"account_blocked","message":"x"}"""
        assertEquals(ReportRefusal.Blocked, refusal())

        reportStatus = 502
        reportBody = "<html>bad gateway</html>"
        assertEquals(ReportRefusal.Unavailable, refusal())
    }

    @Test
    fun `a redirect is not followed with the token`() {
        reportStatus = 302
        assertEquals(ReportRefusal.Unavailable, refusal())
        assertEquals(2, seen.size)
    }

    @Test
    fun `a vault that cannot make the token stops the report there`() {
        tokenStatus = 404
        tokenBody = """{"detail":"Not Found"}"""
        assertEquals(ReportRefusal.VaultTooOld, refusal())

        tokenStatus = 503
        tokenBody = """{"detail":{"error":"contributor_tokens_disabled"}}"""
        assertEquals(ReportRefusal.VaultTooOld, refusal())
        assertEquals(0, seen.count { it.path == "/feedback" })
    }

    private companion object {
        val KDF = VaultKdf(salt = "", opslimit = 1, memlimit = 8L shl 20)
    }
}
