// SPDX-License-Identifier: MPL-2.0
package org.pocketnutrition.ui

import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.pocketnutrition.core.MealSlot
import org.pocketnutrition.model.JournalPatch
import org.pocketnutrition.model.Macros
import org.pocketnutrition.model.MealItem
import org.pocketnutrition.model.SavedMeal

/** The add screen's strip in meal mode: after "+", and for a food loaded from its tick (proposal E). */
class LastAddTest {

    private val live = LiveSlot(meals = { emptyList() }, day = LocalDate.of(2026, 11, 2), add = { _, _, _ -> null })

    @Test
    fun `a ticked food loads into the strip without Annuler`() {
        val lastAdd = LastAdd(live)
        lastAdd.loaded("rice")
        assertEquals(listOf("rice"), lastAdd.strip.foodIds)
        assertFalse(lastAdd.canUndo)
    }

    @Test
    fun `an add offers Annuler, and a ticked food loaded after it does not`() {
        val lastAdd = LastAdd(live)
        val item = MealItem(id = "pizza", ingredientId = "pizza", label = "Pizza", quantityG = 200.0, cookingMethod = "baked", measuredState = "cooked")
        lastAdd.added(JournalPatch(upserts = listOf(SavedMeal(savedAtEpochMs = 0, items = listOf(item), totals = Macros.Zero, slot = MealSlot.LUNCH))))
        assertTrue(lastAdd.canUndo)
        lastAdd.loaded("rice")
        assertFalse(lastAdd.canUndo)
        assertEquals(listOf("rice"), lastAdd.strip.foodIds)
    }
}
