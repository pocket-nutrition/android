// SPDX-License-Identifier: MPL-2.0
package org.pocketnutrition.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.dropShadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.dp
import org.pocketnutrition.core.design.PnTheme

/**
 * A card on the ground of a screen or of a sheet: its fill, the 1 px edge of [PnTheme.cardBorder] and the shadow
 * of [PnTheme.cardShadowColor]. Both are always drawn: each theme makes one of the two transparent, so no
 * screen has to know which. A field drawn directly on the ground is a card too.
 *
 * Not for a card set on another card or on a tinted surface, which keeps its own hairline.
 *
 * Never put a `clip` before it, which would cut the shadow off: clip after it, or ask with `clipsContent`.
 * Radius and padding stay with the caller.
 */
internal fun Modifier.pnCard(
    theme: PnTheme,
    shape: Shape,
    fill: Color = theme.cardBackground,
    /** The edge, when the card has a state of its own to show there (a field's focus, a selected card). */
    border: BorderStroke = BorderStroke(1.dp, theme.cardBorder),
    /**
     * Cuts the card and what it holds to its shape, for a card that clipped before it drew. A `clip` after the
     * card cuts what it holds only. The two differ by the anti-aliasing of the corners, which is why both exist:
     * each card keeps the one it had. The shadow is never cut.
     */
    clipsContent: Boolean = false,
): Modifier =
    pnCardShadow(theme, shape)
        .then(if (clipsContent) Modifier.clip(shape) else Modifier)
        .background(fill, shape)
        .border(border, shape)

/**
 * The shadow of [pnCard] alone, for what sits on the ground like a card but keeps a fill of its own.
 * Nothing shows where the theme marks a card's edge with a hairline instead.
 */
internal fun Modifier.pnCardShadow(theme: PnTheme, shape: Shape): Modifier =
    dropShadow(shape) {
        radius = maskBlurRadius(theme.cardShadowBlur.toPx())
        offset = Offset(0f, theme.cardShadowOffsetY.toPx())
        color = theme.cardShadowColor
    }

/**
 * A block of text set inside a card (a licence notice, recovery codes, a phrase to copy): [PnTheme.insetBackground]
 * with the 1 px edge of [PnTheme.insetBorder].
 */
internal fun Modifier.pnInset(theme: PnTheme, shape: Shape): Modifier =
    background(theme.insetBackground, shape).border(1.dp, theme.insetBorder, shape)

/**
 * The radius Compose's shadow needs to blur like a CSS `box-shadow` of [cssBlurPx], which is how the theme counts
 * its blur. CSS blurs with a Gaussian of deviation blur / 2; the mask filter behind Compose's shadow uses a
 * deviation of 0.57735 × radius + 0.5. Zero stays zero: no blur.
 */
internal fun maskBlurRadius(cssBlurPx: Float): Float =
    ((cssBlurPx / 2f - MASK_SIGMA_OFFSET) / MASK_SIGMA_PER_RADIUS).coerceAtLeast(0f)

private const val MASK_SIGMA_PER_RADIUS = 0.57735f
private const val MASK_SIGMA_OFFSET = 0.5f
