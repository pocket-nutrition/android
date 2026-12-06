// SPDX-License-Identifier: MPL-2.0
package org.pocketnutrition.ui

import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.pocketnutrition.core.FEEDBACK_CATEGORIES
import org.pocketnutrition.core.FEEDBACK_ENGLISH
import org.pocketnutrition.core.FeedbackInput

/**
 * French copy sets a no-break space (U+00A0) before : ; ? ! and inside « », so a line break never leaves
 * the mark alone at the start of a line: "Erreur\u00A0: …", "Supprimer ce repas\u00A0?". Scans the string
 * literals of the same French copy as [FrenchApostropheTest]; iOS checks the same rule with the same
 * character, in `FrenchSpacingTests`.
 */
class FrenchSpacingTest {

    @Test
    fun `no French string has an ordinary space before a colon, semicolon, question or exclamation mark`() {
        val offending = FRENCH_SOURCES.flatMap { (path, startMarker) ->
            val file = File(path)
            assertTrue("$path not found", file.isFile)
            val text = file.readText()
            val start = startMarker?.let { marker -> text.indexOf(marker).also { check(it >= 0) { "$marker not in $path" } } } ?: 0
            val literals = KotlinStringLiterals.scan(text.substring(start))
            // Guards the scanner itself: a scanner that found nothing would pass the check below.
            assertTrue("no literal found in $path", literals.size > 20)
            offending(literals).map { "${file.name}: $it" }
        }
        assertTrue("Ordinary space before : ; ? ! or inside « », use \\u00A0:\n" + offending.joinToString("\n"), offending.isEmpty())
    }

    @Test
    fun `the report sheet's French labels put a no-break space before a colon`() {
        val shown = FEEDBACK_CATEGORIES.flatMap { category ->
            listOf(category.fr) + category.errors.flatMap { error ->
                listOf(error.fr) + when (val input = error.input) {
                    is FeedbackInput.Select -> input.options.map { it.fr }
                    is FeedbackInput.Text -> listOfNotNull(input.placeholder)
                    is FeedbackInput.Number, is FeedbackInput.NumberUnit -> emptyList()
                }
            }
        } + FEEDBACK_ENGLISH.keys
        assertTrue("ex\u00A0: poivre, poivre moulu" in shown)
        assertEquals(emptyList<String>(), offending(shown))
    }

    @Test
    fun `the check catches an ordinary space before each mark and inside guillemets, and accepts U+00A0`() {
        val flagged = listOf("Erreur : x", "a ; b", "Ménopausée ?", "Oui !", "« riz", "riz »")
        assertEquals(flagged, offending(flagged))
        val accepted = listOf(
            "Erreur\u00A0: x", "Erreur\\u00A0: x", "«\u00A0riz\u00A0»", "«\\u00A0riz\\u00A0»",
            "https://example.org", "HH:mm", "75 %",
        )
        assertEquals(emptyList<String>(), offending(accepted))
        // Interpolated code is not text: an Elvis operator inside ${…} is not a French question mark.
        assertEquals(listOf("Recette\\u00A0: ", "", ""), KotlinStringLiterals.scan("val a = \"Recette\\u00A0: \${b ?: \"\"}\""))
    }

    private companion object {
        const val SRC = "src/main/kotlin/org/pocketnutrition"

        /** Each French copy, from the text that starts it (null: the whole file is French). */
        val FRENCH_SOURCES = listOf(
            "$SRC/ui/FrStrings.kt" to null,
            "$SRC/ui/vault/VaultStrings.kt" to "object VaultFr",
            "$SRC/ui/targets/TargetStrings.kt" to "object TargetsFr",
        )

        /** An ordinary space (U+0020) right before : ; ? ! or », or right after «. */
        val ORDINARY_SPACE = Regex(" [:;?!»]|« ")

        fun offending(texts: List<String>): List<String> = texts.filter { ORDINARY_SPACE.containsMatchIn(it) }
    }
}

/**
 * The text of every string literal in Kotlin source, skipping comments and char literals. `${…}`
 * templates are code, not text: they split a literal, and literals nested inside them are scanned too.
 * Escapes are kept as written (`\u00A0` stays six characters), so a no-break space passes either way.
 */
internal object KotlinStringLiterals {
    fun scan(source: String): List<String> = Scanner(source).also { it.code(insideTemplate = false) }.literals

    private class Scanner(val src: String) {
        var i = 0
        val literals = mutableListOf<String>()

        fun code(insideTemplate: Boolean) {
            var depth = 0
            while (i < src.length) {
                when {
                    src.startsWith("//", i) -> while (i < src.length && src[i] != '\n') i++
                    src.startsWith("/*", i) -> i = src.indexOf("*/", i + 2).let { if (it < 0) src.length else it + 2 }
                    src[i] == '"' -> string()
                    src[i] == '\'' -> i = if (src.getOrNull(i + 1) == '\\') src.indexOf('\'', i + 3) + 1 else i + 3
                    else -> {
                        if (src[i] == '{' || src[i] == '(') depth++
                        if (src[i] == '}' || src[i] == ')') {
                            if (depth == 0 && insideTemplate) { i++; return }
                            depth--
                        }
                        i++
                    }
                }
            }
        }

        fun string() {
            val raw = src.startsWith("\"\"\"", i)
            i += if (raw) 3 else 1
            val text = StringBuilder()
            while (i < src.length) {
                when {
                    src.startsWith("\${", i) -> {
                        literals += text.toString()
                        text.clear()
                        i += 2
                        code(insideTemplate = true)
                    }
                    !raw && src[i] == '\\' -> { text.append(src, i, minOf(i + 2, src.length)); i += 2 }
                    raw && src.startsWith("\"\"\"", i) -> { i += 3; break }
                    !raw && src[i] == '"' -> { i++; break }
                    else -> { text.append(src[i]); i++ }
                }
            }
            literals += text.toString()
        }
    }
}
