// SPDX-License-Identifier: MPL-2.0
package org.pocketnutrition.ui

import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * A tab's title: the serif, the same size on all four tabs, pinned above the tab's scrolling content so it
 * never scrolls away (iOS swaps its large title for the bar's small one; this stays put). TalkBack reads it as
 * a heading. [actions] sit at its end (Journal's date picker, Mes plats' menu). Inside a [PnHeader] it takes the
 * header's colours.
 */
@Composable
internal fun TabTitle(text: String, modifier: Modifier = Modifier, actions: @Composable RowScope.() -> Unit = {}) {
    Row(modifier = modifier.heightIn(min = 48.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(
            text = text,
            color = pnHeaderColors.foreground,
            fontFamily = FontFamily.Serif,
            fontSize = 28.sp,
            fontWeight = FontWeight.Medium,
            modifier = Modifier.weight(1f).semantics { heading() },
        )
        actions()
    }
}
