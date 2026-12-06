// SPDX-License-Identifier: MPL-2.0
package org.pocketnutrition.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.pocketnutrition.core.design.PnColor
import org.pocketnutrition.recognition.Entry
import org.pocketnutrition.recognition.EntryIssue
import org.pocketnutrition.recognition.EntryState

/**
 * What the meal builder shows under its search field for a capture made there, until the result is
 * added to the meal. iOS's `dictationRow`: the analysing banner while the server works, a line while the
 * capture waits for the network, a failure with the action that applies.
 */
internal enum class CaptureBanner {
    /** Sent or being sent, or being recognised: the loader, the title and the explanation. */
    ANALYSING,
    /** Kept on the phone until the connection returns; it goes by itself. */
    SAVED_OFFLINE,
    /** Held for another reason (the server refused the key, the vault session went…): it says why. */
    WAITING,
    /** Failed; the recording or photo is still here, so it can be sent again. */
    FAILED_RETRY,
    /** Failed for good: only hiding it is left. */
    FAILED_DISMISS,
    /** In: it is added to the meal and leaves the list. */
    NONE,
}

/** Issues a pending capture is retried through on its own, as iOS keeps showing the analysing banner. */
private val SELF_RETRYING = setOf(EntryIssue.SERVER_ERROR)

internal fun captureBanner(entry: Entry): CaptureBanner = when (entry.state) {
    EntryState.PENDING_UPLOAD -> when (entry.issue) {
        null, in SELF_RETRYING -> CaptureBanner.ANALYSING
        EntryIssue.OFFLINE -> CaptureBanner.SAVED_OFFLINE
        else -> CaptureBanner.WAITING
    }
    EntryState.PROCESSING -> CaptureBanner.ANALYSING
    EntryState.NEEDS_RETRY -> CaptureBanner.FAILED_RETRY
    EntryState.UNRECOVERABLE -> CaptureBanner.FAILED_DISMISS
    EntryState.READY -> CaptureBanner.NONE
}

/**
 * Where a dictation or meal photo stands, as its row's title under a slot says it: the row is about the
 * processing, never a meal ("Dictée en cours d’analyse · 12:40"). Same rule as iOS's `CaptureRowStage`.
 */
enum class CaptureRowStage {
    /** Waiting to be sent, sent, or being recognised. */
    ANALYSING,
    /** The result is in and can be opened. */
    ANALYSED,
    /** The analysis failed, whether or not it can be sent again. */
    FAILED,
}

fun captureRowStage(entry: Entry): CaptureRowStage = when (entry.state) {
    EntryState.PENDING_UPLOAD, EntryState.PROCESSING -> CaptureRowStage.ANALYSING
    EntryState.READY -> CaptureRowStage.ANALYSED
    EntryState.NEEDS_RETRY, EntryState.UNRECOVERABLE -> CaptureRowStage.FAILED
}

/**
 * The outcome of adding a capture's result to the slot, when it needs saying: iOS's `DictationNotice`. A result
 * added in full has none, the "N aliments ajoutés · Annuler" snackbar says it.
 */
internal sealed interface CaptureNotice {
    data class Partly(val added: Int, val names: List<String>) : CaptureNotice
    /** Nothing could be added: the review screen for this capture is offered. */
    data class Nothing(val localId: String) : CaptureNotice
}

internal fun captureNoticeText(notice: CaptureNotice, strings: AppStrings): String = when (notice) {
    is CaptureNotice.Partly -> strings.dictationSkipped(notice.added, notice.names.joinToString(", "))
    is CaptureNotice.Nothing -> strings.DICTATION_NOTHING
}

/** What to say once the rows a capture produced are in the slot: null when all of them are. */
internal fun captureNoticeFor(localId: String, addedRows: Int, skippedNames: List<String>): CaptureNotice? = when {
    addedRows == 0 -> CaptureNotice.Nothing(localId)
    skippedNames.isEmpty() -> null
    else -> CaptureNotice.Partly(addedRows, skippedNames)
}

/** A failure for good says why only when the server refused the account (website#232); others keep the short line. */
internal fun failedBannerText(entry: Entry, strings: AppStrings): String =
    if (entry.issue == EntryIssue.NOT_ALLOWED) strings.RECOGNITION_CLOSED_BODY else strings.DICTATION_FAILED

private val BANNER_SHAPE = RoundedCornerShape(10.dp)

/** One capture's banner; [onSendNow], [onResend] and [onDismiss] are the actions its state offers. */
@Composable
internal fun CaptureBannerRow(entry: Entry, onSendNow: () -> Unit, onResend: () -> Unit, onDismiss: () -> Unit) {
    val strings = Strings.active
    when (captureBanner(entry)) {
        CaptureBanner.ANALYSING -> AnalysingBanner()
        CaptureBanner.SAVED_OFFLINE -> ActionBanner(strings.DICTATION_SAVED_OFFLINE)
        CaptureBanner.WAITING -> ActionBanner(captureStatus(entry), BannerAction(strings.VOICE_SEND_NOW, onSendNow))
        CaptureBanner.FAILED_RETRY -> ActionBanner(strings.DICTATION_FAILED, BannerAction(strings.VOICE_RESEND, onResend))
        CaptureBanner.FAILED_DISMISS -> ActionBanner(failedBannerText(entry, strings), BannerAction(strings.VOICE_DISMISS, onDismiss))
        CaptureBanner.NONE -> Unit
    }
}

/**
 * While the server works, the app icon writing at the banner's left stands for the wait. Beside it, a
 * title says what is happening and an explanation what the person may do meanwhile, both from the start,
 * as on iOS. A screen reader reads it once, title then explanation: the loader carries both.
 */
@Composable
private fun AnalysingBanner() {
    val strings = Strings.active
    val spoken = strings.DICTATION_ANALYZING + " " + strings.DICTATION_ANALYZING_DETAIL
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(PnColor.SurfaceCream, BANNER_SHAPE)
            .padding(12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        LogoLoader(contentDescription = spoken, modifier = Modifier.size(64.dp))
        Column(modifier = Modifier.weight(1f).clearAndSetSemantics {}, verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(strings.DICTATION_ANALYZING, color = PnColor.InkDefault, fontSize = 15.sp, fontWeight = FontWeight.Medium)
            Text(strings.DICTATION_ANALYZING_DETAIL, color = PnColor.InkSoft, fontSize = 12.sp, lineHeight = 16.sp)
        }
    }
}

/** A button on a banner; [muted] is the way out (hiding the line), in the secondary ink as on iOS. */
private class BannerAction(val label: String, val onClick: () -> Unit, val muted: Boolean = false)

/** A line on the cream banner, with up to two actions on its right. */
@Composable
private fun ActionBanner(text: String, vararg actions: BannerAction) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(PnColor.SurfaceCream, BANNER_SHAPE)
            .padding(start = 12.dp, end = 4.dp, top = 4.dp, bottom = 4.dp)
            .semantics(mergeDescendants = true) {},
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text,
            color = PnColor.InkDefault,
            fontSize = 13.sp,
            lineHeight = 18.sp,
            modifier = Modifier.weight(1f).padding(vertical = 8.dp),
        )
        actions.forEach { action ->
            TextButton(onClick = action.onClick) {
                Text(
                    action.label,
                    color = if (action.muted) PnColor.InkSoft else PnColor.BrandLeafDeep,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                )
            }
        }
    }
}

/** The outcome line: what was added, and "Vérifier" when nothing could be. */
@Composable
internal fun CaptureNoticeRow(notice: CaptureNotice, onReview: (String) -> Unit, onDismiss: () -> Unit) {
    val strings = Strings.active
    val text = captureNoticeText(notice, strings)
    val dismiss = BannerAction(strings.VOICE_DISMISS, onDismiss, muted = true)
    if (notice is CaptureNotice.Nothing) {
        ActionBanner(text, BannerAction(strings.DICTATION_REVIEW, { onReview(notice.localId) }), dismiss)
    } else {
        ActionBanner(text, dismiss)
    }
}

/** A capture that could not start or be saved (a clip too short, a photo that could not be read). */
@Composable
internal fun CaptureErrorRow(message: String, onDismiss: () -> Unit) {
    val strings = Strings.active
    ActionBanner(strings.error(message), BannerAction(strings.VOICE_DISMISS, onDismiss, muted = true))
}
