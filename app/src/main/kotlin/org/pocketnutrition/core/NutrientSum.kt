// SPDX-License-Identifier: MPL-2.0
package org.pocketnutrition.core

// The one rule for a sum of any of the 25 nutrients over several foods. Ported from the sandbox reference
// (`todayCard.ts`), mirrored by iOS `NutrientSum.swift`; the `nutrient-sum` vector suite is the contract.

/** A sum of one nutrient over several foods, some of which may not know it. */
data class NutrientSum(
    /** The known values summed, unrounded; null when no food knows the nutrient. */
    val total: Double?,
    /** Some foods know it and some do not: the real sum is at least [total]. */
    val minimum: Boolean,
) {
    /** Rounded half-up to a whole number, as kcal and grams print. */
    val rounded: Int? get() = total?.let(::roundHalfUp)

    fun scaled(ratio: Double): NutrientSum = copy(total = total?.let { it * ratio })
}

/**
 * Exact when every food knows the value, a minimum when one does not, unknown when none does. No food at all is a
 * real zero. An unknown is never counted as 0.
 */
fun nutrientSum(values: List<Double?>): NutrientSum {
    val known = values.filterNotNull()
    if (known.isEmpty() && values.isNotEmpty()) return NutrientSum(total = null, minimum = false)
    return NutrientSum(total = known.fold(0.0) { sum, value -> sum + value }, minimum = known.size < values.size)
}

/** What a screen shows for a value nobody knows. */
const val UNKNOWN_FIGURE = "—"

/** "≥ 12 g": the text of a sum that is only a minimum; the text alone when it is exact. */
fun minimumText(text: String, minimum: Boolean): String = if (minimum) "≥\u00A0$text" else text

/** "≥ 1 215", "1 215" or "—": a whole figure without its unit. */
fun formatWhole(value: Int?, lang: String, minimum: Boolean = false): String =
    if (value == null) UNKNOWN_FIGURE else minimumText(formatGroupedNumber(value.toDouble(), lang), minimum)
