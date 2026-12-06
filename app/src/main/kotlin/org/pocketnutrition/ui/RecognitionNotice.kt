// SPDX-License-Identifier: MPL-2.0
package org.pocketnutrition.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.text.InlineTextContent
import androidx.compose.foundation.text.appendInlineContent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.text.Placeholder
import androidx.compose.ui.text.PlaceholderVerticalAlign
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import org.pocketnutrition.R
import org.pocketnutrition.core.design.PnColor

// The recognition notice (website#229): photo and voice recognition is an experimental service with limited
// capacity. In full where there is room (settings, the vault's hero, the first-use explainers); elsewhere the
// short line or an info button, each opening [RecognitionNoticeDialog]. As iOS `RecognitionNotice`.

/** The notice in full, with one "OK". TalkBack reads the title, then the body. */
@Composable
internal fun RecognitionNoticeDialog(onDismiss: () -> Unit) {
    val strings = Strings.active
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(strings.RECOGNITION_NOTICE_TITLE, color = PnColor.InkDefault) },
        text = { Text(strings.RECOGNITION_NOTICE_BODY, color = PnColor.InkSoft) },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text(strings.ROW_CONFIRM, color = PnColor.BrandLeafDeep) }
        },
        containerColor = PnColor.SurfaceCard,
    )
}

/**
 * The recognition server does not take this account's captures (website#232): shown in place of a recording, the
 * camera or the photo library, under the notice's title, with one "OK". As iOS.
 */
@Composable
internal fun RecognitionClosedDialog(onDismiss: () -> Unit) {
    val strings = Strings.active
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(strings.RECOGNITION_NOTICE_TITLE, color = PnColor.InkDefault) },
        text = { Text(strings.RECOGNITION_CLOSED_BODY, color = PnColor.InkSoft) },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text(strings.ROW_CONFIRM, color = PnColor.BrandLeafDeep) }
        },
        containerColor = PnColor.SurfaceCard,
    )
}

/** The outlined "i" that opens the dialog, on a 48 dp target, labelled for TalkBack. */
@Composable
internal fun RecognitionInfoButton(onOpen: () -> Unit) {
    Box(
        modifier = Modifier
            .size(INFO_TARGET)
            .clickable(role = Role.Button, onClick = onOpen)
            .clearAndSetSemantics {
                contentDescription = Strings.active.RECOGNITION_NOTICE_MORE_A11Y
                role = Role.Button
                onClick { onOpen(); true }
            },
        contentAlignment = Alignment.Center,
    ) {
        PnIcon(R.drawable.ic_info, tint = PnColor.InkSoft, size = INFO_ICON)
    }
}

/**
 * The short line followed by the "i", the whole line one target: TalkBack reads the line, and offers "More about
 * this service" as the action. The "i" is drawn inline, after the last word, so it stays beside the text however
 * the line wraps or is aligned.
 */
@Composable
internal fun RecognitionShortLine(
    onOpen: () -> Unit,
    modifier: Modifier = Modifier,
    fontSize: TextUnit = 13.sp,
    lineHeight: TextUnit = TextUnit.Unspecified,
    textAlign: TextAlign? = null,
) {
    val strings = Strings.active
    val text = buildAnnotatedString {
        append(strings.RECOGNITION_NOTICE_SHORT)
        append("\u00A0")
        appendInlineContent(INFO_INLINE_ID, "ⓘ")
    }
    val inlineContent = mapOf(
        INFO_INLINE_ID to InlineTextContent(Placeholder(INFO_INLINE_SIZE, INFO_INLINE_SIZE, PlaceholderVerticalAlign.TextCenter)) {
            PnIcon(R.drawable.ic_info, tint = PnColor.InkSoft, size = INFO_ICON)
        },
    )
    Box(
        modifier = modifier
            .heightIn(min = INFO_TARGET)
            .clickable(role = Role.Button, onClickLabel = strings.RECOGNITION_NOTICE_MORE_A11Y, onClick = onOpen)
            .clearAndSetSemantics {
                contentDescription = strings.RECOGNITION_NOTICE_SHORT
                role = Role.Button
                onClick(label = strings.RECOGNITION_NOTICE_MORE_A11Y) { onOpen(); true }
            },
        contentAlignment = if (textAlign == TextAlign.Center) Alignment.Center else Alignment.CenterStart,
    ) {
        Text(
            text,
            inlineContent = inlineContent,
            color = PnColor.InkSoft,
            fontSize = fontSize,
            lineHeight = lineHeight,
            textAlign = textAlign,
        )
    }
}

/**
 * A first-use explainer's text, then the notice in full: so it is read at least once before the first photo or
 * recording. Scrolls when a large font size makes the two paragraphs taller than the dialog.
 */
@Composable
internal fun ExplainerWithNotice(body: String) {
    Column(
        modifier = Modifier.verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(body, color = PnColor.InkSoft)
        Text(Strings.active.RECOGNITION_NOTICE_BODY, color = PnColor.InkSoft)
    }
}

private val INFO_TARGET = 48.dp
private val INFO_ICON = 18.dp
private const val INFO_INLINE_ID = "info"
/** The inline "i"'s box, in the line's own font size, so it scales with it. */
private val INFO_INLINE_SIZE = 1.5.em
