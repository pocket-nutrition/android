// SPDX-License-Identifier: MPL-2.0
package org.pocketnutrition.ui

import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import org.pocketnutrition.EN_TEXTS
import org.pocketnutrition.FR_TEXTS
import org.pocketnutrition.api.ApiException
import org.pocketnutrition.api.BarcodeProduct
import org.pocketnutrition.core.IngredientSuggestion
import org.pocketnutrition.core.ReportRefusal
import org.pocketnutrition.core.ReportRefusedException

/** The barcode flow's stages after a detection, the same four outcomes as iOS `BarcodeScanFlowView`. */
class BarcodeScanStateTest {

    private val product = BarcodeProduct(IngredientSuggestion("3017620422003", "Pâte à tartiner"), hasValues = true)
    private val wording: (Exception) -> String = { FR_TEXTS.failureText(it) ?: it.toString() }

    private fun BarcodeScanState.scan(code: String, lookup: suspend (String) -> BarcodeProduct?) =
        runBlocking { lookUp(code, lookup, wording) }

    @Test
    fun `the flow opens on the camera, or says scanning is unavailable without one`() {
        assertEquals(ScanStage.Scanning, BarcodeScanState(hasCamera = true).stage)
        assertEquals(ScanStage.Unavailable, BarcodeScanState(hasCamera = false).stage)
    }

    @Test
    fun `the lookup shows as searching while it runs, and hands the product back`() {
        val state = BarcodeScanState(hasCamera = true)
        var stageDuringLookup: ScanStage? = null

        val found = state.scan(CODE) {
            stageDuringLookup = state.stage
            product
        }

        assertEquals(ScanStage.LookingUp, stageDuringLookup)
        assertSame(product, found)
    }

    @Test
    fun `a product without values is still handed back`() {
        val state = BarcodeScanState(hasCamera = true)
        val withoutValues = product.copy(hasValues = false)

        assertSame(withoutValues, state.scan(CODE) { withoutValues })
    }

    @Test
    fun `a code the catalogue does not know is not found, and can be reported`() {
        val state = BarcodeScanState(hasCamera = true)

        assertNull(state.scan(CODE) { null })

        assertEquals(ScanStage.NotFound, state.stage)
        assertEquals(CODE, state.notFoundCode)
        assertEquals(MissingReport.Idle, state.report)
    }

    @Test
    fun `a failed lookup says why, in the words of the active language`() {
        val state = BarcodeScanState(hasCamera = true)

        assertNull(state.scan(CODE) { throw ApiException.Offline })

        assertEquals(ScanStage.Failed("pas de connexion internet"), state.stage)
    }

    @Test
    fun `a failure with no wording of its own still gives a reason`() {
        val state = BarcodeScanState(hasCamera = true)

        state.scan(CODE) { throw IllegalStateException() }

        assertEquals(ScanStage.Failed("java.lang.IllegalStateException"), state.stage)
    }

    @Test
    fun `retry goes back to the camera after not found and after a failure`() {
        val state = BarcodeScanState(hasCamera = true)

        state.scan(CODE) { null }
        state.retry()
        assertEquals(ScanStage.Scanning, state.stage)

        state.scan(CODE) { throw ApiException.TimedOut }
        state.retry()
        assertEquals(ScanStage.Scanning, state.stage)
    }

    @Test
    fun `retry does not interrupt a lookup or bring a camera to a device without one`() {
        val state = BarcodeScanState(hasCamera = true)
        state.scan(CODE) {
            state.retry()
            assertEquals(ScanStage.LookingUp, state.stage)
            product
        }

        val noCamera = BarcodeScanState(hasCamera = false)
        noCamera.retry()
        assertEquals(ScanStage.Unavailable, noCamera.stage)
    }

    @Test
    fun `a second detection during a lookup, or after an outcome, starts nothing`() {
        val state = BarcodeScanState(hasCamera = true)
        var lookups = 0

        state.scan(CODE) {
            lookups += 1
            // The product is still in frame: the camera reports it again while the first lookup runs.
            assertNull(state.lookUp(CODE, { lookups += 1; product }, wording))
            null
        }
        assertNull(state.scan(CODE) { lookups += 1; product })

        assertEquals(1, lookups)
        assertEquals(ScanStage.NotFound, state.stage)
    }

    @Test
    fun `a cancelled lookup is not shown as a failure`() {
        val state = BarcodeScanState(hasCamera = true)

        try {
            state.scan(CODE) { throw CancellationException("the flow was closed") }
            fail("cancellation must be rethrown")
        } catch (_: CancellationException) {
            assertEquals(ScanStage.LookingUp, state.stage)
        }
    }

    private fun BarcodeScanState.send(send: suspend (String) -> Unit) = runBlocking { reportMissing(send) }

    @Test
    fun `a missing product is reported once`() {
        val state = BarcodeScanState(hasCamera = true)
        val sent = mutableListOf<String>()
        state.scan(CODE) { null }

        state.send {
            assertEquals(MissingReport.Sending, state.report)
            sent += it
        }
        assertEquals(MissingReport.Sent, state.report)
        state.send { sent += it }

        assertEquals(listOf(CODE), sent)
    }

    @Test
    fun `the report stays sent for the same code and is offered again for another`() {
        val state = BarcodeScanState(hasCamera = true)
        state.scan(CODE) { null }
        state.send {}

        state.retry()
        state.scan(CODE) { null }
        assertEquals("the same code was already reported", MissingReport.Sent, state.report)

        state.retry()
        state.scan(OTHER_CODE) { null }
        assertEquals(MissingReport.Idle, state.report)
    }

    @Test
    fun `without an account the report waits for one, then goes out`() {
        val state = BarcodeScanState(hasCamera = true)
        state.scan(CODE) { null }

        state.send { throw ReportRefusedException(ReportRefusal.AccountNeeded) }
        assertEquals(MissingReport.AccountNeeded, state.report)
        state.send {}
        assertEquals(MissingReport.Sent, state.report)
    }

    @Test
    fun `a refused report says why and can be tried again`() {
        val state = BarcodeScanState(hasCamera = true)
        state.scan(CODE) { null }

        state.send { throw ReportRefusedException(ReportRefusal.Quota(60)) }
        assertEquals(MissingReport.Refused(ReportRefusal.Quota(60)), state.report)
        state.send {}
        assertEquals(MissingReport.Sent, state.report)
    }

    @Test
    fun `an answer about one product is not shown for the next one`() {
        val state = BarcodeScanState(hasCamera = true)
        state.scan(CODE) { null }
        state.send {
            state.retry()
            state.lookUp(OTHER_CODE, { null }, wording)
        }

        assertEquals(OTHER_CODE, state.notFoundCode)
        assertEquals(MissingReport.Idle, state.report)
    }

    @Test
    fun `nothing is reported before a code was not found`() {
        BarcodeScanState(hasCamera = true).send { fail("nothing to send") }
    }

    private companion object {
        const val CODE = "3017620422003"
        const val OTHER_CODE = "5449000000996"
    }
}

/** Each outcome of a scan has wording of its own, in both languages. */
class BarcodeScanWordingTest {

    @Test
    fun `searching, not found, failed and unavailable never share a message`() {
        for (strings in listOf(FR_TEXTS, EN_TEXTS)) {
            val messages = listOf(
                strings.scanLookingUp,
                strings.scanNotFoundTitle,
                strings.scanNotFound,
                strings.scanErrorTitle,
                strings.scanUnavailableTitle,
                strings.scanUnavailable,
                strings.resultsUnavailable,
            )
            assertEquals(messages.size, messages.toSet().size)
            assertTrue(messages.none { it.isBlank() })
        }
    }
}
