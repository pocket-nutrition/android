// SPDX-License-Identifier: MPL-2.0
package org.pocketnutrition.ui

import androidx.annotation.DrawableRes
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.pocketnutrition.R
import org.pocketnutrition.api.LanguageSettings
import org.pocketnutrition.core.design.PnColor
import org.pocketnutrition.core.design.PnRadius
import org.pocketnutrition.ui.servers.ServersCard
import org.pocketnutrition.ui.targets.DailyTargetsSettingsSection
import org.pocketnutrition.ui.vault.VaultStrings

/**
 * Language, the vault, daily targets and the servers, split out of [AboutScreen] so that About and
 * Settings are two distinct destinations instead of one screen that mixed licence/attribution
 * obligations with things a user actually comes back to change. The servers are one card that opens
 * Paramètres › Serveurs ([ServersCard], contract 2.26.0).
 *
 * The Paramètres tab ([AppTabs]). About is its last row, opened as its own screen: both used to be reached
 * from a menu in the journal's header. The iOS client mirrors this with its own `SettingsView`.
 */
@Composable
fun SettingsScreen(
    onOpenAbout: () -> Unit,
    onOpenDailyTargets: () -> Unit = {},
    onOpenVault: () -> Unit = {},
    onOpenNutrientsShown: () -> Unit = {},
    onOpenServers: () -> Unit = {},
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .safeDrawingPadding()
            .background(PnColor.SurfacePaper),
    ) {
        TabTitle(Strings.active.SETTINGS_TITLE, Modifier.padding(horizontal = 20.dp, vertical = 16.dp))

        Column(
            modifier = Modifier
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            LanguageSection()
            NavigationRow(R.drawable.ic_check_box_fill, Strings.active.NUTRIENTS_SHOWN_TITLE, onClick = onOpenNutrientsShown)
            VaultSettingsSection(onOpen = onOpenVault)
            DailyTargetsSettingsSection(onOpen = onOpenDailyTargets)
            ServersCard(onOpen = onOpenServers)
            NavigationRow(R.drawable.ic_info, Strings.active.ABOUT_TITLE, onClick = onOpenAbout)
        }
    }
}

/**
 * A row that opens a screen: Nutriments affichés under the language, and About (licence, sources and privacy) as
 * the last thing on the screen.
 */
@Composable
private fun NavigationRow(@DrawableRes icon: Int, title: String, onClick: () -> Unit) {
    val shape = RoundedCornerShape(PnRadius.Default)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(PnColor.SurfaceCard, shape)
            .border(1.dp, PnColor.InkLine, shape)
            .clip(shape)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(16.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        PnIcon(icon, tint = PnColor.BrandLeafDeep)
        Text(
            text = title,
            color = PnColor.BrandLeafDeep,
            fontSize = 14.sp,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.weight(1f),
        )
        PnIcon(R.drawable.ic_chevron_right, tint = PnColor.InkSoft)
    }
}

/**
 * Automatique/Français/English — an every-user setting, at the top of the screen.
 */
@Composable
private fun LanguageSection() {
    var selection by remember { mutableStateOf(LanguageSettings.override) }

    Section(Strings.active.ABOUT_LANGUAGE_TITLE) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            LanguageOption(Strings.active.ABOUT_LANGUAGE_AUTO, selected = selection == null) {
                selection = null
                LanguageSettings.setOverride(null)
            }
            LanguageOption(Strings.active.ABOUT_LANGUAGE_FR, selected = selection == "fr") {
                selection = "fr"
                LanguageSettings.setOverride("fr")
            }
            LanguageOption(Strings.active.ABOUT_LANGUAGE_EN, selected = selection == "en") {
                selection = "en"
                LanguageSettings.setOverride("en")
            }
        }
    }
}

@Composable
private fun LanguageOption(label: String, selected: Boolean, onClick: () -> Unit) {
    val shape = RoundedCornerShape(PnRadius.Default)
    Text(
        text = label,
        color = if (selected) PnColor.InkOnInverse else PnColor.InkDefault,
        fontSize = 13.sp,
        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
        modifier = Modifier
            .background(if (selected) PnColor.BrandLeafDeep else PnColor.SurfaceCard, shape)
            .border(1.dp, PnColor.InkLine, shape)
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 8.dp),
    )
}

/** The cloud vault, one row: the screen itself holds the account. */
@Composable
private fun VaultSettingsSection(onOpen: () -> Unit) {
    Section(Strings.active.VAULT_TITLE) {
        Paragraph(VaultStrings.active.settingsBody)
        PrimaryButton(text = VaultStrings.active.open, onClick = onOpen)
    }
}
