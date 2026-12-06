// SPDX-License-Identifier: MPL-2.0
package org.pocketnutrition.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.pocketnutrition.core.ItemPortion
import org.pocketnutrition.core.LocalizedText
import org.pocketnutrition.core.MealIngredient
import org.pocketnutrition.core.ServingUnit
import org.pocketnutrition.core.applyMethodChange
import org.pocketnutrition.core.savedItemRow

/**
 * A saved meal item keeps its builder row's portion, so editing the meal reopens each row as it was entered
 * and a method change still converts the weight (website#133). The same cases, and the same record JSON, are
 * asserted on iOS (`ItemPortionTests`).
 */
class ItemPortionTest {

    private val fillet = ServingUnit("item", listOf(LocalizedText("fr", "filet"), LocalizedText("en", "fillet")), 0.0, 120.0)

    /** Two grilled fillets, weighed cooked: 2 x 120 g raw, 75 % yield when grilled. */
    private val row = MealIngredient(
        id = "row-1", label = "poulet", ingredientId = "chicken_breast", cookingMethod = "grilled", quantity = 180.0,
        unit = "g", measuredState = "cooked", basePortionG = 120.0, portionFactor = 2.0,
        servingUnits = listOf(fillet), selectedUnit = fillet, unitCount = 2.0, displayUnit = "g", canEatRaw = false,
        yieldFactors = mapOf("grilled" to 0.75, "boiled" to 0.9), imageUrl = null, servingMode = "item",
    )

    private val recordId = "5f0c1d3e-1111-4a4a-9b9b-000000000001"

    /** The vault record both apps write for that row, and read back. */
    private val recordJson = """
        {"v":2,"id":"5f0c1d3e-1111-4a4a-9b9b-000000000001","saved_at":1764590400,"updated_at":1764590400,
        "items":[{"id":"5f0c1d3e-2222-4a4a-9b9b-000000000002","ingredient_id":"chicken_breast","label":"poulet",
        "quantity_g":180,"cooking_method":"grilled","measured_state":"cooked","portion":{"unit":"g",
        "display_unit":"g","base_portion_g":120,"portion_factor":2,"unit_count":2,"selected_unit":"item",
        "serving_units":[{"unit":"item","labels":[{"lang":"fr","text":"filet"},{"lang":"en","text":"fillet"}],
        "volume_ml":0,"grams":120}],"serving_mode":"item","yield_factors":{"grilled":0.75,"boiled":0.9},
        "can_eat_raw":false}},{"id":"5f0c1d3e-3333-4a4a-9b9b-000000000003","ingredient_id":"rice",
        "label":"riz","quantity_g":150,"cooking_method":"boiled","measured_state":"cooked"}],
        "totals":{"energy_kcal":500,"protein_g":40,"carbohydrates_g":50,"fat_g":10},"slot":"lunch"}
    """.trimIndent()

    private fun decode(text: String, id: String): MealRecordPayload {
        val read = MealRecords.decode(text, id)
        check(read is RecordRead.Ok) { "not decoded: $read" }
        return read.payload
    }

    private fun reopen(item: MealRecordItem): MealIngredient = savedItemRow(
        id = "row-1", label = item.label, ingredientId = item.ingredientId ?: "", cookingMethod = item.cookingMethod,
        quantity = item.quantityG, measuredState = item.measuredState, portion = item.portion,
    )

    @Test
    fun `a saved row reopens exactly as it was entered`() {
        val item = MealRecordItem(
            id = "i", ingredientId = row.ingredientId, label = row.label, quantityG = row.quantity,
            cookingMethod = row.cookingMethod, measuredState = row.measuredState, portion = ItemPortion.of(row),
        )
        val payload = MealRecordPayload(id = "m", savedAt = 0.0, updatedAt = 0.0, items = listOf(item), totals = MealRecordTotals(0.0, 0.0, 0.0, 0.0))
        assertEquals(row, reopen(decode(MealRecords.encode(payload), "m").items[0]))
    }

    @Test
    fun `the record JSON both apps share reopens two fillets, and a method change converts the weight`() {
        val chicken = reopen(decode(recordJson, recordId).items[0])
        assertEquals(row, chicken)
        val boiled = applyMethodChange(chicken, "boiled")
        assertEquals(216.0, boiled.quantity, 0.0) // 2 x 120 g raw x 0.9
        assertEquals("cooked", boiled.measuredState)
    }

    @Test
    fun `an item saved before the portion existed reopens as one portion in grams, with nothing to convert`() {
        val rice = reopen(decode(recordJson, recordId).items[1])
        assertEquals(150.0, rice.quantity, 0.0)
        assertEquals(150.0, rice.basePortionG, 0.0)
        assertEquals(1.0, rice.portionFactor, 0.0)
        assertEquals("g", rice.unit)
        assertTrue(rice.servingUnits.isEmpty() && rice.yieldFactors.isEmpty())
        assertEquals(150.0, applyMethodChange(rice, "steamed").quantity, 0.0)
    }

    @Test
    fun `a portion may leave out its empty serving units and yield factors`() {
        val json = """{"unit":"ml","display_unit":"ml","base_portion_g":200,"portion_factor":1,"unit_count":1}"""
        val portion = kotlinx.serialization.json.Json.decodeFromString(ItemPortion.serializer(), json)
        assertTrue(portion.servingUnits.isEmpty() && portion.yieldFactors.isEmpty() && portion.selectedUnit == null)
        assertEquals("ml", portion.unit)
    }

    @Test
    fun `the portion is written in snake_case and left out when absent`() {
        val item = MealRecordItem(id = "i", ingredientId = "x", label = "x", quantityG = 1.0, cookingMethod = "raw", measuredState = "raw")
        val payload = MealRecordPayload(id = "m", savedAt = 0.0, updatedAt = 0.0, items = listOf(item), totals = MealRecordTotals(0.0, 0.0, 0.0, 0.0))
        assertFalse(MealRecords.encode(payload).contains("portion"))
        val text = MealRecords.encode(payload.copy(items = listOf(item.copy(portion = ItemPortion.of(row)))))
        assertTrue(text.contains("\"base_portion_g\":120") && text.contains("\"volume_ml\":0"))
        assertTrue(text.contains("\"selected_unit\":\"item\"") && !text.contains("industrial"))
    }

    @Test
    fun `the journal keeps the portion of a saved row and the edit path reopens it`() {
        val item = row.asMealItem()
        assertEquals(ItemPortion.of(row), item.portion)
        assertEquals(row, item.asMealIngredient("row-1"))
    }
}
