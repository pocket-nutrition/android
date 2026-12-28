// SPDX-License-Identifier: MPL-2.0
package org.pocketnutrition.ui.vault

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.net.toUri
import com.google.zxing.BarcodeFormat
import com.google.zxing.EncodeHintType
import com.google.zxing.WriterException
import com.google.zxing.qrcode.QRCodeWriter
import com.google.zxing.qrcode.decoder.ErrorCorrectionLevel
import kotlinx.coroutines.launch
import org.pocketnutrition.R
import org.pocketnutrition.core.design.PnColor
import org.pocketnutrition.ui.IconLabel
import org.pocketnutrition.ui.Paragraph
import org.pocketnutrition.ui.PnIcon
import org.pocketnutrition.ui.PrimaryButton
import org.pocketnutrition.ui.Section
import org.pocketnutrition.ui.Strings
import org.pocketnutrition.vault.VaultAccountModel
import org.pocketnutrition.vault.VaultAccountModel.TwoFactorStep
import org.pocketnutrition.vault.VaultTwoFactorSetup
import org.pocketnutrition.vault.VaultTwoFactorStatus

/**
 * Two-factor login with an authenticator app (TOTP), iOS's `VaultTwoFactorView`. It guards logging in on
 * a NEW device: devices already linked keep working. Off: the passphrase starts the setup. Setting up:
 * open the authenticator, or scan the QR code from another device, or type the key; then the first code.
 * Then the recovery codes, shown once. On: the passphrase and a code turn it off.
 */
@Composable
internal fun VaultTwoFactorScreen(model: VaultAccountModel, onBack: () -> Unit) {
    val t = Strings.active
    LaunchedEffect(Unit) { model.loadTwoFactor() }
    // Recovery codes are shown once; a setup left halfway simply stays pending on the server.
    DisposableEffect(Unit) { onDispose { model.finishTwoFactorStep() } }

    Column(modifier = Modifier.fillMaxSize().safeDrawingPadding().background(PnColor.SurfacePaper)) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = t.vaultTwoFactorTitle,
                color = PnColor.InkDefault,
                fontFamily = FontFamily.Serif,
                fontSize = 22.sp,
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
            when (val step = model.twoFactorStep) {
                is TwoFactorStep.Confirming -> ConfirmCard(model, step.setup)
                is TwoFactorStep.ShowingRecoveryCodes -> RecoveryCodesCard(model, step.codes)
                TwoFactorStep.Idle -> model.twoFactor?.let { status ->
                    if (status.enabled) DisableCard(model, status) else EnableCard(model)
                }
            }
            model.error?.let { Text(t.vaultError(it), color = PnColor.StatusBad, fontSize = 13.sp, lineHeight = 19.sp) }
        }
    }
}

@Composable
private fun EnableCard(model: VaultAccountModel) {
    val t = Strings.active
    val scope = rememberCoroutineScope()
    var passphrase by remember { mutableStateOf("") }
    Section(t.vaultTwoFactorOff) {
        Paragraph(t.vaultTwoFactorIntro)
        PassphraseField(passphrase) { passphrase = it }
        PrimaryButton(t.vaultTwoFactorStart, enabled = passphrase.isNotEmpty() && !model.isWorking, onClick = {
            scope.launch {
                model.startTwoFactorSetup(passphrase)
                if (model.twoFactorStep is TwoFactorStep.Confirming) passphrase = ""
            }
        })
    }
}

@Composable
private fun ConfirmCard(model: VaultAccountModel, setup: VaultTwoFactorSetup) {
    val t = Strings.active
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var code by remember { mutableStateOf("") }
    val qr = remember(setup.otpauthUri) { qrBitmap(setup.otpauthUri) }
    Section(t.vaultTwoFactorSetupTitle) {
        Paragraph(t.vaultTwoFactorSetupBody)
        Box(modifier = Modifier.heightIn(min = 44.dp).clickable(role = Role.Button) { openAuthenticator(context, setup.otpauthUri) }) {
            IconLabel(
                R.drawable.ic_key,
                t.vaultTwoFactorOpenApp,
                color = PnColor.BrandLeafDeep,
                fontSize = 14.sp,
                fontWeight = FontWeight.Medium,
                modifier = Modifier.align(Alignment.CenterStart),
            )
        }
        qr?.let {
            Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                Image(
                    bitmap = it.asImageBitmap(),
                    contentDescription = t.vaultTwoFactorQR,
                    filterQuality = FilterQuality.None,
                    modifier = Modifier.size(180.dp),
                )
            }
        }
        Paragraph(t.vaultTwoFactorManual)
        Row(verticalAlignment = Alignment.CenterVertically) {
            SelectionContainer(modifier = Modifier.weight(1f)) {
                Text(setup.groupedSecret, color = PnColor.InkDefault, fontSize = 13.sp, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Medium)
            }
            TextButton(onClick = { copySensitive(context, setup.secret) }) {
                Text(t.vaultCopy, color = PnColor.BrandLeafDeep, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
            }
        }
        CodeField(code, t.vaultTwoFactorCodeLabel) { code = it }
        PrimaryButton(t.vaultTwoFactorConfirm, enabled = code.isNotEmpty() && !model.isWorking, onClick = {
            scope.launch {
                model.confirmTwoFactor(code)
                if (model.twoFactorStep is TwoFactorStep.ShowingRecoveryCodes) code = ""
            }
        })
        TextButton(onClick = model::finishTwoFactorStep) { Text(t.vaultCancel, color = PnColor.InkSoft, fontSize = 14.sp, fontWeight = FontWeight.Medium) }
    }
}

@Composable
private fun RecoveryCodesCard(model: VaultAccountModel, codes: List<String>) {
    val t = Strings.active
    val context = LocalContext.current
    var copied by remember { mutableStateOf(false) }
    val text = t.vaultRecoveryCodesText(codes.joinToString("\n"))
    Section(t.vaultRecoveryCodesTitle) {
        Paragraph(t.vaultRecoveryCodesBody)
        SelectionContainer {
            Column(
                modifier = Modifier.fillMaxWidth().background(PnColor.SurfaceCream, RoundedCornerShape(12.dp)).padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                codes.forEach { Text(it, color = PnColor.InkDefault, fontSize = 13.sp, fontFamily = FontFamily.Monospace) }
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            TextButton(onClick = { shareText(context, text) }) {
                Text(t.vaultKitShare, color = PnColor.BrandLeafDeep, fontSize = 14.sp, fontWeight = FontWeight.Medium)
            }
            TextButton(onClick = {
                copySensitive(context, text)
                copied = true
            }) { Text(if (copied) t.vaultCopied else t.vaultCopy, color = PnColor.BrandLeafDeep, fontSize = 14.sp, fontWeight = FontWeight.Medium) }
        }
        PrimaryButton(t.vaultRecoveryCodesDone, onClick = model::finishTwoFactorStep)
    }
}

@Composable
private fun DisableCard(model: VaultAccountModel, status: VaultTwoFactorStatus) {
    val t = Strings.active
    val scope = rememberCoroutineScope()
    var passphrase by remember { mutableStateOf("") }
    var code by remember { mutableStateOf("") }
    Section(t.vaultTwoFactorOn) {
        Paragraph(t.vaultTwoFactorOnBody(status.recoveryCodesLeft))
        PassphraseField(passphrase) { passphrase = it }
        CodeField(code, t.vaultTwoFactorCodeOrRecovery) { code = it }
        TextButton(
            onClick = {
                scope.launch {
                    model.disableTwoFactor(passphrase, code)
                    if (model.error == null) {
                        passphrase = ""
                        code = ""
                    }
                }
            },
            enabled = passphrase.isNotEmpty() && code.isNotEmpty() && !model.isWorking,
        ) {
            Text(
                t.vaultTwoFactorDisable,
                color = if (passphrase.isNotEmpty() && code.isNotEmpty()) PnColor.StatusBad else PnColor.InkSoft,
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold,
            )
        }
    }
}

@Composable
private fun PassphraseField(value: String, onChange: (String) -> Unit) {
    OutlinedTextField(
        value = value,
        onValueChange = onChange,
        label = { Text(Strings.active.vaultPassphraseLabel) },
        singleLine = true,
        visualTransformation = PasswordVisualTransformation(),
        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.None, autoCorrectEnabled = false, keyboardType = KeyboardType.Password),
        modifier = Modifier.fillMaxWidth(),
    )
}

@Composable
private fun CodeField(value: String, label: String, onChange: (String) -> Unit) {
    OutlinedTextField(
        value = value,
        onValueChange = onChange,
        label = { Text(label) },
        singleLine = true,
        textStyle = androidx.compose.ui.text.TextStyle(fontFamily = FontFamily.Monospace),
        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.None, autoCorrectEnabled = false, keyboardType = KeyboardType.Ascii),
        modifier = Modifier.fillMaxWidth(),
    )
}

/** The otpauth URI opens an installed authenticator; with none, nothing happens (the QR code and the key remain). */
private fun openAuthenticator(context: Context, uri: String) {
    val _ = runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, uri.toUri())) }
}

/** The otpauth URI as a QR code, for an authenticator on another device; null if it cannot be encoded. */
internal fun qrBitmap(text: String, size: Int = QR_PIXELS): Bitmap? {
    val matrix = try {
        QRCodeWriter().encode(text, BarcodeFormat.QR_CODE, size, size, mapOf(EncodeHintType.ERROR_CORRECTION to ErrorCorrectionLevel.M))
    } catch (e: WriterException) {
        return null
    } catch (e: IllegalArgumentException) {
        return null
    }
    val pixels = IntArray(matrix.width * matrix.height) { i ->
        if (matrix.get(i % matrix.width, i / matrix.width)) DARK else LIGHT
    }
    return Bitmap.createBitmap(pixels, matrix.width, matrix.height, Bitmap.Config.ARGB_8888)
}

private const val QR_PIXELS = 360
private const val DARK = 0xFF000000.toInt()
private const val LIGHT = 0xFFFFFFFF.toInt()
