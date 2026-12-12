// SPDX-License-Identifier: MPL-2.0
package org.pocketnutrition.ui.servers

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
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
import org.pocketnutrition.R
import org.pocketnutrition.core.design.PnColor
import org.pocketnutrition.core.design.PnRadius
import org.pocketnutrition.recognition.RecognitionSettings
import org.pocketnutrition.recognition.ServerCard
import org.pocketnutrition.recognition.ServerNotices
import org.pocketnutrition.recognition.hostOf
import org.pocketnutrition.ui.OpenLinkDialog
import org.pocketnutrition.ui.Paragraph
import org.pocketnutrition.ui.PnIcon
import org.pocketnutrition.ui.PrimaryButton
import org.pocketnutrition.ui.Strings
import org.pocketnutrition.ui.showsCaptureVaultLock

/**
 * Paramètres › Serveurs › Reconnaissance photo et voix, top to bottom: the vault reminder while no vault is linked
 * (addScreen.vaultLine, servers.activateVault); "Comment ça marche", folded; the server in use, as its own card
 * from GET /notices or, when it gives none, as its address; "Utiliser un autre serveur", folded
 * ([OtherRecognitionServer]). The card is the one stored by [ServerNotices]: this screen reads it, and only a
 * save asks the server again, as before (#237).
 *
 * [vaultLinkKey] changes when the vault is linked or unlinked, so the reminder follows.
 */
@Composable
internal fun RecognitionServerScreen(vaultLinkKey: Any?, onBack: () -> Unit, onActivateVault: () -> Unit) {
    val strings = Strings.active
    val needsVault = showsCaptureVaultLock(rememberVaultLinked(vaultLinkKey))
    // The server in use: the saved one, else the official one.
    var serverBase by remember { mutableStateOf(RecognitionSettings.baseUrl) }
    LaunchedEffect(Unit) { ServerNotices.store?.ensureLoaded() }
    val card = ServerNotices.store?.entryFor(serverBase)?.card

    ServersSubScreen(strings.SERVERS_RECOGNITION_TITLE, onBack) {
        if (needsVault) VaultReminder(onActivateVault)
        FoldingCard(strings.SERVERS_HOW_TITLE) {
            listOf(strings.SERVERS_HOW_STEP1, strings.SERVERS_HOW_STEP2, strings.SERVERS_HOW_STEP3).forEachIndexed { index, step ->
                NumberedStep(index + 1, step)
            }
        }
        val status = recognitionStatus(serverBase)
        if (card != null) {
            ServerAboutCard(card, serverBase, status)
        } else {
            Column(modifier = Modifier.serversCard().padding(16.dp)) { AddressBlock(displayHost(serverBase), status) }
        }
        OtherRecognitionServer(
            // Only while the address in use is not the official one, as iOS.
            canGoBackToOfficial = status == ServerStatus.CUSTOM,
            onServerChanged = { serverBase = RecognitionSettings.baseUrl },
        )
    }
}

/** "Photo et dictée passent par votre coffre-fort." with "Activer le coffre-fort", which opens the vault screen. */
@Composable
private fun VaultReminder(onActivateVault: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(PnColor.StatusWarnSoft, RoundedCornerShape(PnRadius.Default))
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(modifier = Modifier.size(40.dp).background(PnColor.SurfaceCard, CircleShape), contentAlignment = Alignment.Center) {
                PnIcon(R.drawable.ic_lock, tint = PnColor.InkDefault, size = 22.dp)
            }
            Text(Strings.active.ADD_VAULT_LINE, color = PnColor.InkDefault, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
        }
        PrimaryButton(text = Strings.active.SERVERS_ACTIVATE_VAULT, onClick = onActivateVault)
    }
}

@Composable
private fun NumberedStep(number: Int, text: String) {
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.Top) {
        Box(modifier = Modifier.size(24.dp).background(PnColor.StatusOkSoft, CircleShape), contentAlignment = Alignment.Center) {
            Text("$number", color = PnColor.OnSoftOk, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
        }
        Text(text, color = PnColor.InkDefault, fontSize = 14.sp, lineHeight = 20.sp, modifier = Modifier.weight(1f))
    }
}

/**
 * "À propos de ce serveur": what the server in use says about itself, in its own words (name, operator, description,
 * privacy policy, version), under "Présenté par {host}" so it is never read as the app's. Each line is dropped when
 * the server gave no such field. The privacy link goes through [OpenLinkDialog], like a message's link.
 */
@Composable
private fun ServerAboutCard(card: ServerCard, baseUrl: String, status: ServerStatus) {
    val strings = Strings.active
    val host = hostOf(baseUrl)
    var confirming by remember { mutableStateOf<String?>(null) }
    Column(modifier = Modifier.serversCard().padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                strings.RECOGNITION_SERVER_ABOUT_TITLE,
                color = PnColor.InkDefault,
                fontSize = 15.sp,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.weight(1f),
            )
            ServerStatusChip(status)
        }
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
            PnIcon(R.drawable.ic_dns, tint = PnColor.InkSoft, size = 16.dp)
            Text(strings.serversCardFrom(host ?: baseUrl), color = PnColor.InkSoft, fontSize = 13.sp)
        }
        HorizontalDivider(color = PnColor.InkLine)
        card.name?.let { Text(it, color = PnColor.InkDefault, fontSize = 15.sp, fontWeight = FontWeight.SemiBold) }
        card.operator?.let { Text(it, color = PnColor.InkSoft, fontSize = 13.sp) }
        card.description?.let { Paragraph(it) }
        card.privacyUrl?.let { url ->
            Row(
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .clickable(role = Role.Button) { confirming = url },
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Text(strings.RECOGNITION_SERVER_PRIVACY_POLICY, color = PnColor.BrandLeafDeep, fontSize = 13.sp, fontWeight = FontWeight.Medium)
                PnIcon(R.drawable.ic_open_in_new, tint = PnColor.BrandLeafDeep, size = 16.dp)
            }
        }
        card.version?.let { Text(strings.recognitionServerVersion(it), color = PnColor.InkSoft, fontSize = 11.sp) }
    }
    val url = confirming
    if (url != null && host != null) OpenLinkDialog(host = host, url = url, onDismiss = { confirming = null })
}
