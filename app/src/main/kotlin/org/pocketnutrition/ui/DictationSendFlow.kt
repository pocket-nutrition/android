// SPDX-License-Identifier: MPL-2.0
package org.pocketnutrition.ui

import android.os.SystemClock
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import org.pocketnutrition.model.DictationHoldAction
import org.pocketnutrition.model.DictationHoldStep
import org.pocketnutrition.model.DictationSendHold
import org.pocketnutrition.recognition.CaptureCoordinator
import org.pocketnutrition.recognition.EntryStore
import org.pocketnutrition.recognition.deleteCapture

/**
 * "Dictée envoyée · Annuler" (website#202): a stopped dictation is stored on the phone at once, held by the
 * [coordinator] so nothing sends it, and uploaded only once the 5 s snackbar closes without "Annuler". "Annuler"
 * deletes the clip: nothing left the phone. The rules are [DictationSendHold]'s, shared with iOS; this applies
 * their actions and keeps the snackbar shown exactly while a clip waits.
 *
 * [flush] sends a waiting clip at once: when the add screen closes, and when the app leaves the foreground
 * (then through [CaptureCoordinator.releaseInBackground], so the upload outlives the coordinator's stop).
 * [onSent] tells the screen a clip left, for its "Analyse de votre repas…" banner.
 */
@Stable
internal class DictationSendFlow(
    private val store: EntryStore,
    private val coordinator: CaptureCoordinator,
    private val snackbars: SlotFoodActions?,
    private val scope: CoroutineScope,
    private val onSent: (localId: String) -> Unit,
    private val now: () -> Double = { SystemClock.elapsedRealtime() / MS_PER_SECOND },
) {
    var hold by mutableStateOf(DictationSendHold())
        private set

    /** The snackbar showing for the waiting clip. Only that one's closing or "Annuler" acts on the hold. */
    private var snackbar: Job? = null

    /** A stored clip starts its 5 s wait. Without a snackbar to offer "Annuler" in, it is sent at once. */
    fun hold(localId: String) {
        dismissSnackbar()
        apply(hold.hold(localId, now()))
        val host = snackbars ?: return flush()
        var offer: Job? = null
        offer = host.offerUndo(
            Strings.active.DICTATION_SENT,
            windowMs = null,
            // Replaced by another snackbar (an add from the list): "Annuler" is gone, so the clip goes now.
            onClosed = { if (snackbar === offer) flush() },
            undo = { if (snackbar === offer) undo() },
        )
        snackbar = offer
    }

    fun undo() = apply(hold.undo())

    /** Called while a clip waits: sends it once its window has passed. */
    fun tick() = apply(hold.tick(now()))

    fun flush(leavingForeground: Boolean = false) = apply(hold.flush(), leavingForeground)

    private fun apply(step: DictationHoldStep, leavingForeground: Boolean = false) {
        hold = step.next
        step.actions.forEach { action ->
            when (action) {
                is DictationHoldAction.Send -> send(action.clipId, leavingForeground)
                is DictationHoldAction.Erase -> deleteCapture(store, coordinator, action.clipId, scope)
            }
        }
        if (hold.held == null) dismissSnackbar()
    }

    private fun dismissSnackbar() {
        val shown = snackbar ?: return
        snackbar = null
        shown.cancel()
    }

    private fun send(localId: String, leavingForeground: Boolean) {
        if (leavingForeground) coordinator.releaseInBackground(localId) else coordinator.release(localId)
        onSent(localId)
    }

    private companion object {
        const val MS_PER_SECOND = 1_000.0
    }
}
