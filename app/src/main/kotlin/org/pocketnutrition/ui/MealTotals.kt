// SPDX-License-Identifier: MPL-2.0
package org.pocketnutrition.ui

import org.pocketnutrition.api.NutritionalProfile
import org.pocketnutrition.core.MealIngredient
import org.pocketnutrition.model.isQuickAddRow

/**
 * One row's last answer from the server and the inputs it was right for, iOS's `ProfileBaseline`. It can
 * answer a pure quantity change (a typed weight, the steppers, a quick portion) without a request:
 * nutrient content is linear in quantity for a fixed cooking method and measured state, so rescaling it
 * is arithmetic on a fact the server gave, not a value invented on the phone. A change of method or state
 * changes the yield-adjusted values per gram, so it always goes back to the server.
 */
internal data class ProfileBaseline(
    val quantity: Double,
    val cookingMethod: String,
    val measuredState: String,
    val profile: NutritionalProfile,
)

internal fun baselineOf(row: MealIngredient, profile: NutritionalProfile) =
    ProfileBaseline(row.quantity, row.cookingMethod, row.measuredState, profile)

/** [this] answer for [from] of the food, scaled to [to]. Unknown values stay unknown. */
internal fun NutritionalProfile.scaled(to: Double, from: Double): NutritionalProfile {
    val ratio = to / from
    fun Double?.times(): Double? = this?.let { it * ratio }
    return copy(
        quantity = to,
        energyKcal = energyKcal.times(),
        proteinG = proteinG.times(),
        fatG = fatG.times(),
        carbohydratesG = carbohydratesG.times(),
        fiberG = fiberG.times(),
        sugarsG = sugarsG.times(),
        waterG = waterG.times(),
        calciumMg = calciumMg.times(),
        ironMg = ironMg.times(),
        magnesiumMg = magnesiumMg.times(),
        sodiumMg = sodiumMg.times(),
        vitaminCMg = vitaminCMg.times(),
        saturatedFatG = saturatedFatG.times(),
        monounsaturatedFatG = monounsaturatedFatG.times(),
        polyunsaturatedFatG = polyunsaturatedFatG.times(),
        cholesterolMg = cholesterolMg.times(),
        potassiumMg = potassiumMg.times(),
        phosphorusMg = phosphorusMg.times(),
        zincMg = zincMg.times(),
        vitaminAUg = vitaminAUg.times(),
        vitaminDUg = vitaminDUg.times(),
        vitaminB6Mg = vitaminB6Mg.times(),
        vitaminB12Ug = vitaminB12Ug.times(),
        niacinMg = niacinMg.times(),
        alcoholG = alcoholG.times(),
    )
}

/**
 * The meal's answers without a request, or null when one is needed: iOS's `locallyRescaledResults`.
 * Every real row must have a baseline at its current cooking method and measured state; one that does
 * not (new, or changed method or state) sends the whole meal, since the endpoint answers for the list.
 * Quick-add rows carry their own energy and never need the server.
 */
internal fun rescaledResults(rows: List<MealIngredient>, cache: Map<String, ProfileBaseline>): List<NutritionalProfile>? =
    rows.map { row ->
        if (row.isQuickAddRow) return@map NutritionalProfile.quickAdd(row.label, row.quantity)
        val baseline = cache[row.id]
            ?.takeIf { it.cookingMethod == row.cookingMethod && it.measuredState == row.measuredState && it.quantity > 0 }
            ?: return null
        baseline.profile.scaled(to = row.quantity, from = baseline.quantity)
    }

/** Analysed, and not one row could be computed: the total is unknown, not 0. */
internal fun hasNoCountableResult(results: List<NutritionalProfile>?): Boolean =
    !results.isNullOrEmpty() && results.none { it.available }
