// SPDX-License-Identifier: MPL-2.0
package org.pocketnutrition.ui

import androidx.annotation.DrawableRes
import androidx.compose.foundation.background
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
import org.pocketnutrition.core.design.PnRadius
import org.pocketnutrition.ui.servers.ServersCard
import org.pocketnutrition.ui.targets.DailyTargetsSettingsSection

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
    val theme = LocalPnTheme.current
    Column(
        modifier = Modifier
            .fillMaxSize()
            .safeDrawingPadding()
            .background(theme.screenGround),
    ) {
        PnHeader(cardFollows = true) {
            TabTitle(Strings.active.settingsTitle, Modifier.padding(horizontal = 20.dp, vertical = 16.dp))
        }

        Column(
            modifier = Modifier
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            LanguageSection()
            ThemeSection()
            NavigationRow(R.drawable.ic_check_box_fill, Strings.active.nutrientsShownTitle, onClick = onOpenNutrientsShown)
            VaultSettingsSection(onOpen = onOpenVault)
            DailyTargetsSettingsSection(onOpen = onOpenDailyTargets)
            ServersCard(onOpen = onOpenServers)
            NavigationRow(R.drawable.ic_info, Strings.active.aboutTitle, onClick = onOpenAbout)
        }
    }
}

/**
 * A row that opens a screen: Nutriments affichés under the language, and About (licence, sources and privacy) as
 * the last thing on the screen.
 */
@Composable
private fun NavigationRow(@DrawableRes icon: Int, title: String, onClick: () -> Unit) {
    val theme = LocalPnTheme.current
    val shape = RoundedCornerShape(PnRadius.Default)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .pnCard(theme, shape)
            .clip(shape)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(16.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        PnIcon(icon, tint = theme.tint)
        Text(
            text = title,
            color = theme.tint,
            fontSize = 14.sp,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.weight(1f),
        )
        PnIcon(R.drawable.ic_chevron_right, tint = theme.foregroundSoft)
    }
}

/** An every-user setting, at the top of the screen. */
@Composable
private fun LanguageSection() {
    Section(Strings.active.aboutLanguageTitle) { LanguageList() }
}

/** The look of the app, under the language: applied at once, kept on this device. */
@Composable
private fun ThemeSection() {
    Section(Strings.active.settingsThemeTitle) { ThemeList() }
}

/** The cloud vault, one row: the screen itself holds the account. */
@Composable
private fun VaultSettingsSection(onOpen: () -> Unit) {
    Section(Strings.active.vaultTitle) {
        Paragraph(Strings.active.vaultIntro)
        PrimaryButton(text = Strings.active.vaultOpen, onClick = onOpen)
    }
}
