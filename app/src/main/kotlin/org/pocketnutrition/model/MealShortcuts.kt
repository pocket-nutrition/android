// SPDX-License-Identifier: MPL-2.0
package org.pocketnutrition.model

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import java.io.File
import java.time.ZoneId
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import org.pocketnutrition.core.Dish
import org.pocketnutrition.core.NutrientSum
import org.pocketnutrition.core.DishItem
import org.pocketnutrition.core.FavouriteFood
import org.pocketnutrition.core.FavouritesState
import org.pocketnutrition.core.ImportedDish
import org.pocketnutrition.core.ImportedFavourite
import org.pocketnutrition.core.LoggedUse
import org.pocketnutrition.core.MealSlot
import org.pocketnutrition.core.applyDishImport
import org.pocketnutrition.core.dishFavouriteKey
import org.pocketnutrition.core.dishesInListOrder
import org.pocketnutrition.core.favouriteKey
import org.pocketnutrition.core.rankRecents
import org.pocketnutrition.core.recentSections as rankRecentSections

@Serializable
private data class ShortcutsFile(
    val version: Int,
    val dishes: List<Dish>,
    val pinned: List<String>,
    /** Absent in a version 1 file. */
    val favourites: List<FavouriteFood> = emptyList(),
)

/**
 * The version [MealShortcutsStore] writes: 2 since favourites carry a portion, 3 since each dish food carries
 * its unit ([DishItem.unit]).
 */
private const val SHORTCUTS_FILE_VERSION = 3

/**
 * What makes logging fast: saved dishes, and the ★ favourites on dishes and on foods.
 *
 * Local only, by decision (2026-11-02, kept by meal-logging decision 6): dishes and favourites are "made on
 * the phone". A JSON file beside the journal, written atomically (temp file + rename, as [JournalStore]
 * does), excluded from backup like the journal.
 *
 * FAVOURITES (meal-logging decision 4). The ★ "Épingler" of the old builder became "Favori": the same file,
 * the same `pinned` keys (`dish:<id>`, `food:<id>|<method>|<state>`). Any catalogue food can now be starred,
 * and a starred food keeps the portion it was starred with (`favourites`, file version 2), so the Favoris tab
 * adds it in one tap. Pins made before version 2 get the portion of the food's latest use in the journal at
 * launch ([migrateFavourites]). As iOS `MealShortcutsStore`.
 *
 * DISHES (meal-logging step 6). [Dish] and its rules live in core (`Dishes.kt`), tested there. File version 3
 * stores each dish food's unit beside its quantity, outside `portion`; versions 1 and 2 read it from the
 * portion, else grams, and are rewritten as version 3 on the next change. Each dish also keeps its kcal per
 * portion, a cache of the API's last answer ([cacheKcal]).
 */
class MealShortcutsStore(private val file: File) {

    private val json = Json { prettyPrint = true; ignoreUnknownKeys = true }
    private val _dishes = mutableStateListOf<Dish>()
    private var favourites by mutableStateOf(FavouritesState(emptyList(), emptyList()))

    val dishes: List<Dish> get() = _dishes.toList()

    init {
        load()
    }

    /** Dishes to offer, in Mes plats' order ([dishesInListOrder]): starred first, then the most used. */
    val dishesByRelevance: List<Dish>
        get() = dishesInListOrder(_dishes.toList()) { isFavourite(dishKey(it.id)) }

    fun dish(id: String): Dish? = _dishes.firstOrNull { it.id == id }

    /**
     * A new dish. [kcalTotal] is the whole dish's energy when the caller already has the API's answer for these
     * foods (the add screen's total, a logged meal's per-food kcal): the list then shows it at once.
     */
    fun saveDish(name: String, servings: Int, items: List<DishItem>, kcalTotal: NutrientSum? = null): Dish {
        val dish = Dish.new(name, servings, items, System.currentTimeMillis(), kcalTotal)
        _dishes.add(dish)
        persist()
        return dish
    }

    fun updateItems(id: String, items: List<DishItem>, kcalTotal: NutrientSum? = null) {
        replace(id) { it.withItems(items, System.currentTimeMillis(), kcalTotal) }
    }

    fun setServings(id: String, servings: Int) {
        replace(id) { it.withServings(servings, System.currentTimeMillis()) }
    }

    fun rename(id: String, name: String) {
        replace(id) { it.renamed(name, System.currentTimeMillis()) ?: it }
    }

    /** "Dupliquer": a copy named "<name> (copie)", starred if the original is. */
    fun duplicate(id: String, name: String): Dish? {
        val original = dish(id) ?: return null
        val copy = original.duplicated(name, System.currentTimeMillis())
        _dishes.add(copy)
        if (isFavourite(dishKey(id))) favourites = favourites.copy(pinned = favourites.pinned + dishKey(copy.id))
        persist()
        return copy
    }

    fun delete(id: String) {
        _dishes.removeAll { it.id == id }
        val key = dishKey(id)
        favourites = favourites.copy(pinned = favourites.pinned.filter { it != key })
        persist()
    }

    fun markUsed(id: String) {
        replace(id) { it.markedUsed(System.currentTimeMillis()) }
    }

    /**
     * The API's answer for a dish, kept only while the dish still has the foods and servings it was asked for
     * ([Dish.withKcal]). Writes only when the cached figure changes.
     */
    fun cacheKcal(id: String, total: NutrientSum?, answeredItems: List<DishItem>, answeredServings: Int) {
        replace(id) { it.withKcal(total, answeredItems, answeredServings) }
    }

    private fun replace(id: String, change: (Dish) -> Dish) {
        val index = _dishes.indexOfFirst { it.id == id }
        if (index < 0) return
        val updated = change(_dishes[index])
        if (updated == _dishes[index]) return
        _dishes[index] = updated
        persist()
    }

    /** The starred foods with their portions, in the order they were starred. */
    val starredFoods: List<FavouriteFood> get() = favourites.starredFoods

    /** Every star, dishes and foods, in the order they were starred. */
    val pinned: List<String> get() = favourites.pinned

    fun isFavourite(key: String): Boolean = favourites.isStarred(key)

    /** The ★ of a dish. */
    fun toggleFavourite(dishId: String) {
        val key = dishKey(dishId)
        val pinned = favourites.pinned
        favourites = favourites.copy(pinned = if (key in pinned) pinned.filter { it != key } else pinned + key)
        persist()
    }

    /** The ★ of a food: stars it with this portion, or unstars it. */
    fun toggleFavourite(food: FavouriteFood) {
        favourites = favourites.toggled(food)
        persist()
    }

    /**
     * Gives the pins of a version 1 file the portion of the food's latest use ([latestFoodUses]). Run once
     * the journal is loaded; writes only when something changed.
     */
    fun migrateFavourites(latestUses: Map<String, FavouriteFood>) {
        val migrated = favourites.migrated(latestUses)
        if (migrated == favourites) return
        favourites = migrated
        persist()
    }

    /** Every star, dishes and foods, with each starred food's portion: what the dish file exports. */
    val favouritesState: FavouritesState get() = favourites

    /**
     * "Importer N plats": the ticked dishes appended as new dishes, their stars pinned, and the file's
     * favourite foods appended as the ★ does ([applyDishImport]). One write.
     */
    fun importDishes(selected: List<ImportedDish>, imported: List<ImportedFavourite>) {
        val result = applyDishImport(selected, imported, _dishes.toList(), favourites, System.currentTimeMillis())
        if (result.dishes == _dishes.toList() && result.favourites == favourites) return
        _dishes.clear()
        _dishes.addAll(result.dishes)
        favourites = result.favourites
        persist()
    }

    private fun load() {
        if (!file.exists()) return
        val decoded = runCatching { json.decodeFromString<ShortcutsFile>(file.readText()) }.getOrNull() ?: return
        _dishes.addAll(decoded.dishes.map { if (it.servings < 1) it.copy(servings = 1) else it })
        favourites = FavouritesState(decoded.pinned.distinct(), decoded.favourites)
    }

    private fun persist() {
        val payload = json.encodeToString(
            ShortcutsFile(
                version = SHORTCUTS_FILE_VERSION,
                dishes = _dishes.toList(),
                pinned = favourites.pinned,
                favourites = favourites.favourites,
            ),
        )
        // Written to a sibling and moved into place, so an interrupted write cannot truncate the file.
        val temporary = File(file.parentFile, "${file.name}.tmp")
        temporary.writeText(payload)
        temporary.renameTo(file)
    }

    companion object {
        fun dishKey(id: String): String = dishFavouriteKey(id)
    }
}

/** A recent food: the same ingredient cooked and weighed the same way. Null for a quick-add item. */
fun foodKey(item: MealItem): String? {
    val ingredientId = item.ingredientId ?: return null
    if (item.isQuickAdd) return null
    return favouriteKey(ingredientId, item.cookingMethod, item.measuredState)
}

/** A food eaten before, as the add screen's Récents tab offers it: the last way it was logged. */
data class RecentFood(val key: String, val item: MealItem)

/** A food of a meal, starred with the portion it was logged with. Null for a quick add. */
fun favouriteOf(item: MealItem): FavouriteFood? {
    val ingredientId = item.ingredientId ?: return null
    if (item.isQuickAdd) return null
    return FavouriteFood(
        ingredientId = ingredientId,
        label = item.label,
        quantity = item.quantityG,
        unit = item.portion?.unit ?: "g",
        cookingMethod = item.cookingMethod,
        measuredState = item.measuredState,
        portion = item.portion,
    )
}

/** The meal item a favourite adds: its portion, never its nutrition. */
fun FavouriteFood.asMealItem(): MealItem = MealItem(
    ingredientId = ingredientId,
    label = label,
    quantityG = quantity,
    cookingMethod = cookingMethod,
    measuredState = measuredState,
    portion = portion,
)

/** Every logged food's uses, and each one's latest use, read once from the journal. */
private class FoodUses(val uses: List<LoggedUse>, private val latest: Map<String, Pair<Long, MealItem>>) {
    fun recent(key: String): RecentFood? = latest[key]?.let { RecentFood(key, it.second) }

    val latestItems: Map<String, MealItem> get() = latest.mapValues { it.value.second }
}

private fun foodUses(meals: List<SavedMeal>, zone: ZoneId): FoodUses {
    val uses = mutableListOf<LoggedUse>()
    val latest = mutableMapOf<String, Pair<Long, MealItem>>()
    for (meal in meals) {
        val mealSlot = meal.effectiveSlot(zone)
        for (item in meal.items) {
            // An item the server could not compute is not offered again as a recent food.
            if (!item.available) continue
            val key = foodKey(item) ?: continue
            uses += LoggedUse(key, mealSlot, meal.savedAtEpochMs.toDouble())
            val previous = latest[key]
            if (previous == null || meal.savedAtEpochMs > previous.first) latest[key] = meal.savedAtEpochMs to item
        }
    }
    return FoodUses(uses, latest)
}

/**
 * Past foods ranked for [slot] (most eaten in that slot, then overall, then most recent), each with the
 * quantity and cooking of its last use. Computed from the journal, never stored.
 */
fun recentFoods(
    meals: List<SavedMeal>,
    slot: MealSlot,
    limit: Int,
    zone: ZoneId = ZoneId.systemDefault(),
): List<RecentFood> {
    val index = foodUses(meals, zone)
    return rankRecents(index.uses, slot, limit).mapNotNull(index::recent)
}

/** The Récents tab's two sections, as foods: "Hier au déjeuner", then "Souvent au déjeuner". */
data class RecentFoodSections(val yesterday: List<RecentFood>, val usually: List<RecentFood>)

/**
 * The add screen's Récents tab for [slot]: yesterday's foods in that slot first, then the usual ones, at
 * most [limit] of those (core's [rankRecentSections]). Computed from the journal, never stored.
 */
fun recentSections(
    meals: List<SavedMeal>,
    slot: MealSlot,
    limit: Int,
    nowEpochMs: Long = System.currentTimeMillis(),
    zone: ZoneId = ZoneId.systemDefault(),
): RecentFoodSections {
    val index = foodUses(meals, zone)
    val sections = rankRecentSections(index.uses, slot, nowEpochMs, zone, limit)
    return RecentFoodSections(sections.yesterday.mapNotNull(index::recent), sections.usually.mapNotNull(index::recent))
}

/** Each logged food's latest use as a favourite, for migrating the pins of a version 1 shortcuts file. */
fun latestFoodUses(meals: List<SavedMeal>, zone: ZoneId = ZoneId.systemDefault()): Map<String, FavouriteFood> =
    foodUses(meals, zone).latestItems.mapNotNull { (key, item) -> favouriteOf(item)?.let { key to it } }.toMap()

/** The name a new dish is offered: its first three ingredient labels. */
fun suggestedDishName(items: List<MealItem>): String =
    items.filterNot { it.isQuickAdd }.take(3).joinToString(", ") { it.label }
