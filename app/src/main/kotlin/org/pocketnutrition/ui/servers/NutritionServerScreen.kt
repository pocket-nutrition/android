// SPDX-License-Identifier: MPL-2.0
package org.pocketnutrition.ui.servers

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.pocketnutrition.api.ApiSettings
import org.pocketnutrition.api.PocketNutritionApi
import org.pocketnutrition.core.design.PnColor
import org.pocketnutrition.ui.Paragraph
import org.pocketnutrition.ui.PrimaryButton
import org.pocketnutrition.ui.Strings

/**
 * Paramètres › Serveurs › Données nutritionnelles: the nutrition API in use and its status, what it is for
 * (servers.nutritionBody), then "Utiliser un autre serveur", folded: the address, "Utiliser cette adresse" and,
 * while the address is not the official one, "Revenir au serveur officiel". No key: this API takes none.
 * Same storage and validation as the former "Serveur" card ([ApiSettings]): an emptied field means the official one.
 */
@Composable
internal fun NutritionServerScreen(onBack: () -> Unit) {
    val strings = Strings.active
    var baseUrl by remember { mutableStateOf(ApiSettings.baseUrl) }
    var urlInput by remember { mutableStateOf(ApiSettings.customRawValue ?: "") }
    var invalid by remember { mutableStateOf(false) }
    val status = nutritionStatus(baseUrl)

    ServersSubScreen(strings.SERVERS_NUTRITION_TITLE, onBack) {
        Column(modifier = Modifier.serversCard().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            AddressBlock(displayHost(baseUrl), status)
            HorizontalDivider(color = PnColor.InkLine)
            Paragraph(strings.SERVERS_NUTRITION_BODY)
        }
        FoldingCard(strings.SERVERS_OTHER_SERVER, strings.SERVERS_OTHER_SERVER_HINT_NUTRITION) {
            FieldLabel(strings.SERVERS_ADDRESS_LABEL)
            OutlinedTextField(
                value = urlInput,
                onValueChange = {
                    urlInput = it
                    invalid = false
                },
                placeholder = { Text(PocketNutritionApi.DEFAULT_BASE_URL) },
                singleLine = true,
                isError = invalid,
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.None, keyboardType = KeyboardType.Uri),
                modifier = Modifier.fillMaxWidth(),
            )
            if (invalid) Text(strings.SERVERS_ADDRESS_INVALID_NUTRITION, color = PnColor.StatusBad, fontSize = 12.sp)
            PrimaryButton(
                text = strings.SERVERS_USE_ADDRESS,
                onClick = {
                    invalid = !ApiSettings.setCustomBaseUrl(urlInput)
                    if (!invalid) {
                        urlInput = urlInput.trim()
                        baseUrl = ApiSettings.baseUrl
                    }
                },
            )
            // Only while the address in use is not the official one, as iOS.
            if (status == ServerStatus.CUSTOM) {
                BackToOfficialButton(onClick = {
                    ApiSettings.reset()
                    urlInput = ""
                    invalid = false
                    baseUrl = ApiSettings.baseUrl
                })
            }
        }
    }
}
