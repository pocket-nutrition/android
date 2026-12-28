// SPDX-License-Identifier: MPL-2.0
package org.pocketnutrition.ui

import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import org.pocketnutrition.EN_TEXTS
import org.pocketnutrition.FR_TEXTS
import org.pocketnutrition.core.strings.AppTexts

/**
 * Guards the about screen's two claims that go stale by themselves.
 *
 * WHY THIS EXISTS
 * A licences list is the classic write-once artefact: it is correct the day it ships and silently
 * wrong the first time someone adds a dependency, because nothing about adding one prompts you to
 * open the about screen. Apache-2.0 §4(d) only obliges us to carry attribution for what we actually
 * ship — so the failure mode is not a missing legal notice for a library we dropped, it is a missing
 * one for a library we added.
 *
 * The catalogue is therefore read as a file and compared against the rendered list. Adding a
 * dependency group nobody has mapped fails here, naming the group, rather than shipping an
 * attribution list that quietly omits it.
 *
 * The second claim is subtler: [AppTexts.aboutPrivacySummary] on its own reads as "nothing ever
 * leaves the phone", which is false — the app searches and analyses over the network, and with a vault
 * account it sends recordings, photos and an encrypted copy of the journal. It is only honest beside
 * [AppTexts.aboutPrivacyNetwork] and [AppTexts.aboutPrivacyVault]. A well-meaning edit that
 * trims the screen to one line would turn a true summary into a false privacy claim, so the three
 * paragraphs are asserted rather than trusted.
 *
 * Both lists are checked in French and in English: the third-party list used to be French for
 * everyone, and the privacy summary used to deny the account the app now offers.
 */
class AboutScreenTest {

    /**
     * Gradle runs unit tests with the module directory as the working directory, which is what makes
     * reading the catalogue possible at all — the same route `ThemeResourceTest` takes to `res/`.
     */
    private val catalogue = File("../gradle/libs.versions.toml")

    /**
     * Group prefix → the word that must appear in the rendered attribution for it to count.
     *
     * Deliberately keyed on prefix rather than exact group: `androidx.compose.ui` and
     * `androidx.compose.material3` are one entry to a reader and should not become two lines in the
     * UI just because Gradle splits them.
     */
    private val attributionFor = mapOf(
        "androidx." to "AndroidX",
        "org.jetbrains.kotlinx" to "kotlinx.serialization",
        "io.coil-kt" to "Coil",
        "com.google.zxing" to "ZXing",
        // lazysodium-java (same group) is test-only; the Android flavour ships, with libsodium inside.
        "com.goterl" to "Lazysodium",
        "net.java.dev.jna" to "JNA",
    )

    /**
     * Groups that exist in the catalogue but are not in the shipped APK, so they carry no attribution
     * obligation: JUnit is `testImplementation` and the Compose tooling inspector is
     * `debugImplementation`.
     */
    private val notShipped = setOf("junit")

    @Test
    fun `every dependency group in the version catalogue is attributed`() {
        val groups = declaredGroups()
        assertTrue("no [libraries] groups parsed — has the catalogue format changed?", groups.size > 3)

        val unmapped = mutableSetOf<String>()

        LANGUAGES.forEach { strings ->
            val rendered = thirdPartyLines(strings).joinToString(" ")
            groups.filterNot { it in notShipped }.forEach { group ->
                val expected = attributionFor.entries.firstOrNull { group.startsWith(it.key) }?.value
                if (expected == null) {
                    unmapped += group
                } else {
                    assertTrue(
                        "dependency group '$group' ships in the APK but '$expected' does not appear in " +
                            "AboutScreen.THIRD_PARTY_COMPONENTS",
                        rendered.contains(expected),
                    )
                }
            }
        }

        if (unmapped.isNotEmpty()) {
            fail(
                "new dependency group(s) with no attribution decision: ${unmapped.sorted()}. " +
                    "Add a line to AboutScreen.THIRD_PARTY_COMPONENTS with the licence, or add the " +
                    "group to `notShipped` if it is test- or debug-only. Do not delete this test: " +
                    "Apache-2.0 §4(d) attribution covers what the binary actually ships.",
            )
        }
    }

    @Test
    fun `every attributed component names its licence`() {
        LANGUAGES.flatMap(::thirdPartyLines).forEach { line ->
            assertTrue(
                "attribution line carries no licence name: '$line'",
                line.contains("License") || line.contains("Licence"),
            )
        }
    }

    @Test
    fun `the third-party list is worded in the language of the app`() {
        val french = thirdPartyLines(FR_TEXTS)
        val english = thirdPartyLines(EN_TEXTS)

        assertEquals("AndroidX et Jetpack Compose (dont CameraX) — Apache License 2.0", french.first())
        assertEquals("AndroidX and Jetpack Compose (including CameraX) — Apache License 2.0", english.first())
        assertEquals("Kotlin, kotlinx.coroutines and kotlinx.serialization — Apache License 2.0", english[1])
        assertTrue("libffi (dans JNA) — MIT License" in french)
        assertTrue("libffi (in JNA) — MIT License" in english)
        assertEquals("one line per component in each language", french.size, english.size)
        english.forEach { line ->
            assertFalse("French wording in the English list: '$line'", FRENCH_JOINING_WORD.containsMatchIn(line))
        }
    }

    @Test
    fun `every component packaged in the release build is credited`() {
        // From `./gradlew :app:dependencies --configuration releaseRuntimeClasspath` and the native
        // libraries inside the AARs (libsodium in lazysodium, libffi in JNA's dispatcher, libyuv in
        // CameraX core). A transitive dependency is invisible to the catalogue check above.
        val rendered = thirdPartyLines(EN_TEXTS).joinToString(" ")
        listOf(
            "AndroidX", "CameraX", "Kotlin", "kotlinx.coroutines", "kotlinx.serialization", "Compose Multiplatform",
            "JetBrains Java Annotations", "Coil", "Accompanist", "OkHttp", "Okio", "ZXing", "JNA",
            "Guava ListenableFuture", "AutoValue", "JSpecify", "Lazysodium", "Public Suffix List", "libsodium 1.0.20",
            "libffi", "libyuv", "ThreeTen Backport", "EFF Long Wordlist",
        ).forEach { name -> assertTrue("'$name' is packaged but not credited", rendered.contains(name)) }
    }

    @Test
    fun `the copied Material Symbols icons are credited, and every icon says where it comes from`() {
        val icons = File("src/main/res/drawable").listFiles { file -> file.name.startsWith("ic_") && !file.name.startsWith("ic_launcher") }
            .orEmpty()
        assertTrue("no icon found under res/drawable", icons.isNotEmpty())
        icons.forEach { icon ->
            val text = icon.readText()
            assertTrue("${icon.name} does not name its source", text.contains("Material Symbols") && text.contains("Apache License 2.0"))
        }
        LANGUAGES.forEach { strings ->
            assertTrue(thirdPartyLines(strings).any { it.contains("Material Symbols") && it.contains("Apache License 2.0") })
        }
    }

    @Test
    fun `the data sources carry each licence's credit and link, in both languages`() {
        LANGUAGES.forEach { strings ->
            val credits = strings.aboutSources.joinToString(" ")
            listOf(
                "https://ciqual.anses.fr",
                "https://www.nationalarchives.gov.uk/doc/open-government-licence/version/3/",
                "https://fdc.nal.usda.gov",
                "https://www.blsdb.de",
                "https://www.rivm.nl/en/dutch-food-composition-database",
                "https://www.matvaretabellen.no/en/",
                "https://www.livsmedelsverket.se/",
                "https://doi.org/10.11583/DTU.32312844",
                "https://fineli.fi/",
                "https://matis.is/",
                "https://www.alimentinutrizione.it",
                "https://www.efsa.europa.eu/en/microstrategy/food-composition-data-2026",
                "https://creativecommons.org/licenses/by/4.0/",
                "https://world.openfoodfacts.org",
                "https://opendatacommons.org/licenses/odbl/1-0/",
                "https://creativecommons.org/licenses/by-sa/3.0/",
                "**EFSA**",
            ).forEach { expected -> assertTrue("data sources lack $expected", credits.contains(expected)) }
            // The photos are CC BY-SA, not ODbL: the credit names both, the photos under CC BY-SA.
            assertTrue(credits.contains("CC BY-SA"))
            assertTrue(strings.aboutSourcesNoEndorsement.contains("Pocket Nutrition"))
        }
    }

    @Test
    fun `the licence card links the MPL and names the servers' licence in the settled wording`() {
        LANGUAGES.forEach { strings ->
            assertTrue(strings.aboutLicenceBody.contains("(https://www.mozilla.org/MPL/2.0/)"))
            assertTrue(strings.aboutLicenceServers.contains("https://www.gnu.org/licenses/agpl-3.0.html"))
            assertTrue(strings.aboutLicenceServers.contains("https://github.com/pocket-nutrition"))
            assertTrue(strings.aboutLazysodiumSource.contains("https://github.com/terl/lazysodium-android"))
            assertTrue(strings.aboutWordlistCredit.contains("© Electronic Frontier Foundation"))
            assertTrue(strings.aboutWordlistCredit.contains("(https://www.eff.org/dice)"))
            assertTrue(strings.aboutWordlistCredit.contains("(https://creativecommons.org/licenses/by/3.0/us/)"))
        }
        assertTrue(EN_TEXTS.aboutLicenceServers.contains("GNU Affero General Public License v3 or later"))
        assertTrue(FR_TEXTS.aboutLicenceServers.contains("GNU Affero General Public License v3 ou ultérieure"))
    }

    @Test
    fun `every link in the About copy parses as a link`() {
        val markdown = LANGUAGES.flatMap { strings ->
            strings.aboutSources + listOf(
                strings.aboutLicenceBody, strings.aboutLicenceServers,
                strings.aboutLazysodiumSource, strings.aboutWordlistCredit,
            )
        }
        markdown.forEach { text ->
            val plain = parseRichText(text).filterIsInstance<RichSpan.Plain>().joinToString("") { it.text }
            assertFalse("unparsed link markup in '$text'", plain.contains("](") || plain.contains("**"))
            parseRichText(text).filterIsInstance<RichSpan.Link>().forEach { link ->
                assertTrue("not an https link: ${link.url}", link.url.startsWith("https://"))
            }
        }
    }

    @Test
    fun `the privacy summary is never shown without what leaves the phone`() {
        val screen = File("src/main/kotlin/org/pocketnutrition/ui/AboutScreen.kt").readText()
        fun shows(name: String) = screen.contains("Paragraph(Strings.active.$name)")

        assertTrue(
            "AboutScreen renders ABOUT_PRIVACY_SUMMARY without ABOUT_PRIVACY_NETWORK and " +
                "ABOUT_PRIVACY_VAULT. Alone, the summary reads as 'nothing ever leaves the phone', which " +
                "is false: searching and analysing both send requests, and a vault account sends " +
                "recordings, photos and the encrypted journal. Restore the three paragraphs.",
            !shows("ABOUT_PRIVACY_SUMMARY") || (shows("ABOUT_PRIVACY_NETWORK") && shows("ABOUT_PRIVACY_VAULT")),
        )
    }

    @Test
    fun `the privacy text says there is an optional account, in both languages`() {
        // It read "No account" / "Aucun compte" long after the cloud vault shipped.
        assertFalse(EN_TEXTS.aboutPrivacySummary.contains("No account", ignoreCase = true))
        assertFalse(FR_TEXTS.aboutPrivacySummary.contains("Aucun compte", ignoreCase = true))
        assertTrue(EN_TEXTS.aboutPrivacySummary.contains("vault account is optional"))
        assertTrue(FR_TEXTS.aboutPrivacySummary.contains("compte coffre-fort dans le cloud est facultatif"))
    }

    @Test
    fun `the privacy text covers voice recordings and meal photos, in both languages`() {
        listOf("voice recording", "meal photo", "48 hours", "7 days").forEach { fact ->
            assertTrue("the English privacy text no longer mentions: $fact", EN_TEXTS.aboutPrivacyVault.contains(fact))
        }
        listOf("enregistrement vocal", "photo de repas", "48 heures", "7 jours").forEach { fact ->
            assertTrue("the French privacy text no longer mentions: $fact", FR_TEXTS.aboutPrivacyVault.contains(fact))
        }
    }

    /** Reads the `group = "…"` of every entry under `[libraries]`. */
    private fun declaredGroups(): List<String> {
        var inLibraries = false
        return catalogue.readLines().mapNotNull { raw ->
            val line = raw.trim()
            if (line.startsWith("[")) {
                inLibraries = line == "[libraries]"
                return@mapNotNull null
            }
            if (!inLibraries) return@mapNotNull null
            GROUP_RE.find(line)?.groupValues?.get(1)
        }
    }

    private companion object {
        val GROUP_RE = Regex("""group\s*=\s*"([^"]+)"""")

        val LANGUAGES = listOf(FR_TEXTS, EN_TEXTS)

        /** "et" and "dont" as whole words: what joined the names when the list was French only. */
        val FRENCH_JOINING_WORD = Regex("""\b(et|dont)\b""")
    }
}
