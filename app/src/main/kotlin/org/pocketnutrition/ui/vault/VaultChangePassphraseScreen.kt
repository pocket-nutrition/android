// SPDX-License-Identifier: MPL-2.0
package org.pocketnutrition.ui.vault

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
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
import kotlinx.coroutines.launch
import org.pocketnutrition.core.design.PnColor
import org.pocketnutrition.ui.Paragraph
import org.pocketnutrition.ui.PrimaryButton
import org.pocketnutrition.ui.Section
import org.pocketnutrition.ui.Strings
import org.pocketnutrition.vault.VaultAccountModel
import org.pocketnutrition.vault.VaultSessionGuard
import org.pocketnutrition.vault.vaultAddressLabel
import org.pocketnutrition.vault.vaultNewPassphraseError

/**
 * "Change passphrase", iOS's `VaultChangePassphraseView`, from a phone that is linked and so holds the
 * user key: the current passphrase is never asked, so the same screen serves a forgotten one. It explains
 * what happens, lets the person pick a generated passphrase (recommended) or their own, asks the device
 * owner (fingerprint, face or screen lock) and, when two-factor is on, a code. It always goes through the
 * reset endpoint, so a new recovery key comes with it, and the new emergency kit is shown behind the same
 * save gate as at account creation. The screen cannot be left while the kit is up, short of its button.
 */
@Composable
internal fun VaultChangePassphraseScreen(
    model: VaultAccountModel,
    sessionGuard: VaultSessionGuard,
    ownerCheck: DeviceOwnerCheck,
    onBack: () -> Unit,
) {
    val t = Strings.active
    LaunchedEffect(Unit) { model.loadTwoFactor() }
    // A change left before it went through is dropped, with the passphrase prepared for it.
    DisposableEffect(Unit) { onDispose { if (model.resetKit == null) model.cancelReset() } }
    val kit = model.resetKit
    // The kit is shown once: system back does nothing while it is up, as iOS hides its back button.
    BackHandler(enabled = kit != null) {}

    Column(modifier = Modifier.fillMaxSize().safeDrawingPadding().background(PnColor.SurfacePaper)) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = t.vaultChangePassphraseTitle,
                color = PnColor.InkDefault,
                fontFamily = FontFamily.Serif,
                fontSize = 22.sp,
                fontWeight = FontWeight.Medium,
                modifier = Modifier.weight(1f),
            )
            if (model.isWorking) CircularProgressIndicator(modifier = Modifier.padding(end = 8.dp), strokeWidth = 2.dp)
            if (kit == null) TextButton(onClick = onBack) { Text(t.aboutClose, color = PnColor.BrandLeafDeep, fontSize = 14.sp) }
        }
        Column(
            modifier = Modifier.verticalScroll(rememberScrollState()).padding(horizontal = 20.dp).padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            if (kit != null) {
                EmergencyKit(
                    title = t.vaultResetDoneTitle,
                    body = t.vaultResetDoneBody(kit.revokedDevices),
                    host = vaultAddressLabel(kit.serverUrl),
                    username = kit.username,
                    shownPassphrase = kit.passphrase.takeIf { kit.isGenerated },
                    passphrase = kit.passphrase,
                    recoveryKey = kit.recoveryKey,
                    finishLabel = t.vaultResetFinish,
                    isWorking = model.isWorking,
                    onFinish = {
                        model.dismissResetKit()
                        onBack()
                    },
                )
            } else {
                ExplanationCard()
                NewPassphraseCard(model, sessionGuard, ownerCheck)
            }
        }
    }
}

@Composable
private fun ExplanationCard() {
    val t = Strings.active
    Section(t.vaultChangePassphraseTitle) {
        Paragraph(t.vaultResetIntro)
        t.vaultResetEffects.forEach { effect ->
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Box(modifier = Modifier.padding(top = 7.dp).size(5.dp).background(PnColor.InkSoft, CircleShape))
                Paragraph(effect)
            }
        }
    }
}

@Composable
private fun NewPassphraseCard(model: VaultAccountModel, sessionGuard: VaultSessionGuard, ownerCheck: DeviceOwnerCheck) {
    val t = Strings.active
    val scope = rememberCoroutineScope()
    var chooseOwn by remember { mutableStateOf(false) }
    var own by remember { mutableStateOf("") }
    var confirmation by remember { mutableStateOf("") }
    var code by remember { mutableStateOf("") }
    var notice by remember { mutableStateOf<String?>(null) }
    // Asked up front when two-factor is known to be on, or once the server says it is.
    val needsCode = model.resetNeedsTwoFactor || model.twoFactor?.enabled == true
    val canSubmit = (!chooseOwn || (own.isNotEmpty() && confirmation.isNotEmpty())) && (!needsCode || code.isNotBlank())
    // Passphrases must not outlive the screen that took them.
    DisposableEffect(Unit) {
        onDispose {
            own = ""
            confirmation = ""
            code = ""
        }
    }

    Section(t.vaultNewPassphrase) {
        ChoiceRow(t.vaultPassphraseChoiceGenerated, selected = !chooseOwn) {
            chooseOwn = false
            own = ""
            confirmation = ""
            notice = null
            model.clearError()
        }
        ChoiceRow(t.vaultPassphraseChoiceOwn, selected = chooseOwn) {
            chooseOwn = true
            notice = null
            model.clearError()
        }
        if (chooseOwn) {
            SecretField(own, { own = it; notice = null }, t.vaultNewPassphrase)
            SecretField(confirmation, { confirmation = it; notice = null }, t.vaultPassphraseConfirmLabel)
            Paragraph(t.vaultPassphraseHint)
        } else {
            Paragraph(t.vaultGeneratedHint)
        }
        if (needsCode) {
            Paragraph(t.vaultResetTwoFactorHint)
            PlainField(code, { code = it }, t.vaultTwoFactorCodeOrRecovery, monospace = true)
        }
        PrimaryButton(t.vaultChangePassphraseTitle, enabled = canSubmit && !model.isWorking, onClick = {
            notice = null
            model.clearError()
            // The registration rules, checked before the owner's prompt, so a typo does not cost a prompt.
            vaultNewPassphraseError(own, confirmation)?.takeIf { chooseOwn }?.let {
                notice = t.vaultError(it)
                return@PrimaryButton
            }
            scope.launch {
                when (sessionGuard.authenticating { ownerCheck.authenticate(t.vaultResetConfirmTitle, t.vaultResetReason) }) {
                    OwnerCheckResult.UNAVAILABLE -> notice = t.vaultResetNeedsPasscode
                    OwnerCheckResult.FAILED -> notice = t.vaultResetAuthFailed
                    OwnerCheckResult.PASSED -> {
                        val typedCode = code.takeIf { needsCode }
                        code = ""
                        if (chooseOwn) {
                            model.changePassphrase(own, confirmation, typedCode)
                        } else {
                            model.changePassphrase(twoFactorCode = typedCode)
                        }
                        if (model.resetKit != null) {
                            own = ""
                            confirmation = ""
                        }
                    }
                }
            }
        })
        notice?.let { Text(it, color = PnColor.StatusBad, fontSize = 13.sp, lineHeight = 19.sp) }
        model.error?.let { Text(t.vaultError(it), color = PnColor.StatusBad, fontSize = 13.sp, lineHeight = 19.sp) }
    }
}

/** iOS's radio row: the whole row is the target. */
@Composable
private fun ChoiceRow(label: String, selected: Boolean, onSelect: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 44.dp)
            .selectable(selected = selected, role = Role.RadioButton, onClick = onSelect),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RadioButton(
            selected = selected,
            onClick = null,
            colors = RadioButtonDefaults.colors(selectedColor = PnColor.BrandLeafDeep, unselectedColor = PnColor.BrandLeafDeep),
        )
        Text(
            label,
            color = PnColor.InkDefault,
            fontSize = 13.sp,
            fontWeight = FontWeight.Medium,
            modifier = Modifier.padding(start = 10.dp).weight(1f),
        )
    }
}
