// SPDX-License-Identifier: MPL-2.0
package org.pocketnutrition.recognition

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class RecognitionUrlTest {

    @Test
    fun `https with a host is accepted`() {
        assertTrue(isValidRecognitionUrl("https://recognition.pocketnutrition.org"))
        assertTrue(isValidRecognitionUrl("https://192.168.1.5:8443/base"))
        assertTrue(isValidRecognitionUrl("HTTPS://Example.org"))
    }

    @Test
    fun `http is rejected, cleartext is not relaxed`() {
        assertFalse(isValidRecognitionUrl("http://recognition.pocketnutrition.org"))
    }

    @Test
    fun `missing scheme, missing host, other schemes and junk are rejected`() {
        listOf(
            "", "   ", "recognition.pocketnutrition.org", "192.168.1.5", "https://", "https:///path",
            "ftp://example.org", "https://example.org?token=1", "https://example.org/a#frag", "https://example.org/?", "file:///etc/passwd", "https://exa mple.org", "https://user:pw@example.org",
        ).forEach { assertFalse("'$it' must be rejected", isValidRecognitionUrl(it)) }
    }

    @Test
    fun `normalising trims whitespace and trailing slashes`() {
        assertEquals("https://example.org", normalizeRecognitionUrl("  https://example.org/  "))
        assertEquals("https://example.org/base", normalizeRecognitionUrl("https://example.org/base//"))
    }

    @Test
    fun `config uses the saved url and its key, and the official server otherwise`() {
        assertEquals(RecognitionConfig("https://example.org", "k"), recognitionConfig("https://example.org/", " k "))
        // No key is fine: the official server authenticates by drop token.
        assertEquals(RecognitionConfig("https://example.org", null), recognitionConfig("https://example.org", null))
        assertEquals(RecognitionConfig("https://example.org", null), recognitionConfig("https://example.org", "   "))
        // Nothing saved, or an unusable URL: the official server, and a stored key is never sent to it.
        assertEquals(RecognitionConfig(DEFAULT_RECOGNITION_URL, null), recognitionConfig(null, null))
        assertEquals(RecognitionConfig(DEFAULT_RECOGNITION_URL, null), recognitionConfig(null, "k"))
        assertEquals(RecognitionConfig(DEFAULT_RECOGNITION_URL, null), recognitionConfig("http://example.org", "k"))
    }

    @Test
    fun `api keys must be visible ascii`() {
        assertTrue(isValidApiKey("sk_live-AbC123.~"))
        assertTrue(isValidApiKey("  padded  "))
        listOf("", "  ", "has space", "new\nline", "ta\tb", "caf\u00e9", "\u0000", "a".repeat(513)).forEach {
            assertFalse("'$it'", isValidApiKey(it))
        }
        assertNull(recognitionConfig("https://example.org", "bad\nkey").apiKey)
    }

    @Test
    fun `the host compares case-insensitively, path and port ignored, as iOS`() {
        assertFalse(recognitionHostChanged("https://Example.org", "https://example.org:8443/other/path", hasStoredKey = true))
        assertTrue(recognitionHostChanged("https://example.org", "https://evil.example.org", hasStoredKey = true))
        assertTrue(recognitionHostChanged("garbage", "https://example.org", hasStoredKey = false))
        assertEquals("example.org", hostOf("https://example.org:8443/x"))
    }

    @Test
    fun `a new host with a stored key and an empty key field drops the key, never sends it`() {
        assertEquals(KeyOnSave.DROP, recognitionKeyOnSave("https://a.example.org", "https://b.example.org", "", hasStoredKey = true))
        assertEquals(KeyOnSave.DROP, recognitionKeyOnSave("https://a.example.org", "https://b.example.org", "  ", hasStoredKey = true))
        // A key with no address on record has no host it was typed for: not trusted for the one being saved.
        assertEquals(KeyOnSave.DROP, recognitionKeyOnSave(null, "https://b.example.org", "", hasStoredKey = true))
        // And once dropped, the new address carries no key.
        assertNull(recognitionConfig("https://b.example.org", null).apiKey)
    }

    @Test
    fun `a new host without a stored key saves without asking for one`() {
        assertEquals(KeyOnSave.KEEP, recognitionKeyOnSave("https://a.example.org", "https://b.example.org", "", hasStoredKey = false))
        assertEquals(KeyOnSave.KEEP, recognitionKeyOnSave(null, "https://b.example.org", "", hasStoredKey = false))
    }

    @Test
    fun `the same host keeps the stored key when the field is left empty`() {
        assertEquals(
            KeyOnSave.KEEP,
            recognitionKeyOnSave("https://a.example.org", "https://A.example.org:8443/v2", "", hasStoredKey = true),
        )
    }

    @Test
    fun `a typed key is stored for the address being saved, same host or not`() {
        assertEquals(KeyOnSave.REPLACE, recognitionKeyOnSave("https://a.example.org", "https://b.example.org", "k-123", hasStoredKey = true))
        assertEquals(KeyOnSave.REPLACE, recognitionKeyOnSave("https://a.example.org", "https://a.example.org", "k-123", hasStoredKey = true))
        assertEquals(KeyOnSave.REPLACE, recognitionKeyOnSave(null, "https://b.example.org", "k-123", hasStoredKey = false))
    }
}
