// SPDX-License-Identifier: MPL-2.0
package org.pocketnutrition.ui.servers

import androidx.annotation.DrawableRes
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.pocketnutrition.R
import org.pocketnutrition.api.ApiSettings
import org.pocketnutrition.recognition.RecognitionSettings
import org.pocketnutrition.ui.LocalPnTheme
import org.pocketnutrition.ui.PnIcon
import org.pocketnutrition.ui.Strings
import org.pocketnutrition.ui.pnTheme
import org.pocketnutrition.ui.showsCaptureVaultLock
import org.pocketnutrition.vault.VaultSettings

/**
 * Whether a vault session exists, read as the add screen reads it (off the main thread: the session is decrypted
 * through the Keystore). Null while it is being read, so the "Nécessite le coffre-fort" lock never flashes for a
 * person who has an account. [key] re-reads it, e.g. when the vault model's phase changes.
 */
@Composable
internal fun rememberVaultLinked(key: Any?): Boolean? {
    var linked by remember { mutableStateOf<Boolean?>(null) }
    LaunchedEffect(key) { linked = withContext(Dispatchers.IO) { VaultSettings.sessions.load() != null } }
    return linked
}

/**
 * The "Serveurs" card at the root of Paramètres (servers.title, summaryOfficial or summaryCustom, summaryWhat). It
 * replaces the nutrition API's "Serveur" card, the recognition server's card and "À propos de ce serveur".
 */
@Composable
internal fun ServersCard(onOpen: () -> Unit) {
    val theme = LocalPnTheme.current
    val strings = Strings.active
    val official = usesOnlyOfficialServers(ApiSettings.baseUrl, RecognitionSettings.baseUrl)
    Column(
        modifier = Modifier
            .serversCard(theme)
            .clickable(role = Role.Button, onClick = onOpen)
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            IconDisc(R.drawable.ic_dns)
            Text(
                strings.serversTitle,
                color = theme.foreground,
                fontSize = 16.sp,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.weight(1f),
            )
            PnIcon(R.drawable.ic_chevron_right, tint = theme.foreground)
        }
        Text(
            if (official) strings.serversSummaryOfficial else strings.serversSummaryCustom,
            color = theme.foreground,
            fontSize = 15.sp,
            fontWeight = FontWeight.Medium,
            modifier = Modifier.padding(top = 4.dp),
        )
        Text(strings.serversSummaryWhat, color = theme.foregroundSoft, fontSize = 13.sp, lineHeight = 19.sp)
    }
}

/**
 * Paramètres › Serveurs: Données nutritionnelles, Coffre-fort, then Reconnaissance photo et voix (the vault before
 * what depends on it). Each row: icon, name, role, host and status. The vault row opens the vault screen.
 *
 * [vaultLinked] and [vaultScreensLocked] come from the vault model (its phase, and the session guard's biometric
 * lock); [vaultServerUrl] is the linked vault's address, null when none is linked.
 */
@Composable
internal fun ServersScreen(
    vaultLinked: Boolean,
    vaultScreensLocked: Boolean,
    vaultServerUrl: String?,
    onBack: () -> Unit,
    onOpenNutrition: () -> Unit,
    onOpenVault: () -> Unit,
    onOpenRecognition: () -> Unit,
) {
    val theme = LocalPnTheme.current
    val strings = Strings.active
    // The add screen's test, read the add screen's way; re-read when the vault is linked or unlinked.
    val sessionRead = rememberVaultLinked(vaultLinked)
    val nutritionBase = ApiSettings.baseUrl
    val recognitionBase = RecognitionSettings.baseUrl
    ServersSubScreen(strings.serversTitle, onBack) {
        Column(modifier = Modifier.serversCard(theme)) {
            ServerRow(
                icon = R.drawable.ic_search,
                title = strings.serversNutritionTitle,
                subtitle = strings.serversNutritionSubtitle,
                host = displayHost(nutritionBase),
                onClick = onOpenNutrition,
            ) { ServerStatusChip(nutritionStatus(nutritionBase)) }
            HorizontalDivider(color = theme.hairline)
            ServerRow(
                icon = R.drawable.ic_lock,
                title = strings.vaultTitle,
                subtitle = strings.serversVaultSubtitle,
                host = vaultRowHost(vaultServerUrl),
                onClick = onOpenVault,
            ) { VaultChip(vaultRowStatus(vaultLinked, vaultScreensLocked)) }
            HorizontalDivider(color = theme.hairline)
            ServerRow(
                icon = R.drawable.ic_photo_camera,
                title = strings.serversRecognitionTitle,
                subtitle = strings.serversRecognitionSubtitle,
                host = displayHost(recognitionBase),
                onClick = onOpenRecognition,
            ) {
                when (val status = recognitionRowStatus(showsCaptureVaultLock(sessionRead), recognitionBase)) {
                    RecognitionRowStatus.NeedsVault -> StatusChip(strings.addScreenLockedA11y, ChipTone.WARN, locked = true)
                    is RecognitionRowStatus.Address -> ServerStatusChip(status.status)
                }
            }
        }
    }
}

@Composable
private fun VaultChip(status: VaultRowStatus) {
    val strings = Strings.active
    when (status) {
        VaultRowStatus.OFF -> StatusChip(strings.serversStatusVaultOff, ChipTone.NEUTRAL)
        VaultRowStatus.ON -> StatusChip(strings.serversStatusVaultOn, ChipTone.OK)
        VaultRowStatus.LOCKED -> StatusChip(strings.serversStatusVaultLocked, ChipTone.NEUTRAL, locked = true)
    }
}

@Composable
private fun ServerRow(
    @DrawableRes icon: Int,
    title: String,
    subtitle: String,
    host: String,
    onClick: () -> Unit,
    status: @Composable () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(role = Role.Button, onClick = onClick)
            .padding(16.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.align(Alignment.Top)) { IconDisc(icon) }
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(title, color = pnTheme.foreground, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
            Text(subtitle, color = pnTheme.foregroundSoft, fontSize = 13.sp, lineHeight = 18.sp)
            Text(host, color = pnTheme.foreground, fontSize = 13.sp, fontWeight = FontWeight.Medium)
            Column(modifier = Modifier.padding(top = 4.dp)) { status() }
        }
        PnIcon(R.drawable.ic_chevron_right, tint = pnTheme.foreground)
    }
}
