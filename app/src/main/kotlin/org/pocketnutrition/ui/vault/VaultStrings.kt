// SPDX-License-Identifier: MPL-2.0
package org.pocketnutrition.ui.vault

import org.pocketnutrition.api.LanguageSettings
import org.pocketnutrition.vault.VaultAccountError
import org.pocketnutrition.vault.VaultSessionTimeout
import org.pocketnutrition.vault.VaultTimeoutAction

// Copy for the cloud vault. Client-authored in both languages, not yet in the shared deck: the same wording
// as iOS (`EnStrings.swift` / `FrStrings.swift`, "Cloud vault" section) so both apps say the same thing.
//
// One exception, where this file is ahead of iOS: the emergency kit and the passphrase change no longer
// present the recovery key as a way back in. No screen takes it, in either app; a forgotten passphrase
// can only be replaced from a device that is still logged in ("Change passphrase").

interface VaultCopy {
    val title: String
    val settingsBody: String
    val open: String
    val close: String
    val heroTitle: String
    val benefitSync: String
    /** Why the microphone and the camera of the meal builder lead here when no account is linked. */
    val benefitVoice: String
    val benefitPrivate: String
    val connecting: String
    val retry: String
    val advanced: String
    val advancedHint: String
    val serverLabel: String
    val checkServer: String
    fun serverFound(name: String): String
    fun officialServer(host: String): String
    val registrationClosed: String
    val usernameLabel: String
    val passphraseLabel: String
    val passphraseConfirmLabel: String
    val passphraseHint: String
    val generatedHint: String
    val ownPassphrase: String
    val generatePassphrase: String
    /** contract: vault.transferHint / transferHintOne; [meals] is `journalMealCount`, never the record count (website#226). */
    fun transferHint(meals: Int): String
    val createAccount: String
    val createVault: String
    val login: String
    val twoFactorLoginHint: String
    val twoFactorCodeOrRecovery: String
    val recoveryTitle: String
    val recoveryBody: String
    val recoveryKeyLabel: String
    val kitShare: String
    val recoveryCopy: String
    val recoveryCopied: String
    val kitOnce: String
    val kitSaveFirst: String
    fun kitWordLabel(position: Int): String
    val kitWholeLabel: String
    val kitRetypeWrong: String
    val recoveryContinue: String
    fun kitText(host: String, username: String, passphrase: String?, recoveryKey: String): String
    val cancel: String
    fun signedInAs(username: String, host: String): String
    val syncing: String
    /** contract: vault.synced / syncedOne, the same count. */
    fun synced(meals: Int): String
    val syncOffline: String
    val syncFull: String
    val syncFailed: String
    fun syncUnsupported(count: Int): String
    val syncNow: String
    val logout: String
    val logoutUnreached: String
    val fingerprintTitle: String
    // Session expiration and the lock, iOS's `vaultSession*` / `vaultTimeout*` / `vaultLock*`. Where iOS
    // names Face ID or Touch ID, Android names its own biometric kind or the screen lock.
    val lockReason: String
    val lockEnableReason: String
    val lockedTitle: String
    val lockedBody: String
    val unlock: String
    val sessionTitle: String
    fun lockToggle(kind: DeviceLockKind): String
    val timeoutLabel: String
    fun timeoutOption(timeout: VaultSessionTimeout): String
    val timeoutActionLabel: String
    fun timeoutAction(action: VaultTimeoutAction): String
    val sessionHint: String
    val sessionHintLock: String
    // Linked devices, iOS's `vaultDevices*` / `vaultRevoke*` / `vaultThisDevice`.
    val devicesTitle: String
    val devices: String
    val devicesHint: String
    val devicesEmpty: String
    val deviceUnnamed: String
    fun deviceLinked(date: String): String
    val thisDevice: String
    val revoke: String
    fun revokeTitle(label: String): String
    val revokeBody: String
    // Two-factor setup and removal, iOS's `vaultTwoFactor*` / `vaultRecoveryCodes*`.
    val twoFactorTitle: String
    val twoFactorOff: String
    val twoFactorIntro: String
    val twoFactorStart: String
    val twoFactorSetupTitle: String
    val twoFactorSetupBody: String
    val twoFactorOpenApp: String
    val twoFactorQr: String
    val twoFactorManual: String
    val twoFactorCodeLabel: String
    val twoFactorConfirm: String
    val twoFactorOn: String
    fun twoFactorOnBody(recoveryCodesLeft: Int): String
    val twoFactorDisable: String
    val recoveryCodesTitle: String
    val recoveryCodesBody: String
    val recoveryCodesDone: String
    fun recoveryCodesText(codes: List<String>): String
    val copy: String
    val copied: String
    val fingerprintBody: String
    val fingerprintNotPassphrase: String
    val otherOptions: String
    val changeTitle: String
    val newPassphrase: String
    val resetIntro: String
    val resetEffects: List<String>
    val resetTwoFactorHint: String
    val resetAuthFailed: String
    val changeGenerate: String
    val changeOwn: String
    val resetNoLock: String
    val resetLockTitle: String
    val resetLockBody: String
    val resetKitTitle: String
    fun resetKitBody(revokedDevices: Int): String
    val resetFinish: String
    val deleteAccount: String
    val deleteBody: String
    val deleteConfirm: String
    /** The journal's card offering the vault while none is linked: iOS `journalVaultCard*`. */
    val journalCardTitle: String
    val journalCardBody: String
    val journalCardAction: String
    val journalCardLater: String
    /**
     * Without a vault: the one sentence a tap on the Photo or Dicter tile shows, with [journalCardAction]. Same
     * words as iOS (`captureVault*`).
     */
    val captureTitle: String
    val captureBody: String
    /**
     * The vault screen's line naming the web viewer ([org.pocketnutrition.vault.journalViewerUrl]) for a
     * computer, for an account on the official vault; [address] is the viewer's address without its scheme.
     * Then the button that shares the link, and the message shared with it. Same words as iOS (`vaultViewer*`).
     */
    fun viewerOnComputer(address: String): String
    val viewerSend: String
    val viewerShareMessage: String
    fun error(error: VaultAccountError): String
}

object VaultStrings {
    val active: VaultCopy get() = if (LanguageSettings.effective == "en") VaultEn else VaultFr
}

object VaultEn : VaultCopy {
    override val title = "Cloud vault"
    override val settingsBody = "Keep an encrypted copy of your journal and targets, and use them on your other devices. Optional, no email."
    override val open = "Open"
    override val close = "Close"
    override val heroTitle = "Your private vault"
    override val benefitSync = "Your whole journal is saved there and stays in step on all your devices."
    override val benefitVoice = "Dictate your meals out loud instead of typing them."
    override val benefitPrivate = "Your data is encrypted before it leaves your phone and stays encrypted in the cloud. Nobody else can read it, not even us."
    override val connecting = "Connecting to the vault…"
    override val retry = "Try again"
    override val advanced = "Advanced"
    override val advancedHint = "Most people never need this. Use your own vault server instead of the official one."
    override val serverLabel = "Server address"
    override val checkServer = "Check server"
    override fun serverFound(name: String) = "Server found: $name"
    override fun officialServer(host: String) = "Official vault: $host"
    override val registrationClosed = "This server is not accepting new accounts. You can only log in to it."
    override val usernameLabel = "Username"
    override val passphraseLabel = "Passphrase"
    override val passphraseConfirmLabel = "Confirm passphrase"
    override val passphraseHint = "At least 12 characters. It never leaves your phone and nobody can recover it for you."
    override val generatedHint = "We generate a strong passphrase for you. You will keep it in an emergency kit on the next screen."
    override val ownPassphrase = "Choose my own passphrase"
    override val generatePassphrase = "Generate one for me instead"
    override fun transferHint(meals: Int) =
        if (meals == 1) "Your meal will be saved to the vault right away." else "Your $meals meals will be saved to the vault right away."
    override val createAccount = "Create account"
    override val createVault = "Create my vault"
    override val login = "Log in"
    override val twoFactorLoginHint = "This account uses two-factor. Enter the code from your authenticator app, or a recovery code."
    override val twoFactorCodeOrRecovery = "Code or recovery code"
    override val recoveryTitle = "Your emergency kit"
    override val recoveryBody = "You need your passphrase to log in to your vault on a new phone. If you forget it, only a device that is still logged in can set a new one: we cannot recover it for you. Send this kit to yourself or save it in your password manager, not only on this phone."
    override val recoveryKeyLabel = "Recovery key"
    override val kitShare = "Send or save…"
    override val recoveryCopy = "Copy kit"
    override val recoveryCopied = "Kit copied"
    override val kitOnce = "The passphrase cannot be shown again; without it a new device cannot be linked. The recovery key does not replace it."
    override val kitSaveFirst = "First copy the kit, or send or save it somewhere safe."
    override fun kitWordLabel(position: Int) = "Type word $position of your passphrase"
    override val kitWholeLabel = "Type your passphrase"
    override val kitRetypeWrong = "That does not match. Check your saved kit."
    override val recoveryContinue = "Finish creating the account"
    override fun kitText(host: String, username: String, passphrase: String?, recoveryKey: String) = buildList {
        add("Pocket Nutrition vault: emergency kit")
        add("Server: $host")
        add("Username: $username")
        passphrase?.let { add("Passphrase: $it") }
        add("Recovery key: $recoveryKey")
        add("")
        add("Keep this somewhere safe and private. Nobody, including us, can recover it for you.")
    }.joinToString("\n")
    override val cancel = "Cancel"
    override fun signedInAs(username: String, host: String) = "Logged in as $username on $host"
    override val syncing = "Syncing your journal…"
    override fun synced(meals: Int) = if (meals == 1) "Journal synced: 1 meal" else "Journal synced: $meals meals"
    override val syncOffline = "Offline. Your meals will sync as soon as the vault can be reached."
    override val syncFull = "Your vault is full. Free some space to keep syncing."
    override val syncFailed = "The sync ran into a problem. It will try again."
    override fun syncUnsupported(count: Int) =
        "$count item${if (count == 1) " was" else "s were"} saved by a newer version of the app. Update the app to see ${if (count == 1) "it" else "them"}; ${if (count == 1) "it is" else "they are"} left untouched meanwhile."
    override val syncNow = "Sync now"
    override val logout = "Log out of this device"
    override val logoutUnreached = "This device is logged out, but the server could not be told. Revoke it from another logged-in device."
    override val fingerprintTitle = "Fingerprint phrase"
    override val lockReason = "Unlock your vault settings"
    override val lockEnableReason = "Confirm it is you to turn on the vault lock"
    override val lockedTitle = "Vault locked"
    override val lockedBody = "Your journal keeps syncing. Unlock to manage your account."
    override val unlock = "Unlock"
    override val sessionTitle = "Session expiration"
    override fun lockToggle(kind: DeviceLockKind) = "Lock with " + when (kind) {
        DeviceLockKind.FINGERPRINT -> "fingerprint"
        DeviceLockKind.FACE -> "face unlock"
        DeviceLockKind.BIOMETRICS -> "biometrics"
        DeviceLockKind.SCREEN_LOCK -> "your screen lock"
    }
    override val timeoutLabel = "Expire after"
    override fun timeoutOption(timeout: VaultSessionTimeout) = when (timeout) {
        VaultSessionTimeout.IMMEDIATELY -> "Immediately"
        VaultSessionTimeout.ONE_MINUTE -> "1 minute"
        VaultSessionTimeout.FIVE_MINUTES -> "5 minutes"
        VaultSessionTimeout.FIFTEEN_MINUTES -> "15 minutes"
        VaultSessionTimeout.THIRTY_MINUTES -> "30 minutes"
        VaultSessionTimeout.ONE_HOUR -> "1 hour"
        VaultSessionTimeout.FOUR_HOURS -> "4 hours"
        VaultSessionTimeout.ON_RESTART -> "When the app restarts"
        VaultSessionTimeout.NEVER -> "Never"
    }
    override val timeoutActionLabel = "When it expires"
    override fun timeoutAction(action: VaultTimeoutAction) = when (action) {
        VaultTimeoutAction.LOCK -> "Lock"
        VaultTimeoutAction.LOG_OUT -> "Log out"
    }
    override val sessionHint = "Time spent with the app in the background. Logging out keeps your meals on this phone; you log in again with your passphrase. Turn on the lock to be able to lock instead."
    override val sessionHintLock = "Time spent with the app in the background. Locking only hides these settings: your journal keeps syncing."
    override val devicesTitle = "Manage devices"
    override val devices = "Devices"
    override val devicesHint = "Every device logged in to your vault. Revoke one you lost or no longer use: it stops syncing at once."
    override val devicesEmpty = "No device found."
    override val deviceUnnamed = "Unnamed device"
    override fun deviceLinked(date: String) = "Logged in $date"
    override val thisDevice = "This device"
    override val revoke = "Revoke"
    override fun revokeTitle(label: String) = "Revoke $label?"
    override val revokeBody = "That device is logged out of the vault. What it already downloaded stays on it."
    override val twoFactorTitle = "Two-factor authentication"
    override val twoFactorOff = "Two-factor is off"
    override val twoFactorIntro =
        "Logging in on a new device will also ask for a code from an authenticator app (Passwords, 1Password, Google Authenticator…). Devices already logged in are not affected. Enter your passphrase to start."
    override val twoFactorStart = "Set up two-factor"
    override val twoFactorSetupTitle = "Add the vault to your authenticator"
    override val twoFactorSetupBody = "Add this account to your authenticator app, then type the 6-digit code it shows."
    override val twoFactorOpenApp = "Open in my authenticator app"
    override val twoFactorQr = "QR code to scan with an authenticator on another device"
    override val twoFactorManual = "Or type this key into the app:"
    override val twoFactorCodeLabel = "6-digit code"
    override val twoFactorConfirm = "Turn on two-factor"
    override val twoFactorOn = "Two-factor is on"
    override fun twoFactorOnBody(recoveryCodesLeft: Int) =
        "A code is asked for when logging in on a new device. $recoveryCodesLeft recovery code${if (recoveryCodesLeft == 1) "" else "s"} left. To turn it off, enter your passphrase and a code."
    override val twoFactorDisable = "Turn off two-factor"
    override val recoveryCodesTitle = "Your recovery codes"
    override val recoveryCodesBody =
        "Each code logs you in once if you lose your authenticator. They are shown only now: save them with your emergency kit."
    override val recoveryCodesDone = "I have saved them"
    override fun recoveryCodesText(codes: List<String>) =
        (listOf("Pocket Nutrition vault: two-factor recovery codes") + codes + listOf("", "Each code works once.")).joinToString("\n")
    override val copy = "Copy"
    override val copied = "Copied"
    override val fingerprintNotPassphrase = "This is not your passphrase: it only checks that another device has the same keys."
    override val otherOptions = "Other options"
    override val changeTitle = "Change passphrase"
    override val newPassphrase = "New passphrase"
    override val resetIntro = "You do not need your current passphrase: this phone is linked and holds your keys, so it can set a new one even if you forgot it. Here is what will happen:"
    override val resetEffects = listOf(
        "A new emergency kit is created and shown once, with your new passphrase.",
        "Your other linked devices and the web viewer are logged out. They must log in again with the new passphrase.",
        "Your old kit stops working.",
        "This phone stays linked and your journal is kept as it is.",
    )
    override val resetTwoFactorHint = "Two-factor login is on: enter a code from your authenticator app or a recovery code."
    override val resetAuthFailed = "The device could not confirm it is you. Nothing was changed."
    override val changeGenerate = "Generate a passphrase (recommended)"
    override val changeOwn = "Choose my own"
    override val resetNoLock = "Set a screen lock on this device first (PIN, pattern or password). It protects this step."
    override val resetLockTitle = "Confirm it is you"
    override val resetLockBody = "Confirm it is you to change your vault passphrase"
    override val resetKitTitle = "Your new emergency kit"
    override fun resetKitBody(revokedDevices: Int): String {
        val devices = when (revokedDevices) {
            0 -> "No other device was logged in."
            1 -> "1 other device was logged out."
            else -> "$revokedDevices other devices were logged out."
        }
        return "Your passphrase was replaced. $devices Save this kit before you leave this screen."
    }
    override val resetFinish = "Done, my kit is saved"
    override val fingerprintBody = "This phrase names your account's keys. It is the same on all your devices; if another device shows different words, it was not given your real keys."
    override val deleteAccount = "Delete my account and data"
    override val deleteBody = "Permanently erases the account and everything stored on the server. Enter your passphrase to confirm."
    override val deleteConfirm = "Delete permanently"
    override val journalCardTitle = "Activate your vault"
    override val journalCardBody = "Save your journal in an encrypted vault that only you can open, and dictate your meals."
    override val journalCardAction = "Activate"
    override val journalCardLater = "Not now"
    override val captureTitle = "Vault needed"
    override val captureBody = "Dictated and photographed meals come back to you through your encrypted vault: activate it to use them."
    override fun viewerOnComputer(address: String) = "On a computer, read your journal at $address"
    override val viewerSend = "Send the link"
    override val viewerShareMessage = "My Pocket Nutrition journal, to open on a computer:"
    override fun error(error: VaultAccountError) = when (error) {
        VaultAccountError.InvalidServerUrl -> "Invalid address. Use a full https:// URL, for example https://example.org"
        VaultAccountError.NotAVault -> "This address does not answer like a vault server."
        VaultAccountError.Offline -> "Could not reach the server. Check your connection and try again."
        VaultAccountError.InvalidUsername -> "Invalid username: 3 to 64 characters from a-z, 0-9, \"_\", \".\" and \"-\"."
        VaultAccountError.PassphraseTooShort -> "The passphrase must be at least 12 characters."
        VaultAccountError.PassphraseMismatch -> "The two passphrases do not match."
        VaultAccountError.UsernameTaken -> "That username is already taken."
        VaultAccountError.RegistrationClosed -> "This server is not accepting new accounts."
        VaultAccountError.InvalidCredentials -> "Wrong username or passphrase."
        is VaultAccountError.TooManyAttempts ->
            error.retryAfterSeconds?.let { "Too many attempts. Try again in ${maxOf(1, (it + 59) / 60)} min." } ?: "Too many attempts. Try again later."
        VaultAccountError.UnsafeKdf -> "The server asked for security settings that are too weak. Login refused as a precaution."
        VaultAccountError.KeyringUnreadable -> "The server answered, but your keys could not be opened by this version of the app."
        VaultAccountError.InvalidTwoFactor -> "Wrong or already used code."
        VaultAccountError.ServerError -> "The server had a problem. Try again later."
        VaultAccountError.Storage -> "Could not save the session in the device's secure storage."
        VaultAccountError.Crypto -> "Key derivation failed on this device."
        VaultAccountError.TwoFactorStateChanged -> "Two-factor was changed from another device. Reopen this screen."
        VaultAccountError.DeviceRevoked -> "This device is no longer logged in to the vault. Log out and log in again."
    }
}

object VaultFr : VaultCopy {
    override val title = "Coffre-fort"
    override val settingsBody = "Gardez une copie chiffrée de votre journal et de vos repères, et retrouvez-les sur vos autres appareils. Facultatif, sans e-mail."
    override val open = "Ouvrir"
    override val close = "Fermer"
    override val heroTitle = "Votre coffre-fort privé"
    override val benefitSync = "Tout votre journal y est sauvegardé et reste à jour sur tous vos appareils."
    override val benefitVoice = "Dictez vos repas à voix haute au lieu de les saisir."
    override val benefitPrivate = "Vos données sont chiffrées avant de quitter votre téléphone et restent chiffrées dans le cloud. Personne d’autre ne peut les lire, nous non plus."
    override val connecting = "Connexion au coffre-fort…"
    override val retry = "Réessayer"
    override val advanced = "Avancé"
    override val advancedHint = "La plupart des gens n’en ont jamais besoin. Utilisez votre propre serveur de coffre-fort au lieu du serveur officiel."
    override val serverLabel = "Adresse du serveur"
    override val checkServer = "Vérifier le serveur"
    override fun serverFound(name: String) = "Serveur trouvé\u00A0: $name"
    override fun officialServer(host: String) = "Coffre-fort officiel\u00A0: $host"
    override val registrationClosed = "Ce serveur n’accepte pas de nouveaux comptes. Vous pouvez seulement vous y connecter."
    override val usernameLabel = "Nom d’utilisateur"
    override val passphraseLabel = "Phrase secrète"
    override val passphraseConfirmLabel = "Confirmer la phrase secrète"
    override val passphraseHint = "12 caractères minimum. Elle ne quitte jamais votre téléphone et personne ne peut la récupérer pour vous."
    override val generatedHint = "Nous générons pour vous une phrase secrète solide. Vous la conserverez dans un kit de secours, à l’écran suivant."
    override val ownPassphrase = "Choisir ma propre phrase secrète"
    override val generatePassphrase = "En générer une pour moi"
    override fun transferHint(meals: Int) =
        if (meals == 1) "Votre repas sera sauvegardé dans le coffre-fort tout de suite."
        else "Vos $meals repas seront sauvegardés dans le coffre-fort tout de suite."
    override val createAccount = "Créer un compte"
    override val createVault = "Créer mon coffre-fort"
    override val login = "Se connecter"
    override val twoFactorLoginHint = "Ce compte utilise la double authentification. Saisissez le code de votre app d’authentification, ou un code de secours."
    override val twoFactorCodeOrRecovery = "Code ou code de secours"
    override val recoveryTitle = "Votre kit de secours"
    override val recoveryBody = "Il vous faut votre phrase secrète pour vous connecter à votre coffre-fort sur un nouveau téléphone. Si vous l’oubliez, seul un appareil encore connecté peut en définir une nouvelle\u00A0: nous ne pouvons pas la récupérer pour vous. Envoyez-vous ce kit ou enregistrez-le dans votre gestionnaire de mots de passe, pas seulement sur ce téléphone."
    override val recoveryKeyLabel = "Clé de récupération"
    override val kitShare = "Envoyer ou enregistrer…"
    override val recoveryCopy = "Copier le kit"
    override val recoveryCopied = "Kit copié"
    override val kitOnce = "La phrase secrète ne pourra plus être affichée\u00A0; sans elle, aucun nouvel appareil ne pourra être relié. La clé de récupération ne la remplace pas."
    override val kitSaveFirst = "Copiez d’abord le kit, ou envoyez-le ou enregistrez-le en lieu sûr."
    override fun kitWordLabel(position: Int) = "Tapez le mot $position de votre phrase secrète"
    override val kitWholeLabel = "Tapez votre phrase secrète"
    override val kitRetypeWrong = "Ça ne correspond pas. Vérifiez votre kit enregistré."
    override val recoveryContinue = "Terminer la création du compte"
    override fun kitText(host: String, username: String, passphrase: String?, recoveryKey: String) = buildList {
        add("Coffre-fort Pocket Nutrition\u00A0: kit de secours")
        add("Serveur\u00A0: $host")
        add("Identifiant\u00A0: $username")
        passphrase?.let { add("Phrase secrète\u00A0: $it") }
        add("Clé de récupération\u00A0: $recoveryKey")
        add("")
        add("Gardez ceci en lieu sûr et privé. Personne, nous non plus, ne peut le récupérer pour vous.")
    }.joinToString("\n")
    override val cancel = "Annuler"
    override fun signedInAs(username: String, host: String) = "Connecté en tant que $username sur $host"
    override val syncing = "Synchronisation du journal…"
    override fun synced(meals: Int) = "Journal synchronisé\u00A0: $meals repas"
    override val syncOffline = "Hors ligne. Vos repas se synchroniseront dès que le coffre-fort sera joignable."
    override val syncFull = "Votre coffre-fort est plein. Libérez de la place pour continuer à synchroniser."
    override val syncFailed = "La synchronisation a rencontré un problème. Elle va réessayer."
    override fun syncUnsupported(count: Int) =
        if (count == 1) "1 élément a été enregistré par une version plus récente de l’app. Mettez l’app à jour pour le voir\u00A0; il reste intact en attendant."
        else "$count éléments ont été enregistrés par une version plus récente de l’app. Mettez l’app à jour pour les voir\u00A0; ils restent intacts en attendant."
    override val syncNow = "Synchroniser maintenant"
    override val logout = "Se déconnecter de cet appareil"
    override val logoutUnreached = "Cet appareil est déconnecté, mais le serveur n’a pas pu être prévenu. Révoquez-le depuis un autre appareil connecté."
    override val fingerprintTitle = "Phrase d’empreinte"
    override val lockReason = "Déverrouiller les paramètres du coffre"
    override val lockEnableReason = "Confirmez que c’est vous pour activer le verrouillage du coffre"
    override val lockedTitle = "Coffre verrouillé"
    override val lockedBody = "Votre journal continue de se synchroniser. Déverrouillez pour gérer votre compte."
    override val unlock = "Déverrouiller"
    override val sessionTitle = "Expiration de la session"
    override fun lockToggle(kind: DeviceLockKind) = "Verrouiller avec " + when (kind) {
        DeviceLockKind.FINGERPRINT -> "l’empreinte digitale"
        DeviceLockKind.FACE -> "la reconnaissance faciale"
        DeviceLockKind.BIOMETRICS -> "la biométrie"
        DeviceLockKind.SCREEN_LOCK -> "le code de l’appareil"
    }
    override val timeoutLabel = "Délai d’expiration"
    override fun timeoutOption(timeout: VaultSessionTimeout) = when (timeout) {
        VaultSessionTimeout.IMMEDIATELY -> "Immédiatement"
        VaultSessionTimeout.ONE_MINUTE -> "1 minute"
        VaultSessionTimeout.FIVE_MINUTES -> "5 minutes"
        VaultSessionTimeout.FIFTEEN_MINUTES -> "15 minutes"
        VaultSessionTimeout.THIRTY_MINUTES -> "30 minutes"
        VaultSessionTimeout.ONE_HOUR -> "1 heure"
        VaultSessionTimeout.FOUR_HOURS -> "4 heures"
        VaultSessionTimeout.ON_RESTART -> "Au redémarrage de l’app"
        VaultSessionTimeout.NEVER -> "Jamais"
    }
    override val timeoutActionLabel = "Action à l’expiration"
    override fun timeoutAction(action: VaultTimeoutAction) = when (action) {
        VaultTimeoutAction.LOCK -> "Verrouiller"
        VaultTimeoutAction.LOG_OUT -> "Se déconnecter"
    }
    override val sessionHint = "Temps passé avec l’app en arrière-plan. Se déconnecter garde vos repas sur ce téléphone\u00A0; vous vous reconnectez avec votre phrase secrète. Activez le verrouillage pour pouvoir verrouiller à la place."
    override val sessionHintLock = "Temps passé avec l’app en arrière-plan. Le verrouillage masque seulement ces paramètres\u00A0: votre journal continue de se synchroniser."
    override val devicesTitle = "Gérer les appareils"
    override val devices = "Appareils"
    override val devicesHint =
        "Tous les appareils connectés à votre coffre. Révoquez celui que vous avez perdu ou n’utilisez plus\u00A0: il arrête aussitôt de se synchroniser."
    override val devicesEmpty = "Aucun appareil trouvé."
    override val deviceUnnamed = "Appareil sans nom"
    override fun deviceLinked(date: String) = "Connecté le $date"
    override val thisDevice = "Cet appareil"
    override val revoke = "Révoquer"
    override fun revokeTitle(label: String) = "Révoquer $label\u00A0?"
    override val revokeBody = "Cet appareil est déconnecté du coffre. Ce qu’il a déjà téléchargé reste dessus."
    override val twoFactorTitle = "Authentification à deux facteurs"
    override val twoFactorOff = "Double authentification désactivée"
    override val twoFactorIntro =
        "La connexion sur un nouvel appareil demandera aussi un code d’une app d’authentification (Mots de passe, 1Password, Google Authenticator…). Les appareils déjà connectés ne sont pas concernés. Saisissez votre phrase secrète pour commencer."
    override val twoFactorStart = "Configurer la double authentification"
    override val twoFactorSetupTitle = "Ajoutez le coffre à votre app d’authentification"
    override val twoFactorSetupBody = "Ajoutez ce compte à votre app d’authentification, puis saisissez le code à 6 chiffres qu’elle affiche."
    override val twoFactorOpenApp = "Ouvrir dans mon app d’authentification"
    override val twoFactorQr = "QR code à scanner avec une app d’authentification sur un autre appareil"
    override val twoFactorManual = "Ou saisissez cette clé dans l’app\u00A0:"
    override val twoFactorCodeLabel = "Code à 6 chiffres"
    override val twoFactorConfirm = "Activer la double authentification"
    override val twoFactorOn = "Double authentification activée"
    override fun twoFactorOnBody(recoveryCodesLeft: Int) =
        "Un code est demandé à la connexion sur un nouvel appareil. $recoveryCodesLeft code${if (recoveryCodesLeft > 1) "s" else ""} de secours restant${if (recoveryCodesLeft > 1) "s" else ""}. Pour la désactiver, saisissez votre phrase secrète et un code."
    override val twoFactorDisable = "Désactiver la double authentification"
    override val recoveryCodesTitle = "Vos codes de secours"
    override val recoveryCodesBody =
        "Chaque code vous connecte une fois si vous perdez votre app d’authentification. Ils ne sont affichés que maintenant\u00A0: rangez-les avec votre kit de secours."
    override val recoveryCodesDone = "Je les ai enregistrés"
    override fun recoveryCodesText(codes: List<String>) =
        (listOf("Coffre Pocket Nutrition\u00A0: codes de secours de la double authentification") + codes + listOf("", "Chaque code ne fonctionne qu’une fois.")).joinToString("\n")
    override val copy = "Copier"
    override val copied = "Copié"
    override val fingerprintNotPassphrase = "Ce n’est pas votre phrase secrète\u00A0: elle sert seulement à vérifier qu’un autre appareil a les mêmes clés."
    override val otherOptions = "Autres options"
    override val changeTitle = "Changer la phrase secrète"
    override val newPassphrase = "Nouvelle phrase secrète"
    override val resetIntro = "Votre phrase secrète actuelle n’est pas demandée\u00A0: ce téléphone est connecté et détient vos clés, il peut donc en définir une nouvelle même si vous l’avez oubliée. Voici ce qui va se passer\u00A0:"
    override val resetEffects = listOf(
        "Un nouveau kit de secours est créé et affiché une seule fois, avec votre nouvelle phrase secrète.",
        "Vos autres appareils connectés et la consultation web sont déconnectés. Ils devront se reconnecter avec la nouvelle phrase secrète.",
        "Votre ancien kit ne fonctionnera plus.",
        "Ce téléphone reste connecté et votre journal est conservé tel quel.",
    )
    override val resetTwoFactorHint = "La double authentification est activée\u00A0: saisissez un code de votre application d’authentification ou un code de récupération."
    override val resetAuthFailed = "L’appareil n’a pas pu confirmer votre identité. Rien n’a été modifié."
    override val changeGenerate = "Générer une phrase (recommandé)"
    override val changeOwn = "Choisir la mienne"
    override val resetNoLock = "Définissez d’abord un verrouillage de l’écran sur cet appareil (code, schéma ou mot de passe). Il protège cette étape."
    override val resetLockTitle = "Confirmez que c’est vous"
    override val resetLockBody = "Confirmez votre identité pour changer la phrase secrète du coffre"
    override val resetKitTitle = "Votre nouveau kit de secours"
    override fun resetKitBody(revokedDevices: Int): String {
        val devices = when (revokedDevices) {
            0 -> "Aucun autre appareil n’était connecté."
            1 -> "1 autre appareil a été déconnecté."
            else -> "$revokedDevices autres appareils ont été déconnectés."
        }
        return "Votre phrase secrète a été remplacée. $devices Enregistrez ce kit avant de quitter cet écran."
    }
    override val resetFinish = "Terminé, mon kit est enregistré"
    override val fingerprintBody = "Cette phrase identifie les clés de votre compte. Elle est la même sur tous vos appareils\u00A0; si un autre appareil affiche d’autres mots, il n’a pas reçu vos vraies clés."
    override val deleteAccount = "Supprimer mon compte et mes données"
    override val deleteBody = "Efface définitivement le compte et tout ce qui est stocké sur le serveur. Saisissez votre phrase secrète pour confirmer."
    override val deleteConfirm = "Supprimer définitivement"
    override val journalCardTitle = "Activez votre coffre-fort"
    override val journalCardBody = "Sauvegardez votre journal dans un coffre-fort chiffré que vous seul pouvez ouvrir, et dictez vos repas."
    override val journalCardAction = "Activer"
    override val journalCardLater = "Plus tard"
    override val captureTitle = "Coffre-fort requis"
    override val captureBody = "La dictée et la photo de repas vous reviennent par votre coffre-fort chiffré\u00A0: activez-le pour les utiliser."
    override fun viewerOnComputer(address: String) = "Sur ordinateur, relisez votre journal sur $address"
    override val viewerSend = "Envoyer le lien"
    override val viewerShareMessage = "Mon journal Pocket Nutrition, à ouvrir sur un ordinateur\u00A0:"
    override fun error(error: VaultAccountError) = when (error) {
        VaultAccountError.InvalidServerUrl -> "Adresse invalide. Utilisez une URL https:// complète, par exemple https://exemple.org"
        VaultAccountError.NotAVault -> "Cette adresse ne répond pas comme un serveur coffre-fort."
        VaultAccountError.Offline -> "Impossible de joindre le serveur. Vérifiez la connexion et réessayez."
        VaultAccountError.InvalidUsername -> "Nom d’utilisateur invalide\u00A0: 3 à 64 caractères parmi a-z, 0-9, «\u00A0_\u00A0», «\u00A0.\u00A0» et «\u00A0-\u00A0»."
        VaultAccountError.PassphraseTooShort -> "La phrase secrète doit contenir au moins 12 caractères."
        VaultAccountError.PassphraseMismatch -> "Les deux phrases secrètes ne correspondent pas."
        VaultAccountError.UsernameTaken -> "Ce nom d’utilisateur est déjà pris."
        VaultAccountError.RegistrationClosed -> "Ce serveur n’accepte pas de nouveaux comptes."
        VaultAccountError.InvalidCredentials -> "Nom d’utilisateur ou phrase secrète incorrect."
        is VaultAccountError.TooManyAttempts ->
            error.retryAfterSeconds?.let { "Trop de tentatives. Réessayez dans ${maxOf(1, (it + 59) / 60)} min." } ?: "Trop de tentatives. Réessayez plus tard."
        VaultAccountError.UnsafeKdf -> "Le serveur impose des paramètres de sécurité trop faibles. Connexion refusée par précaution."
        VaultAccountError.KeyringUnreadable -> "Le serveur a répondu, mais vos clés n’ont pas pu être ouvertes sur cette version de l’app."
        VaultAccountError.InvalidTwoFactor -> "Code incorrect ou déjà utilisé."
        VaultAccountError.ServerError -> "Le serveur a rencontré un problème. Réessayez plus tard."
        VaultAccountError.Storage -> "Impossible d’enregistrer la session dans le stockage sécurisé de l’appareil."
        VaultAccountError.Crypto -> "Le calcul des clés a échoué sur cet appareil."
        VaultAccountError.TwoFactorStateChanged -> "La double authentification a été modifiée depuis un autre appareil. Rouvrez cet écran."
        VaultAccountError.DeviceRevoked -> "Cet appareil n’est plus connecté au coffre. Déconnectez-vous puis reconnectez-vous."
    }
}
