// SPDX-License-Identifier: MPL-2.0
package org.pocketnutrition.ui.vault

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.util.Locale
import kotlinx.coroutines.launch
import org.pocketnutrition.R
import org.pocketnutrition.api.LanguageSettings
import org.pocketnutrition.core.appLocale
import org.pocketnutrition.core.design.PnColor
import org.pocketnutrition.ui.Paragraph
import org.pocketnutrition.ui.PnIcon
import org.pocketnutrition.ui.Section
import org.pocketnutrition.ui.Strings
import org.pocketnutrition.vault.VaultAccountModel
import org.pocketnutrition.vault.VaultDevice

/** "Gérer les appareils" on the signed-in vault screen: one row that opens the list, as on iOS. */
@Composable
internal fun DevicesSection(onOpen: () -> Unit) {
    val t = Strings.active
    Section(t.vaultDevicesTitle) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 44.dp)
                .clickable(role = Role.Button, onClick = onOpen),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(t.vaultDevices, color = PnColor.InkDefault, fontSize = 14.sp, fontWeight = FontWeight.Medium, modifier = Modifier.weight(1f))
            PnIcon(R.drawable.ic_chevron_right, tint = PnColor.InkSoft, size = 18.dp)
        }
    }
}

/**
 * The devices linked to the vault, iOS's `VaultDevicesView`: each with when it was linked, this phone
 * marked "Cet appareil" (leaving it is logging out), any other one with "Révoquer" behind a confirmation.
 */
@Composable
internal fun VaultDevicesScreen(model: VaultAccountModel, onBack: () -> Unit) {
    val t = Strings.active
    val scope = rememberCoroutineScope()
    var pendingRevoke by remember { mutableStateOf<VaultDevice?>(null) }
    LaunchedEffect(Unit) { model.loadDevices() }

    Column(modifier = Modifier.fillMaxSize().safeDrawingPadding().background(PnColor.SurfacePaper)) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = t.vaultDevices,
                color = PnColor.InkDefault,
                fontFamily = FontFamily.Serif,
                fontSize = 24.sp,
                fontWeight = FontWeight.Medium,
                modifier = Modifier.weight(1f),
            )
            if (model.isWorking) CircularProgressIndicator(modifier = Modifier.padding(end = 8.dp), strokeWidth = 2.dp)
            TextButton(onClick = onBack) { Text(t.aboutClose, color = PnColor.BrandLeafDeep, fontSize = 14.sp) }
        }
        Column(
            modifier = Modifier.verticalScroll(rememberScrollState()).padding(horizontal = 20.dp).padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Section(t.vaultDevicesTitle) {
                Paragraph(t.vaultDevicesHint)
                model.devices.forEach { device ->
                    HorizontalDivider(color = PnColor.InkLine)
                    DeviceRow(device, isThis = device.id == model.currentDeviceId, onRevoke = { pendingRevoke = device })
                }
                if (model.devices.isEmpty() && !model.isWorking) Paragraph(t.vaultDevicesEmpty)
            }
            model.error?.let { Text(t.vaultError(it), color = PnColor.StatusBad, fontSize = 13.sp, lineHeight = 19.sp) }
        }
    }

    pendingRevoke?.let { device ->
        AlertDialog(
            onDismissRequest = { pendingRevoke = null },
            title = { Text(t.vaultRevokeTitle(deviceName(device)), color = PnColor.InkDefault) },
            text = { Text(t.vaultRevokeBody, color = PnColor.InkSoft) },
            confirmButton = {
                TextButton(onClick = {
                    pendingRevoke = null
                    scope.launch { model.revokeDevice(device.id) }
                }) { Text(t.vaultRevoke, color = PnColor.StatusBad, fontWeight = FontWeight.SemiBold) }
            },
            dismissButton = { TextButton(onClick = { pendingRevoke = null }) { Text(t.vaultCancel, color = PnColor.InkSoft) } },
            containerColor = PnColor.SurfaceCard,
        )
    }
}

@Composable
private fun DeviceRow(device: VaultDevice, isThis: Boolean, onRevoke: () -> Unit) {
    val t = Strings.active
    Row(modifier = Modifier.fillMaxWidth().heightIn(min = 44.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(deviceName(device), color = PnColor.InkDefault, fontSize = 13.sp, fontWeight = FontWeight.Medium)
            linkedDate(device)?.let { Text(t.vaultDeviceLinked(it), color = PnColor.InkSoft, fontSize = 12.sp) }
        }
        if (isThis) {
            Text(t.vaultThisDevice, color = PnColor.BrandLeafDeep, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
        } else {
            TextButton(onClick = onRevoke) {
                Text(t.vaultRevoke, color = PnColor.StatusBad, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
            }
        }
    }
}

private fun deviceName(device: VaultDevice): String = device.label.ifEmpty { Strings.active.vaultDeviceUnnamed }

/** The date and time a device was linked, in the app's language: "30 nov. 2026, 21:28". */
private fun linkedDate(device: VaultDevice): String? {
    val instant = device.createdInstant ?: return null
    val locale = appLocale(LanguageSettings.effective)
    return DateTimeFormatter.ofLocalizedDateTime(FormatStyle.MEDIUM, FormatStyle.SHORT)
        .withLocale(locale)
        .withZone(ZoneId.systemDefault())
        .format(instant)
}
