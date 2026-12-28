// SPDX-License-Identifier: MPL-2.0
package org.pocketnutrition.core

/**
 * What a multiplier's portion weighs on this row: the base portion times [factor], through the yield
 * when the row is weighed after cooking, since the base portion is always a raw weight. The one figure
 * both the tap and the lit state read, so a button that was just tapped is the one that lights up.
 */
internal fun portionWeight(row: MealIngredient, factor: Double): Double {
    val raw = row.basePortionG * factor
    return if (row.measuredState == "cooked") raw * resolveYieldFactor(row.yieldFactors, row.cookingMethod) else raw
}

/**
 * The row after a tap on a multiplier (`docs/SPECIFICATION.md` §7.10, `selectPortion`). It puts the row
 * back *on* the ladder, so the factor is recorded as well as the weight. The two must move together: a
 * weight without its factor is a row applyMethodChange can no longer rescale.
 */
internal fun withPortion(row: MealIngredient, factor: Double): MealIngredient =
    row.copy(portionFactor = factor, quantity = roundHalfUp(portionWeight(row, factor)).toDouble())
