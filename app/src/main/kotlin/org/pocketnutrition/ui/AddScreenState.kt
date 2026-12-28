// SPDX-License-Identifier: MPL-2.0
package org.pocketnutrition.ui

import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import java.time.LocalDate
import java.util.UUID
import org.pocketnutrition.core.NutrientSum
import org.pocketnutrition.core.nutrientSum
import org.pocketnutrition.model.Macros
import org.pocketnutrition.api.NutritionalProfile
import org.pocketnutrition.core.AddScreenMode
import org.pocketnutrition.core.Dish
import org.pocketnutrition.core.DishItem
import org.pocketnutrition.core.FavouriteFood
import org.pocketnutrition.core.IngredientSuggestion
import org.pocketnutrition.core.MealIngredient
import org.pocketnutrition.core.MealSlot
import org.pocketnutrition.core.MealTray
import org.pocketnutrition.core.SearchPill
import org.pocketnutrition.core.foodToOpen
import org.pocketnutrition.core.isInMeal
import org.pocketnutrition.core.searchLimit
import org.pocketnutrition.model.DishGroup
import org.pocketnutrition.model.DishNutrition
import org.pocketnutrition.model.JournalPatch
import org.pocketnutrition.model.MealItem
import org.pocketnutrition.model.MealShortcutsStore
import org.pocketnutrition.model.RecentFood
import org.pocketnutrition.model.SavedMeal
import org.pocketnutrition.model.SlotFood
import org.pocketnutrition.model.slotFoods as foodsOf
import org.pocketnutrition.model.applyDish
import org.pocketnutrition.model.asMealIngredient
import org.pocketnutrition.model.asMealItem
import org.pocketnutrition.model.asMealRow
import org.pocketnutrition.model.favouriteOf
import org.pocketnutrition.model.isQuickAddRow
import org.pocketnutrition.model.quickAddRow
import org.pocketnutrition.recognition.CaptureMeal
import org.pocketnutrition.recognition.filedMeal
import org.pocketnutrition.recognition.mealTime
import org.pocketnutrition.recognition.spokenMealRow

/** The add screen's tabs while the field is empty (meal-logging decision 12). */
enum class EmptyTab { RECENTS, FAVOURITES, DISHES }

/**
 * The slot the add screen writes into in meal mode: every add lands in the journal at once,
 * one record per food, so there is no draft to keep or to lose.
 */
internal class LiveSlot(
    /** The meals of a slot on the screen's day, as the journal holds them now. */
    val meals: (MealSlot) -> List<SavedMeal>,
    /** The screen's day. */
    val day: LocalDate,
    /**
     * Writes the rows into that meal at once, one record each, dated at the given time or by `slotTime`; the patch it
     * wrote is what the strip's "Annuler" takes back. Null when nothing was written.
     */
    val add: (List<MealIngredient>, CaptureMeal, atEpochMs: Long?) -> JournalPatch?,
    /** Takes back what [add] wrote: the strip's "Annuler". */
    val undo: (JournalPatch) -> Unit = {},
)

/**
 * Everything the add screen (meal-logging topic 3, step 5) holds: the search, the slot it adds to, and in dish
 * mode the dish's rows, the dishes applied to it, the tray and the live total. The composables of
 * `MealBuilderScreen`, `AddScreenLists`, `MealTray`, `SlotTray` and friends read and change this one object, as
 * iOS's `MealBuilderView` extensions share the view's state.
 *
 * In meal mode the screen is a live view of one slot of one day ([live]): what is added goes straight into the
 * journal, and the tray lists that slot's foods. In dish mode the rows are a draft until "Enregistrer le plat".
 * Rows are [MealIngredient] rather than [MealItem] because that is what the corpus functions operate on;
 * [MealItem] is the journal's shape (model/MealRow.kt).
 */
@Stable
internal class AddScreenState(
    /** Dish mode: the dish's foods at the quantities it is saved with. */
    initialItems: List<MealIngredient>,
    initialSlot: MealSlot,
    /**
     * A meal, or a dish (meal-logging step 6, "dish mode"): the same search, the barcode tile and the tray,
     * whose button then saves a dish.
     */
    val mode: AddScreenMode = AddScreenMode.Meal,
    /** The name of the dish being edited in dish mode; null for a meal or a new dish. */
    private val dishName: String? = null,
    /** A row to open in the pulled-up tray, as tapping a food in a dish's detail asks. */
    openRowId: String? = null,
    /** Meal mode: the slot every add is written into at once. */
    val live: LiveSlot? = null,
    /** Meal mode: the foods of the dictations and photos of this meal ("À vérifier"). */
    val review: CaptureReview? = null,
) {
    // ── Search ──────────────────────────────────────────────────────────────

    var query by mutableStateOf("")
        private set

    /** The field's text changed: a new search folds the strip of the last add, a cleared field does not. */
    fun type(text: String) {
        lastAdd.searched(from = query, to = text)
        query = text
    }

    /** The catalogue's answer for [searchedQuery], deduplicated (`deduplicateByLabel`). */
    val suggestions = mutableStateListOf<IngredientSuggestion>()
    var searchedQuery by mutableStateOf("")
    /** The `limit` [suggestions] were asked with: Vendu en magasin asks again with a larger one. */
    var searchedLimit by mutableIntStateOf(0)
    var isSearching by mutableStateOf(false)
    var searchError by mutableStateOf<String?>(null)
    var pill by mutableStateOf(SearchPill.ALL)
    var emptyTab by mutableStateOf(EmptyTab.RECENTS)

    /** Bumped to search the same text again (Vendu en magasin's larger window); see [refetchIfNarrow]. */
    var searchRequest by mutableIntStateOf(0)
        private set

    /** The next search keeps the rows on screen and skips the debounce: it answers the same text. */
    var keepsResultsOnNextSearch = false

    val isTyping: Boolean get() = query.isNotBlank()

    /** The results answering the text in the field; nothing while a new text's answer is pending. */
    val shownSuggestions: List<IngredientSuggestion>
        get() = if (searchedQuery == query.trim()) suggestions.toList() else emptyList()

    /**
     * A pill tapped. Vendu en magasin asks the API again with its largest window when the current results came from
     * a smaller one: the API keeps a fifth of the window for products when curated foods also match. The rows
     * on screen stay until the answer lands, since they answer the same text.
     */
    fun choosePill(candidate: SearchPill) {
        pill = candidate
        refetchIfNarrow()
    }

    private fun refetchIfNarrow() {
        if (!isTyping || searchedLimit >= searchLimit(pill)) return
        keepsResultsOnNextSearch = true
        searchRequest++
    }

    // ── Meal ────────────────────────────────────────────────────────────────

    /** Dish mode's rows, in the order they were added. Always empty in meal mode, which has no draft. */
    val items = mutableStateListOf<MealIngredient>().apply { addAll(initialItems) }

    /** Dish mode leaving with these rows has nothing unsaved. */
    private val savedRows = initialItems

    /**
     * Opens on the search, the tray down; a dish opens on one of its foods in the tray when that food was tapped
     * in its detail. Meal mode's bar never pulls up (proposal E): the slot's foods are on the meal's page.
     */
    var tray by mutableStateOf(if (openRowId != null) MealTray(isExpanded = true, openRow = openRowId) else MealTray())

    /** Meal mode: the slot's foods as the journal holds them now, the tray's rows. */
    val slotFoods: List<SlotFood> get() = live?.let { foodsOf(it.meals(slot), slot) }.orEmpty()

    /** How many rows the tray holds: the slot's foods, or the dish's rows. */
    val trayCount: Int get() = if (live != null) slotFoods.size else items.size

    /** Dish mode: leaving now would drop a new dish holding foods, or changes to a dish. */
    val hasUnsavedDish: Boolean get() = mode.isDish && !hasSaved && items.toList() != savedRows

    val dishes = MealBuilderDishes(items)

    /** Rows of scanned products the catalogue holds no nutrient values for: each says so. */
    val unavailableRowIds = mutableStateListOf<String>()

    /**
     * The rows each recipe or dish added (by `recipe:` or `dish:` key): one unpacks into several foods, so its
     * tick cannot be read from the ingredient ids. It shows while one of those foods is still there.
     */
    private val batches = mutableStateMapOf<String, List<String>>()

    /** Whether some row's weight field has the keyboard up: the tray's total and "Enregistrer" step aside. */
    var isEditingWeight by mutableStateOf(false)

    // ── Slot ────────────────────────────────────────────────────────────────

    var slot by mutableStateOf(initialSlot)
        private set

    /**
     * The title's slot menu (decision 13): which slot of the day the screen shows and adds to. It moves nothing:
     * what is already there stays where it is.
     */
    fun chooseSlot(candidate: MealSlot) {
        slot = candidate
        // The food being replaced belongs to the meal the screen has just left.
        if (review?.replacing != null) stopReplacing()
    }

    // ── The strip of the last add ───────────────────────────────────────────

    /** Meal mode: the last add, at the top of the collapsed slot bar ([LastAdd]). */
    val lastAdd = LastAdd(live)

    // ── Totals ──────────────────────────────────────────────────────────────

    /** The server's per-row answer for the meal as it stands, aligned with [items]; null until the first. */
    var results by mutableStateOf<List<NutritionalProfile>?>(null)
    var isComputingTotals by mutableStateOf(false)
    /** A failed total, with "Réessayer". */
    var errorMessage by mutableStateOf<String?>(null)
    /** Bumped by "Réessayer" to ask again for the same rows. */
    var totalsAttempt by mutableIntStateOf(0)
    /** Each row's last server answer, by row id, so a pure quantity change is rescaled without a request. */
    val profileCache = mutableStateMapOf<String, ProfileBaseline>()
    /** Guards a double save: a double tap landing before recomposition would write the dish twice. */
    var hasSaved by mutableStateOf(false)

    fun isUnavailable(row: MealIngredient): Boolean =
        row.id in unavailableRowIds || profileCache[row.id]?.profile?.available == false

    /** A row's energy from the meal's last answer, for the tray. Null while the answer does not line up. */
    fun rowKcal(id: String): Double? = answerFor(id)?.let { Macros.of(it).energyKcal }

    /** Whether the server answered a row without its energy, protein, fat or carbohydrate ("Données incomplètes"). */
    fun isRowIncomplete(id: String): Boolean {
        val row = items.firstOrNull { it.id == id } ?: return false
        if (row.isQuickAddRow) return false
        return answerFor(id)?.let { it.available && Macros.of(it).isIncomplete } ?: false
    }

    private fun answerFor(id: String): NutritionalProfile? {
        val current = results ?: return null
        if (current.size != items.size) return null
        return current.getOrNull(items.indexOfFirst { it.id == id })
    }

    /** A dish group's energy, the sum of its rows' answers. */
    fun groupKcal(group: DishGroup): NutrientSum? {
        val current = results ?: return null
        if (current.size != items.size) return null
        return nutrientSum(items.zip(current).filter { (row, _) -> row.id in group.base }.map { Macros.of(it.second).energyKcal })
    }

    // ── Adding ──────────────────────────────────────────────────────────────

    /**
     * Rows going in, as one action: in meal mode written into the slot at once (one undo), in dish mode added to
     * the draft.
     *
     * [food] is the food of "À vérifier" they come from; while another is searched for one ([searchOther]), any add
     * answers for it.
     */
    fun put(rows: List<MealIngredient>, food: ReviewFood? = null) {
        if (rows.isEmpty()) return
        val slotSink = live
        if (slotSink == null) {
            items.addAll(rows)
            return
        }
        val meal = CaptureMeal(slot, slotSink.day)
        val reviewed = food ?: review?.replacing
        // A capture's food is dated at the capture when that is in this meal.
        val capture = reviewed?.let { review?.entry(it.captureId) }?.takeIf { it.filedMeal() == meal }
        val patch = slotSink.add(rows, meal, capture?.mealTime()) ?: return
        lastAdd.added(patch)
        if (reviewed != null) {
            if (review?.replacing != null) type("")
            review?.finish(reviewed)
        }
    }

    // ── À vérifier ──────────────────────────────────────────────────────────

    /** The meal and day the screen is on, which the captures made here keep. Null in dish mode. */
    val captureMeal: CaptureMeal? get() = live?.let { CaptureMeal(slot, it.day) }

    /**
     * Takes a ready capture's foods: the ones the app is sure of go at once into the capture's own meal, as one
     * action, even if the screen shows another by now (the strip and its "Annuler" are then not shown). The others,
     * and the one the person has opened or is replacing meanwhile, wait under "À vérifier".
     */
    suspend fun takeCapture(captureId: String, lang: String) {
        val review = review ?: return
        val sure = review.take(captureId, lang).filter { it.id != review.openId && it.id != review.replacing?.id }
        val entry = review.entry(captureId) ?: return
        if (sure.isEmpty()) return
        val meal = entry.filedMeal()
        val patch = live?.add?.invoke(sure.mapNotNull { it.row }, meal, entry.mealTime()) ?: return
        review.remember(
            sure.map { food ->
                val row = food.row
                AddedFood(food.id, meal, entry.isPhoto, usualQuantity = row?.quantity?.takeIf { food.isUsualPortion })
            },
        )
        if (meal == captureMeal) lastAdd.added(patch)
        sure.forEach(review::finish)
    }

    /** Bumped to give the search field the keyboard. */
    var searchFocusRequest by mutableIntStateOf(0)
        private set

    /** "Chercher un autre aliment": the search opens on what was said, and what is added next takes its place. */
    fun searchOther(food: ReviewFood) {
        review?.replacing = food
        type(food.item.rawText)
        searchFocusRequest++
    }

    fun stopReplacing() {
        review?.replacing = null
        type("")
    }

    /**
     * A result's "+": the food goes in at once with its usual portion, and the "+" turns into a tick. The
     * search stays as it is, so several foods of one search are added one tap each. A recipe unpacks into
     * its components.
     */
    fun add(suggestion: IngredientSuggestion): List<MealIngredient> {
        val replaced = review?.replacing
        // Chosen for a dictated food: it takes the quantity and the cooking that were said.
        val rows =
            if (replaced == null || suggestion.isRecipe) rowsFor(suggestion)
            else listOf(suggestion.spokenMealRow(replaced.item, UUID.randomUUID().toString()).row)
        if (suggestion.isRecipe) batches[recipeKey(suggestion.ingredientId)] = rows.map { it.id }
        put(rows)
        return rows
    }

    /** A past food, as it was last logged (same quantity, cooking and state). */
    fun addRecent(food: RecentFood) {
        put(listOf(food.item.asMealIngredient()))
    }

    /** A favourite, with the portion it was starred with. */
    fun addFavourite(food: FavouriteFood) {
        put(listOf(food.asMealItem().asMealIngredient()))
    }

    /** A typed "350" (the field) or "Saisie rapide" (the menu): an energy figure with no food behind it. */
    fun addQuickAdd(kcal: Int, fromQuery: Boolean) {
        put(listOf(quickAddRow(kcal.toDouble(), id = UUID.randomUUID().toString())))
        if (fromQuery) type("")
    }

    /**
     * One portion of the dish. In meal mode its foods go into the slot, one record each, as one action; in dish
     * mode it is folded into one group the tray rescales (½ · 1 · 1½ · 2).
     */
    fun apply(dish: Dish, store: MealShortcutsStore) {
        if (live == null) {
            dishes.apply(dish, store)
            return
        }
        val rows = applyDish(dish)?.second ?: return
        batches[dishKey(dish.id)] = rows.map { it.id }
        put(rows)
        store.markUsed(dish.id)
    }

    /** Removing a row also forgets its server answer and its place in a dish. */
    fun remove(id: String) {
        dishes.removeRow(id)
        profileCache.remove(id)
        unavailableRowIds.remove(id)
    }

    fun removeGroup(group: DishGroup) {
        dishes.removeGroup(group)
        group.base.keys.forEach {
            profileCache.remove(it)
            unavailableRowIds.remove(it)
        }
    }

    // ── Dish mode ───────────────────────────────────────────────────────────

    /** The title in dish mode: the dish's name, or "Nouveau plat". */
    val dishTitle: String get() = dishName ?: Strings.active.dishesNew

    /** The pulled-up tray's heading: "Mon déjeuner", or the dish's title in dish mode. */
    val trayHeading: String get() = if (mode.isDish) dishTitle else Strings.active.trayTitle(slot)

    /** The collapsed slot bar's first line: "Déjeuner · 3 aliments". */
    val traySummary: String get() = Strings.active.let { it.addScreenTraySummary(slot = it.mealSlotName(slot), count = trayCount) }

    /** The meal's foods as a dish keeps them: quick adds have no food and are left out. */
    val dishItems: List<DishItem> get() = items.filterNot { it.isQuickAddRow }.map(DishItem::of)

    /**
     * The whole energy of those foods from the API's last answer, when it is in and covers them all, so a dish
     * saved from here shows its kcal per portion at once.
     */
    val answeredKcalTotal: NutrientSum?
        get() {
            val current = results ?: return null
            if (current.size != items.size || hasNoCountableResult(current)) return null
            return DishNutrition.kcalTotal(items.zip(current).filterNot { it.first.isQuickAddRow }.map { it.second })
        }

    // ── Ticks and stars ─────────────────────────────────────────────────────

    /** The ids of what the tray holds now: the slot's foods, or the dish's rows. */
    private val trayRowIds: List<String>
        get() = if (live != null) slotFoods.map { it.item.id } else items.map { it.id }

    private val trayIngredientIds: List<String>
        get() = if (live != null) slotFoods.mapNotNull { it.item.ingredientId } else items.map { it.ingredientId }

    /**
     * Whether a result is in the slot (or the dish) now: its "+" shows as a tick. Never while a food is searched for
     * a dictated one: a food the meal already has can be the answer.
     */
    fun isAdded(suggestion: IngredientSuggestion): Boolean =
        if (review?.replacing != null) false
        else if (suggestion.isRecipe) isBatchIn(recipeKey(suggestion.ingredientId))
        else isInMeal(suggestion.ingredientId, trayIngredientIds)

    fun isAdded(item: MealItem): Boolean =
        review?.replacing == null && item.ingredientId?.let { isInMeal(it, trayIngredientIds) } ?: false

    /** Whether a dish's "+" shows as a tick: one of its foods is in the slot, or it is applied to the dish. */
    fun isDishAdded(dishId: String): Boolean = if (live == null) dishes.isApplied(dishId) else isBatchIn(dishKey(dishId))

    private fun isBatchIn(key: String): Boolean {
        val ids = batches[key] ?: return false
        val present = trayRowIds.toSet()
        return ids.any { it in present }
    }

    /**
     * A tap on a ticked row: in meal mode the slot's latest food with that ingredient is loaded into the strip
     * (proposal E: its cooking, report and delete are on the meal's page); in dish mode the dish's latest row with
     * it opens in the pulled-up tray.
     */
    fun openAdded(ingredientId: String) {
        if (live != null) {
            val foods = slotFoods
            val index = foodToOpen(ingredientId, foods.map { it.item.ingredientId }) ?: return
            lastAdd.loaded(foods[index].item.id)
        } else {
            val index = foodToOpen(ingredientId, items.map { it.ingredientId }) ?: return
            tray = MealTray(isExpanded = true, openRow = items[index].id)
        }
    }

    /** A catalogue result as a favourite: the row its "+" would add. Null for a recipe (several foods). */
    fun favourite(suggestion: IngredientSuggestion): FavouriteFood? =
        if (suggestion.isRecipe) null else favouriteOf(suggestion.asMealRow(id = "favourite").asMealItem())

    private companion object {
        fun recipeKey(id: String) = "recipe:$id"
        fun dishKey(id: String) = "dish:$id"
    }
}
