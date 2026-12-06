// SPDX-License-Identifier: MPL-2.0
package org.pocketnutrition.ui

import androidx.annotation.DrawableRes
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.pocketnutrition.R
import org.pocketnutrition.core.design.PnColor
import org.pocketnutrition.core.design.PnRadius

/**
 * The empty journal's four ways to log a meal, for a first launch: the builder holds all four, but its
 * icons say nothing until tapped. Same order and words as iOS (`journalWay*`); voice and photo say they go
 * through the vault, as a fact rather than a prompt to set one up.
 */
@Composable
internal fun JournalWaysCard(modifier: Modifier = Modifier) {
    val s = Strings.active
    val shape = RoundedCornerShape(PnRadius.Default)
    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(PnColor.SurfaceCard, shape)
            .border(1.dp, PnColor.InkLine, shape)
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(s.JOURNAL_WAYS_TITLE, color = PnColor.BrandLeafDeep, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
        Way(R.drawable.ic_search, s.JOURNAL_WAY_SEARCH, s.JOURNAL_WAY_SEARCH_DETAIL)
        Way(R.drawable.ic_mic, s.JOURNAL_WAY_VOICE, s.JOURNAL_WAY_VOICE_DETAIL)
        Way(R.drawable.ic_photo_camera, s.JOURNAL_WAY_PHOTO, s.JOURNAL_WAY_PHOTO_DETAIL)
        Way(R.drawable.ic_barcode_scanner, s.JOURNAL_WAY_BARCODE, s.JOURNAL_WAY_BARCODE_DETAIL)
    }
}

@Composable
private fun Way(@DrawableRes icon: Int, title: String, detail: String) {
    Row(
        modifier = Modifier.semantics(mergeDescendants = true) {},
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.Top,
    ) {
        PnIcon(icon, tint = PnColor.BrandLeafDeep, modifier = Modifier.padding(top = 1.dp))
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(title, color = PnColor.InkDefault, fontSize = 14.sp, fontWeight = FontWeight.Medium)
            Text(detail, color = PnColor.InkSoft, fontSize = 13.sp, lineHeight = 18.sp)
        }
    }
}
