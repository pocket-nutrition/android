// SPDX-License-Identifier: MPL-2.0
package org.pocketnutrition.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.pocketnutrition.core.NutrientSum
import org.pocketnutrition.api.NutritionalProfile
import org.pocketnutrition.core.IngredientSuggestion
import org.pocketnutrition.model.asMealRow
import org.pocketnutrition.model.quickAddRow

/** The builder's live total, against iOS's `scheduleRecompute`, `locallyRescaledResults` and `save()`. */
class MealTotalsTest {

    private val rice = IngredientSuggestion(
        ingredientId = "rice", label = "Riz", servingG = 100.0, typicalState = "boiled", portionMeasuredState = "cooked",
    ).asMealRow("row-rice")

    private fun profile(quantity: Double, kcal: Double, available: Boolean = true, sodiumMg: Double? = null) =
        NutritionalProfile("Riz", quantity, "g", "boiled", "cooked", kcal, 2.7, 0.3, 28.0, sodiumMg = sodiumMg, available = available)

    @Test
    fun `a pure quantity change is rescaled from the last answer, every value in proportion`() {
        val cache = mapOf(rice.id to baselineOf(rice, profile(100.0, 130.0, sodiumMg = 1.0)))

        val rescaled = rescaledResults(listOf(rice.copy(quantity = 250.0)), cache)

        val answer = rescaled!!.single()
        assertEquals(250.0, answer.quantity, 1e-9)
        assertEquals(325.0, answer.energyKcal!!, 1e-9)
        assertEquals(6.75, answer.proteinG!!, 1e-9)
        assertEquals(2.5, answer.sodiumMg!!, 1e-9)
        assertNull("unknown stays unknown", answer.fiberG)
    }

    @Test
    fun `a new row, or a changed method or state, needs the server`() {
        val cache = mapOf(rice.id to baselineOf(rice, profile(100.0, 130.0)))

        assertNull(rescaledResults(listOf(rice, rice.copy(id = "row-2")), cache))
        assertNull(rescaledResults(listOf(rice.copy(cookingMethod = "steamed")), cache))
        assertNull(rescaledResults(listOf(rice.copy(measuredState = "raw")), cache))
        assertNull(rescaledResults(listOf(rice), emptyMap()))
    }

    @Test
    fun `a quick-add row never needs the server`() {
        val quick = quickAddRow(120.0, id = "q")

        val rescaled = rescaledResults(listOf(quick), emptyMap())!!

        assertEquals(120.0, rescaled.single().energyKcal!!, 1e-9)
        assertTrue(rescaled.single().isQuickAdd)
    }

    @Test
    fun `the total is unknown only when an answer came and none of it counts`() {
        assertFalse(hasNoCountableResult(null))
        assertFalse(hasNoCountableResult(emptyList()))
        assertFalse(hasNoCountableResult(listOf(profile(100.0, 130.0), profile(10.0, 0.0, available = false))))
        assertTrue(hasNoCountableResult(listOf(profile(10.0, 0.0, available = false))))
    }

    @Test
    fun `an unknown macro stays unknown when the weight changes`() {
        val beer = profile(100.0, 76.0).copy(proteinG = null, fatG = null, carbohydratesG = null)
        val answer = rescaledResults(listOf(rice.copy(quantity = 330.0)), mapOf(rice.id to baselineOf(rice, beer)))!!.single()
        assertEquals(250.8, answer.energyKcal!!, 1e-9)
        assertNull(answer.proteinG)
    }

    @Test
    fun `the macro line marks a minimum and a figure nobody knows`() {
        val exact = NutrientSum(58.33, minimum = false)
        val least = NutrientSum(84.0, minimum = true)
        val unknown = NutrientSum(null, minimum = false)
        // The letters follow the machine's language, French or English.
        val (carbs, fat) = if (Strings.active.language == "fr") "G" to "L" else "C" to "F"
        assertEquals("P\u00A058\u00A0g · $carbs\u00A0≥\u00A084\u00A0g · $fat\u00A0—", macroSummaryText(exact, least, unknown, "fr"))
    }
}
