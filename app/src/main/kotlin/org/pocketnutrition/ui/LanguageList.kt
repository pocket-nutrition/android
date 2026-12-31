// SPDX-License-Identifier: MPL-2.0
package org.pocketnutrition.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.pocketnutrition.R
import org.pocketnutrition.api.LanguageSettings
import org.pocketnutrition.core.strings.SHIPPED_CATALOG

/**
 * Automatic, then every language of the copy deck under its own name: a language added to the deck shows here with
 * no change to the app. One that is not fully translated carries a beta badge.
 */
@Composable
internal fun LanguageList() {
    // A stored choice this build no longer has counts as Automatic, as it does for the texts.
    val selected = LanguageSettings.override?.let(SHIPPED_CATALOG::language)?.code
    Column(modifier = Modifier.selectableGroup()) {
        LanguageRow(Strings.active.aboutLanguageAuto, code = null, isSelected = selected == null, isBeta = false)
        SHIPPED_CATALOG.languages.forEach { language ->
            HorizontalDivider(color = pnTheme.hairline)
            LanguageRow(language.name, language.code, isSelected = selected == language.code, isBeta = !language.isComplete)
        }
    }
}

@Composable
private fun LanguageRow(name: String, code: String?, isSelected: Boolean, isBeta: Boolean) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .selectable(selected = isSelected, role = Role.RadioButton) { LanguageSettings.setOverride(code) }
            .testTag("language-${code ?: "auto"}")
            .heightIn(min = 48.dp)
            .padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(name, color = pnTheme.foreground, fontSize = 14.sp)
                if (isBeta) BetaBadge()
            }
            if (isBeta) Text(Strings.active.languageBetaHint, color = pnTheme.foregroundSoft, fontSize = 12.sp)
        }
        if (isSelected) PnIcon(R.drawable.ic_check, tint = pnTheme.tint)
    }
}

/** "Beta", next to a language that is not fully translated. */
@Composable
private fun BetaBadge() {
    Text(
        text = Strings.active.languageBeta,
        color = pnTheme.onSeaSoft,
        fontSize = 11.sp,
        fontWeight = FontWeight.Medium,
        modifier = Modifier.background(pnTheme.seaSoft, CircleShape).padding(horizontal = 6.dp, vertical = 2.dp),
    )
}
