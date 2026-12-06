// SPDX-License-Identifier: MPL-2.0
package org.pocketnutrition.api

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** What is read from a `200` body of `GET /ingredients/barcode/{ean13}`. */
class BarcodeProductTest {

    private fun body(nutrition: String?) =
        """{"ingredientId":"3017620422003","label":"Pâte à tartiner","lang":"fr","servingG":100.0""" +
            (nutrition?.let { ""","nutrition":$it""" } ?: "") + "}"

    @Test
    fun `the product decodes as a suggestion`() {
        val product = PocketNutritionApi.decodeBarcodeProduct(body("""{"energyKcal":539.0,"available":true}"""))

        assertEquals("3017620422003", product.suggestion.ingredientId)
        assertEquals("Pâte à tartiner", product.suggestion.label)
        assertEquals(100.0, product.suggestion.servingG ?: 0.0, 0.0)
        assertTrue(product.hasValues)
    }

    @Test
    fun `a product the server holds no values for says so`() {
        val product = PocketNutritionApi.decodeBarcodeProduct(body("""{"energyKcal":0.0,"available":false}"""))

        assertFalse(product.hasValues)
    }

    @Test
    fun `a response that does not say counts as having values`() {
        assertTrue(PocketNutritionApi.decodeBarcodeProduct(body("""{"energyKcal":539.0}""")).hasValues)
        assertTrue(PocketNutritionApi.decodeBarcodeProduct(body("null")).hasValues)
        assertTrue(PocketNutritionApi.decodeBarcodeProduct(body(null)).hasValues)
    }
}
