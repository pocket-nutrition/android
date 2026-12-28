// SPDX-License-Identifier: MPL-2.0
package org.pocketnutrition.core

import org.junit.Assert.assertEquals
import org.junit.Test
import org.pocketnutrition.core.strings.AppTexts

/** The report form's reference weight is the portion the person sees, not the raw base behind it. */
class FeedbackReferenceWeightTest {

    private val rice = IngredientSuggestion(
        ingredientId = "rice_white", label = "riz blanc", servingG = 225.0, displayUnit = "g", typicalState = "boiled",
        portionMeasuredState = "cooked", yieldFactors = mapOf("boiled" to 2.7), productType = "ingredient",
    )

    private fun referenceWeight(row: MealIngredient) =
        feedbackCurrentValue("reference_weight", row, detail = null, texts = AppTexts("en"))

    @Test
    fun `cooked rice shows its 225 g portion`() {
        assertEquals("225 g", referenceWeight(buildMealIngredient(AddItem(rice), "r")!!))
    }

    @Test
    fun `a food weighed raw shows its raw portion`() {
        val raw = rice.copy(servingG = 80.0, portionMeasuredState = "raw")
        assertEquals("80 g", referenceWeight(buildMealIngredient(AddItem(raw), "r")!!))
    }
}
