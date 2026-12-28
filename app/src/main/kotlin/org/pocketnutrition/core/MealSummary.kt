// SPDX-License-Identifier: MPL-2.0
package org.pocketnutrition.core

// The arithmetic behind the summary at the top of a meal's page (proposal E, design
// products/proposals/sheet-stack.md): where a meal sits in its day, a selected food alone, the food's live figures
// while its weight changes, and the rows to light up when the add screen closes. iOS has the same rules
// (`MealSummary.swift`, `MealSummaryTests`).

/**
 * One bar or ring of the summary, as fractions of the target (0…1): the day eaten so far (drawn pale), and the
 * meal's or the food's own part (drawn leaf), which ends where the day's ends.
 */
data class SummaryBar(
    /** How far the day's pale part reaches. 0 when only the part is drawn (a food alone). */
    val rest: Double,
    val partStart: Double,
    val partEnd: Double,
)

/**
 * The meal within its day against [reference] (the target's min, else its max): the day's part, and the meal's at
 * its end. Past the target the day fills the bar and the meal keeps its own length, at the end. Null without a
 * usable reference.
 */
fun mealInDayBar(day: Double, meal: Double, reference: Double?): SummaryBar? {
    if (reference == null || reference <= 0) return null
    val end = clampFraction(day / reference)
    val start = maxOf(0.0, end - clampFraction(meal / reference))
    return SummaryBar(rest = end, partStart = start, partEnd = end)
}

/** A food alone against [reference]: its part only, from the start. */
fun foodBar(food: Double, reference: Double?): SummaryBar? {
    if (reference == null || reference <= 0) return null
    return SummaryBar(rest = 0.0, partStart = 0.0, partEnd = clampFraction(food / reference))
}

/** A target's reference for a bar: its min, else its max (as `dayProgress` reads it). */
fun summaryReference(min: Double?, max: Double?): Double? = min ?: max

/**
 * A food's figures at the weight on screen, before the server has answered for it: its last figures scaled by the
 * weight. Only for the same food cooked and weighed the same way; null otherwise (the summary then waits for the
 * answer), and for a saved weight that tells nothing.
 */
fun liveFoodNutrients(
    saved: Map<String, Double>,
    savedQuantity: Double,
    quantity: Double,
    sameCookingAndState: Boolean,
): Map<String, Double>? {
    if (!sameCookingAndState || savedQuantity <= 0 || quantity < 0) return null
    if (quantity == savedQuantity) return saved
    val ratio = quantity / savedQuantity
    return saved.mapValues { (_, value) -> value * ratio }
}

/** The slot's foods that were not there when the add screen opened, in the slot's order: the rows to light up. */
fun freshFoodIds(before: Set<String>, after: List<String>): List<String> = after.filter { it !in before }

private fun clampFraction(value: Double): Double = if (!value.isFinite()) 0.0 else value.coerceIn(0.0, 1.0)
