// SPDX-License-Identifier: MPL-2.0
package org.pocketnutrition.ui

import androidx.annotation.DrawableRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * An icon from `res/drawable/ic_*.xml`: vector drawables copied from Google's Material Symbols
 * (Outlined, weight 400; `_fill` marks the filled variant), Apache-2.0, credited on the About screen.
 * Each stands for the SF Symbol iOS shows at the same place. [contentDescription] is null for an icon
 * beside text that already says what it means.
 */
@Composable
internal fun PnIcon(
    @DrawableRes id: Int,
    tint: Color,
    modifier: Modifier = Modifier,
    size: Dp = 20.dp,
    contentDescription: String? = null,
) {
    Icon(painter = painterResource(id), contentDescription = contentDescription, tint = tint, modifier = modifier.size(size))
}

/** An icon followed by its text, as iOS's `Label(_:systemImage:)` draws it. */
@Composable
internal fun IconLabel(
    @DrawableRes icon: Int,
    text: String,
    color: Color,
    modifier: Modifier = Modifier,
    fontSize: TextUnit = 13.sp,
    fontWeight: FontWeight? = null,
    lineHeight: TextUnit = TextUnit.Unspecified,
    iconSize: Dp = 18.dp,
) {
    Row(modifier = modifier, horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.Top) {
        PnIcon(icon, tint = color, size = iconSize)
        Text(text = text, color = color, fontSize = fontSize, fontWeight = fontWeight, lineHeight = lineHeight)
    }
}
