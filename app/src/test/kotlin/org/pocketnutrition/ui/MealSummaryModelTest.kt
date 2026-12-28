// SPDX-License-Identifier: MPL-2.0
package org.pocketnutrition.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test
import org.pocketnutrition.core.DayTarget
import org.pocketnutrition.core.MealIngredient
import org.pocketnutrition.core.MealSlot
import org.pocketnutrition.core.TargetUnit
import org.pocketnutrition.model.Macros
import org.pocketnutrition.model.MealItem
import org.pocketnutrition.model.SavedMeal

/**
 * The summary at the top of a meal's page (proposal E): the meal within its day, a selected food alone, and the
 * figures a selected food shows (its record's, then live while its weight changes). No percentage anywhere.
 */
class MealSummaryModelTest {

    private fun item(id: String, kcal: Double = 236.0, protein: Double = 5.0) = MealItem(
        id = id,
        ingredientId = "rice",
        label = "Riz basmati",
        quantityG = 150.0,
        cookingMethod = "boiled",
        measuredState = "cooked",
        macros = Macros(kcal, protein, 52.0, 1.0),
    )

    private fun meal(slot: MealSlot, kcal: Double, protein: Double, vararg items: MealItem = arrayOf(item("x", kcal, protein))) = SavedMeal(
        savedAtEpochMs = 0,
        items = items.toList(),
        totals = Macros(kcal, protein, 0.0, 0.0),
        slot = slot,
        nutrients = mapOf("energyKcal" to kcal, "proteinG" to protein),
    )

    private fun target(key: String, unit: TargetUnit, min: Double?, max: Double? = null) =
        DayTarget(key, unit, min, max, upperLimit = null, sources = emptyList(), overridden = false)

    private val targets = listOf(target("energyKcal", TargetUnit.KCAL, 2100.0), target("proteinG", TargetUnit.G, 75.0))
    private val lunch = meal(MealSlot.LUNCH, kcal = 583.0, protein = 37.0)
    private val day = listOf(meal(MealSlot.BREAKFAST, kcal = 381.0, protein = 14.0), lunch)

    @Test
    fun `at rest the meal sits in its day - meal value, then the day against its target`() {
        val model = MealSummaryModel(day, listOf(lunch), targets, listOf("proteinG"), "fr", nameOf = { it })
        assertEquals("583", model.kcal)
        val line = model.lines.single()
        assertEquals("37\u00A0g · 51 / 75\u00A0g", line.text)
        val bar = requireNotNull(line.bar)
        assertEquals(51.0 / 75, bar.partEnd, 1e-12)
        assertEquals(14.0 / 75, bar.partStart, 1e-12)
        val ring = requireNotNull(model.ring)
        assertEquals((381.0 + 583.0) / 2100, ring.bar.rest, 1e-12)
        assertEquals(381.0 / 2100, ring.bar.partStart, 1e-12)
    }

    @Test
    fun `targets off - no ring, no bar, the meal's own values`() {
        val model = MealSummaryModel(day, listOf(lunch), null, listOf("proteinG"), "fr", nameOf = { it })
        assertNull(model.ring)
        assertEquals("37\u00A0g", model.lines.single().text)
        assertNull(model.lines.single().bar)
    }

    @Test
    fun `an empty meal reads zero against the day as it stands`() {
        val model = MealSummaryModel(listOf(day.first()), emptyList(), targets, listOf("proteinG"), "fr", nameOf = { it })
        assertEquals("0", model.kcal)
        assertEquals("0\u00A0g · 14 / 75\u00A0g", model.lines.single().text)
    }

    @Test
    fun `a selected food alone - its value against the day's target, its part only`() {
        val food = FocusedFood("Riz basmati", mapOf("energyKcal" to 236.0, "proteinG" to 5.0))
        val model = MealSummaryModel(day, listOf(lunch), targets, listOf("proteinG"), "fr", food = food, nameOf = { it })
        assertEquals("5 / 75\u00A0g", model.lines.single().text)
        val bar = requireNotNull(model.lines.single().bar)
        assertEquals(0.0, bar.rest, 0.0)
        assertEquals(5.0 / 75, bar.partEnd, 1e-12)
        val ring = requireNotNull(model.ring)
        assertEquals("236", ring.figure)
        assertEquals(236.0 / 2100, ring.bar.partEnd, 1e-12)
    }

    @Test
    fun `a food's figures - its record's when alone in it, else its four macros`() {
        val alone = meal(MealSlot.LUNCH, kcal = 236.0, protein = 5.0, item("a"))
        assertEquals(alone.nutrients, foodSummaryNutrients(alone, alone.items.single()))
        val shared = meal(MealSlot.LUNCH, kcal = 400.0, protein = 9.0, item("a"), item("b", kcal = 164.0, protein = 4.0))
        val second = foodSummaryNutrients(shared, shared.items[1])!!
        assertEquals(164.0, second.getValue("energyKcal"), 0.0)
        assertEquals(setOf("energyKcal", "proteinG", "carbohydratesG", "fatG"), second.keys)
    }

    @Test
    fun `a food waiting for its figures has none yet`() {
        val waiting = SavedMeal(savedAtEpochMs = 0, items = listOf(item("a").copy(macros = null)), totals = Macros.Zero, slot = MealSlot.LUNCH, pending = true)
        assertNull(foodSummaryNutrients(waiting, waiting.items.single()))
    }

    @Test
    fun `live figures follow the weight for the same cooking, and wait otherwise`() {
        val known = KnownFigures(mapOf("energyKcal" to 236.0), quantity = 150.0, cookingMethod = "boiled", measuredState = "cooked")
        val row = MealIngredient(
            id = "a", label = "Riz", ingredientId = "rice", cookingMethod = "boiled", quantity = 200.0, unit = "g",
            measuredState = "cooked", basePortionG = 150.0, portionFactor = 0.0,
        )
        assertEquals(236.0 * 200 / 150, liveFocusNutrients(known, row)!!.getValue("energyKcal"), 1e-9)
        assertNull(liveFocusNutrients(known, row.copy(cookingMethod = "steamed")))
        assertNull(liveFocusNutrients(known, row.copy(measuredState = "raw")))
        assertNotNull(liveFocusNutrients(known, null))
        assertNull(liveFocusNutrients(null, row))
    }

    @Test
    fun `a food that lacks a value makes the meal and the day a minimum, and its own line a dash`() {
        val beer = item("beer").copy(macros = Macros(energyKcal = 251.0))
        val slot = listOf(lunch, meal(MealSlot.LUNCH, 251.0, 0.0, beer).copy(totals = Macros(energyKcal = 251.0), nutrients = mapOf("energyKcal" to 251.0)))
        val model = MealSummaryModel(listOf(day.first()) + slot, slot, targets, listOf("proteinG"), "fr", nameOf = { it })
        assertEquals("834", model.kcal)
        assertEquals("≥\u00A037\u00A0g · ≥\u00A051 / 75\u00A0g", model.lines.single().text)

        val alone = MealSummaryModel(slot, slot, null, listOf("proteinG"), "fr", food = FocusedFood("Bière", foodSummaryNutrients(slot[1], beer)), nameOf = { it })
        assertEquals("—", alone.lines.single().text)
        assertEquals("251\u00A0kcal", alone.kcal)
    }

    @Test
    fun `a food answered without its energy reads a dash, not as still computing`() {
        val model = MealSummaryModel(day, listOf(lunch), null, listOf("proteinG"), "fr", food = FocusedFood("X", mapOf("proteinG" to 3.0)), nameOf = { it })
        assertEquals("—", model.kcal)
        assertNull(MealSummaryModel(day, listOf(lunch), null, listOf("proteinG"), "fr", food = FocusedFood("X", null), nameOf = { it }).kcal)
    }
}
