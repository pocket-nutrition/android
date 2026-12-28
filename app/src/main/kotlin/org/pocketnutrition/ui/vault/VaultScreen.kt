// SPDX-License-Identifier: MPL-2.0
package org.pocketnutrition.ui.vault

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.os.PersistableBundle
import androidx.activity.compose.BackHandler
import androidx.annotation.DrawableRes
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.pocketnutrition.R
import org.pocketnutrition.core.design.PnColor
import org.pocketnutrition.core.design.PnRadius
import org.pocketnutrition.ui.IconLabel
import org.pocketnutrition.ui.Paragraph
import org.pocketnutrition.ui.PnIcon
import org.pocketnutrition.ui.PrimaryButton
import org.pocketnutrition.ui.Section
import org.pocketnutrition.ui.Strings
import org.pocketnutrition.vault.VaultAccountError
import org.pocketnutrition.vault.VaultAccountModel
import org.pocketnutrition.vault.VaultCrypto
import org.pocketnutrition.vault.VaultKitCheck
import org.pocketnutrition.vault.VaultPassphraseSuggestion
import org.pocketnutrition.vault.VaultProtocol
import org.pocketnutrition.vault.VaultServerInfo
import org.pocketnutrition.vault.VaultSessionGuard
import org.pocketnutrition.vault.VaultSessionTimeout
import org.pocketnutrition.vault.VaultTimeoutAction
import org.pocketnutrition.vault.VaultSettings
import org.pocketnutrition.vault.VaultSyncStatus
import org.pocketnutrition.vault.fingerprintPhrase
import org.pocketnutrition.vault.journalViewerAddress
import org.pocketnutrition.vault.journalViewerShareText
import org.pocketnutrition.vault.journalViewerUrl
import org.pocketnutrition.vault.vaultNewPassphraseError
import org.pocketnutrition.vault.vaultAddressLabel
import org.pocketnutrition.vault.vaultHostLabel

/**
 * The cloud vault: create an account or log in (which links this phone), see who is logged in and how the
 * sync is doing, unlink, or erase the account. A port of iOS `VaultView`.
 *
 * The official vault is contacted as soon as the screen opens, so a new person only ever sees a username
 * and a passphrase; their own server is an option under "Advanced", never a step.
 *
 * Signed in, the screen can be locked behind the device owner's check ([VaultSessionGuard]): only this
 * screen, the journal and its sync carry on underneath, as on iOS.
 */
@Composable
fun VaultScreen(
    model: VaultAccountModel,
    syncStatus: VaultSyncStatus,
    unsupportedCount: Int,
    mealCount: Int,
    onSyncNow: () -> Unit,
    /** This phone was just linked: start the first sync. */
    onLinked: () -> Unit,
    /** This phone is no longer linked: forget the sync bookkeeping, keep the data. */
    onUnlinked: () -> Unit,
    onClose: () -> Unit,
    sessionGuard: VaultSessionGuard = VaultSettings.sessionGuard,
) {
    val t = Strings.active
    val scope = rememberCoroutineScope()
    val ownerCheck = rememberDeviceOwnerCheck()
    val unlock: () -> Unit = {
        scope.launch { sessionGuard.unlock { ownerCheck.authenticate(t.vaultLockReason, null) == OwnerCheckResult.PASSED } }
    }
    var serverUrl by remember { mutableStateOf(VaultSettings.rawServerUrl) }
    var notice by remember { mutableStateOf<String?>(null) }
    var showingDevices by remember { mutableStateOf(false) }
    var showingTwoFactor by remember { mutableStateOf(false) }
    var showingChangePassphrase by remember { mutableStateOf(false) }

    // Opening the screen is enough to reach the vault the person last used (the official one by default).
    // Keyed on the phase so a logout from this screen (tapped, timed out, or the account deleted) checks
    // the server again; otherwise the signed-out form waits forever on "Connexion au coffre…".
    LaunchedEffect(model.phase) {
        if (model.phase == VaultAccountModel.Phase.SignedOut && model.serverInfo == null) model.checkServer(serverUrl)
    }
    // A locked vault asks for the owner as soon as it is opened, as iOS does.
    LaunchedEffect(Unit) {
        if (model.phase is VaultAccountModel.Phase.SignedIn && sessionGuard.isLocked) unlock()
    }
    val isOpen = model.phase is VaultAccountModel.Phase.SignedIn && !sessionGuard.isLocked

    // The device list opens over this screen, as iOS pushes it; system back returns here.
    if (showingDevices && isOpen) {
        BackHandler { showingDevices = false }
        VaultDevicesScreen(model, onBack = { showingDevices = false })
        return
    }
    if (showingTwoFactor && isOpen) {
        BackHandler { showingTwoFactor = false }
        VaultTwoFactorScreen(model, onBack = { showingTwoFactor = false })
        return
    }
    // A new kit stays on screen until its button, wherever the change was started.
    if ((showingChangePassphrase || model.resetKit != null) && isOpen) {
        BackHandler { showingChangePassphrase = false }
        VaultChangePassphraseScreen(model, sessionGuard, ownerCheck, onBack = { showingChangePassphrase = false })
        return
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .safeDrawingPadding()
            .background(PnColor.SurfacePaper),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = Strings.active.vaultTitle,
                color = PnColor.InkDefault,
                fontFamily = FontFamily.Serif,
                fontSize = 24.sp,
                fontWeight = FontWeight.Medium,
                modifier = Modifier.weight(1f),
            )
            if (model.isWorking) CircularProgressIndicator(modifier = Modifier.padding(end = 8.dp), strokeWidth = 2.dp)
            TextButton(onClick = onClose) { Text(t.aboutClose, color = PnColor.BrandLeafDeep, fontSize = 14.sp) }
        }

        Column(
            modifier = Modifier
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            when (val phase = model.phase) {
                is VaultAccountModel.Phase.SignedIn -> if (sessionGuard.isLocked) {
                    LockedSection(onUnlock = unlock)
                } else {
                    SignedInSections(
                        model = model,
                        username = phase.summary.username,
                        host = vaultHostLabel(phase.summary.serverUrl),
                        viewerUrl = journalViewerUrl(phase.summary.serverUrl),
                        syncStatus = syncStatus,
                        unsupportedCount = unsupportedCount,
                        mealCount = mealCount,
                        onSyncNow = onSyncNow,
                        onOpenDevices = { showingDevices = true },
                        onOpenTwoFactor = { showingTwoFactor = true },
                        onOpenChangePassphrase = { showingChangePassphrase = true },
                        sessionGuard = sessionGuard,
                        ownerCheck = ownerCheck,
                        onLogout = {
                            scope.launch {
                                val reached = model.logout()
                                onUnlinked()
                                sessionGuard.signedOut()
                                notice = if (reached) null else t.vaultLogoutUnreached
                            }
                        },
                        onDelete = { passphrase ->
                            scope.launch {
                                model.deleteAccount(passphrase)
                                if (model.phase == VaultAccountModel.Phase.SignedOut) {
                                    onUnlinked()
                                    sessionGuard.signedOut()
                                }
                            }
                        },
                    )
                }
                VaultAccountModel.Phase.SignedOut -> {
                    val recoveryKey = model.pendingRecoveryKey
                    if (recoveryKey != null) {
                        KitSection(model, recoveryKey, serverUrl, onLinked)
                    } else {
                        HeroSection()
                        val info = model.serverInfo
                        if (info != null) {
                            AccountSection(model, info, mealCount, isOfficial = serverUrl.trim().trimEnd('/') == VaultProtocol.DEFAULT_SERVER_URL, onLinked)
                        } else {
                            Section(Strings.active.vaultTitle) {
                                if (model.error == null) {
                                    IconLabel(R.drawable.ic_language, t.vaultConnecting, color = PnColor.InkSoft, lineHeight = 19.sp)
                                } else {
                                    PrimaryButton(t.vaultRetry, onClick = { scope.launch { model.checkServer(serverUrl) } }, enabled = !model.isWorking)
                                }
                            }
                        }
                        AdvancedSection(model, serverUrl, onChange = { serverUrl = it; model.clearError() })
                    }
                }
            }
            model.error?.let { Text(t.vaultError(it), color = PnColor.StatusBad, fontSize = 13.sp, lineHeight = 19.sp) }
            notice?.let { Paragraph(it) }
        }
    }
}

/** The vault screen behind the owner's check (opt-in). Only this screen: sync keeps running underneath. */
@Composable
private fun LockedSection(onUnlock: () -> Unit) {
    val t = Strings.active
    Section(t.vaultLockedTitle) {
        IconLabel(R.drawable.ic_lock_fill, t.vaultLockedBody, color = PnColor.InkSoft, lineHeight = 19.sp)
        PrimaryButton(t.vaultUnlock, onClick = onUnlock)
    }
}

@Composable
private fun HeroSection() {
    val t = Strings.active
    Section(t.vaultHeroTitle) {
        IconLabel(R.drawable.ic_cloud, t.vaultBenefitSync, color = PnColor.InkSoft, lineHeight = 19.sp)
        IconLabel(R.drawable.ic_mic, t.vaultBenefitVoice, color = PnColor.InkSoft, lineHeight = 19.sp)
        IconLabel(R.drawable.ic_shield_lock, t.vaultBenefitPrivate, color = PnColor.InkSoft, lineHeight = 19.sp)
    }
}

@Composable
private fun AccountSection(model: VaultAccountModel, info: VaultServerInfo, mealCount: Int, isOfficial: Boolean, onLinked: () -> Unit) {
    val t = Strings.active
    val scope = rememberCoroutineScope()
    var creating by remember { mutableStateOf(info.isRegistrationOpen) }
    var username by remember { mutableStateOf("") }
    var passphrase by remember { mutableStateOf("") }
    var confirmation by remember { mutableStateOf("") }
    var twoFactorCode by remember { mutableStateOf("") }
    var useOwnPassphrase by remember { mutableStateOf(false) }

    Section(if (creating) t.vaultCreateAccount else t.vaultLogin) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            ModeChip(t.vaultLogin, selected = !creating) {
                creating = false
                model.cancelTwoFactor()
                twoFactorCode = ""
            }
            ModeChip(t.vaultCreateAccount, selected = creating) {
                creating = true
                model.cancelTwoFactor()
                twoFactorCode = ""
            }
        }
        if (!info.isRegistrationOpen) Paragraph(t.vaultRegistrationClosed)

        PlainField(username, { username = it }, t.vaultUsernameLabel)
        if (!creating || useOwnPassphrase) SecretField(passphrase, { passphrase = it }, t.vaultPassphraseLabel)
        if (!creating && model.needsTwoFactor) {
            Paragraph(t.vaultTwoFactorLoginHint)
            PlainField(twoFactorCode, { twoFactorCode = it }, t.vaultTwoFactorCodeOrRecovery, monospace = true)
        }
        if (creating) {
            if (useOwnPassphrase) {
                SecretField(confirmation, { confirmation = it }, t.vaultPassphraseConfirmLabel)
                Paragraph(t.vaultPassphraseHint)
            } else {
                Paragraph(t.vaultGeneratedHint)
            }
            if (mealCount > 0) Paragraph(t.vaultTransferHint(mealCount))
            LinkText(if (useOwnPassphrase) t.vaultGeneratePassphrase else t.vaultOwnPassphrase) {
                useOwnPassphrase = !useOwnPassphrase
                passphrase = ""
                confirmation = ""
            }
        }

        PrimaryButton(
            text = if (creating) t.vaultCreateVault else t.vaultLogin,
            enabled = !model.isWorking && (!creating || info.isRegistrationOpen),
            onClick = {
                scope.launch {
                    if (creating) {
                        val phrase = if (useOwnPassphrase) passphrase else VaultPassphraseSuggestion.make()
                        model.prepareAccount(username, phrase, if (useOwnPassphrase) confirmation else phrase)
                        // The generated passphrase is shown once, in the kit; a chosen one is never repeated back.
                        KitDraft.username = username.trim().lowercase()
                        KitDraft.passphrase = phrase
                        KitDraft.isGenerated = !useOwnPassphrase
                    } else {
                        model.login(username, passphrase, if (model.needsTwoFactor) twoFactorCode else null)
                        if (model.phase is VaultAccountModel.Phase.SignedIn) {
                            passphrase = ""
                            twoFactorCode = ""
                            onLinked()
                        }
                    }
                }
            },
        )
        if (isOfficial) Text(t.vaultOfficialServer(vaultHostLabel(VaultProtocol.DEFAULT_SERVER_URL)), color = PnColor.InkSoft, fontSize = 12.sp)
    }
}

/**
 * What the kit shows besides the recovery key, held only while the kit is on screen. Not Compose state on
 * purpose: it must not be saved into the activity's saved-instance bundle.
 */
private object KitDraft {
    var username: String = ""
    /** Shown in the kit only when generated; a chosen one is only checked by the retype step. */
    var passphrase: String = ""
    var isGenerated: Boolean = true

    fun clear() {
        username = ""
        passphrase = ""
        isGenerated = true
    }
}

@Composable
private fun KitSection(model: VaultAccountModel, recoveryKey: String, serverUrl: String, onLinked: () -> Unit) {
    val t = Strings.active
    val scope = rememberCoroutineScope()
    EmergencyKit(
        title = t.vaultRecoveryTitle,
        body = t.vaultRecoveryBody,
        host = vaultAddressLabel(serverUrl),
        username = KitDraft.username,
        shownPassphrase = KitDraft.passphrase.takeIf { KitDraft.isGenerated },
        passphrase = KitDraft.passphrase,
        recoveryKey = recoveryKey,
        finishLabel = t.vaultRecoveryContinue,
        isWorking = model.isWorking,
        onFinish = {
            scope.launch {
                model.registerPreparedAccount()
                if (model.phase is VaultAccountModel.Phase.SignedIn) {
                    KitDraft.clear()
                    onLinked()
                }
            }
        },
        onCancel = {
            KitDraft.clear()
            model.discardPendingAccount()
        },
    )
}

/**
 * An emergency kit shown once (account creation, passphrase change). "Finish" stays disabled until the kit
 * was copied or shared AND the person typed the passphrase back ([VaultKitCheck]): one random word of a
 * generated passphrase, or the whole of one they chose. A kit merely glanced at is how the maintainer lost
 * a vault. [shownPassphrase] is null for a chosen passphrase, which the kit does not repeat.
 */
@Composable
internal fun EmergencyKit(
    title: String,
    body: String,
    host: String,
    username: String,
    shownPassphrase: String?,
    passphrase: String,
    recoveryKey: String,
    finishLabel: String,
    isWorking: Boolean,
    onFinish: () -> Unit,
    onCancel: (() -> Unit)? = null,
) {
    val t = Strings.active
    val context = LocalContext.current
    var saved by remember(recoveryKey) { mutableStateOf(false) }
    var copied by remember(recoveryKey) { mutableStateOf(false) }
    var typed by remember(recoveryKey) { mutableStateOf("") }
    val wordIndex = remember(recoveryKey) { shownPassphrase?.let(VaultKitCheck::pickWordIndex) }
    val kit = t.vaultKit(host, username, shownPassphrase, recoveryKey)
    val retypeLabel = wordIndex?.let { t.vaultKitWordPrompt(it + 1) } ?: t.vaultKitWholePrompt

    Section(title) {
        Paragraph(body)
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(PnColor.SurfaceCream, RoundedCornerShape(PnRadius.Default))
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            KitRow(t.vaultServerLabel, host)
            KitRow(t.vaultUsernameLabel, username)
            shownPassphrase?.let { KitRow(t.vaultPassphraseLabel, it) }
            KitRow(t.vaultRecoveryKeyLabel, recoveryKey)
        }
        Text(t.vaultKitCannotShowAgain, color = PnColor.InkDefault, fontSize = 13.sp, fontWeight = FontWeight.Medium, lineHeight = 19.sp)
        Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            LinkText(if (copied) t.vaultRecoveryCopied else t.vaultRecoveryCopy) {
                copySensitive(context, kit)
                copied = true
                saved = true
            }
            // Android cannot tell whether the share sheet sent anything, so opening it counts as saved, and
            // the label does not turn into iOS's "Kit saved".
            LinkText(t.vaultKitShare) {
                shareText(context, kit)
                saved = true
            }
        }
        if (!saved) Text(t.vaultKitSaveFirst, color = PnColor.InkSoft, fontSize = 12.sp)
        if (wordIndex != null) {
            PlainField(typed, { typed = it }, retypeLabel, keyboardType = KeyboardType.Password, monospace = true)
        } else {
            SecretField(typed, { typed = it }, retypeLabel)
        }
        if (typed.isNotEmpty() && !VaultKitCheck.isRetypeCorrect(typed, passphrase, wordIndex)) {
            Text(t.vaultKitWordWrong, color = PnColor.StatusBad, fontSize = 12.sp)
        }
        PrimaryButton(
            text = finishLabel,
            enabled = !isWorking && VaultKitCheck.canFinish(saved, typed, passphrase, wordIndex),
            onClick = {
                typed = ""
                onFinish()
            },
        )
        onCancel?.let { LinkText(t.vaultCancel, color = PnColor.InkSoft, onClick = it) }
    }
}

@Composable
private fun KitRow(label: String, value: String) {
    Column {
        Text(label, color = PnColor.InkSoft, fontSize = 12.sp)
        Text(value, color = PnColor.InkDefault, fontSize = 13.sp, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Medium)
    }
}

@Composable
private fun AdvancedSection(model: VaultAccountModel, serverUrl: String, onChange: (String) -> Unit) {
    val t = Strings.active
    val scope = rememberCoroutineScope()
    var expanded by remember { mutableStateOf(false) }
    // iOS's DisclosureGroup: the chevron turns down once the section is open.
    Row(
        modifier = Modifier
            .heightIn(min = 48.dp)
            .clickable { expanded = !expanded }
            .padding(vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        PnIcon(if (expanded) R.drawable.ic_expand_more else R.drawable.ic_chevron_right, tint = PnColor.InkSoft, size = 18.dp)
        Text(t.vaultAdvanced, color = PnColor.InkSoft, fontSize = 14.sp, fontWeight = FontWeight.Medium)
    }
    if (expanded) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Paragraph(t.vaultAdvancedHint)
            PlainField(serverUrl, onChange, t.vaultServerLabel, keyboardType = KeyboardType.Uri)
            model.serverInfo?.let { IconLabel(R.drawable.ic_check_circle, t.vaultServerFound(it.name), color = PnColor.BrandLeafDeep) }
            LinkText(t.vaultCheckServer, color = PnColor.InkSoft) { scope.launch { model.checkServer(serverUrl) } }
        }
    }
}

@Composable
private fun SignedInSections(
    model: VaultAccountModel,
    username: String,
    host: String,
    /** The web viewer for this account, null for a self-hosted vault (see `journalViewerUrl`). */
    viewerUrl: String?,
    syncStatus: VaultSyncStatus,
    unsupportedCount: Int,
    mealCount: Int,
    onSyncNow: () -> Unit,
    onOpenDevices: () -> Unit,
    onOpenTwoFactor: () -> Unit,
    onOpenChangePassphrase: () -> Unit,
    sessionGuard: VaultSessionGuard,
    ownerCheck: DeviceOwnerCheck,
    onLogout: () -> Unit,
    onDelete: (String) -> Unit,
) {
    val t = Strings.active
    var fingerprint by remember { mutableStateOf<String?>(null) }
    var showingFingerprint by remember { mutableStateOf(false) }
    var showDelete by remember { mutableStateOf(false) }
    var deletePassphrase by remember { mutableStateOf("") }

    // The fingerprint needs libsodium; computed once, off the main thread.
    LaunchedEffect(model.linkedSession?.accountId) {
        val session = model.linkedSession ?: return@LaunchedEffect
        fingerprint = withContext(Dispatchers.Default) {
            runCatching { VaultCrypto().fingerprintPhrase(session.accountId, session.keys.inbox.publicKey) }.getOrNull()?.joinToString("-")
        }
    }

    Section(Strings.active.vaultTitle) {
        IconLabel(R.drawable.ic_shield_lock, t.vaultSignedInAs(username, host), color = PnColor.BrandLeafDeep)
        Paragraph(
            when (syncStatus) {
                VaultSyncStatus.OFF, VaultSyncStatus.SYNCING -> t.vaultSyncing
                VaultSyncStatus.IDLE -> t.vaultSynced(mealCount)
                VaultSyncStatus.OFFLINE -> t.vaultSyncOffline
                VaultSyncStatus.FULL -> t.vaultSyncFull
                VaultSyncStatus.FAILED -> t.vaultSyncFailed
            },
        )
        if (unsupportedCount > 0) Paragraph(t.vaultSyncUnsupported(unsupportedCount))
        LinkText(t.vaultSyncNow, enabled = syncStatus != VaultSyncStatus.SYNCING, onClick = onSyncNow)
        // The viewer is for a computer: the app already shows the journal here. So its address is written out,
        // and "Send the link" hands it to the share sheet (mail, messages, notes) to open it there.
        viewerUrl?.let { url ->
            val context = LocalContext.current
            val address = journalViewerAddress(url)
            Text(journalViewerLine(t.vaultViewerOnComputer(address), address), fontSize = 13.sp, lineHeight = 19.sp)
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                PnIcon(R.drawable.ic_share, tint = PnColor.BrandLeafDeep, size = 18.dp)
                LinkText(t.vaultViewerSend) { shareText(context, journalViewerShareText(t.vaultViewerShareMessage, url)) }
            }
        }
        // Logging out sits well apart from "sync now": the two used to be adjacent on iOS, an easy mis-tap.
        HorizontalDivider(color = PnColor.InkLine, modifier = Modifier.padding(vertical = 12.dp))
        PrimaryButton(t.vaultLogout, onClick = onLogout, enabled = !model.isWorking)
    }

    SessionSection(sessionGuard, ownerCheck)

    DevicesSection(onOpen = onOpenDevices)

    // iOS's "Autres options": the fingerprint phrase in a sheet, two-factor and the passphrase change as screens.
    Section(t.vaultOtherOptions) {
        OptionRow(t.vaultFingerprintTitle, R.drawable.ic_fingerprint, onClick = { showingFingerprint = true })
        HorizontalDivider(color = PnColor.InkLine)
        OptionRow(t.vaultTwoFactorTitle, R.drawable.ic_chevron_right, onClick = onOpenTwoFactor)
        HorizontalDivider(color = PnColor.InkLine)
        OptionRow(t.vaultChangePassphraseTitle, R.drawable.ic_chevron_right, onClick = onOpenChangePassphrase)
    }
    if (showingFingerprint) FingerprintSheet(fingerprint, onDismiss = { showingFingerprint = false })

    Section(t.vaultDeleteAccount) {
        if (showDelete) {
            Paragraph(t.vaultDeleteBody)
            SecretField(deletePassphrase, { deletePassphrase = it }, t.vaultPassphraseLabel)
            LinkText(t.vaultDeleteConfirm, color = PnColor.StatusBad, enabled = deletePassphrase.isNotEmpty() && !model.isWorking) {
                onDelete(deletePassphrase)
            }
            LinkText(t.vaultCancel, color = PnColor.InkSoft) {
                showDelete = false
                deletePassphrase = ""
            }
        } else {
            LinkText(t.vaultDeleteAccount, color = PnColor.StatusBad) { showDelete = true }
        }
    }
}

/**
 * "Session expiration": the lock switch (only when the device has a screen lock to check the owner with),
 * how long the app may stay in the background, and what happens then. iOS `VaultSecuritySection.sessionCard`.
 */
@Composable
private fun SessionSection(sessionGuard: VaultSessionGuard, ownerCheck: DeviceOwnerCheck) {
    val t = Strings.active
    val scope = rememberCoroutineScope()
    // Read on every composition, so a lock set up in the system settings shows on return.
    val lockKind = ownerCheck.lockKind
    Section(t.vaultSessionTitle) {
        if (lockKind != null) {
            Row(modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(t.vaultLockToggle(lockKind), color = PnColor.InkDefault, fontSize = 13.sp, modifier = Modifier.weight(1f))
                Switch(
                    checked = sessionGuard.isBiometricLockEnabled,
                    onCheckedChange = { enabled ->
                        scope.launch {
                            sessionGuard.setBiometricLock(enabled) {
                                ownerCheck.authenticate(t.vaultResetConfirmTitle, t.vaultLockEnableReason) == OwnerCheckResult.PASSED
                            }
                        }
                    },
                    colors = SwitchDefaults.colors(checkedTrackColor = PnColor.BrandLeafDeep),
                )
            }
        }
        MenuPicker(
            label = t.vaultTimeoutLabel,
            selected = sessionGuard.timeout,
            options = VaultSessionTimeout.entries,
            text = t::vaultTimeoutOption,
            onSelect = { sessionGuard.timeout = it },
        )
        if (sessionGuard.timeout != VaultSessionTimeout.NEVER) {
            MenuPicker(
                label = t.vaultTimeoutActionLabel,
                selected = sessionGuard.action,
                options = sessionGuard.availableActions,
                text = t::vaultTimeoutAction,
                onSelect = { sessionGuard.action = it },
            )
        }
        Paragraph(if (sessionGuard.isBiometricLockEnabled) t.vaultSessionHintLock else t.vaultSessionHint)
    }
}

/** iOS's menu picker: the label, then the current value; tapping the row lists the choices. */
@Composable
private fun <T> MenuPicker(label: String, selected: T, options: List<T>, text: (T) -> String, onSelect: (T) -> Unit) {
    var expanded by remember { mutableStateOf(false) }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .clickable { expanded = true },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, color = PnColor.InkDefault, fontSize = 13.sp, modifier = Modifier.weight(1f))
        Box {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(text(selected), color = PnColor.BrandLeafDeep, fontSize = 13.sp, fontWeight = FontWeight.Medium)
                PnIcon(R.drawable.ic_arrow_drop_down, tint = PnColor.BrandLeafDeep, size = 20.dp)
            }
            DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
                options.forEach { option ->
                    DropdownMenuItem(
                        text = { Text(text(option)) },
                        trailingIcon = if (option == selected) {
                            { PnIcon(R.drawable.ic_check, tint = PnColor.BrandLeafDeep, size = 18.dp) }
                        } else {
                            null
                        },
                        onClick = {
                            expanded = false
                            onSelect(option)
                        },
                    )
                }
            }
        }
    }
}

/** A row of the "Other options" card, iOS's `VaultRow`: the title, then a chevron or the option's icon. */
@Composable
private fun OptionRow(title: String, @DrawableRes icon: Int, onClick: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).clickable(role = Role.Button, onClick = onClick),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(title, color = PnColor.InkDefault, fontSize = 14.sp, fontWeight = FontWeight.Medium, modifier = Modifier.weight(1f))
        PnIcon(icon, tint = PnColor.InkSoft, size = 18.dp)
    }
}

/**
 * The fingerprint phrase, read-only, in a sheet as on iOS. It names the account's keys so two devices can
 * be compared by eye; it is not a passphrase, and offering to copy it made it look like one.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun FingerprintSheet(phrase: String?, onDismiss: () -> Unit) {
    val t = Strings.active
    ModalBottomSheet(onDismissRequest = onDismiss, containerColor = PnColor.SurfacePaper) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp).padding(bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(t.vaultFingerprintTitle, color = PnColor.InkDefault, fontSize = 17.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                TextButton(onClick = onDismiss) { Text(t.aboutClose, color = PnColor.BrandLeafDeep, fontSize = 14.sp) }
            }
            Text(
                phrase ?: "—",
                color = PnColor.InkDefault,
                fontSize = 15.sp,
                fontFamily = FontFamily.Monospace,
                modifier = Modifier
                    .fillMaxWidth()
                    .background(PnColor.SurfaceCream, RoundedCornerShape(PnRadius.Default))
                    .padding(12.dp),
            )
            // People mistook these words for their passphrase: say plainly that they are not.
            Text(t.vaultFingerprintNotPassphrase, color = PnColor.InkDefault, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, lineHeight = 19.sp)
            Paragraph(t.vaultFingerprintExplanation)
        }
    }
}

// ── Small pieces ─────────────────────────────────────────────────────────────

@Composable
private fun ModeChip(label: String, selected: Boolean, onClick: () -> Unit) {
    val shape = RoundedCornerShape(PnRadius.Default)
    Box(
        modifier = Modifier
            .background(if (selected) PnColor.BrandLeafDeep else PnColor.SurfaceCream, shape)
            .clickable(onClick = onClick)
            .heightIn(min = 40.dp)
            .padding(horizontal = 14.dp, vertical = 10.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            label,
            color = if (selected) PnColor.InkOnInverse else PnColor.InkDefault,
            fontSize = 13.sp,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
        )
    }
}

@Composable
internal fun LinkText(text: String, color: androidx.compose.ui.graphics.Color = PnColor.BrandLeafDeep, enabled: Boolean = true, onClick: () -> Unit) {
    Text(
        text = text,
        color = if (enabled) color else PnColor.InkSoft,
        fontSize = 14.sp,
        fontWeight = FontWeight.Medium,
        modifier = Modifier
            .heightIn(min = 48.dp)
            .clickable(enabled = enabled, onClick = onClick)
            .padding(vertical = 14.dp),
    )
}

@Composable
internal fun PlainField(
    value: String,
    onChange: (String) -> Unit,
    label: String,
    keyboardType: KeyboardType = KeyboardType.Ascii,
    monospace: Boolean = false,
) {
    OutlinedTextField(
        value = value,
        onValueChange = onChange,
        label = { Text(label) },
        singleLine = true,
        textStyle = if (monospace) androidx.compose.ui.text.TextStyle(fontFamily = FontFamily.Monospace) else androidx.compose.ui.text.TextStyle.Default,
        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.None, autoCorrectEnabled = false, keyboardType = keyboardType),
        modifier = Modifier.fillMaxWidth(),
    )
}

@Composable
internal fun SecretField(value: String, onChange: (String) -> Unit, label: String) {
    OutlinedTextField(
        value = value,
        onValueChange = onChange,
        label = { Text(label) },
        singleLine = true,
        visualTransformation = PasswordVisualTransformation(),
        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.None, autoCorrectEnabled = false, keyboardType = KeyboardType.Password),
        modifier = Modifier.fillMaxWidth(),
    )
}

/** "On a computer, read your journal at me.pocketnutrition.org", the address set apart from the sentence, as on iOS. */
private fun journalViewerLine(line: String, address: String): AnnotatedString = buildAnnotatedString {
    withStyle(SpanStyle(color = PnColor.InkSoft)) { append(line) }
    val start = line.indexOf(address)
    if (start >= 0) addStyle(SpanStyle(color = PnColor.InkDefault, fontWeight = FontWeight.SemiBold), start, start + address.length)
}

/** The system share sheet: the person picks where the text goes (their notes, a password manager, mail). */
internal fun shareText(context: Context, text: String) {
    val send = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, text)
    val _ = runCatching { context.startActivity(Intent.createChooser(send, null)) }
}

/**
 * A secret on the clipboard: flagged sensitive, so Android 13+ hides it from the paste preview and from
 * keyboard suggestions.
 */
internal fun copySensitive(context: Context, text: String) {
    val clipboard = context.getSystemService(ClipboardManager::class.java) ?: return
    val clip = ClipData.newPlainText("Pocket Nutrition", text)
    clip.description.extras = PersistableBundle().apply { putBoolean(EXTRA_IS_SENSITIVE, true) }
    clipboard.setPrimaryClip(clip)
}

/** `ClipDescription.EXTRA_IS_SENSITIVE` (API 33), spelled out so older releases simply ignore it. */
private const val EXTRA_IS_SENSITIVE = "android.content.extra.IS_SENSITIVE"
