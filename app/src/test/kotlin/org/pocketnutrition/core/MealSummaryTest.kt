// SPDX-License-Identifier: MPL-2.0
package org.pocketnutrition.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** The summary at the top of a meal's page (proposal E). iOS's `MealSummaryTests` runs the same cases. */
class MealSummaryTest {

    @Test
    fun `the meal's part ends where the day's ends`() {
        val bar = mealInDayBar(day = 51.0, meal = 37.0, reference = 75.0)!!
        assertEquals(51.0 / 75, bar.rest, 0.0)
        assertEquals(51.0 / 75, bar.partEnd, 0.0)
        assertEquals(14.0 / 75, bar.partStart, 1e-12)
    }

    @Test
    fun `past the target the day fills the bar and the meal keeps its length at the end`() {
        val bar = mealInDayBar(day = 100.0, meal = 30.0, reference = 75.0)!!
        assertEquals(1.0, bar.rest, 0.0)
        assertEquals(1.0, bar.partEnd, 0.0)
        assertEquals(1 - 30.0 / 75, bar.partStart, 1e-12)
    }

    @Test
    fun `an empty meal draws no part`() {
        val bar = mealInDayBar(day = 51.0, meal = 0.0, reference = 75.0)!!
        assertEquals(bar.partEnd, bar.partStart, 0.0)
    }

    @Test
    fun `no bar without a usable reference`() {
        assertNull(mealInDayBar(day = 10.0, meal = 5.0, reference = null))
        assertNull(mealInDayBar(day = 10.0, meal = 5.0, reference = 0.0))
        assertNull(foodBar(food = 10.0, reference = null))
    }

    @Test
    fun `a food alone is its part only, capped at the target`() {
        assertEquals(SummaryBar(rest = 0.0, partStart = 0.0, partEnd = 0.2), foodBar(food = 52.0, reference = 260.0))
        assertEquals(1.0, foodBar(food = 400.0, reference = 260.0)!!.partEnd, 0.0)
    }

    @Test
    fun `the reference is the target's min, else its max`() {
        assertEquals(75.0, summaryReference(min = 75.0, max = 90.0))
        assertEquals(5.0, summaryReference(min = null, max = 5.0))
        assertNull(summaryReference(min = null, max = null))
    }

    @Test
    fun `live figures scale with the weight, for the same cooking only`() {
        val saved = mapOf("energyKcal" to 236.0, "proteinG" to 5.0)
        val live = liveFoodNutrients(saved, savedQuantity = 150.0, quantity = 200.0, sameCookingAndState = true)
        assertEquals(236.0 * 200 / 150, live!!.getValue("energyKcal"), 1e-9)
        assertNull(liveFoodNutrients(saved, savedQuantity = 150.0, quantity = 200.0, sameCookingAndState = false))
        assertNull(liveFoodNutrients(saved, savedQuantity = 0.0, quantity = 200.0, sameCookingAndState = true))
        assertEquals(saved, liveFoodNutrients(saved, savedQuantity = 150.0, quantity = 150.0, sameCookingAndState = true))
    }

    @Test
    fun `the fresh rows are the foods that were not there before, in the slot's order`() {
        assertEquals(listOf("c", "d"), freshFoodIds(before = setOf("a", "b"), after = listOf("a", "c", "b", "d")))
        assertTrue(freshFoodIds(before = setOf("a"), after = listOf("a")).isEmpty())
    }
}
