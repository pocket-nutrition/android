// SPDX-License-Identifier: MPL-2.0
package org.pocketnutrition.ui

import org.junit.Assert.assertEquals
import org.junit.Test
import org.pocketnutrition.EN_TEXTS
import org.pocketnutrition.FR_TEXTS
import org.pocketnutrition.recognition.Entry
import org.pocketnutrition.recognition.EntryIssue
import org.pocketnutrition.recognition.EntryState

/** The builder's capture banners and outcome line, against iOS's `dictationRow` and `noticeRow`. */
class CaptureStatusTest {

    private fun entry(state: EntryState, issue: EntryIssue? = null) =
        Entry(localId = "id", createdAtEpochMs = 0, state = state, issue = issue)

    @Test
    fun `a capture on its way or being recognised shows the analysing banner`() {
        assertEquals(CaptureBanner.ANALYSING, captureBanner(entry(EntryState.PENDING_UPLOAD)))
        assertEquals(CaptureBanner.ANALYSING, captureBanner(entry(EntryState.PROCESSING)))
        // A server error is retried by itself: still under way, as iOS shows it.
        assertEquals(CaptureBanner.ANALYSING, captureBanner(entry(EntryState.PENDING_UPLOAD, EntryIssue.SERVER_ERROR)))
        assertEquals(CaptureBanner.ANALYSING, captureBanner(entry(EntryState.PROCESSING, EntryIssue.SERVER_ERROR)))
    }

    @Test
    fun `offline it says it is saved, and a capture held for another reason says why`() {
        assertEquals(CaptureBanner.SAVED_OFFLINE, captureBanner(entry(EntryState.PENDING_UPLOAD, EntryIssue.OFFLINE)))
        assertEquals(CaptureBanner.WAITING, captureBanner(entry(EntryState.PENDING_UPLOAD, EntryIssue.UNAUTHORIZED)))
        assertEquals(CaptureBanner.WAITING, captureBanner(entry(EntryState.PENDING_UPLOAD, EntryIssue.VAULT_REQUIRED)))
    }

    @Test
    fun `a failure offers sending again while the recording is kept, and hiding once it is not`() {
        assertEquals(CaptureBanner.FAILED_RETRY, captureBanner(entry(EntryState.NEEDS_RETRY, EntryIssue.FAILED)))
        assertEquals(CaptureBanner.FAILED_DISMISS, captureBanner(entry(EntryState.UNRECOVERABLE, EntryIssue.TOO_LARGE)))
        assertEquals(CaptureBanner.NONE, captureBanner(entry(EntryState.READY)))
    }

    @Test
    fun `a capture the server refused says recognition is not open, other failures keep the short line`() {
        for (strings in listOf(FR_TEXTS, EN_TEXTS)) {
            val refused = entry(EntryState.UNRECOVERABLE, EntryIssue.NOT_ALLOWED)
            assertEquals(CaptureBanner.FAILED_DISMISS, captureBanner(refused))
            assertEquals(strings.recognitionClosedBody, failedBannerText(refused, strings))
            assertEquals(strings.dictationFailed, failedBannerText(entry(EntryState.UNRECOVERABLE, EntryIssue.TOO_LARGE), strings))
            assertEquals(strings.recognitionClosedBody, strings.voiceIssue(EntryIssue.NOT_ALLOWED, null, false))
        }
        assertEquals(CaptureRowStage.FAILED, captureRowStage(entry(EntryState.UNRECOVERABLE, EntryIssue.NOT_ALLOWED)))
    }

    @Test
    fun `the dictation panel's time reads as the contract says, with its plural rule per language`() {
        assertEquals("12\u00A0s", FR_TEXTS.dictationSeconds(12))
        assertEquals("sur 60\u00A0s", FR_TEXTS.dictationOfLimit(60))
        assertEquals("encore 8\u00A0s", FR_TEXTS.dictationRemaining(8))
        assertEquals("8 s left", EN_TEXTS.dictationRemaining(8))
        assertEquals("Dictée · Dîner", FR_TEXTS.dictationPanelTitle("Dîner"))
        // French: the singular at 0 and 1; English: at exactly 1.
        assertEquals("0 seconde sur 60", FR_TEXTS.dictationTimeA11y(0, 60))
        assertEquals("1 seconde sur 60", FR_TEXTS.dictationTimeA11y(1, 60))
        assertEquals("12 secondes sur 60", FR_TEXTS.dictationTimeA11y(12, 60))
        assertEquals("0 seconds of 60", EN_TEXTS.dictationTimeA11y(0, 60))
        assertEquals("1 second of 60", EN_TEXTS.dictationTimeA11y(1, 60))
        assertEquals("12 seconds of 60", EN_TEXTS.dictationTimeA11y(12, 60))
        assertEquals("Encore 10 secondes", FR_TEXTS.dictationRemainingA11y(10))
    }
}
