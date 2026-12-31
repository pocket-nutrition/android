// SPDX-License-Identifier: MPL-2.0
package org.pocketnutrition.ui

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.withLink
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.sp
import androidx.core.net.toUri
import org.pocketnutrition.core.design.PnTheme

/** One run of a paragraph written with inline Markdown: plain, `**bold**` or `[label](url)`. */
internal sealed interface RichSpan {
    val text: String

    data class Plain(override val text: String) : RichSpan
    data class Bold(override val text: String) : RichSpan
    data class Link(override val text: String, val url: String) : RichSpan
}

private val RICH_MARKUP = Regex("""\*\*(.+?)\*\*|\[([^\]]+)]\(([^)\s]+)\)""")

/**
 * Splits [markdown] into its runs. Only the two forms the About copy uses are read, bold and link, which
 * is what lets the same strings serve iOS (`AttributedString(markdown:)`) and this app. Anything else is
 * kept as written: a credit must not vanish because of a stray bracket.
 */
internal fun parseRichText(markdown: String): List<RichSpan> {
    val spans = mutableListOf<RichSpan>()
    var cursor = 0
    RICH_MARKUP.findAll(markdown).forEach { match ->
        if (match.range.first > cursor) spans += RichSpan.Plain(markdown.substring(cursor, match.range.first))
        val bold = match.groups[1]?.value
        spans += if (bold != null) {
            RichSpan.Bold(bold)
        } else {
            RichSpan.Link(match.groupValues[2], match.groupValues[3])
        }
        cursor = match.range.last + 1
    }
    if (cursor < markdown.length) spans += RichSpan.Plain(markdown.substring(cursor))
    return spans
}

/**
 * Opens [url] in the browser. A device with no browser is unusual but possible (kiosk images, stripped
 * ROMs), and letting the exception through would crash the About screen of all places.
 */
internal fun openInBrowser(context: Context, url: String) {
    try {
        context.startActivity(Intent(Intent.ACTION_VIEW, url.toUri()))
    } catch (_: ActivityNotFoundException) {
        // Nothing sensible to fall back to: the link is the whole action.
    }
}

/**
 * A paragraph with inline links, written as Markdown in the string tables. A licence that asks for a
 * link to its text gets one where it is named, not in a list of URLs further down. The links are
 * underlined: colour alone would not mark them for everyone.
 */
@Composable
internal fun RichParagraph(markdown: String, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val theme = LocalPnTheme.current
    val text = remember(markdown, context, theme) { richAnnotatedString(markdown, theme) { openInBrowser(context, it) } }
    Text(text = text, color = theme.foregroundSoft, fontSize = 13.sp, lineHeight = 19.sp, modifier = modifier)
}

private fun richAnnotatedString(markdown: String, theme: PnTheme, open: (String) -> Unit): AnnotatedString = buildAnnotatedString {
    val linkStyles = TextLinkStyles(style = SpanStyle(color = theme.tint, textDecoration = TextDecoration.Underline))
    parseRichText(markdown).forEach { span ->
        when (span) {
            is RichSpan.Plain -> append(span.text)
            is RichSpan.Bold -> withStyle(SpanStyle(fontWeight = FontWeight.SemiBold, color = theme.foreground)) {
                append(span.text)
            }
            is RichSpan.Link -> withLink(LinkAnnotation.Url(span.url, linkStyles) { open(span.url) }) {
                append(span.text)
            }
        }
    }
}
