// SPDX-License-Identifier: MPL-2.0
package org.pocketnutrition.ui

import android.Manifest
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.SystemClock
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.core.content.FileProvider
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.LifecycleOwner
import java.io.File
import java.util.UUID
import java.time.LocalDate
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.pocketnutrition.core.CameraAccess
import org.pocketnutrition.core.design.PnColor
import org.pocketnutrition.model.DictationClock
import org.pocketnutrition.recognition.AudioRecorder
import org.pocketnutrition.recognition.CaptureCoordinator
import org.pocketnutrition.core.MealSlot
import org.pocketnutrition.recognition.CaptureMeal
import org.pocketnutrition.recognition.Entry
import org.pocketnutrition.recognition.EntryStore
import org.pocketnutrition.recognition.MAX_RECORDING_MS
import org.pocketnutrition.recognition.PHOTO_EXTENSION
import org.pocketnutrition.recognition.PhotoEncoder
import org.pocketnutrition.recognition.RecognitionAccess
import org.pocketnutrition.recognition.checkRecognitionAccess
import org.pocketnutrition.recognition.isUsableRecording
import org.pocketnutrition.vault.VaultSettings

/** What a tap on the Dicter or Photo tile leads to. */
internal enum class CaptureTap {
    /** Whether a vault account is linked is still being read: the tap does nothing. */
    WAIT,
    /** No vault account: one sentence says why, with "Activer" to open the vault setup, as on iOS. */
    EXPLAIN_VAULT,
    CAPTURE,
}

/** [vaultLinked] is null until the session has been read. Same rule as iOS `captureTap(vaultLinked:)`. */
internal fun captureTap(vaultLinked: Boolean?): CaptureTap = when (vaultLinked) {
    null -> CaptureTap.WAIT
    false -> CaptureTap.EXPLAIN_VAULT
    true -> CaptureTap.CAPTURE
}

/**
 * The lock badge on the Photo and Dicter tiles: shown once the app knows no vault is linked, never while it is
 * still finding out (a person with an account must not see it flash).
 */
internal fun showsCaptureVaultLock(vaultLinked: Boolean?): Boolean = captureTap(vaultLinked) == CaptureTap.EXPLAIN_VAULT

/**
 * The add screen's dictation and meal photo, started from the Photo and Dicter tiles (meal-logging topic 3;
 * the search field's microphone is gone). As iOS's `DictationSession`.
 *
 * Every recording or photo becomes a stored `PENDING_UPLOAD` entry BEFORE any network call, then the
 * coordinator sends it, and `onCaptured` tells the screen so it can add the result when it is in. What
 * outlives the screen shows in the journal as a meal in progress. A dictation waits 5 s first, held by
 * [DictationSendFlow] while "Dictée envoyée · Annuler" shows; a photo is sent at once.
 *
 * Without a linked vault account a tap explains in one sentence that the vault is needed, with "Activer"
 * leading to the vault setup; never to a capture. With one, the recognition server is asked first whether it takes
 * this account: if not, [RecognitionClosedDialog] says so before any permission prompt, explainer,
 * recording, camera or library, and nothing is captured. The first photo is preceded by [PhotoExplainerDialog], as
 * the first recording is by the microphone explainer.
 *
 * Made by [rememberCaptureHost]; its dialogs are drawn by [CaptureDialogs], the photo source menu by
 * [PhotoSourceMenu] under whatever opened it, and the recording by [DictationPanel], a bottom sheet.
 */
@Stable
class CaptureHost internal constructor(savedMeal: MutableState<CaptureMeal?>) {
    /** Null until the session has been read off the main thread. */
    var vaultLinked by mutableStateOf<Boolean?>(null)
        internal set
    internal var recordingId by mutableStateOf<String?>(null)
    internal var startedAt by mutableLongStateOf(0L)
    var elapsedMs by mutableLongStateOf(0L)
        internal set
    /** The meter's recent input levels, 0..1, oldest first. */
    internal var levels by mutableStateOf(emptyList<Float>())
    /**
     * The meal the capture under way is for: the screen's when its tile was tapped. In saved state, since Android may
     * end the app while its camera is open.
     */
    internal var meal: CaptureMeal? by savedMeal
    /** "Effacer" past 10 s asks first; the recording goes on meanwhile. */
    internal var confirmingErase by mutableStateOf(false)
    internal var permissionDialog by mutableStateOf<CameraPermissionDialog?>(null)
    internal var photoMenu by mutableStateOf(false)
    internal var photoExplainer by mutableStateOf(false)
    internal var cameraDenied by mutableStateOf(false)
    internal var explainVault by mutableStateOf(false)
    /** The recognition server is being asked whether it takes this account: taps wait for it. */
    internal var checkingAccess by mutableStateOf(false)
    /** It said no: [RecognitionClosedDialog] shows, and nothing was recorded or opened. */
    internal var recognitionClosed by mutableStateOf(false)
    internal var vaultReads by mutableIntStateOf(0)

    // Bound by rememberCaptureHost on every composition: they close over its launchers and context.
    internal var micAction: () -> Unit = {}
    internal var photoAction: () -> Unit = {}
    internal var sendAction: () -> Unit = {}
    internal var eraseAction: () -> Unit = {}
    internal var takePhotoAction: () -> Unit = {}
    internal var libraryAction: () -> Unit = {}
    internal var openVaultAction: () -> Unit = {}
    internal var openSettingsAction: () -> Unit = {}
    internal var markPhotoExplainedAction: () -> Unit = {}
    internal var requestMicrophoneAction: () -> Unit = {}

    val isRecording: Boolean get() = recordingId != null

    /** Photo and Dicter wear a lock, and the line under the tiles shows, while no vault is linked. */
    val isLocked: Boolean get() = showsCaptureVaultLock(vaultLinked)

    /** The Dicter tile. */
    fun tapMic() = micAction()

    /** The Photo tile: the explainer the first time, then the source menu ([PhotoSourceMenu]). */
    fun tapPhoto() = photoAction()

    /** "Arrêter et envoyer", system back, leaving the screen, or the 60 s limit: stops, then the 5 s undo. */
    fun sendRecording() = sendAction()

    /** "Effacer": at once before 10 s, then after one confirmation ([confirmErase]). */
    fun tapErase() {
        if (DictationClock.erasingAsksFirst(elapsedMs / MS_PER_SECOND)) confirmingErase = true else eraseAction()
    }

    fun confirmErase() {
        confirmingErase = false
        eraseAction()
    }

    fun keepRecording() {
        confirmingErase = false
    }

    /** "Activer" under the tiles: straight to the vault setup. */
    fun openVault() = openVaultAction()

    /** Reads again whether a vault is linked, after the vault setup closes. */
    fun refreshVaultLink() {
        vaultReads++
    }
}

private val CAPTURE_MEAL_SAVER = listSaver<CaptureMeal?, String>(
    save = { meal -> meal?.let { listOf(it.slot.id, it.day.toString()) }.orEmpty() },
    restore = { (slot, day) -> MealSlot.fromId(slot)?.let { CaptureMeal(it, LocalDate.parse(day)) } },
)

/**
 * The [CaptureHost] of a screen. [onCaptured] receives each stored capture's local id; [onNeedsVault] opens
 * the vault setup; [onError] shows (or, with null, clears) a capture error.
 */
@Composable
internal fun rememberCaptureHost(
    store: EntryStore,
    coordinator: CaptureCoordinator,
    /** The meal and day of the screen, read when a tile is tapped and kept by the capture. */
    meal: () -> CaptureMeal?,
    onCaptured: (localId: String) -> Unit,
    onNeedsVault: () -> Unit,
    onError: (String?) -> Unit,
    /** The add screen's snackbars, which "Dictée envoyée · Annuler" and "Dictée effacée" share. */
    snackbars: SlotFoodActions? = null,
): CaptureHost {
    val savedMeal = rememberSaveable(stateSaver = CAPTURE_MEAL_SAVER) { mutableStateOf<CaptureMeal?>(null) }
    val host = remember { CaptureHost(savedMeal) }
    val context = LocalContext.current
    val activity = remember(context) { context.findActivity() }
    val scope = rememberCoroutineScope()
    val strings = Strings.active
    val recorder = remember { AudioRecorder(context.applicationContext) }
    val haptics = LocalHapticFeedback.current
    val sendFlow = remember { DictationSendFlow(store, coordinator, snackbars, scope, onSent = { onCaptured(it) }) }

    // Off the main thread: reading the session decrypts it through the Keystore.
    LaunchedEffect(host.vaultReads) {
        host.vaultLinked = withContext(Dispatchers.IO) { VaultSettings.sessions.load() != null }
    }

    /** Captures need a linked vault account (the result is sealed into it); it is explained otherwise. */
    fun ready(): Boolean = when (captureTap(host.vaultLinked)) {
        CaptureTap.WAIT -> false
        CaptureTap.EXPLAIN_VAULT -> {
            host.explainVault = true
            false
        }
        CaptureTap.CAPTURE -> {
            onError(null)
            true
        }
    }

    /** A photo: stored, then sent at once. */
    fun persist(id: String, fileName: String): Boolean {
        if (!store.upsert(Entry.pendingUpload(id, System.currentTimeMillis(), fileName, host.meal))) return false
        coordinator.track(id)
        onCaptured(id)
        return true
    }

    /** A dictation: held before it is stored, so nothing sends it during its 5 s "Annuler". */
    fun persistHeld(id: String, fileName: String): Boolean {
        coordinator.hold(id)
        if (!store.upsert(Entry.pendingUpload(id, System.currentTimeMillis(), fileName, host.meal))) {
            coordinator.forget(id)
            return false
        }
        sendFlow.hold(id)
        return true
    }

    fun endRecording(): String? {
        val id = host.recordingId ?: return null
        host.recordingId = null
        host.confirmingErase = false
        host.levels = emptyList()
        haptics.performHapticFeedback(HapticFeedbackType.Confirm)
        return id
    }

    fun sendRecording() {
        val startedAt = host.startedAt
        val id = endRecording() ?: return
        val file = File(store.audioDir, "$id.m4a")
        val duration = SystemClock.elapsedRealtime() - startedAt
        // A silent or accidental clip is discarded, not uploaded.
        if (recorder.stop() && isUsableRecording(duration) && persistHeld(id, file.name)) return
        recorder.cancel()
        file.delete()
        onError(strings.voiceTooShort)
    }

    fun eraseRecording() {
        val id = endRecording() ?: return
        recorder.cancel()
        File(store.audioDir, "$id.m4a").delete()
        snackbars?.showMessage(strings.dictationErased, ERASED_SNACKBAR_MS)
    }

    fun startRecording() {
        val id = UUID.randomUUID().toString()
        onError(null)
        if (recorder.start(File(store.audioDir, "$id.m4a"), onMaxDuration = ::sendRecording)) {
            host.recordingId = id
            host.startedAt = SystemClock.elapsedRealtime()
            host.elapsedMs = 0
            haptics.performHapticFeedback(HapticFeedbackType.Confirm)
        } else {
            onError(strings.microphoneFailed)
        }
    }

    val micLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) startRecording()
    }

    // Meal photo: encoded (metadata dropped, size bounded) into the private capture folder as `<id>.jpg`.
    // The `.jpg` extension is what makes it upload as a photo.
    fun submitPhoto(source: Uri, scratch: File? = null) {
        onError(null)
        scope.launch {
            val id = UUID.randomUUID().toString()
            val file = File(store.audioDir, "$id.$PHOTO_EXTENSION")
            val saved = withContext(Dispatchers.IO) {
                val jpeg = PhotoEncoder.jpeg(context.contentResolver, source)
                scratch?.delete()
                jpeg != null && runCatching { file.writeBytes(jpeg) }.isSuccess
            }
            if (!saved || !persist(id, file.name)) {
                file.delete()
                onError(strings.photoSaveFailed)
            }
        }
    }

    val libraryLauncher = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) submitPhoto(uri)
    }

    // The camera app writes into a scratch file in the cache, shared through the FileProvider only.
    val cameraScratch = remember { File(File(context.cacheDir, "meal-photo"), "capture.jpg") }
    val cameraLauncher = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { taken ->
        if (taken) submitPhoto(Uri.fromFile(cameraScratch), scratch = cameraScratch) else cameraScratch.delete()
    }

    fun takePhoto() {
        cameraScratch.parentFile?.mkdirs()
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.camera", cameraScratch)
        runCatching { cameraLauncher.launch(uri) }.onFailure { onError(strings.photoNoCameraApp) }
    }

    // The app declares CAMERA (barcode scanning), so the system camera may only be opened once it is granted.
    val cameraPermissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        activity?.let(::markCameraPermissionRequested)
        // Refused at the system prompt just now: nothing more to say. Refused for good shows the dialog
        // on the next tap, as iOS does for a camera already refused in Settings.
        if (granted) takePhoto()
    }

    /**
     * Asks the recognition server whether it takes this account, then runs [capture] unless it said no. Taps on the
     * microphone or the camera are ignored while it asks, so one tap never starts two captures.
     */
    fun afterAccessCheck(capture: () -> Unit) {
        if (host.checkingAccess) return
        host.checkingAccess = true
        scope.launch {
            val access = try {
                checkRecognitionAccess()
            } finally {
                host.checkingAccess = false
            }
            when (access) {
                RecognitionAccess.OPEN -> capture()
                RecognitionAccess.CLOSED -> host.recognitionClosed = true
            }
        }
    }

    host.micAction = mic@{
        if (!host.isRecording) host.meal = meal()
        val act = activity ?: return@mic
        if (host.checkingAccess || !ready()) return@mic
        afterAccessCheck {
            when (currentMicrophoneAccess(act)) {
                CameraAccess.GRANTED -> startRecording()
                CameraAccess.NOT_DETERMINED, CameraAccess.DENIED_RETRIABLE -> host.permissionDialog = CameraPermissionDialog.Explain
                CameraAccess.PERMANENTLY_DENIED -> host.permissionDialog = CameraPermissionDialog.Settings
            }
        }
    }
    host.photoAction = photo@{
        host.meal = meal()
        if (host.checkingAccess) return@photo
        when (photoTap(host.vaultLinked, isMealPhotoExplained(context))) {
            PhotoTap.WAIT -> Unit
            PhotoTap.EXPLAIN_VAULT -> host.explainVault = true
            PhotoTap.EXPLAIN, PhotoTap.CHOOSE_SOURCE -> {
                onError(null)
                afterAccessCheck {
                    if (isMealPhotoExplained(context)) host.photoMenu = true else host.photoExplainer = true
                }
            }
        }
    }
    host.sendAction = ::sendRecording
    host.eraseAction = ::eraseRecording
    host.takePhotoAction = take@{
        val act = activity ?: return@take
        when (currentCameraAccess(act)) {
            CameraAccess.GRANTED -> takePhoto()
            CameraAccess.PERMANENTLY_DENIED -> host.cameraDenied = true
            else -> cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
        }
    }
    host.libraryAction = {
        libraryLauncher.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
    }
    host.openVaultAction = onNeedsVault
    host.openSettingsAction = { openAppSettings(context) }
    host.markPhotoExplainedAction = { markMealPhotoExplained(context) }
    host.requestMicrophoneAction = {
        activity?.let(::markMicrophonePermissionRequested)
        micLauncher.launch(Manifest.permission.RECORD_AUDIO)
    }

    // A backgrounded app records silence on current Android: what was said so far is kept and, as the app
    // leaves, sent at once rather than after the 5 s "Annuler" nobody would see.
    val owner = remember(activity) { activity as? LifecycleOwner }
    DisposableEffect(owner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_STOP) {
                sendRecording()
                sendFlow.flush(leavingForeground = true)
            }
        }
        owner?.lifecycle?.addObserver(observer)
        onDispose { owner?.lifecycle?.removeObserver(observer) }
    }
    // Leaving the screen keeps a recording in progress and sends it, with what waits for "Annuler", at once.
    DisposableEffect(Unit) {
        onDispose {
            sendRecording()
            sendFlow.flush()
        }
    }

    LaunchedEffect(host.recordingId) {
        if (host.recordingId == null) return@LaunchedEffect
        while (true) {
            host.elapsedMs = SystemClock.elapsedRealtime() - host.startedAt
            if (host.elapsedMs >= MAX_RECORDING_MS) {
                sendRecording()
                break
            }
            host.levels = (host.levels + recorder.level()).takeLast(METER_BARS)
            delay(RECORDING_TICK_MS)
        }
    }
    // While a dictation waits for its "Annuler", its window is checked.
    LaunchedEffect(sendFlow.hold.held) {
        while (sendFlow.hold.held != null) {
            delay(RECORDING_TICK_MS)
            sendFlow.tick()
        }
    }
    return host
}

/** The recording's clock and meter refresh. */
private const val RECORDING_TICK_MS = 100L

/** How many recent levels the meter shows. */
internal const val METER_BARS = 36

private const val MS_PER_SECOND = 1_000.0

/** "Dictée effacée" shows this long, without "Annuler". */
private const val ERASED_SNACKBAR_MS = 3_000L

/** "Prendre une photo" and "Choisir une photo", anchored under whatever opened them (the Photo tile). */
@Composable
internal fun PhotoSourceMenu(host: CaptureHost) {
    val strings = Strings.active
    DropdownMenu(expanded = host.photoMenu, onDismissRequest = { host.photoMenu = false }, containerColor = PnColor.SurfaceCard) {
        DropdownMenuItem(text = { Text(strings.photoTake, color = PnColor.InkDefault) }, onClick = {
            host.photoMenu = false
            host.takePhotoAction()
        })
        DropdownMenuItem(text = { Text(strings.photoChoose, color = PnColor.InkDefault) }, onClick = {
            host.photoMenu = false
            host.libraryAction()
        })
    }
}

/** The recognition-closed notice, the vault explanation, the camera and microphone permission dialogs, and the photo explainer. */
@Composable
internal fun CaptureDialogs(host: CaptureHost) {
    if (host.recognitionClosed) {
        RecognitionClosedDialog(onDismiss = { host.recognitionClosed = false })
    }
    if (host.explainVault) {
        CaptureVaultDialog(
            onActivate = {
                host.explainVault = false
                host.openVault()
            },
            onDismiss = { host.explainVault = false },
        )
    }
    if (host.cameraDenied) {
        PhotoCameraSettingsDialog(
            onOpenSettings = {
                host.cameraDenied = false
                host.openSettingsAction()
            },
            onDismiss = { host.cameraDenied = false },
        )
    }
    if (host.photoExplainer) {
        PhotoExplainerDialog(
            onContinue = {
                host.markPhotoExplainedAction()
                host.photoExplainer = false
                host.photoMenu = true
            },
            onDismiss = { host.photoExplainer = false },
        )
    }
    when (host.permissionDialog) {
        CameraPermissionDialog.Explain -> MicrophonePrePermissionDialog(
            onContinue = {
                host.permissionDialog = null
                host.requestMicrophoneAction()
            },
            onDismiss = { host.permissionDialog = null },
        )
        CameraPermissionDialog.Settings -> MicrophoneSettingsDialog(
            onOpenSettings = {
                host.openSettingsAction()
                host.permissionDialog = null
            },
            onDismiss = { host.permissionDialog = null },
        )
        null -> Unit
    }
}

/** One sentence on why voice and photo need the vault, with "Activer" and "Plus tard", as on iOS. */
@Composable
private fun CaptureVaultDialog(onActivate: () -> Unit, onDismiss: () -> Unit) {
    val t = Strings.active
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(t.captureVaultTitle, color = PnColor.InkDefault) },
        text = { Text(t.captureVaultBody, color = PnColor.InkSoft) },
        confirmButton = {
            TextButton(onClick = onActivate) { Text(t.journalVaultCardAction, color = PnColor.BrandLeafDeep) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(t.journalVaultCardLater, color = PnColor.InkSoft) }
        },
        containerColor = PnColor.SurfaceCard,
    )
}

/** The system screen with this app's permissions. */
private fun openAppSettings(context: Context) {
    context.startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", context.packageName, null)))
}
