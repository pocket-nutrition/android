// SPDX-License-Identifier: MPL-2.0
package org.pocketnutrition.ui.targets

import androidx.compose.foundation.layout.Row
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import org.pocketnutrition.model.DailyTargetsFlag
import org.pocketnutrition.ui.PrimaryButton
import org.pocketnutrition.ui.Strings
import org.pocketnutrition.ui.pnSwitchColors
import org.pocketnutrition.ui.pnTheme

/** Settings → "Daily targets (preview)": the feature flag, and the way into the feature's own settings. */
@Composable
fun DailyTargetsSettingsSection(onOpen: () -> Unit) {
    val s = Strings.active
    TargetsCard(null) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(s.targetsPreviewToggle, color = pnTheme.tint, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
            Switch(checked = DailyTargetsFlag.enabled, onCheckedChange = { DailyTargetsFlag.set(it) }, colors = pnSwitchColors())
        }
        Note(s.targetsPreviewBody)
        // The design system's primary pill button, as the vault card's "Ouvrir" and iOS's entry.
        if (DailyTargetsFlag.enabled) PrimaryButton(text = s.targetsDailyTitle, onClick = onOpen)
    }
}
