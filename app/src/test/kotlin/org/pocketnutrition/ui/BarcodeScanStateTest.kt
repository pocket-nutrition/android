// SPDX-License-Identifier: MPL-2.0
package org.pocketnutrition.ui

import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import org.pocketnutrition.api.ApiException
import org.pocketnutrition.api.BarcodeProduct
import org.pocketnutrition.core.IngredientSuggestion

/** The barcode flow's stages after a detection, the same four outcomes as iOS `BarcodeScanFlowView`. */
class BarcodeScanStateTest {

    private val product = BarcodeProduct(IngredientSuggestion("3017620422003", "Pâte à tartiner"), hasValues = true)
    private val wording: (Exception) -> String = { FrStrings.failureText(it) ?: it.toString() }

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
        assertFalse(state.isReportSent)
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

    @Test
    fun `a missing product is reported once`() {
        val state = BarcodeScanState(hasCamera = true)
        state.scan(CODE) { null }

        assertEquals(CODE, state.report())
        assertTrue(state.isReportSent)
        assertNull(state.report())
    }

    @Test
    fun `the report stays sent for the same code and is offered again for another`() {
        val state = BarcodeScanState(hasCamera = true)
        state.scan(CODE) { null }
        state.report()

        state.retry()
        state.scan(CODE) { null }
        assertTrue("the same code was already reported", state.isReportSent)

        state.retry()
        state.scan(OTHER_CODE) { null }
        assertFalse(state.isReportSent)
        assertEquals(OTHER_CODE, state.report())
    }

    @Test
    fun `nothing is reported before a code was not found`() {
        assertNull(BarcodeScanState(hasCamera = true).report())
    }

    private companion object {
        const val CODE = "3017620422003"
        const val OTHER_CODE = "5449000000996"
    }
}

/** #113: each outcome of a scan has wording of its own, in both languages. */
class BarcodeScanWordingTest {

    @Test
    fun `searching, not found, failed and unavailable never share a message`() {
        for (strings in listOf(FrStrings, EnStrings)) {
            val messages = listOf(
                strings.SCAN_LOOKING_UP,
                strings.SCAN_NOT_FOUND_TITLE,
                strings.SCAN_NOT_FOUND,
                strings.SCAN_ERROR_TITLE,
                strings.SCAN_UNAVAILABLE_TITLE,
                strings.SCAN_UNAVAILABLE,
                strings.UNRECOGNISED_NOTE,
            )
            assertEquals(messages.size, messages.toSet().size)
            assertTrue(messages.none { it.isBlank() })
        }
    }
}
