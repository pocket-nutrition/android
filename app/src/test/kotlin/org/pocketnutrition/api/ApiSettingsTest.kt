// SPDX-License-Identifier: MPL-2.0
package org.pocketnutrition.api

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Covers [isValidServerUrl] only — the pure half of [ApiSettings]. The persistence half needs a
 * [android.content.SharedPreferences] instance, which this module's plain-JUnit test setup (no
 * Robolectric) cannot provide; splitting the validation out is what keeps it testable without one.
 */
class ApiSettingsTest {

    @Test
    fun `accepts https URLs with a host`() {
        assertTrue(isValidServerUrl("https://api.pocketnutrition.org"))
        assertTrue(isValidServerUrl("https://192.168.1.5:8443"))
        assertTrue(isValidServerUrl("HTTPS://my-server.example/api"))
    }

    @Test
    fun `rejects http, which the app can never reach`() {
        // No cleartext traffic is allowed: accepting it would fail later as "offline".
        assertFalse(isValidServerUrl("http://192.168.1.5:8080"))
        assertFalse(isValidServerUrl("http://localhost:8080"))
    }

    @Test
    fun `rejects a blank string`() {
        assertFalse(isValidServerUrl(""))
        assertFalse(isValidServerUrl("   "))
    }

    @Test
    fun `rejects a bare host with no scheme`() {
        // Without this check, URI parses this as a relative path with no host at all — silently
        // resolving to nothing rather than to the intended server.
        assertFalse(isValidServerUrl("192.168.1.5"))
    }

    @Test
    fun `rejects an unsupported scheme`() {
        assertFalse(isValidServerUrl("ftp://example.org"))
    }

    @Test
    fun `rejects a scheme with no host`() {
        assertFalse(isValidServerUrl("https://"))
    }

    @Test
    fun `the name a token is made for is the host contacted`() {
        assertEquals("api.pocketnutrition.org", nutritionServerAudience("https://api.pocketnutrition.org"))
        assertEquals("my-server.example", nutritionServerAudience("HTTPS://My-Server.example:443/api/"))
        assertEquals("192.168.1.5:8443", nutritionServerAudience("https://192.168.1.5:8443"))
        assertEquals("[::1]:8443", nutritionServerAudience("https://[::1]:8443"))
        assertEquals("evil.example", nutritionServerAudience("https://api.pocketnutrition.org@evil.example"))
    }
}
