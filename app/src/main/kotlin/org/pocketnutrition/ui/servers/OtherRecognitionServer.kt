// SPDX-License-Identifier: MPL-2.0
package org.pocketnutrition.ui.servers

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.pocketnutrition.core.design.PnColor
import org.pocketnutrition.recognition.DEFAULT_RECOGNITION_URL
import org.pocketnutrition.recognition.RecognitionSettings
import org.pocketnutrition.recognition.ServerNotices
import org.pocketnutrition.ui.PrimaryButton
import org.pocketnutrition.ui.Strings
import org.pocketnutrition.ui.pnTheme

/** The message under the fields after a save: an error, or "Enregistré.". */
private data class SaveMessage(val text: String, val isError: Boolean)

/** Each refusal of [RecognitionSettings.save], in the deck's words (servers.*), the key's format in the app's. */
private fun refusalText(result: RecognitionSettings.SaveResult): String? {
    val strings = Strings.active
    return when (result) {
        RecognitionSettings.SaveResult.SAVED -> null
        RecognitionSettings.SaveResult.KEY_INVALID -> strings.serversKeyInvalid
        RecognitionSettings.SaveResult.URL_INVALID -> strings.serversAddressInvalid
        RecognitionSettings.SaveResult.STORAGE_FAILED -> strings.serversKeySaveFailed
    }
}

/**
 * "Utiliser un autre serveur" on the recognition screen, folded: the address (https only), the API key (masked,
 * never prefilled; a stored key shows as servers.keyKeepHint, and a blank field keeps it on the same host and drops
 * it on another, [RecognitionSettings.save]), the trust warning, "Enregistrer", and "Revenir au serveur officiel",
 * which removes the address and the key, shown only while the address in use is not the official one
 * ([canGoBackToOfficial]), as iOS. A save asks the new server for its card and messages at once. [onServerChanged]
 * tells the screen the server in use may have changed.
 */
@Composable
internal fun OtherRecognitionServer(canGoBackToOfficial: Boolean, onServerChanged: () -> Unit) {
    val strings = Strings.active
    var url by remember { mutableStateOf(RecognitionSettings.rawUrl ?: "") }
    var key by remember { mutableStateOf("") }
    var hasKey by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf<SaveMessage?>(null) }
    val scope = rememberCoroutineScope()
    // The key lives behind the Keystore: never touched on the main thread.
    LaunchedEffect(Unit) { hasKey = withContext(Dispatchers.IO) { RecognitionSettings.hasApiKey } }

    FoldingCard(strings.serversOtherServer, strings.serversOtherServerHint) {
        FieldLabel(strings.serversAddressLabel)
        OutlinedTextField(
            value = url,
            onValueChange = {
                url = it
                message = null
            },
            placeholder = { Text(DEFAULT_RECOGNITION_URL) },
            singleLine = true,
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.None, keyboardType = KeyboardType.Uri),
            modifier = Modifier.fillMaxWidth(),
        )
        FieldLabel(strings.serversApiKeyLabel)
        OutlinedTextField(
            value = key,
            onValueChange = {
                key = it
                message = null
            },
            placeholder = if (hasKey) ({ Text(strings.serversKeyKeepHint) }) else null,
            singleLine = true,
            visualTransformation = PasswordVisualTransformation(),
            keyboardOptions = KeyboardOptions(
                capitalization = KeyboardCapitalization.None,
                autoCorrectEnabled = false,
                keyboardType = KeyboardType.Password,
            ),
            modifier = Modifier.fillMaxWidth(),
        )
        Text(strings.serversOwnServerTrustHint, color = pnTheme.foregroundSoft, fontSize = 13.sp)
        message?.let { Text(it.text, color = if (it.isError) pnTheme.danger else pnTheme.accent, fontSize = 12.sp) }
        PrimaryButton(text = strings.serversSave, onClick = {
            val urlToSave = url
            val keyToSave = key
            scope.launch {
                val result = withContext(Dispatchers.IO) { RecognitionSettings.save(urlToSave, keyToSave) }
                val refusal = refusalText(result)
                if (refusal != null) {
                    message = SaveMessage(refusal, isError = true)
                    return@launch
                }
                url = urlToSave.trim()
                key = ""
                hasKey = withContext(Dispatchers.IO) { RecognitionSettings.hasApiKey }
                message = SaveMessage(strings.serversSaved, isError = false)
                onServerChanged()
                // A server was just added: what it says about itself is asked at once.
                val config = withContext(Dispatchers.IO) { RecognitionSettings.config }
                ServerNotices.store?.refresh(config, force = true)
            }
        })
        if (canGoBackToOfficial) {
            BackToOfficialButton(onClick = {
                scope.launch {
                    // The Keystore lock may be held by a decrypt: never take it on the main thread.
                    withContext(Dispatchers.IO) { RecognitionSettings.clear() }
                    url = ""
                    key = ""
                    hasKey = false
                    message = null
                    onServerChanged()
                }
            })
        }
    }
}
