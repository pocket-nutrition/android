// SPDX-License-Identifier: MPL-2.0
package org.pocketnutrition.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.pocketnutrition.core.MealIngredient
import org.pocketnutrition.core.withPortion

/**
 * The quick-portion buttons, "Half", "1 Serving", "Double" (`docs/SPECIFICATION.md` §7.10).
 *
 * Pins a live bug: on a row weighed after cooking, "1 Serving" set the raw reference weight (grilled
 * salmon: 122 g, where the cooked serving is 111 g) and then no button lit up, because the lit state
 * was computed through the yield and the tap was not.
 */
class PortionLadderTest {

    private fun salmon(measuredState: String, cookingMethod: String = "grilled", quantity: Double = 140.0) =
        MealIngredient(
            id = "row",
            label = "saumon",
            ingredientId = "salmon",
            cookingMethod = cookingMethod,
            quantity = quantity,
            unit = "g",
            measuredState = measuredState,
            basePortionG = 122.0,
            portionFactor = 0.0,
            yieldFactors = mapOf("grilled" to 0.91, "boiled" to 0.86),
        )

    @Test
    fun `one serving of a food weighed after cooking is the cooked weight`() {
        val row = withPortion(salmon(measuredState = "cooked"), 1.0)

        assertEquals(111.0, row.quantity, 0.0)
        assertEquals(1.0, row.portionFactor, 0.0)
    }

    @Test
    fun `the cooked weight follows the row's own cooking method`() {
        assertEquals(105.0, withPortion(salmon("cooked", cookingMethod = "boiled"), 1.0).quantity, 0.0)
    }

    @Test
    fun `one serving of a food weighed before cooking is the reference weight`() {
        val row = withPortion(salmon(measuredState = "raw"), 1.0)

        assertEquals(122.0, row.quantity, 0.0)
        assertEquals(1.0, row.portionFactor, 0.0)
    }

    @Test
    fun `half and double scale the same way, rounded half up`() {
        assertEquals(56.0, withPortion(salmon("cooked"), 0.5).quantity, 0.0) // 55.51
        assertEquals(222.0, withPortion(salmon("cooked"), 2.0).quantity, 0.0) // 222.04
        assertEquals(61.0, withPortion(salmon("raw"), 0.5).quantity, 0.0)
        assertEquals(244.0, withPortion(salmon("raw"), 2.0).quantity, 0.0)
    }

    @Test
    fun `a raw food and a food with no known yield keep the reference weight`() {
        val raw = salmon(measuredState = "raw", cookingMethod = "raw")
        val noYield = salmon(measuredState = "cooked").copy(yieldFactors = emptyMap())

        assertEquals(122.0, withPortion(raw, 1.0).quantity, 0.0)
        assertEquals(122.0, withPortion(noYield, 1.0).quantity, 0.0)
    }

    @Test
    fun `the button that was tapped is the one that lights up`() {
        for (state in listOf("raw", "cooked")) {
            for (factor in FACTORS) {
                val row = withPortion(salmon(measuredState = state), factor)
                assertEquals("$state x$factor", listOf(factor), FACTORS.filter { isFactorActive(row, it) })
            }
        }
    }

    @Test
    fun `a weight near the cooked serving lights it up, the raw reference weight does not`() {
        assertTrue(isFactorActive(salmon("cooked", quantity = 113.0), 1.0))
        assertFalse(isFactorActive(salmon("cooked", quantity = 122.0), 1.0))
        assertTrue(isFactorActive(salmon("raw", quantity = 122.0), 1.0))
    }

    private companion object {
        val FACTORS = listOf(0.5, 1.0, 2.0)
    }
}
