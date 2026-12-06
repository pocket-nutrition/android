// SPDX-License-Identifier: MPL-2.0
package org.pocketnutrition.ui

import java.io.File
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * French typography uses the typographic apostrophe: "l’erreur", not "l'erreur". The store listings and
 * screenshots already do, and a mix shows on screen. Scans the string literals of every French copy in
 * the app; English copy keeps its straight apostrophes.
 */
class FrenchApostropheTest {

    @Test
    fun `no French string has a straight apostrophe between letters`() {
        val offending = FRENCH_SOURCES.flatMap { (path, startMarker) ->
            val file = File(path)
            assertTrue("$path not found", file.isFile)
            val lines = file.readLines()
            val start = startMarker?.let { marker -> lines.indexOfFirst { it.startsWith(marker) }.also { check(it >= 0) { "$marker not in $path" } } } ?: 0
            lines.withIndex().drop(start).flatMap { (index, line) ->
                val code = line.trim()
                if (code.startsWith("//") || code.startsWith("*") || code.startsWith("/*")) return@flatMap emptyList()
                // The feedback catalog pairs a French label with its English one: only the left side is French.
                val french = if (path.endsWith("FeedbackCatalog.kt")) code.substringBefore("\" to \"") else code
                STRING_LITERAL.findAll(french).map { it.value }.filter { STRAIGHT_APOSTROPHE.containsMatchIn(it) }
                    .map { "${file.name}:${index + 1} $it" }.toList()
            }
        }
        assertTrue("Straight apostrophes in French strings, use ’:\n" + offending.joinToString("\n"), offending.isEmpty())
    }

    private companion object {
        const val SRC = "src/main/kotlin/org/pocketnutrition"

        /** Each French copy, from the line that starts it (null: the whole file is French). */
        val FRENCH_SOURCES = listOf(
            "$SRC/ui/FrStrings.kt" to null,
            "$SRC/ui/vault/VaultStrings.kt" to "object VaultFr",
            "$SRC/ui/targets/TargetStrings.kt" to "object TargetsFr",
            "$SRC/core/FeedbackCatalog.kt" to null,
        )

        val STRING_LITERAL = Regex("\"(?:[^\"\\\\]|\\\\.)*\"")
        val STRAIGHT_APOSTROPHE = Regex("\\p{L}'\\p{L}")
    }
}
