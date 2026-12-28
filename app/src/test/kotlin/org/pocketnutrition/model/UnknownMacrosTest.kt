// SPDX-License-Identifier: MPL-2.0
package org.pocketnutrition.model

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.jsonObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.pocketnutrition.core.MealSlot
import org.pocketnutrition.core.NutrientSum
import org.pocketnutrition.core.kcalFigure
import org.pocketnutrition.core.kcalFigureTexts

/**
 * A food may not know its energy, protein, fat or carbohydrate: null in the API's answer, null in the saved record,
 * and a sum with it is a minimum. As iOS `UnknownMacrosTests`.
 */
class UnknownMacrosTest {

    private fun item(id: String, macros: Macros?, available: Boolean = true) = MealItem(
        id = id, ingredientId = "ing-$id", label = id, quantityG = 100.0, cookingMethod = "raw", measuredState = "raw",
        available = available, macros = macros,
    )

    private val quick = MealItem(
        id = "q", ingredientId = null, label = "350 kcal", quantityG = 0.0, cookingMethod = "", measuredState = "", energyKcal = 350.0,
    )

    /** Tripel Karmeliet: Open Food Facts publishes its energy only. */
    private val beer = Macros(energyKcal = 570.0)
    private val rice = Macros(236.0, 5.0, 52.0, 0.0)

    private fun meal(item: MealItem, totals: Macros, nutrients: Map<String, Double>? = null, pending: Boolean? = null) = SavedMeal(
        id = ID, savedAtEpochMs = 1_000L, updatedAtEpochMs = 1_000L, items = listOf(item), totals = totals,
        slot = MealSlot.LUNCH, nutrients = nutrients, pending = pending,
    )

    private fun answered(id: String, macros: Macros, nutrients: Map<String, Double>): SavedMeal = checkNotNull(
        answering(meal(item(id, null), Macros.Unknown, pending = true), listOf(FoodAnswer(true, macros, nutrients)), 2_000L),
    )

    @Test
    fun `the server's nulls are saved as null, written as null and read back`() {
        val meal = answered(ITEM_ID, beer, mapOf("energyKcal" to 570.0, "alcoholG" to 49.7))
        assertEquals(beer, meal.items.single().macros)
        assertEquals(beer, meal.totals)

        val written = MealRecords.encode(meal.toRecord())
        val totals = Json.parseToJsonElement(written).jsonObject.getValue("totals").jsonObject
        assertEquals("written as null, not left out and not 0", JsonNull, totals["protein_g"])
        val read = MealRecords.decode(written, meal.id) as RecordRead.Ok
        assertEquals(meal, read.payload.toSavedMeal())
    }

    @Test
    fun `a record with a missing key reads like null`() {
        val json = """{"v":2,"id":"$ID","saved_at":1,"updated_at":1,"items":[],"totals":{"energy_kcal":12}}"""
        val read = MealRecords.decode(json, ID) as RecordRead.Ok
        assertEquals(MealRecordTotals(12.0, null, null, null), read.payload.totals)
    }

    @Test
    fun `a record whose totals are not numbers is refused`() {
        val json = """{"v":2,"id":"$ID","saved_at":1,"updated_at":1,"items":[],"totals":{"energy_kcal":"12"}}"""
        assertFalse(MealRecords.decode(json, ID) is RecordRead.Ok)
    }

    @Test
    fun `a sum with a food that lacks the value is a minimum, for energy, macros and any other nutrient`() {
        val meals = listOf(
            answered("beer", beer, mapOf("energyKcal" to 570.0, "alcoholG" to 49.7)),
            answered("rice", rice, mapOf("energyKcal" to 236.0, "proteinG" to 5.0, "carbohydratesG" to 52.0, "fatG" to 0.0, "ironMg" to 0.4)),
        )
        assertEquals(NutrientSum(806.0, minimum = false), nutrientSumOver(meals, "energyKcal"))
        assertEquals(NutrientSum(5.0, minimum = true), nutrientSumOver(meals, "proteinG"))
        assertEquals(NutrientSum(0.0, minimum = true), nutrientSumOver(meals, "fatG"))
        assertEquals(NutrientSum(0.4, minimum = true), nutrientSumOver(meals, "ironMg"))
        assertEquals(NutrientSum(null, minimum = false), nutrientSumOver(meals, "zincMg"))
        assertEquals(NutrientSum(0.0, minimum = false), nutrientSumOver(emptyList(), "proteinG"))
    }

    @Test
    fun `a quick add knows its energy only, also one saved with zeros by an older version`() {
        val old = meal(quick, Macros(350.0, 0.0, 0.0, 0.0))
        assertEquals(Macros(energyKcal = 350.0), recordTotals(old))
        assertNull(nutrientSumOver(listOf(old), "proteinG").total)
    }

    @Test
    fun `an unavailable food knows nothing and makes the sum a minimum`() {
        val off = meal(item("x", null, available = false), Macros.Zero, emptyMap())
        val known = meal(item("rice", rice), rice, mapOf("energyKcal" to 236.0))
        assertEquals(Macros.Unknown, recordTotals(off))
        assertEquals(NutrientSum(236.0, minimum = true), nutrientSumOver(listOf(off, known), "energyKcal"))
        assertEquals(NutrientSum(null, minimum = false), nutrientSumOver(listOf(off), "energyKcal"))
    }

    @Test
    fun `a food waiting for its figures stays out of the sums, old zeros included`() {
        val known = meal(item("rice", rice), rice, mapOf("energyKcal" to 236.0))
        for (totals in listOf(Macros.Unknown, Macros.Zero)) {
            val waiting = meal(item("w", null), totals, pending = true)
            assertTrue(waiting.isAwaitingFigures)
            assertEquals(NutrientSum(236.0, minimum = false), nutrientSumOver(listOf(known, waiting), "energyKcal"))
            assertEquals(NutrientSum(null, minimum = false), nutrientSumOver(listOf(waiting), "energyKcal"))
            assertEquals(NutrientSum(236.0, minimum = false), energySumOver(listOf(known, waiting)))
            assertNull(energySumOver(listOf(waiting)).total)
            assertEquals(1, journalNutrients(listOf(known, waiting)).size)
        }
    }

    @Test
    fun `a food is noted incomplete only when energy, protein, fat or carbohydrate is missing`() {
        assertTrue(item("beer", beer).hasIncompleteFigures)
        assertFalse(item("rice", rice).hasIncompleteFigures)
        assertFalse(quick.hasIncompleteFigures)
        assertFalse(item("x", null, available = false).hasIncompleteFigures)
        assertFalse("a meal saved before per-food figures says nothing", item("old", null).hasIncompleteFigures)
    }

    @Test
    fun `taking a food out of a meal keeps the unknowns unknown`() {
        val both = meal(item("beer", beer), beer + rice).copy(items = listOf(item("beer", beer), item("rice", rice)))
        assertEquals(Macros(806.0, 5.0, 52.0, 0.0), both.totals)
        assertEquals(beer, checkNotNull(removingFood("rice", both, 2_000L)).upserts.single().totals)
    }

    @Test
    fun `energy sums from the records' own totals`() {
        val known = meal(item("rice", rice), rice)
        val noEnergy = Macros(null, 1.0, 1.0, 1.0).let { meal(item("x", it), it) }
        assertEquals(NutrientSum(236.0, minimum = true), energySumOver(listOf(known, noEnergy)))
        assertNull(energySumOver(listOf(noEnergy)).total)
        assertEquals(NutrientSum(0.0, minimum = false), energySumOver(emptyList()))
    }

    @Test
    fun `the key figure marks what was eaten and what is past the target, never what is left`() {
        fun texts(eaten: NutrientSum, target: Double?) = kcalFigureTexts(kcalFigure(eaten.total ?: 0.0, target), eaten, "fr")
        val least = NutrientSum(615.0, minimum = true)
        assertEquals("885" to "≥\u00A0615", texts(least, 1500.0).let { it.kcal to it.consumed })
        assertEquals("≥\u00A0100", texts(least, 515.0).kcal)
        assertEquals("≥\u00A0615", texts(least, null).kcal)
        assertEquals("—" to "—", texts(NutrientSum(null, minimum = false), 1500.0).let { it.kcal to it.consumed })
    }

    private companion object {
        const val ID = "0f8fad5b-d9cb-469f-a165-70867728950e"
        const val ITEM_ID = "7c9e6679-7425-40de-944b-e07fc1f90ae7"
    }
}
