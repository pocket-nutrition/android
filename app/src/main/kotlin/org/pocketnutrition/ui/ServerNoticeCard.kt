// SPDX-License-Identifier: MPL-2.0
package org.pocketnutrition.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withLink
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch
import org.pocketnutrition.R
import org.pocketnutrition.core.design.PnColor
import org.pocketnutrition.recognition.ServerNotice
import org.pocketnutrition.recognition.ServerNotices
import org.pocketnutrition.recognition.hostOf

// A recognition server's newest unseen message, as an amber card directly under the capture tiles, and the
// confirmation every link a server gives goes through. The words of the message are the server's; the card
// only ever names the server by the host of the address set in the settings. As iOS `ServerNoticeCard`.

/** Lines of the body shown while the card is folded. */
private const val FOLDED_BODY_LINES = 2

/** The card for the server at [baseUrl], or nothing when it has no message left to show on this phone. */
@Composable
internal fun ServerNoticeCard(baseUrl: String, modifier: Modifier = Modifier) {
    val store = ServerNotices.store ?: return
    val notice = store.entryFor(baseUrl)?.noticeToShow ?: return
    val host = hostOf(baseUrl) ?: return
    val strings = Strings.active
    val scope = rememberCoroutineScope()
    var expanded by remember(notice.id) { mutableStateOf(false) }
    var confirming by remember { mutableStateOf<String?>(null) }
    val shape = RoundedCornerShape(14.dp)

    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(PnColor.StatusWarnSoft, shape)
            .border(1.dp, PnColor.StatusWarn, shape)
            .padding(start = 14.dp, end = 14.dp, top = 12.dp, bottom = 8.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Text(strings.serverNoticeFrom(host), color = PnColor.OnSoftWarn, fontSize = 11.sp, fontWeight = FontWeight.Medium)
        Text(
            notice.title,
            color = PnColor.OnSoftWarn,
            fontSize = 15.sp,
            lineHeight = 20.sp,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.semantics { heading() },
        )
        NoticeBody(notice.body, expanded, onToggle = { expanded = !expanded })
        NoticeActions(
            notice = notice,
            expanded = expanded,
            onLearnMore = { confirming = it },
            onDismiss = { scope.launch { store.dismiss(baseUrl, notice.id) } },
        )
    }
    confirming?.let { url -> OpenLinkDialog(host = host, url = url, onDismiss = { confirming = null }) }
}

@Composable
private fun NoticeActions(notice: ServerNotice, expanded: Boolean, onLearnMore: (String) -> Unit, onDismiss: () -> Unit) {
    val strings = Strings.active
    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        val url = notice.url
        if (expanded && url != null) {
            TextButton(onClick = { onLearnMore(url) }, contentPadding = ButtonDefaults.TextButtonWithIconContentPadding) {
                Text(strings.SERVER_NOTICE_LEARN_MORE, color = PnColor.BrandLeafDeep, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                PnIcon(R.drawable.ic_open_in_new, tint = PnColor.BrandLeafDeep, size = 14.dp, modifier = Modifier.padding(start = 4.dp))
            }
        }
        Spacer(Modifier.weight(1f))
        OutlinedButton(
            onClick = onDismiss,
            modifier = Modifier.heightIn(min = 40.dp),
            border = BorderStroke(1.dp, PnColor.StatusWarn),
            colors = ButtonDefaults.outlinedButtonColors(containerColor = PnColor.SurfaceCard, contentColor = PnColor.BrandLeafDeep),
        ) {
            Text(strings.SERVER_NOTICE_DISMISS, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
        }
    }
}

/**
 * The body, folded to two lines ending in "Lire la suite", or whole and ending in "Réduire". Only those two links
 * fold and unfold: a tap elsewhere on the card does nothing. A body that fits in two lines gets no link at all.
 *
 * Folding needs the laid-out text: it is first drawn whole, clipped to two lines; if it overflows, it is cut where
 * the second line ends, and cut back a word at a time until the cut text, an ellipsis and the link fit.
 */
@Composable
private fun NoticeBody(body: String, expanded: Boolean, onToggle: () -> Unit) {
    val strings = Strings.active
    val links = TextLinkStyles(SpanStyle(color = PnColor.BrandLeafDeep, fontWeight = FontWeight.SemiBold))
    fun AnnotatedString.Builder.toggle(label: String) {
        withLink(LinkAnnotation.Clickable(tag = "fold", styles = links) { onToggle() }) { append(label) }
    }
    if (expanded) {
        Text(
            buildAnnotatedString {
                append(body)
                append(' ')
                toggle(strings.SERVER_NOTICE_SHOW_LESS)
            },
            color = PnColor.OnSoftWarn,
            fontSize = 13.sp,
            lineHeight = 18.sp,
        )
        return
    }
    var cut by remember(body, strings) { mutableStateOf<Int?>(null) }
    val shown = cut
    val text = if (shown == null) {
        AnnotatedString(body)
    } else {
        buildAnnotatedString {
            append(body.substring(0, shown).trimEnd())
            append("… ")
            toggle(strings.SERVER_NOTICE_READ_MORE)
        }
    }
    Text(
        text,
        color = PnColor.OnSoftWarn,
        fontSize = 13.sp,
        lineHeight = 18.sp,
        maxLines = FOLDED_BODY_LINES,
        overflow = TextOverflow.Clip,
        onTextLayout = { layout ->
            if (!layout.hasVisualOverflow) return@Text
            cut = if (shown == null) {
                layout.getLineEnd(FOLDED_BODY_LINES - 1, visibleEnd = true)
            } else {
                foldCutBefore(body, shown)
            }
        },
    )
}

/**
 * Where to cut [text] next when cutting at [cut] still left no room for the link: at the last space before it,
 * or one character earlier when the word has no space to break at. Never below zero.
 */
internal fun foldCutBefore(text: String, cut: Int): Int {
    if (cut <= 0) return 0
    val trimmed = text.substring(0, cut).trimEnd()
    val space = trimmed.lastIndexOfAny(charArrayOf(' ', '\n'))
    return if (space > 0) space else (trimmed.length - 1).coerceAtLeast(0)
}

/**
 * Asked before an address a recognition server gave is opened: names the server by [host], shows [url] whole,
 * in a monospace face, and opens it in the browser only on "Ouvrir".
 */
@Composable
internal fun OpenLinkDialog(host: String, url: String, onDismiss: () -> Unit) {
    val strings = Strings.active
    val context = LocalContext.current
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(strings.OPEN_LINK_TITLE, color = PnColor.InkDefault) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(strings.openLinkBody(host), color = PnColor.InkSoft)
                SelectionContainer {
                    Text(
                        url,
                        color = PnColor.InkDefault,
                        fontFamily = FontFamily.Monospace,
                        fontSize = 13.sp,
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(PnColor.SurfaceCream, RoundedCornerShape(10.dp))
                            .padding(10.dp),
                    )
                }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                onDismiss()
                openInBrowser(context, url)
            }) { Text(strings.OPEN_LINK_OPEN, color = PnColor.BrandLeafDeep, fontWeight = FontWeight.SemiBold) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(strings.OPEN_LINK_CANCEL, color = PnColor.InkSoft) }
        },
        containerColor = PnColor.SurfaceCard,
    )
}
