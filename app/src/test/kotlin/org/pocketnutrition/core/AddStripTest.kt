// SPDX-License-Identifier: MPL-2.0
package org.pocketnutrition.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The add screen's strip of the last add (variant D+1) and the food a ticked row opens. iOS's
 * `AddStripTests` runs the same cases.
 */
class AddStripTest {

    @Test
    fun `an add shows the strip, and the next add replaces it`() {
        var strip = AddStrip()
        assertFalse(strip.isShown)
        strip = strip.added(listOf("pizza"))
        assertTrue(strip.isShown)
        assertEquals("pizza", strip.food)
        strip = strip.added(listOf("rice", "beans"))
        assertEquals(listOf("rice", "beans"), strip.foodIds)
        assertNull(strip.food)
    }

    @Test
    fun `an add of no food changes nothing`() {
        val strip = AddStrip(foodIds = listOf("pizza")).added(emptyList())
        assertEquals(listOf("pizza"), strip.foodIds)
    }

    @Test
    fun `a new search folds the strip, the same text or a cleared field does not`() {
        var strip = AddStrip(foodIds = listOf("pizza"))
        strip = strip.searched(from = "pizza", to = "pizza ")
        assertTrue(strip.isShown)
        strip = strip.searched(from = "350", to = "")
        assertTrue(strip.isShown)
        strip = strip.searched(from = "pizza", to = "riz")
        assertFalse(strip.isShown)
    }

    @Test
    fun `Annuler and Terminé fold the strip`() {
        val strip = AddStrip(foodIds = listOf("pizza")).dismiss()
        assertEquals(AddStrip(), strip)
    }

    @Test
    fun `a food gone from the slot folds the strip, other changes do not`() {
        var strip = AddStrip(foodIds = listOf("rice", "beans"))
        strip = strip.slotChanged(listOf("yoghurt", "rice", "beans"))
        assertTrue(strip.isShown)
        strip = strip.slotChanged(listOf("yoghurt", "rice"))
        assertFalse(strip.isShown)
    }

    @Test
    fun `the kcal follows the weight from the last figures - 480 kcal for 200 g, 240 for Demi, 624 for 260 g`() {
        var strip = AddStrip(foodIds = listOf("pizza"))
        assertNull(strip.kcal(at = 200.0))
        strip = strip.figuresArrived(kcal = 480.0, quantity = 200.0)
        assertEquals(480, strip.kcal(at = 200.0))
        assertEquals(240, strip.kcal(at = 100.0))
        assertEquals(624, strip.kcal(at = 260.0))
        // 213 kcal / 100 g, a pack of 355 g: 756.15 rounds half up to 756.
        strip = strip.figuresArrived(kcal = 213.0, quantity = 100.0)
        assertEquals(756, strip.kcal(at = 355.0))
    }

    @Test
    fun `figures at no weight, or for several foods, give no live kcal, a new add forgets the last figures`() {
        var strip = AddStrip(foodIds = listOf("pizza"))
        strip = strip.figuresArrived(kcal = 480.0, quantity = 0.0)
        assertNull(strip.kcalPerUnit)
        strip = strip.added(listOf("rice", "beans"))
        strip = strip.figuresArrived(kcal = 200.0, quantity = 150.0)
        assertNull(strip.kcalPerUnit)
        strip = strip.added(listOf("milk"))
        strip = strip.figuresArrived(kcal = 123.0, quantity = 246.0)
        strip = strip.added(listOf("pizza"))
        assertNull(strip.kcal(at = 200.0))
    }

    @Test
    fun `several foods show their sum once every one has its figures`() {
        val sum = AddStrip.totalKcal(listOf(98.0, 480.4), isAwaiting = false)
        assertEquals(578 to false, sum?.rounded to sum?.minimum)
        assertNull(AddStrip.totalKcal(listOf(98.0, null), isAwaiting = true))
        assertEquals("a food with no known energy", NutrientSum(98.0, minimum = true), AddStrip.totalKcal(listOf(98.0, null), isAwaiting = false))
        assertNull(AddStrip.totalKcal(emptyList(), isAwaiting = false))
    }

    @Test
    fun `a ticked row opens the slot's latest food with that ingredient`() {
        val slot: List<String?> = listOf("rice", null, "pizza", "rice")
        assertEquals(3, foodToOpen(ingredientId = "rice", slotIngredientIds = slot))
        assertEquals(2, foodToOpen(ingredientId = "pizza", slotIngredientIds = slot))
        assertNull(foodToOpen(ingredientId = "salmon", slotIngredientIds = slot))
    }
}
