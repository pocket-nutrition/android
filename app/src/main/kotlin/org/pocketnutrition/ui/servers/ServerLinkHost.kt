// SPDX-License-Identifier: MPL-2.0
package org.pocketnutrition.ui.servers

import android.content.Intent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import org.pocketnutrition.core.ServerLink
import org.pocketnutrition.core.ServerLinkOutcome
import org.pocketnutrition.core.ServerLinkServer
import org.pocketnutrition.core.ServerLinkVault
import org.pocketnutrition.core.isPocketNutritionLink
import org.pocketnutrition.core.parseServerLink
import org.pocketnutrition.ui.LocalPnTheme
import org.pocketnutrition.ui.Strings

/**
 * The app's own link an intent carries, if any. Not when the app is reopened from the recent apps, which hands it
 * the intent it was first started with: that link was already answered.
 */
fun serverLinkText(intent: Intent?): String? = intent
    ?.takeIf { it.action == Intent.ACTION_VIEW && it.flags and Intent.FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY == 0 }
    ?.dataString?.takeIf(::isPocketNutritionLink)

/** What is said once a link was accepted, or refused. */
private data class ServerLinkMessage(val title: String, val paragraphs: List<String>)

/**
 * A `pocketnutrition://servers` link opened with the app, usually by scanning a QR code: one
 * confirmation listing its servers, then what [apply] did if there is something to say. Nothing is saved before
 * "Accepter". The rules are `core/ServerLink.kt`; the key never reaches a message or a log. As iOS
 * `ServerLinkFlow.swift`.
 *
 * Dialogs, so it shows over whatever screen or sheet is open. [scope] is the app's: an accepted link is applied
 * to the end. [onHandled] forgets the link.
 */
@Composable
internal fun ServerLinkHost(
    raw: String?,
    scope: CoroutineScope,
    apply: suspend (ServerLink) -> ServerLinkOutcome,
    onHandled: () -> Unit,
) {
    val strings = Strings.active
    var message by remember { mutableStateOf<ServerLinkMessage?>(null) }
    if (raw != null) {
        val link = remember(raw) { parseServerLink(raw) }
        if (link == null) {
            MessageDialog(
                ServerLinkMessage(strings.serverLinkInvalidTitle, listOf(strings.serverLinkInvalidBody, strings.serverLinkUnchanged)),
                onClose = onHandled,
            )
        } else {
            ConfirmDialog(
                link = link,
                onCancel = onHandled,
                onAccept = {
                    onHandled()
                    scope.launch { message = messageFor(apply(link)) }
                },
            )
        }
    } else {
        message?.let { MessageDialog(it, onClose = { message = null }) }
    }
}

private fun messageFor(outcome: ServerLinkOutcome): ServerLinkMessage? {
    val strings = Strings.active
    if (outcome !is ServerLinkOutcome.Applied) {
        return ServerLinkMessage(strings.serverLinkInvalidTitle, listOf(strings.serversKeySaveFailed, strings.serverLinkUnchanged))
    }
    val kept = outcome.vault as? ServerLinkVault.Kept ?: return null
    return ServerLinkMessage(
        strings.serverLinkVaultKeptTitle,
        listOfNotNull(
            strings.serverLinkVaultKept(kept.current, kept.requested),
            strings.serverLinkRecognitionMayRefuse.takeIf { kept.recognitionMayRefuse },
        ),
    )
}

/** Each server by purpose and address, then the warning. */
@Composable
private fun ConfirmDialog(link: ServerLink, onCancel: () -> Unit, onAccept: () -> Unit) {
    val theme = LocalPnTheme.current
    val strings = Strings.active
    AlertDialog(
        onDismissRequest = onCancel,
        title = { Text(strings.serverLinkTitle) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                link.entries.forEach { entry ->
                    Column {
                        Text(
                            when (entry.server) {
                                ServerLinkServer.NUTRITION -> strings.serversNutritionTitle
                                ServerLinkServer.VAULT -> strings.vaultTitle
                                ServerLinkServer.RECOGNITION -> strings.serversRecognitionTitle
                            },
                            color = theme.foregroundSoft,
                            fontSize = 13.sp,
                        )
                        Text(entry.address, color = theme.foreground, fontWeight = FontWeight.SemiBold)
                    }
                }
                Text(strings.serverLinkWarning, color = theme.foreground)
            }
        },
        confirmButton = { TextButton(onClick = onAccept) { Text(strings.serverLinkAccept) } },
        dismissButton = { TextButton(onClick = onCancel) { Text(strings.openLinkCancel) } },
        containerColor = theme.sheetGround,
    )
}

@Composable
private fun MessageDialog(message: ServerLinkMessage, onClose: () -> Unit) {
    val theme = LocalPnTheme.current
    AlertDialog(
        onDismissRequest = onClose,
        title = { Text(message.title) },
        text = { Text(message.paragraphs.joinToString("\n\n")) },
        confirmButton = { TextButton(onClick = onClose) { Text(Strings.active.rowConfirm) } },
        containerColor = theme.sheetGround,
    )
}
