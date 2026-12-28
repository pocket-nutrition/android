// SPDX-License-Identifier: MPL-2.0
package org.pocketnutrition.recognition

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.pocketnutrition.api.IngredientDetail
import org.pocketnutrition.core.IngredientSuggestion
import org.pocketnutrition.core.LocalizedText
import org.pocketnutrition.core.ServingUnit
import org.pocketnutrition.core.switchMeasuredState
import org.pocketnutrition.core.withPortion

/** Mirrors iOS `SpokenFoodTests`, on foods as the API sends them (2026-12-26). */
class SpokenFoodTest {

    private val rice = IngredientSuggestion(
        ingredientId = "rice_white", label = "riz blanc", servingG = 225.0, displayUnit = "g", typicalState = "boiled",
        portionMeasuredState = "cooked", yieldFactors = mapOf("steamed" to 2.7, "boiled" to 2.7, "fried" to 2.5713),
        productType = "ingredient", servingMode = "weight",
    )
    private val tofu = IngredientSuggestion(
        ingredientId = "tofu", label = "tofu", servingG = 85.0, displayUnit = "g", typicalState = "processed",
        portionMeasuredState = "raw", yieldFactors = mapOf("fried" to 0.73), productType = "ingredient",
    )
    private val apple = IngredientSuggestion(
        ingredientId = "apple", label = "pomme", servingG = 167.0, typicalState = "raw", portionMeasuredState = "raw",
        productType = "ingredient", servingMode = "item", servingUnits = listOf(ServingUnit("item", emptyList(), 0.0, 167.0)),
    )
    private val milk = IngredientSuggestion(
        ingredientId = "milk", label = "lait", servingG = 246.0, displayUnit = "ml", typicalState = "raw",
        portionMeasuredState = "raw", productType = "ingredient", servingMode = "volume",
        servingUnits = listOf(ServingUnit("glass", emptyList(), 200.0, 206.0)),
    )
    private val ratatouille = IngredientSuggestion(
        ingredientId = "off:0011900510025", label = "Ratatouille", servingG = 140.0, typicalState = "raw",
        portionMeasuredState = "cooked", productType = "off_product",
    )

    private fun item(quantity: Double? = null, unit: String? = null, cooking: String? = null, candidates: List<Candidate> = emptyList()) =
        RecognizedItem("x", quantity, unit, cooking, candidates)

    private fun row(food: IngredientSuggestion, item: RecognizedItem) = spokenRow(item, food, "r")!!

    @Test
    fun `rice with no quantity is its usual 225 g of cooked rice, the yield applied once`() {
        val rice = row(rice, item())
        assertTrue(rice.isUsualPortion)
        assertEquals(225.0, rice.row.quantity, 0.0)
        assertEquals("cooked", rice.row.measuredState)
        assertEquals("boiled", rice.row.cookingMethod)
        assertEquals(225.0, withPortion(rice.row, 1.0).quantity, 0.0)
    }

    @Test
    fun `rice said raw or fried is its usual portion, weighed that way`() {
        val raw = row(rice, item(cooking = "raw")).row
        assertEquals(83.0, raw.quantity, 0.0)
        assertEquals("raw", raw.measuredState)
        val fried = row(rice, item(cooking = "fried")).row
        assertEquals(225.0, fried.quantity, 0.0)
        assertEquals("cooked", fried.measuredState)
    }

    @Test
    fun `fried tofu with no quantity is its usual 85 g, weighed raw`() {
        val tofu = row(tofu, item(cooking = "fried"))
        assertTrue(tofu.isUsualPortion)
        assertEquals(85.0, tofu.row.quantity, 0.0)
        assertEquals("raw", tofu.row.measuredState)
        assertEquals("fried", tofu.row.cookingMethod)
    }

    @Test
    fun `two apples are two apples`() {
        val apples = row(apple, item(quantity = 2.0, unit = "piece"))
        assertFalse(apples.isUsualPortion)
        assertEquals(334.0, apples.row.quantity, 0.0)
        assertEquals(2.0, apples.row.portionFactor, 0.0)
    }

    @Test
    fun `200 g of rice are 200 g of cooked rice`() {
        val rice = row(rice, item(quantity = 200.0, unit = "g"))
        assertFalse(rice.isUsualPortion)
        assertEquals(200.0, rice.row.quantity, 0.0)
        assertEquals("cooked", rice.row.measuredState)
        assertEquals(74.0, switchMeasuredState(rice.row, "raw").quantity, 0.0)
    }

    @Test
    fun `grams of a food whose portion is weighed raw are raw grams`() {
        val tofu = row(tofu, item(quantity = 120.0, unit = "g", cooking = "fried")).row
        assertEquals(120.0, tofu.quantity, 0.0)
        assertEquals("raw", tofu.measuredState)
    }

    @Test
    fun `300 ml of milk are 300 ml, and its grams stay grams`() {
        val poured = row(milk, item(quantity = 300.0, unit = "ml")).row
        assertEquals(300.0, poured.quantity, 0.0)
        assertEquals("ml", poured.unit)
        val weighed = row(milk, item(quantity = 200.0, unit = "g")).row
        assertEquals(200.0, weighed.quantity, 0.0)
        assertEquals("g", weighed.unit)
        assertEquals("g", weighed.displayUnit)
    }

    @Test
    fun `millilitres of a food weighed in grams go through a unit whose volume and weight are known`() {
        val oil = tofu.copy(ingredientId = "oil", typicalState = "raw", servingUnits = listOf(ServingUnit("tbsp", emptyList(), 15.0, 13.8)))
        assertEquals(28.0, row(oil, item(quantity = 30.0, unit = "ml")).row.quantity, 0.0)
    }

    @Test
    fun `a quantity the food cannot take is as if none had been said`() {
        val unusable = listOf(
            item(2.0, "piece"), item(300.0, "ml"), item(3.0), item(0.0, "g"), item(-5.0, "g"),
            item(Double.POSITIVE_INFINITY, "g"), item(Double.NaN, "g"), item(null, "g"),
        )
        unusable.forEach {
            val rice = row(rice, it)
            assertTrue(rice.isUsualPortion)
            assertEquals(225.0, rice.row.quantity, 0.0)
        }
    }

    @Test
    fun `a cooking the app does not know is dropped`() {
        listOf("sauteed", "Fried", "", "cooked").forEach { assertEquals("boiled", row(rice, item(cooking = it)).row.cookingMethod) }
    }

    @Test
    fun `a product keeps its own values`() {
        val product = row(ratatouille, item(quantity = 1.0, unit = "piece", cooking = "fried"))
        assertTrue(product.isUsualPortion)
        assertEquals(140.0, product.row.quantity, 0.0)
        assertEquals("raw", product.row.cookingMethod)
        assertTrue(product.row.isIndustrialProduct)
    }

    @Test
    fun `a food the server says too little about has no row, nothing is invented`() {
        assertNull(spokenRow(item(200.0, "g"), rice.copy(servingG = null), "r"))
        assertNull(spokenRow(item(), rice.copy(typicalState = "cooked"), "r"))
    }

    @Test
    fun `only an ingredient whose exact name was said is sure`() {
        fun candidate(id: String, type: String?, exact: Boolean?) = Candidate(id, id, 0.9, productType = type, exactMatch = exact)
        val choices = listOf(candidate("wild_rice", "ingredient", false), candidate("rice_white", "ingredient", true))
        assertEquals(1, item(candidates = choices).sureCandidateIndex)
        listOf(
            candidate("tofu_smoked", "ingredient", false),
            candidate("off:0011900510025", "off_product", true),
            candidate("off:0011900510025", "ingredient", true),
            candidate("ratatouille", "recipe", true),
            candidate("rice_white", null, true),
            candidate("rice_white", "ingredient", null),
        ).forEach { assertNull(item(candidates = listOf(it)).sureCandidateIndex) }
        assertNull(item().sureCandidateIndex)
    }

    @Test
    fun `the worker's fields are read, and a result without them still decodes`() {
        val item = recognitionJson.decodeFromString<RecognizedItem>(
            """{"raw_text": "du riz", "candidates": [
              {"ingredient_id": "rice_white", "name": "riz blanc", "score": 0.95, "brand": null,
               "product_type": "ingredient", "exact_match": true},
              {"ingredient_id": "off:1", "name": "Riz", "score": 0.8, "brand": "Taureau Ailé"},
              {"ingredient_id": "old", "name": "old", "score": 0.7}]}""",
        )
        assertEquals(0, item.sureCandidateIndex)
        assertEquals("Taureau Ailé", item.candidates[1].brand)
        assertTrue(item.candidates[1].isProduct)
        assertNull(item.candidates[2].exactMatch)
    }

    @Test
    fun `an id is a catalogue id or an Open Food Facts product`() {
        listOf("oeuf_poule_entier_cuit", "a.b-c_1", "off:0011900510025").forEach { assertTrue(it, isValidIngredientId(it)) }
        listOf("", ".", "..", "a/b", "a b", "off:", "off:12a", "off:../1", "usda:123", "a".repeat(129)).forEach {
            assertFalse(it, isValidIngredientId(it))
        }
    }

    @Test
    fun `a detail becomes the suggestion the search would give`() {
        val detail = IngredientDetail(
            ingredientId = "rice_white", names = listOf(LocalizedText("fr", "riz blanc"), LocalizedText("en", "white rice")),
            typicalState = "boiled", servingG = 225.0, portionMeasuredState = "cooked", yieldFactors = mapOf("boiled" to 2.7),
            servingMode = "weight", productType = "ingredient", referenceWeightG = 100.0,
        )
        val suggestion = detail.asSuggestion("en")!!
        assertEquals("white rice", suggestion.label)
        assertEquals(225.0, suggestion.servingG!!, 0.0)
        assertEquals("cooked", suggestion.portionMeasuredState)
        assertEquals("weight", suggestion.servingMode)
        val product = IngredientDetail(ingredientId = "off:1", productType = "off_product")
        assertEquals("raw", product.asSuggestion("fr", "Ratatouille")!!.typicalState)
        assertNull(product.asSuggestion("fr"))
    }
}
