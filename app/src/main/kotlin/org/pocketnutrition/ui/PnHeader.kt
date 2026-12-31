// SPDX-License-Identifier: MPL-2.0
package org.pocketnutrition.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ButtonColors
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.pocketnutrition.R
import org.pocketnutrition.core.design.PnTheme

/** What is drawn in a screen's header: its title, its second line, and its actions. */
@Immutable
internal class PnHeaderColors(
    /** The title, the back arrow, plain icons, the key figure under the title. */
    val foreground: Color,
    /** The second line under the title: a date, a caption. */
    val foregroundSoft: Color,
    /** An action written as text or as a tinted icon: Close, Done. */
    val tint: Color,
    /** A small mark in the brand's leaf where the header is light: the chevron of a title that opens a menu. */
    val accent: Color,
)

/**
 * The colours of the header being drawn. Set by [PnHeader]; null outside one, where [pnHeaderColors] gives the
 * theme's plain text and greens.
 */
internal val LocalPnHeaderColors = staticCompositionLocalOf<PnHeaderColors?> { null }

/**
 * The header of a screen: the status bar, the navigation icons, the title, its second line and its key figure.
 *
 * It paints the band of [PnTheme.headerBackground] behind what it holds, up to the top of what it is shown in
 * (the status bar sits on it) and across its whole width, and gives its content the header colours through
 * [LocalPnHeaderColors]. When [cardFollows], the first thing under the header being a card or a field drawn as
 * one, the band continues [PnTheme.headerOverlap] under it. This is paint only: the header takes the room its
 * content takes, and nothing moves.
 *
 * A screen shown as a sheet that reaches the top of the display has the same header as when it is a page: the
 * sheet cuts the band to its own shape.
 */
@Composable
internal fun PnHeader(
    modifier: Modifier = Modifier,
    cardFollows: Boolean = false,
    /** How far the band continues into the gap under the header when no card follows. Paint only. */
    bandBelow: Dp = 0.dp,
    verticalArrangement: Arrangement.Vertical = Arrangement.Top,
    content: @Composable ColumnScope.() -> Unit,
) {
    val theme = LocalPnTheme.current
    val band = theme.headerBackground
    val overlap = if (cardFollows) theme.headerOverlap else bandBelow
    val colors = remember(theme) { theme.headerColors() }
    Column(
        modifier = modifier
            .fillMaxWidth()
            .drawBehind {
                drawRect(
                    color = band,
                    topLeft = Offset(-BAND_BLEED_PX, -BAND_BLEED_PX),
                    size = Size(size.width + 2 * BAND_BLEED_PX, BAND_BLEED_PX + size.height + overlap.toPx()),
                )
            },
        verticalArrangement = verticalArrangement,
    ) {
        CompositionLocalProvider(LocalPnHeaderColors provides colors, content = { content() })
    }
}

/**
 * The header row of a screen opened over the tabs and closed by a word: the serif title, a spinner while
 * [isWorking], then "Close" (none without [onClose]). TalkBack reads the title as a heading. Takes the colours of
 * the [PnHeader] it is in.
 */
@Composable
internal fun TitleAndCloseRow(
    title: String,
    onClose: (() -> Unit)?,
    modifier: Modifier = Modifier,
    fontSize: TextUnit = 24.sp,
    isWorking: Boolean = false,
) {
    val colors = pnHeaderColors
    Row(
        modifier = modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = title,
            color = colors.foreground,
            fontFamily = FontFamily.Serif,
            fontSize = fontSize,
            fontWeight = FontWeight.Medium,
            modifier = Modifier.weight(1f).semantics { heading() },
        )
        if (isWorking) CircularProgressIndicator(modifier = Modifier.padding(end = 8.dp), color = colors.tint, strokeWidth = 2.dp)
        if (onClose != null) {
            TextButton(onClick = onClose, colors = headerTextButtonColors()) {
                Text(Strings.active.aboutClose, color = colors.tint, fontSize = 14.sp)
            }
        }
    }
}

/**
 * The header row of a screen pushed from another: the back arrow, the serif title, then [actions]. TalkBack reads
 * the title as a heading. Takes the colours of the [PnHeader] it is in.
 */
@Composable
internal fun BackAndTitleRow(
    title: String,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    lineHeight: TextUnit = TextUnit.Unspecified,
    actions: @Composable RowScope.() -> Unit = {},
) {
    val colors = pnHeaderColors
    Row(modifier = modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        IconButton(onClick = onBack, modifier = Modifier.semantics { contentDescription = Strings.active.questionnaireBack }) {
            PnIcon(R.drawable.ic_chevron_right, tint = colors.foreground, modifier = Modifier.rotate(180f), size = 24.dp)
        }
        Text(
            title,
            color = colors.foreground,
            fontFamily = FontFamily.Serif,
            fontSize = 24.sp,
            lineHeight = lineHeight,
            fontWeight = FontWeight.Medium,
            modifier = Modifier.weight(1f).semantics { heading() },
        )
        actions()
    }
}

/**
 * The colours of a text button in a header: its press and focus highlights take the header's action colour.
 * Material3's own choice, the scheme's primary, is the band's colour in a theme with a dark header.
 */
@Composable
internal fun headerTextButtonColors(): ButtonColors = ButtonDefaults.textButtonColors(contentColor = pnHeaderColors.tint)

/**
 * The colours of the header this is called in: the band's inside a [PnHeader]; elsewhere, on a card or on the
 * ground, the theme's text and greens.
 */
internal val pnHeaderColors: PnHeaderColors
    @Composable @ReadOnlyComposable get() = LocalPnHeaderColors.current ?: LocalPnTheme.current.plainColors()

private fun PnTheme.headerColors() = PnHeaderColors(headerForeground, headerForegroundSoft, headerTint, headerAccent)

private fun PnTheme.plainColors() = PnHeaderColors(foreground, foregroundSoft, tint, accent)

/**
 * How far the band is painted beyond the header, upwards and sideways: more than any status bar or display
 * cutout. The window clips what is left over.
 */
private const val BAND_BLEED_PX = 4096f
