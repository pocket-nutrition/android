// SPDX-License-Identifier: MPL-2.0
package org.pocketnutrition

import java.time.LocalDate
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.pocketnutrition.core.IngredientSuggestion
import org.pocketnutrition.core.LocalizedText
import org.pocketnutrition.core.MealIngredient
import org.pocketnutrition.core.MealSlot
import org.pocketnutrition.core.ServingUnit
import org.pocketnutrition.core.applyMethodChange
import org.pocketnutrition.model.asMealItem
import org.pocketnutrition.model.asMealIngredient
import org.pocketnutrition.model.asMealRow
import org.pocketnutrition.model.asSlotItem
import org.pocketnutrition.model.quickAddRow
import org.pocketnutrition.model.summary

/**
 * Pins how a saved food gets back into an editor: its sheet (website#201) rebuilds the row from the item, which
 * keeps its row's portion (website#133). And the add screen's place, the day and slot of the "+", survives a
 * saved-state round trip (a language change recreates the activity).
 */
class EditMealScreenTest {

    @Test
    fun `a saved food's row keeps its yield factor and its serving unit`() {
        // The row rebuilt from a saved item still converts its weight when its cooking method changes
        // (60 g raw x 2.4 steamed), and still reads in the unit it was entered in.
        val rebuilt = RICE.asMealItem().asMealIngredient()
        assertEquals(144.0, applyMethodChange(rebuilt, "steamed").quantity, 0.001)

        val twoSlices = BREAD.copy(quantity = 60.0, portionFactor = 2.0)
        val rebuiltBread = twoSlices.asMealItem().asMealIngredient()
        assertEquals(twoSlices.summary("en").primary, rebuiltBread.summary("en").primary)
        assertTrue(rebuiltBread.summary("en").primary != "1 serving")
    }

    @Test
    fun `a food saved before items kept their portion reopens as one serving of its weight`() {
        val old = RICE.asMealItem().copy(portion = null)
        val rebuilt = old.asMealIngredient()
        assertEquals(60.0, applyMethodChange(rebuilt, "steamed").quantity, 0.001)
        assertEquals("rice", rebuilt.ingredientId)
        assertEquals("boiled", rebuilt.cookingMethod)
        assertEquals("raw", rebuilt.measuredState)
    }

    @Test
    fun `the add screen keeps its day and slot through a saved-state round trip`() {
        val screen: Screen = Screen.Building.on(LocalDate.of(2026, 11, 30), MealSlot.BREAKFAST)

        val restored = STATE_JSON.decodeFromString(Screen.serializer(), STATE_JSON.encodeToString(Screen.serializer(), screen))

        assertEquals(screen, restored)
        assertEquals(LocalDate.of(2026, 11, 30), (restored as Screen.Building).day)
    }

    @Test
    fun `a slot row keeps its id as the food's id, so the add screen's tick follows the food`() {
        val item = RICE.asSlotItem()
        assertEquals("row-rice", item.id)
        assertEquals(quickAddRow(120.0, id = "q").asSlotItem().energyKcal, 120.0)
    }

    private companion object {
        /** The same leniency as the activity's own saver. */
        val STATE_JSON = Json { ignoreUnknownKeys = true }

        val SLICE = ServingUnit(
            unit = "item",
            labels = listOf(LocalizedText("fr", "tranche"), LocalizedText("en", "slice")),
            volumeMl = 0.0,
            grams = 30.0,
        )

        /** Weighed raw and boiled by default: 60 g, with a yield factor per method. */
        val RICE: MealIngredient = IngredientSuggestion(
            ingredientId = "rice",
            label = "Riz blanc",
            servingG = 60.0,
            typicalState = "boiled",
            portionMeasuredState = "raw",
            yieldFactors = mapOf("boiled" to 2.5, "steamed" to 2.4),
        ).asMealRow("row-rice")

        /** Eaten as sold, counted in slices of 30 g. */
        val BREAD: MealIngredient = IngredientSuggestion(
            ingredientId = "bread",
            label = "Pain complet",
            servingG = 30.0,
            typicalState = "processed",
            servingMode = "item",
            servingUnits = listOf(SLICE),
        ).asMealRow("row-bread")
    }
}
