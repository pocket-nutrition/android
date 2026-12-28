// SPDX-License-Identifier: MPL-2.0
package org.pocketnutrition.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** The `pocketnutrition://servers` link. iOS `ServerLinkTests` asserts the same cases. */
class ServerLinkTest {

    private val nutrition = "nutrition=https%3A%2F%2Fapi.example.org"
    private val vault = "vault=https%3A%2F%2Fvault.example.org"
    private val recognition = "recognition=https%3A%2F%2Frecognition.example.org"

    private fun parse(query: String) = parseServerLink("pocketnutrition://servers?$query")

    // ── Reading the link ─────────────────────────────────────────────────────

    @Test
    fun `one, two or three servers are read, and only those`() {
        assertEquals(listOf(ServerLinkServer.VAULT), parse(vault)?.entries?.map { it.server })
        assertEquals(
            listOf(ServerLinkServer.NUTRITION, ServerLinkServer.RECOGNITION),
            parse("$recognition&$nutrition")?.entries?.map { it.server },
        )
        val three = checkNotNull(parse("$nutrition&$vault&$recognition&recognition_key=s3cret%2B%2F%3D"))
        assertEquals(listOf("api.example.org", "vault.example.org", "recognition.example.org"), three.entries.map { it.address })
        assertEquals("s3cret+/=", three.recognitionKey)
    }

    @Test
    fun `addresses may be left unencoded, and a plus sign is a plus sign`() {
        assertEquals("https://vault.example.org", parse("vault=https://vault.example.org")?.vault)
        assertEquals("a+b", parse("$recognition&recognition_key=a+b")?.recognitionKey)
    }

    @Test
    fun `the scheme and host ignore case, and a trailing slash is accepted`() {
        assertNotNull(parseServerLink("POCKETNUTRITION://Servers/?$vault"))
    }

    @Test
    fun `a port and a path are shown, as they are part of where the data goes`() {
        assertEquals("192.168.1.84:8444/v", parse("vault=https%3A%2F%2F192.168.1.84%3A8444%2Fv")?.entries?.first()?.address)
        assertEquals("vault.example.org", parse("vault=https%3A%2F%2Fvault.example.org%3A443%2F")?.entries?.first()?.address)
    }

    @Test
    fun `an unknown parameter is ignored`() {
        assertEquals(listOf(ServerLinkServer.VAULT), parse("$vault&theme=dark&flag&x=%zz")?.entries?.map { it.server })
    }

    @Test
    fun `no server at all is refused`() {
        for (query in listOf("", "theme=dark", "recognition_key=abc")) assertNull(query, parse(query))
    }

    @Test
    fun `one bad value refuses the whole link`() {
        val bad = listOf(
            "vault=http%3A%2F%2Fvault.example.org", "vault=", "vault", "vault=vault.example.org", "vault=https%3A%2F%2F",
            "vault=https%3A%2F%2Fuser%3Apw%40vault.example.org", "vault=https%3A%2F%2Fvault.example.org%3Fx%3D1",
            "vault=https%3A%2F%2Fvault.example.org%23top", "vault=%zz", "vault=https%3A%2F%2Fgood.org%5C%40evil.org",
            "vault=https%3A%2F%2Fpocketnutr%C3%ADtion.org", "vault=https%3A%2F%2Fvault%252Eexample.org",
            "vault=https%3A%2F%2Fa.org%0Ab", "vault=https%3A%2F%2Fa.org&vault=https%3A%2F%2Fb.org",
        )
        for (value in bad) {
            assertNull(value, parse("$nutrition&$value"))
            assertNull(value, parse(value))
        }
    }

    @Test
    fun `an address must be written plainly, so both apps read it the same way`() {
        val unusual = listOf(
            "vault=https%3A%2F%2Fmy_vault.lan",
            "vault=https%3A%2F%2F999.999.999.999",
            "vault=https%3A%2F%2F1.2.3",
            "vault=https%3A%2F%2Fa..org",
            "vault=https%3A%2F%2Fa.org.",
            "vault=https%3A%2F%2F-a.org",
            "vault=https%3A%2F%2Fa-.org",
            "vault=https%3A%2F%2Fa.1b",
            "vault=https%3A%2F%2F0x7f.1",
            "vault=https%3A%2F%2Fapi.pocketnutrition.org%3Bx.evil.com",
            "vault=https%3A%2F%2Fa.org%2Cb.com",
            "vault=https%3A%2F%2Fa.org%2F%7Bx%7D",
            "vault=https%3A%2F%2Fa.org%2F%252541",
            "vault=https%3A%2F%2Fa.org%3A0",
            "vault=https%3A%2F%2Fa.org%3A99999",
            "vault=https%3A%2F%2Fa.org%3A",
            "vault=https%3A%2F%2F%5B%3A%3A1%5D",
        )
        for (value in unusual) assertNull(value, parse(value))
    }

    @Test
    fun `home server addresses are accepted`() {
        val home = listOf(
            "raspberrypi",
            "my-vault.lan:8443",
            "192.168.1.84:8444/v1/",
            "a1.b2.example.org/x_y~z",
        )
        for (address in home) assertNotNull(address, parse("vault=https://$address"))
    }

    @Test
    fun `an address too long to leave the rest of the confirmation in view is refused`() {
        val base = "https://a.org/"
        assertNotNull(parse("vault=$base" + "x".repeat(100 - base.length)))
        assertNull(parse("vault=$base" + "x".repeat(101 - base.length)))
    }

    @Test
    fun `a key needs a recognition server and must fit in a header`() {
        assertNull(parse("$vault&recognition_key=abc"))
        for (bad in listOf("", "a%20b", "a%0Ab", "cl%C3%A9", "k".repeat(513))) {
            assertNull(bad, parse("$recognition&recognition_key=$bad"))
        }
        assertNull(parse("$recognition&recognition_key=a&recognition_key=b"))
        // An unencoded # would silently cut the key short.
        assertNull(parse("$recognition&recognition_key=abc#def"))
    }

    @Test
    fun `other links are not server links`() {
        assertNull(parseServerLink("pocketnutrition://dishes?$vault"))
        assertNull(parseServerLink("pocketnutrition://servers/more?$vault"))
        assertNull(parseServerLink("https://servers?$vault"))
    }

    @Test
    fun `an opened link is never a dish file, and a dish file is never a link`() {
        assertTrue(isPocketNutritionLink("pocketnutrition://anything"))
        assertTrue(isPocketNutritionLink("PocketNutrition://servers"))
        assertFalse(isPocketNutritionLink("content://drive/a.pndishes"))
        assertFalse(isPocketNutritionLink("file:///tmp/a.pndishes"))
        assertFalse(isPocketNutritionLink(null))
    }

    @Test
    fun `a punycode host is shown as punycode, never as the look-alike it stands for`() {
        assertEquals("xn--pocketnutrtion-dlb.org", parse("vault=https%3A%2F%2Fxn--pocketnutrtion-dlb.org")?.entries?.first()?.address)
    }

    @Test
    fun `the key is never printed`() {
        assertFalse(parse("$recognition&recognition_key=s3cret").toString().contains("s3cret"))
    }

    // ── Applying it ──────────────────────────────────────────────────────────

    /** Records what was saved, in order. */
    private class Settings(val acceptsRecognition: Boolean = true) {
        val saved = mutableListOf<String>()

        fun apply(link: ServerLink?, linkedVault: String? = null) = applyServerLink(
            checkNotNull(link),
            linkedVault,
            saveRecognition = { url, key -> acceptsRecognition.also { if (it) saved += "recognition $url ${key ?: "-"}" } },
            saveNutrition = { saved += "nutrition $it" },
            saveVault = { saved += "vault $it" },
        )
    }

    @Test
    fun `only the servers of the link are saved`() {
        val one = Settings()
        assertEquals(ServerLinkOutcome.Applied(ServerLinkVault.Unchanged), one.apply(parse(nutrition)))
        assertEquals(listOf("nutrition https://api.example.org"), one.saved)

        val two = Settings()
        assertEquals(ServerLinkOutcome.Applied(ServerLinkVault.Open), two.apply(parse("$recognition&$vault&recognition_key=k")))
        assertEquals(listOf("recognition https://recognition.example.org k", "vault https://vault.example.org"), two.saved)
    }

    @Test
    fun `a key that cannot be stored changes nothing`() {
        val settings = Settings(acceptsRecognition = false)
        assertEquals(ServerLinkOutcome.Failed, settings.apply(parse("$nutrition&$vault&$recognition&recognition_key=k")))
        assertEquals(emptyList<String>(), settings.saved)
    }

    @Test
    fun `a phone linked to another vault keeps it, and the other servers are saved`() {
        val settings = Settings()
        assertEquals(
            ServerLinkOutcome.Applied(ServerLinkVault.Kept("vault.pocketnutrition.org", "vault.example.org", recognitionMayRefuse = true)),
            settings.apply(parse("$vault&$recognition"), linkedVault = "https://vault.pocketnutrition.org"),
        )
        assertEquals(listOf("recognition https://recognition.example.org -"), settings.saved)

        val alone = Settings()
        assertEquals(
            ServerLinkOutcome.Applied(ServerLinkVault.Kept("vault.pocketnutrition.org", "vault.example.org", recognitionMayRefuse = false)),
            alone.apply(parse(vault), linkedVault = "https://vault.pocketnutrition.org"),
        )
        assertEquals(emptyList<String>(), alone.saved)
    }

    @Test
    fun `a phone already linked to this vault, nothing changes for it`() {
        for (linked in listOf("https://vault.example.org", "https://VAULT.example.org/", "https://vault.example.org:443")) {
            val settings = Settings()
            assertEquals(ServerLinkOutcome.Applied(ServerLinkVault.Unchanged), settings.apply(parse(vault), linkedVault = linked))
            assertEquals(emptyList<String>(), settings.saved)
        }
        // Another port or path is another vault.
        assertNotEquals(
            ServerLinkOutcome.Applied(ServerLinkVault.Unchanged),
            Settings().apply(parse(vault), linkedVault = "https://vault.example.org:8444"),
        )
    }

    @Test
    fun `a link without a vault says nothing about the linked one`() {
        assertEquals(
            ServerLinkOutcome.Applied(ServerLinkVault.Unchanged),
            Settings().apply(parse(nutrition), linkedVault = "https://vault.pocketnutrition.org"),
        )
    }
}
