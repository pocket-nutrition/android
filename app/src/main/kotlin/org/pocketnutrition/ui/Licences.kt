// SPDX-License-Identifier: MPL-2.0
package org.pocketnutrition.ui

/**
 * A licence or notice text the app carries, copied byte for byte from the component's own artifact or
 * repository into `src/main/resources/org/pocketnutrition/licences/`. Java resources rather than `res/raw`
 * so the unit tests read the very files the release build packages (they land at the root of the APK and
 * the bundle, outside `res/`, where R8 leaves them alone).
 *
 * Where each file comes from, checked against the version in use (`./gradlew :app:dependencies
 * --configuration releaseRuntimeClasspath`):
 * - `apache-2.0.txt`: https://www.apache.org/licenses/LICENSE-2.0.txt. §4(a) asks that every recipient of
 *   an Apache-2.0 work is given a copy of the licence, and the app is such a copy.
 * - `kotlin-NOTICE.txt`, `threetenbp-LICENSE.txt`: the Kotlin repository's `license/` folder. Part of
 *   `kotlin.time` in the standard library is derived from the ThreeTen backport (BSD 3-Clause).
 * - `kotlinx-coroutines-NOTICE.txt` (1.10.2), `kotlinx-serialization-NOTICE.txt` (1.13.0): each
 *   repository's `license/NOTICE.txt` at that tag.
 * - `zxing-NOTICE.txt`: the ZXing repository's `NOTICE` at `zxing-3.5.4`.
 * - `okhttp-publicsuffix-NOTICE.txt`: `okhttp3/internal/publicsuffix/NOTICE` inside okhttp-4.12.0.jar,
 *   for the Public Suffix List (MPL-2.0) the jar embeds.
 * - `libsodium-LICENSE.txt`: libsodium's `LICENSE` at `1.0.20-RELEASE`, the version lazysodium-android
 *   5.2.0 bundles (its `libsodium.so` reports 1.0.20).
 * - `libffi-LICENSE.txt`: JNA's `native/libffi/LICENSE` at 5.17.0; libffi is built into `libjnidispatch.so`.
 * - `libyuv-LICENSE.txt`: libyuv's `LICENSE`; CameraX core links it into `libimage_processing_util_jni.so`.
 *
 * A dependency bump means checking these again: years and versions change.
 */
internal enum class BundledText(val fileName: String) {
    APACHE_2_0("apache-2.0.txt"),
    KOTLIN_NOTICE("kotlin-NOTICE.txt"),
    KOTLINX_COROUTINES_NOTICE("kotlinx-coroutines-NOTICE.txt"),
    KOTLINX_SERIALIZATION_NOTICE("kotlinx-serialization-NOTICE.txt"),
    ZXING_NOTICE("zxing-NOTICE.txt"),
    OKHTTP_PUBLIC_SUFFIX_NOTICE("okhttp-publicsuffix-NOTICE.txt"),
    LIBSODIUM_LICENSE("libsodium-LICENSE.txt"),
    LIBFFI_LICENSE("libffi-LICENSE.txt"),
    LIBYUV_LICENSE("libyuv-LICENSE.txt"),
    THREETENBP_LICENSE("threetenbp-LICENSE.txt"),
    ;

    /** The text as shipped, or null if the resource is missing from the build. */
    fun read(): String? = BundledText::class.java.getResourceAsStream("$LICENCES_DIR/$fileName")
        ?.use { stream -> stream.reader(Charsets.UTF_8).readText() }
}

private const val LICENCES_DIR = "/org/pocketnutrition/licences"

/**
 * A notice shown on the About screen: whose it is and the bundled text that carries it. The heading is a
 * proper noun, like the component names, so it is not translated; nor is the text, which is legal text
 * and stays as its authors wrote it.
 */
internal class ShownNotice(val heading: String, val text: BundledText)

/**
 * Every notice the licences of the packaged components ask to be reproduced: the NOTICE files of the
 * Apache-2.0 components that have one (§4(d)), the ISC, MIT and BSD notices "in all copies" or "in the
 * documentation and/or other materials provided with the distribution", and the Public Suffix List's MPL
 * notice, which says where its source is.
 */
internal val SHOWN_NOTICES = listOf(
    ShownNotice("libsodium 1.0.20", BundledText.LIBSODIUM_LICENSE),
    ShownNotice("libffi", BundledText.LIBFFI_LICENSE),
    ShownNotice("libyuv", BundledText.LIBYUV_LICENSE),
    ShownNotice("ThreeTen Backport", BundledText.THREETENBP_LICENSE),
    ShownNotice("Kotlin", BundledText.KOTLIN_NOTICE),
    ShownNotice("kotlinx.coroutines", BundledText.KOTLINX_COROUTINES_NOTICE),
    ShownNotice("kotlinx.serialization", BundledText.KOTLINX_SERIALIZATION_NOTICE),
    ShownNotice("ZXing", BundledText.ZXING_NOTICE),
    ShownNotice("OkHttp — Public Suffix List", BundledText.OKHTTP_PUBLIC_SUFFIX_NOTICE),
)

private val RULE_LINE = Regex("""^[=\-]{3,}$""")
private val BANNER_LINE = Regex("""^==(.*)==$""")
private val COMMENT_PREFIX = Regex("""^\*\s?""")

/**
 * [raw] as it reads on a phone. The files are wrapped at about 72 columns for a terminal; on a narrow
 * screen those hard breaks fall mid-line, so each paragraph is joined back into one line and the screen
 * wraps it. Nothing is reworded: a C comment frame (`/*`, ` * `, ` */`) and the `====` rules and borders
 * around a NOTICE heading are the only characters dropped. A copyright line or a bullet keeps its own line.
 */
internal fun licenceDisplayText(raw: String): String {
    val lines = raw.lines().map { it.trim() }
    val isComment = lines.firstOrNull { it.isNotEmpty() } == "/*"
    val kept = lines.mapNotNull { line ->
        when {
            isComment && (line == "/*" || line == "*/") -> null
            RULE_LINE.matches(line) -> null
            else -> {
                val unframed = if (isComment) line.replaceFirst(COMMENT_PREFIX, "") else line
                BANNER_LINE.matchEntire(unframed)?.groupValues?.get(1)?.trim() ?: unframed
            }
        }
    }
    return paragraphs(kept).joinToString("\n\n") { paragraph ->
        paragraph.fold(StringBuilder()) { text, line ->
            when {
                text.isEmpty() -> text.append(line)
                startsOwnLine(line) -> text.append('\n').append(line)
                else -> text.append(' ').append(line)
            }
        }.toString()
    }
}

private fun startsOwnLine(line: String): Boolean =
    line.startsWith("Copyright") || line.startsWith("* ") || line.startsWith("- ")

/** Runs of non-blank lines; blank lines separate them, however many there are. */
private fun paragraphs(lines: List<String>): List<List<String>> {
    val result = mutableListOf<List<String>>()
    var current = mutableListOf<String>()
    lines.forEach { line ->
        if (line.isEmpty()) {
            if (current.isNotEmpty()) result += current
            current = mutableListOf()
        } else {
            current += line
        }
    }
    if (current.isNotEmpty()) result += current
    return result
}
