// SPDX-License-Identifier: MPL-2.0
package org.pocketnutrition.ui

import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.edit
import org.pocketnutrition.R
import org.pocketnutrition.core.design.PnColor
import org.pocketnutrition.core.design.PnRadius
import org.pocketnutrition.ui.vault.VaultStrings

// The card at the top of the journal that offers the vault, as iOS `JournalView.vaultCard`: shown once
// the journal has something in it, which is when a vault starts to mean something, and while no account
// is linked. "Plus tard" hides it for good; the vault stays reachable from Settings and from the
// Dicter and Photo tiles of the add screen.

private const val PREFS_NAME = "journal_vault_card"
private const val KEY_DISMISSED = "dismissed"

/** The card's conditions, as iOS: a journal with meals or captures, no linked vault, not dismissed. */
internal fun showsVaultCard(hasEntries: Boolean, isVaultLinked: Boolean, isDismissed: Boolean): Boolean =
    hasEntries && !isVaultLinked && !isDismissed

fun isVaultCardDismissed(context: Context): Boolean =
    context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).getBoolean(KEY_DISMISSED, false)

fun dismissVaultCard(context: Context) {
    context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).edit { putBoolean(KEY_DISMISSED, true) }
}

@Composable
internal fun JournalVaultCard(onActivate: () -> Unit, onLater: () -> Unit) {
    val copy = VaultStrings.active
    val shape = RoundedCornerShape(PnRadius.Default)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(PnColor.SurfaceCard, shape)
            // SurfaceCard on SurfacePaper is 1.07:1: without the border the card has no edge.
            .border(1.dp, PnColor.InkLine, shape)
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        IconLabel(R.drawable.ic_shield_lock, copy.journalCardTitle, color = PnColor.BrandLeafDeep, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
        Text(text = copy.journalCardBody, color = PnColor.InkSoft, fontSize = 13.sp, lineHeight = 19.sp)
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            val buttonShape = RoundedCornerShape(PnRadius.Default)
            Box(
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .clip(buttonShape)
                    .background(PnColor.BrandLeafDeep, buttonShape)
                    .clickable(role = Role.Button, onClick = onActivate)
                    .padding(horizontal = 20.dp, vertical = 12.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(copy.journalCardAction, color = PnColor.InkOnInverse, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
            }
            TextButton(onClick = onLater) {
                Text(copy.journalCardLater, color = PnColor.InkSoft, fontSize = 14.sp, fontWeight = FontWeight.Medium)
            }
        }
    }
}
