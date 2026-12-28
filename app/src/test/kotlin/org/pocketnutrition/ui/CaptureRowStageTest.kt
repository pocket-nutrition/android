// SPDX-License-Identifier: MPL-2.0
package org.pocketnutrition.ui

import org.junit.Assert.assertEquals
import org.junit.Test
import org.pocketnutrition.EN_TEXTS
import org.pocketnutrition.FR_TEXTS
import org.pocketnutrition.recognition.Entry
import org.pocketnutrition.recognition.EntryState

/** The title of a capture row under its slot: the processing's stage, never "Repas en cours". Same cases as iOS's `CaptureRowStageTests`. */
class CaptureRowStageTest {

    private fun entry(state: EntryState) = Entry(localId = "id", createdAtEpochMs = 0, state = state)

    @Test
    fun `waiting to be sent and being recognised both read as being analysed`() {
        assertEquals(CaptureRowStage.ANALYSING, captureRowStage(entry(EntryState.PENDING_UPLOAD)))
        assertEquals(CaptureRowStage.ANALYSING, captureRowStage(entry(EntryState.PROCESSING)))
    }

    @Test
    fun `a result that is in reads as analysed`() {
        assertEquals(CaptureRowStage.ANALYSED, captureRowStage(entry(EntryState.READY)))
    }

    @Test
    fun `a failure reads as failed, whether or not it can be sent again`() {
        assertEquals(CaptureRowStage.FAILED, captureRowStage(entry(EntryState.NEEDS_RETRY)))
        assertEquals(CaptureRowStage.FAILED, captureRowStage(entry(EntryState.UNRECOVERABLE)))
    }

    @Test
    fun `the title names the capture and its stage, and keeps the time`() {
        assertEquals("Dictée en cours d’analyse · 12:40", FR_TEXTS.journalCaptureTitle(false, CaptureRowStage.ANALYSING, "12:40"))
        assertEquals("Photo non analysée · 12:40", FR_TEXTS.journalCaptureTitle(true, CaptureRowStage.FAILED, "12:40"))
        assertEquals("Dictation analysed · 12:40", EN_TEXTS.journalCaptureTitle(false, CaptureRowStage.ANALYSED, "12:40"))
    }
}
