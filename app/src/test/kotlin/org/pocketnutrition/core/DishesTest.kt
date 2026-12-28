// SPDX-License-Identifier: MPL-2.0
package org.pocketnutrition.core

import java.time.LocalDateTime
import java.time.ZoneId
import java.util.UUID
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.double
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Mes plats (meal-logging step 6): a dish's file, the unit of each food, the cached kcal per portion, the list
 * order, dish mode and adding a dish to a meal. iOS `DishesTests` runs the same cases.
 */
class DishesTest {

    private val paris: ZoneId = ZoneId.of("Europe/Paris")

    private fun at(hour: Int, minute: Int = 0, day: Int = 3): Long =
        LocalDateTime.of(2026, 12, day, hour, minute).atZone(paris).toInstant().toEpochMilli()

    private val milk = DishItem(
        ingredientId = "lait_demi_ecreme", label = "Lait demi-écrémé", quantity = 200.0, unit = "ml",
        cookingMethod = "raw", measuredState = "raw",
    )
    private val oats = DishItem(
        ingredientId = "flocons_avoine", label = "Flocons d’avoine", quantity = 60.0, unit = "g",
        cookingMethod = "raw", measuredState = "raw",
    )

    private val json = Json { ignoreUnknownKeys = true }

    private fun itemsOf(written: String): JsonArray = json.parseToJsonElement(written).jsonObject.getValue("items").jsonArray

    private fun JsonArray.units(): List<String?> = map { (it as JsonObject)["unit"]?.jsonPrimitive?.content }

    // ── Unit ────────────────────────────────────────────────────────────────

    @Test
    fun `a millilitre food keeps its unit through the file and back into a row, with no portion`() {
        val dish = Dish.new("Porridge", 1, listOf(milk, oats), at(8))
        val written = json.encodeToString(Dish.serializer(), dish)
        val items = itemsOf(written)
        assertEquals(listOf("ml", "g"), items.units())
        assertEquals(200.0, items[0].jsonObject.getValue("quantityG").jsonPrimitive.double, 0.0)

        val read = json.decodeFromString(Dish.serializer(), written)
        assertEquals(dish, read)
        val row = read.items[0].row("r1")
        assertEquals("ml", row.unit)
        assertEquals("ml", row.displayUnit)
        assertEquals(200.0, row.quantity, 0.0)
        assertEquals("lait_demi_ecreme", row.ingredientId)
    }

    @Test
    fun `dishes of a version 2 file read their unit from the portion, else grams`() {
        val v2 = """
            {"id":"6f1c9a52-3d5b-4e10-9a7e-2b8d4c1e0f11","name":"Bol du matin","servings":2,
             "createdAtEpochMs":1793604600000,"updatedAtEpochMs":1793604600000,
             "items":[
              {"id":"0e5b7c21-1111-4a3b-8c9d-000000000001","ingredientId":"lait_demi_ecreme","label":"Lait",
               "quantityG":250,"cookingMethod":"raw","measuredState":"raw",
               "portion":{"unit":"ml","display_unit":"ml","base_portion_g":250,"portion_factor":1,"unit_count":1}},
              {"id":"0e5b7c21-1111-4a3b-8c9d-000000000002","ingredientId":"flocons_avoine","label":"Avoine",
               "quantityG":60,"cookingMethod":"raw","measuredState":"raw","macros":{"energyKcal":1,"proteinG":1,"carbohydratesG":1,"fatG":1}},
              {"id":"0e5b7c21-1111-4a3b-8c9d-000000000003","label":"Miel","quantityG":10,"cookingMethod":"raw",
               "measuredState":"raw","portion":{"unit":"G","display_unit":"g","base_portion_g":10,"portion_factor":1,"unit_count":1}}
             ]}
        """.trimIndent()
        val dish = json.decodeFromString(Dish.serializer(), v2)
        assertEquals(listOf("ml", "g", "g"), dish.items.map { it.unit })
        assertEquals(listOf(250.0, 60.0, 10.0), dish.items.map { it.quantity })
        assertNull(dish.items[2].ingredientId)
        assertEquals(0, dish.useCount)
        assertNull(dish.lastUsedAtEpochMs)
        assertNull(dish.kcalPerPortion)
        assertEquals("g", dishItemUnit(null, null))
        assertEquals("ml", dishItemUnit("ML", "g"))

        // Written again, every food carries its unit, so the next read needs no portion.
        val items = itemsOf(json.encodeToString(Dish.serializer(), dish))
        assertEquals(listOf("ml", "g", "g"), items.units())
        assertNull(items[1].jsonObject["macros"])
    }

    // ── Cached kcal per portion ─────────────────────────────────────────────

    @Test
    fun `the kcal per portion come from the API's answer, and follow the dish when it changes`() {
        val now = at(8)
        val dish = Dish.new("Porridge", 2, listOf(milk, oats), now, kcalTotal = exactly(520.0))
        assertEquals(260.0, dish.kcalPerPortion)

        // Two portions become four: a quarter of the same total, no request needed.
        val four = dish.withServings(4, now)
        assertEquals(130.0, four.kcalPerPortion)
        assertEquals(1, four.withServings(0, now).servings)

        // Same foods: the cache stays. Other foods: unknown ("—") until the API answers again.
        assertEquals(260.0, dish.withItems(listOf(milk, oats), now).kcalPerPortion)
        val lessMilk = milk.copy(quantity = 150.0)
        val edited = dish.withItems(listOf(lessMilk, oats), now)
        assertNull(edited.kcalPerPortion)
        assertEquals(225.0, dish.withItems(listOf(lessMilk, oats), now, kcalTotal = exactly(450.0)).kcalPerPortion)

        // An answer for the foods as they were is dropped; one for the foods as they are is kept.
        assertNull(edited.withKcal(exactly(520.0), dish.items, 2).kcalPerPortion)
        assertEquals(225.0, edited.withKcal(exactly(450.0), edited.items, 2).kcalPerPortion)
        assertNull(edited.withKcal(exactly(450.0), edited.items, 3).kcalPerPortion)
    }

    @Test
    fun `a minimum follows the dish through its portions, and goes with its figure`() {
        val now = at(8)
        val dish = Dish.new("Porridge", 2, listOf(milk, oats), now, kcalTotal = NutrientSum(520.0, minimum = true))
        assertEquals(NutrientSum(130.0, minimum = true), dish.withServings(4, now).portionKcal)
        assertEquals(NutrientSum(null, minimum = false), dish.withItems(listOf(milk), now).portionKcal)
    }

    @Test
    fun `a dish's total counts the foods the API could compute, and is unknown when it could compute none`() {
        assertEquals(NutrientSum(219.0, minimum = true), dishKcalTotal(listOf(121.0, null, 98.0)))
        assertEquals(exactly(219.0), dishKcalTotal(listOf(121.0, 98.0)))
        assertNull(dishKcalTotal(listOf(null, null)))
        assertNull(dishKcalTotal(emptyList()))
    }

    // ── Order ───────────────────────────────────────────────────────────────

    @Test
    fun `starred dishes come first, then the most used, then the most recent, then by name`() {
        fun dish(name: String, uses: Int, lastUsed: Int?) = Dish(
            name = name, servings = 1, items = listOf(oats), createdAtEpochMs = at(7, day = 1),
            updatedAtEpochMs = at(7, day = 1), lastUsedAtEpochMs = lastUsed?.let { at(12, day = it) }, useCount = uses,
        )
        val soupe = dish("Soupe du soir", 9, 2)
        val salade = dish("Salade niçoise", 2, 3)
        val porridge = dish("Porridge du matin", 5, 1)
        val poulet = dish("Poulet, riz, brocoli", 2, 2)
        val chili = dish("Chili sin carne", 0, null)
        val blanquette = dish("Blanquette", 0, null)
        val starred = setOf(salade.id, porridge.id)
        val ordered = dishesInListOrder(listOf(soupe, chili, salade, poulet, porridge, blanquette)) { it.id in starred }
        assertEquals(
            listOf("Porridge du matin", "Salade niçoise", "Soupe du soir", "Poulet, riz, brocoli", "Blanquette", "Chili sin carne"),
            ordered.map { it.name },
        )
    }

    // ── Dish mode ───────────────────────────────────────────────────────────

    @Test
    fun `dish mode saves a dish - a new one asks for its name, an existing one takes the new foods`() {
        assertFalse(AddScreenMode.Meal.isDish)
        assertTrue(AddScreenMode.Meal.showsCaptureTiles)
        assertTrue(AddScreenMode.Dish(null).isDish)
        assertTrue(AddScreenMode.Dish(null).asksForName)
        assertFalse(AddScreenMode.Dish(null).showsCaptureTiles)
        val id = UUID.randomUUID().toString()
        assertTrue(AddScreenMode.Dish(id).isDish)
        assertFalse(AddScreenMode.Dish(id).asksForName)

        val rows = listOf(milk.row("a"), oats.row("b"))
        val items = rows.map(DishItem::of)
        val dish = Dish.new("  Porridge du matin ", 0, items, at(8), kcalTotal = exactly(382.0))
        assertEquals("Porridge du matin", dish.name)
        assertEquals(1, dish.servings)
        assertEquals(382.0, dish.kcalPerPortion)
        assertEquals(listOf("ml", "g"), dish.items.map { it.unit })
        assertEquals(0, dish.useCount)
        assertNull(Dish.new("Sans réponse", 2, items, at(8)).kcalPerPortion)

        assertNull(dish.renamed("   ", at(9)))
        assertEquals("Bol", dish.renamed(" Bol ", at(9))?.name)
        val copy = dish.duplicated("Porridge du matin (copie)", at(9))
        assertNotEquals(dish.id, copy.id)
        assertTrue(copy.items.map { it.id }.intersect(dish.items.map { it.id }.toSet()).isEmpty())
        assertEquals(dish.items.map { it.quantity }, copy.items.map { it.quantity })
        assertEquals(0, copy.useCount)
    }

    // ── Add to a meal ───────────────────────────────────────────────────────

    @Test
    fun `adding a dish to a meal adds one portion, now in the current slot, else at the slot's usual time`() {
        val now = at(19, 30)
        assertEquals(now, dishMealDate(MealSlot.DINNER, now, paris))
        assertEquals(at(8), dishMealDate(MealSlot.BREAKFAST, now, paris))
        assertEquals(at(16), dishMealDate(MealSlot.SNACK, now, paris))

        val gratin = Dish.new("Gratin", 4, listOf(milk, oats), now)
        val portion = gratin.portion()
        assertEquals(listOf(50.0, 15.0), portion.map { it.quantity })
        assertEquals(listOf("ml", "g"), portion.map { it.unit })
        assertEquals(listOf(100.0, 30.0), gratin.portion(2.0).map { it.quantity })

        val used = gratin.markedUsed(now)
        assertEquals(1, used.useCount)
        assertEquals(now, used.lastUsedAtEpochMs)

        // The row a portion adds restarts its ladder from the portion's weight.
        val row = portion[0].row("m").resized(to = portion[0].quantity)
        assertEquals(50.0, row.quantity, 0.0)
        assertEquals(50.0, row.basePortionG, 0.0)
        assertEquals(1.0, row.portionFactor, 0.0)
        assertEquals("ml", row.unit)
    }

    @Test
    fun `a cooked food of a dish keeps its quantity on a portion button and on a method change`() {
        val rice = DishItem(
            ingredientId = "rice_white", label = "riz blanc", quantity = 225.0, unit = "g",
            cookingMethod = "boiled", measuredState = "cooked",
            portion = ItemPortion(
                unit = "g", displayUnit = "g", basePortionG = 225.0 / 2.7, portionFactor = 1.0, unitCount = 1.0,
                yieldFactors = mapOf("boiled" to 2.7, "steamed" to 2.7, "fried" to 2.5713),
            ),
        )
        val row = rice.row("r").resized(to = 225.0)
        assertEquals(225.0, row.quantity, 0.0)
        assertEquals("cooked", row.measuredState)
        assertEquals(225.0, withPortion(row, 1.0).quantity, 0.0) // was 608
        assertEquals(214.0, applyMethodChange(row, "fried").quantity, 0.0) // was 579
        assertEquals(83.0, applyMethodChange(row, "raw").quantity, 0.0)

        // Half the dish, then the same two changes.
        val half = row.resized(to = 112.5)
        assertEquals(113.0, withPortion(half, 1.0).quantity, 0.0)
        assertEquals(107.0, applyMethodChange(half, "fried").quantity, 0.0)

        // Weighed raw, or with no yield, the weight is its own base.
        assertEquals(80.0, row.copy(measuredState = "raw").resized(to = 80.0).basePortionG, 0.0)
        assertEquals(80.0, row.copy(yieldFactors = emptyMap()).resized(to = 80.0).basePortionG, 0.0)
    }

    private fun exactly(kcal: Double) = NutrientSum(kcal, minimum = false)
}
