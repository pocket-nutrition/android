// SPDX-License-Identifier: MPL-2.0
package org.pocketnutrition.ui

import org.pocketnutrition.core.strings.AppTexts
import org.pocketnutrition.recognition.EntryIssue

// Which text goes with which case of the app's own types. The words are the deck's: a function here only chooses
// between keys, so that a translator sees each case as its own entry.

fun AppTexts.journalCaptureTitle(isPhoto: Boolean, stage: CaptureRowStage, time: String): String = when (stage) {
    CaptureRowStage.ANALYSING -> if (isPhoto) journalCapturePhotoAnalysing(time) else journalCaptureDictationAnalysing(time)
    CaptureRowStage.ANALYSED -> if (isPhoto) journalCapturePhotoAnalysed(time) else journalCaptureDictationAnalysed(time)
    CaptureRowStage.FAILED -> if (isPhoto) journalCapturePhotoFailed(time) else journalCaptureDictationFailed(time)
}

fun AppTexts.voiceDeleteBody(hasAudio: Boolean, ready: Boolean): String = when {
    ready -> voiceDeleteBodyReady
    hasAudio -> voiceDeleteBodyAudio
    else -> voiceDeleteBody
}

fun AppTexts.voiceProcessing(lastStatus: String?): String = when (lastStatus) {
    "transcribing" -> voiceStatusTranscribing
    "extracting" -> voiceStatusExtracting
    else -> voiceStatusQueued
}

/** Why a capture is not analysed yet, or never will be. [audioKept]: the phone still has the recording. */
fun AppTexts.voiceIssue(issue: EntryIssue, serverMessage: String?, audioKept: Boolean): String = when (issue) {
    EntryIssue.OFFLINE -> voicePendingOffline
    EntryIssue.SERVER_ERROR -> voicePendingServerError
    EntryIssue.UNAUTHORIZED -> voiceApiKeyRefused
    EntryIssue.TOO_LARGE -> voiceTooLarge
    EntryIssue.UNSUPPORTED -> voiceUnsupportedFormat
    EntryIssue.REJECTED -> voiceRejected
    EntryIssue.REDIRECTED -> voiceRedirected
    EntryIssue.SECURE_CONNECTION -> voiceSecureConnection
    EntryIssue.EXPIRED -> if (audioKept) voiceExpiredKept else voiceUnrecoverable
    EntryIssue.GONE -> if (audioKept) voiceGoneKept else voiceUnrecoverable
    EntryIssue.FAILED -> when {
        serverMessage == null -> if (audioKept) voiceFailedKept else voiceProcessingFailed
        audioKept -> voiceMessageKept(serverMessage)
        else -> serverMessage
    }
    EntryIssue.AUDIO_LOST -> voiceUnrecoverable
    EntryIssue.VAULT_REQUIRED -> voiceVaultRequired
    EntryIssue.NOT_ALLOWED -> recognitionClosedBody
}
