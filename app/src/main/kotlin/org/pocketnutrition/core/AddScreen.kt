// SPDX-License-Identifier: MPL-2.0
package org.pocketnutrition.core

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import kotlinx.serialization.Serializable

// The add screen's rules that are not filters (meal-logging topic 3, step 5): the Récents tab's two
// sections, the meal tray, and favourites. iOS has the same rules with the same test cases
// (`AddScreen.swift`, `AddScreenTests`).

// ── Récents ─────────────────────────────────────────────────────────────────

/**
 * The Récents tab for a slot: yesterday's foods in that slot first ("Hier au déjeuner"), in the order they
 * were logged, then the usual ones ("Souvent au déjeuner") ranked by [rankRecents], without the foods
 * already listed for yesterday.
 */
data class RecentSections(val yesterday: List<String>, val usually: List<String>)

/**
 * [uses] are every logged food (key, slot, time in epoch milliseconds, as the Android journal keeps it).
 * Yesterday is the calendar day before [nowEpochMs]'s, in [zone]; [limit] caps the usual section only.
 */
fun recentSections(
    uses: List<LoggedUse>,
    slot: MealSlot,
    nowEpochMs: Long,
    zone: ZoneId = ZoneId.systemDefault(),
    limit: Int,
): RecentSections {
    val yesterday: LocalDate = Instant.ofEpochMilli(nowEpochMs).atZone(zone).toLocalDate().minusDays(1)
    val listed = uses
        .filter { it.slot == slot && Instant.ofEpochMilli(it.at.toLong()).atZone(zone).toLocalDate() == yesterday }
        .sortedBy { it.at }
        .map { it.key }
        .distinct()
    val usually = rankRecents(uses, slot, limit + listed.size).filterNot { it in listed }.take(limit.coerceAtLeast(0))
    return RecentSections(listed, usually)
}

// ── The meal tray ───────────────────────────────────────────────────────────

/**
 * The meal in progress, in a tray at the bottom of the add screen. Collapsed, it is a summary line, the live
 * total and "Enregistrer"; pulled up, it lists the meal's rows, at most one of them open ([OpenRow] rules).
 */
data class MealTray(val isExpanded: Boolean = false, val openRow: String? = null) {

    /** Pulling the tray up (its handle, its summary). Only a meal with rows can be pulled up. */
    fun expand(rowCount: Int): MealTray = if (isShown(rowCount)) copy(isExpanded = true) else this

    /** "Réduire", or pushing the tray down: the rows hide, and the open one closes, keeping its values. */
    fun collapse(): MealTray = MealTray()

    /** A tap on a row's header: opens it, closing any other, or closes it. */
    fun tapRow(id: String): MealTray = copy(openRow = if (openRow == id) null else id)

    /** The open row's "OK". */
    fun confirmRow(): MealTray = copy(openRow = null)

    /** The meal changed: a removed open row is closed, and an empty meal folds the tray away. */
    fun rowsChanged(ids: List<String>): MealTray {
        if (ids.isEmpty()) return collapse()
        return if (openRow != null && openRow !in ids) copy(openRow = null) else this
    }

    /** The search field took the focus: the open row closes and the tray goes down out of the way. */
    fun searchFocused(): MealTray = collapse()

    companion object {
        /** The tray shows once the meal holds a row; an empty meal has nothing to total or save. */
        fun isShown(rowCount: Int): Boolean = rowCount > 0
    }
}

/** Whether a search result is already in the meal: its "+" shows as a tick. */
fun isInMeal(ingredientId: String, mealIngredientIds: List<String>): Boolean = ingredientId in mealIngredientIds

// ── Favourites ──────────────────────────────────────────────────────────────

/** The key of a food favourite, the same one recents and the old pins use. */
fun favouriteKey(ingredientId: String, cookingMethod: String, measuredState: String): String =
    "food:$ingredientId|$cookingMethod|$measuredState"

/**
 * A starred food with its portion (meal-logging decision 4): any catalogue food can be starred, and it is
 * stored with the portion it is added with, so the Favoris tab adds it in one tap and the shared dish file
 * can export it. Local only, like dishes. Never nutrition: its kcal come from the API when it is added.
 */
@Serializable
data class FavouriteFood(
    val ingredientId: String,
    val label: String,
    /** In [unit]: grams, or millilitres for a liquid. */
    val quantity: Double,
    val unit: String,
    val cookingMethod: String,
    val measuredState: String,
    /** The row's portion ladder, as a saved meal item keeps it, so the food reopens as it was entered. */
    val portion: ItemPortion? = null,
) {
    /** `food:<ingredientId>|<cookingMethod>|<measuredState>`, the key the ★ "Épingler" pins already used. */
    val key: String get() = favouriteKey(ingredientId, cookingMethod, measuredState)
}

/**
 * The favourites part of the shortcuts file. [pinned] keeps every star, dishes (`dish:<id>`) and foods
 * (`food:…`), as before; [favourites] adds each starred food's portion. Empty in files written before
 * favourites existed (version 1).
 */
data class FavouritesState(val pinned: List<String>, val favourites: List<FavouriteFood>) {

    fun isStarred(key: String): Boolean = key in pinned

    /** The starred foods, in the order they were starred. */
    val starredFoods: List<FavouriteFood> get() = favourites.filter { it.key in pinned }

    /** The ★ of a food: stars it with this portion, or unstars it. */
    fun toggled(food: FavouriteFood): FavouritesState =
        if (isStarred(food.key)) {
            FavouritesState(pinned.filter { it != food.key }, favourites.filter { it.key != food.key })
        } else {
            FavouritesState(pinned + food.key, favourites.filter { it.key != food.key } + food)
        }

    /**
     * Pins made before favourites carried a portion ("Épingler" on a recent food) get the portion of the
     * food's latest use in the journal, from [latestUses] (key → that use). A pin with no use left keeps its
     * key, so the star is not lost. Dish pins are left alone. Idempotent.
     */
    fun migrated(latestUses: Map<String, FavouriteFood>): FavouritesState {
        val known = favourites.map { it.key }.toSet()
        val added = pinned.filter { it.startsWith("food:") && it !in known }.mapNotNull { latestUses[it] }
        return FavouritesState(pinned, favourites + added)
    }
}
