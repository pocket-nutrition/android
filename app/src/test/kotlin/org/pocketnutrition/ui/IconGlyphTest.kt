// SPDX-License-Identifier: MPL-2.0
package org.pocketnutrition.ui

import java.io.File
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The UI draws its icons from Material Symbols (see [PnIcon]), as iOS draws SF Symbols: an emoji or a
 * text glyph standing in for an icon takes neither the tint nor the size of the text beside it, and a
 * screen reader reads it out by its Unicode name. Food emoji (food groups, cooking methods, serving units)
 * are content, the same on iOS, and are not checked here.
 */
class IconGlyphTest {
    @Test
    fun `no emoji or text glyph stands in for an icon in the UI code`() {
        val sources = File("src/main/kotlin/org/pocketnutrition/ui").walkTopDown().filter { it.extension == "kt" }.toList()
        assertTrue("no UI source found", sources.isNotEmpty())
        val offending = sources.flatMap { file ->
            file.readLines().mapIndexedNotNull { index, line ->
                val code = line.trim()
                val isComment = code.startsWith("//") || code.startsWith("*") || code.startsWith("/*")
                val glyph = ICON_GLYPHS.firstOrNull { it in code }
                if (!isComment && glyph != null) "${file.name}:${index + 1} uses '$glyph'" else null
            }
        }
        assertTrue(offending.joinToString("\n"), offending.isEmpty())
    }

    private companion object {
        val ICON_GLYPHS = listOf(
            "📷", "🎙", "🔒", "ℹ️", "⚙️", "⋯", "▾", "▴", "▸", "⌄", "☑", "☐", "✓", "★", "⚡", "↺", "↗", "↑", "↓", "✕", "■",
            // A chevron glued to a label or standing alone; "›" between two words of a breadcrumb is text, as on iOS.
            "\"›\"", "\" ›\"",
        )
    }
}
