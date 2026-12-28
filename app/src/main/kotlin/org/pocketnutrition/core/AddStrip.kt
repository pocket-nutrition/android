// SPDX-License-Identifier: MPL-2.0
package org.pocketnutrition.core

// The strip at the top of the add screen's slot bar (variant D+1): the last add, with its name, its
// live kcal and "Annuler", and for one food its portion ladder and weight row. iOS has the same rules with the
// same test cases (`AddStrip.swift`, `AddStripTests`).

/**
 * What the strip shows, and when it goes. It holds the ids of the foods the last add put into the slot (as the
 * journal writes them, lower case), never their figures: those are read from the slot as they arrive. A value:
 * each change returns the next strip.
 */
data class AddStrip(
    /** The foods of the last add, in the order they were added. Empty: no strip. */
    val foodIds: List<String> = emptyList(),
    /**
     * The strip's food's kcal per gram (or millilitre), from its last figures: what makes the kcal live while its
     * weight changes, before the server has answered for the new weight.
     */
    val kcalPerUnit: Double? = null,
) {
    val isShown: Boolean get() = foodIds.isNotEmpty()

    /**
     * The one food whose portion the strip edits. Null for an add of several foods (a recipe, a dish, a
     * dictation), which shows its first line only: a portion ladder means nothing for several foods.
     */
    val food: String? get() = foodIds.singleOrNull()

    /** An add replaces the strip, whatever it showed. */
    fun added(ids: List<String>): AddStrip = if (ids.isEmpty()) this else AddStrip(foodIds = ids)

    /**
     * The search text changed. A new search (a text that is not blank and not the same once trimmed) folds the
     * strip; clearing the field does not, so a quick add typed as "350" keeps its strip.
     */
    fun searched(from: String, to: String): AddStrip {
        val trimmed = to.trim()
        return if (trimmed.isEmpty() || trimmed == from.trim()) this else AddStrip()
    }

    /** "Annuler" or "OK" in the strip, or "Terminé". */
    fun dismiss(): AddStrip = AddStrip()

    /**
     * The slot's foods changed: once one of the strip's foods is gone (deleted on the meal's page), the
     * add it describes is no longer whole and the strip folds.
     */
    fun slotChanged(ids: List<String>): AddStrip =
        if (!isShown || ids.containsAll(foodIds)) this else AddStrip()

    /** The server's figures for the strip's food at [quantity]. A zero or negative quantity tells nothing. */
    fun figuresArrived(kcal: Double, quantity: Double): AddStrip =
        if (food == null || quantity <= 0) this else copy(kcalPerUnit = kcal / quantity)

    /** The strip's food's kcal at [quantity], from its last figures; null until the server has answered once. */
    fun kcal(at: Double): Int? = kcalPerUnit?.let { roundHalfUp(it * at) }

    companion object {
        /**
         * The first line's kcal for several foods: their sum ([nutrientSum]) once the server has answered for every
         * one, else null. A null figure is a food with no known energy.
         */
        fun totalKcal(figures: List<Double?>, isAwaiting: Boolean): NutrientSum? =
            if (figures.isEmpty() || isAwaiting) null else nutrientSum(figures)
    }
}

/**
 * The food a tap on a ticked result row opens: the slot's latest food with that ingredient, by
 * position in [slotIngredientIds] (the slot's foods in their order). Null when none matches.
 */
fun foodToOpen(ingredientId: String, slotIngredientIds: List<String?>): Int? =
    slotIngredientIds.indexOfLast { it == ingredientId }.takeIf { it >= 0 }
