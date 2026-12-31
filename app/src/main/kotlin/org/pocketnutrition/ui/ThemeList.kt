// SPDX-License-Identifier: MPL-2.0
package org.pocketnutrition.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.pocketnutrition.R
import org.pocketnutrition.api.ThemeSettings
import org.pocketnutrition.core.design.PnTheme
import org.pocketnutrition.core.strings.AppTexts

/**
 * Every theme the app can wear, in the order of [PnTheme.All], the one in use with the check mark. A tap applies
 * it at once. A theme this build has no name for is not listed.
 */
@Composable
internal fun ThemeList() {
    val selected = ThemeSettings.current
    val named = PnTheme.All.mapNotNull { theme -> Strings.active.themeName(theme)?.let { theme to it } }
    Column(modifier = Modifier.selectableGroup()) {
        named.forEachIndexed { index, (theme, name) ->
            if (index > 0) HorizontalDivider(color = pnTheme.hairline)
            ThemeRow(name = name, theme = theme, isSelected = theme.id == selected.id)
        }
    }
}

@Composable
private fun ThemeRow(name: String, theme: PnTheme, isSelected: Boolean) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .selectable(selected = isSelected, role = Role.RadioButton) { ThemeSettings.choose(theme) }
            .testTag("theme-${theme.id}")
            .heightIn(min = 48.dp)
            .padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(name, color = pnTheme.foreground, fontSize = 14.sp, modifier = Modifier.weight(1f))
        if (isSelected) PnIcon(R.drawable.ic_check, tint = pnTheme.tint)
    }
}

/**
 * The name Settings shows for [theme], or null for a theme the texts do not name. The one place in the app that
 * tells one theme from another: everything else reads a role.
 */
internal fun AppTexts.themeName(theme: PnTheme): String? = when (theme.id) {
    PnTheme.WhiteGreen.id -> settingsThemeWhiteGreen
    PnTheme.Cream.id -> settingsThemeCream
    PnTheme.Dark.id -> settingsThemeDark
    else -> null
}
