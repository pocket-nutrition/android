// SPDX-License-Identifier: MPL-2.0
package org.pocketnutrition.model

import kotlin.coroutines.cancellation.CancellationException
import org.pocketnutrition.api.FoodItemRequest
import org.pocketnutrition.api.NutritionalProfile
import org.pocketnutrition.api.PocketNutritionApi
import org.pocketnutrition.core.DishItem
import org.pocketnutrition.core.dishItemUnit
import org.pocketnutrition.core.NutrientSum
import org.pocketnutrition.core.dishKcalTotal

// Bridges core's Dish (the rules, tested in core) to the shapes the app works in: the journal's items and
// `POST /nutrition`. As iOS `Dish+App.swift`.

/** A logged food ("Enregistrer comme plat" from the Journal). Null for a quick add, which has no food. */
fun dishItemOf(item: MealItem): DishItem? {
    if (item.isQuickAdd) return null
    return DishItem(
        ingredientId = item.ingredientId,
        label = item.label,
        quantity = item.quantityG,
        unit = dishItemUnit(item.portion?.unit, null),
        cookingMethod = item.cookingMethod,
        measuredState = item.measuredState,
        portion = item.portion,
    )
}

/** One item of a `POST /nutrition` request, in the food's own unit. */
fun DishItem.asRequest() = FoodItemRequest(
    name = label,
    quantity = quantity,
    unit = unit,
    cookingMethod = cookingMethod,
    measuredState = measuredState,
    ingredientId = ingredientId,
)

/**
 * The whole energy of logged foods, from the API's answer kept with each one: null unless every food kept it,
 * since a partial sum would read as the dish's kcal.
 */
fun List<MealItem>.loggedKcalTotal(): NutrientSum? {
    val foods = filterNot { it.isQuickAdd }
    if (foods.isEmpty() || foods.any { it.macros == null }) return null
    return dishKcalTotal(foods.map { it.macros?.energyKcal })
}

/**
 * The API's answer for a dish's foods: Mes plats' kcal per portion, the detail's per-food kcal and the meal a
 * dish is added to all come from `POST /nutrition`, never from embedded data.
 */
object DishNutrition {

    /** Each food's profile, in the dish's order. */
    suspend fun analyse(items: List<DishItem>): List<NutritionalProfile> {
        if (items.isEmpty()) return emptyList()
        return PocketNutritionApi.analyse(items.map { it.asRequest() })
    }

    /** The whole dish's energy from that answer ([dishKcalTotal]), a minimum when it could not compute them all. */
    fun kcalTotal(profiles: List<NutritionalProfile>): NutrientSum? =
        dishKcalTotal(profiles.map { Macros.of(it).energyKcal })

    /**
     * Asks the API for every dish whose kcal per portion is unknown (older dishes, edited ones), one dish at a
     * time, and caches each answer. A failure leaves "—" and is tried again next time.
     */
    suspend fun refreshUnknown(store: MealShortcutsStore) {
        for (dish in store.dishes.filter { it.kcalPerPortion == null && it.items.isNotEmpty() }) {
            val profiles = try {
                analyse(dish.items)
            } catch (cancellation: CancellationException) {
                throw cancellation
            } catch (_: Exception) {
                continue
            }
            store.cacheKcal(dish.id, kcalTotal(profiles), dish.items, dish.servings)
        }
    }
}
