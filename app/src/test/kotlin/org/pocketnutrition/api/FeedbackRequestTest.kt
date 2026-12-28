// SPDX-License-Identifier: MPL-2.0
package org.pocketnutrition.api

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

/** What `POST /feedback` sends. */
class FeedbackRequestTest {

    private fun wire(request: FeedbackRequest) =
        Json.parseToJsonElement(PocketNutritionApi.encodeFeedback(request)).jsonObject

    @Test
    fun `every report says it comes from the Android app`() {
        val body = wire(FeedbackRequest(name = "riz", corrections = emptyList(), comment = "trop sec"))

        assertEquals("android", body["sourceSurface"]?.jsonPrimitive?.content)
    }

    @Test
    fun `unknown optional context is omitted rather than sent empty`() {
        val body = wire(FeedbackRequest(name = "riz", corrections = emptyList(), comment = "trop sec"))

        assertFalse(body.containsKey("cookingMethod"))
        assertFalse(body.containsKey("source"))
        assertFalse(body.containsKey("ingredientId"))
    }

    @Test
    fun `a report names the food on screen by its id`() {
        val body = wire(
            FeedbackRequest(name = "raisin", ingredientId = "grape", corrections = emptyList(), comment = "trop sec"),
        )

        assertEquals("grape", body["ingredientId"]?.jsonPrimitive?.content)
        assertEquals("raisin", body["name"]?.jsonPrimitive?.content)
    }
}
