// SPDX-License-Identifier: MPL-2.0
package org.pocketnutrition.ui

import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.util.UUID
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import org.pocketnutrition.api.ApiException
import org.pocketnutrition.api.FoodItemRequest
import org.pocketnutrition.api.NutritionalProfile
import org.pocketnutrition.api.PocketNutritionApi
import org.pocketnutrition.core.MealIngredient
import org.pocketnutrition.core.MealSlot
import org.pocketnutrition.model.FoodAnswer
import org.pocketnutrition.model.JournalPatch
import org.pocketnutrition.model.JournalStore
import org.pocketnutrition.model.MealItem
import org.pocketnutrition.model.SavedMeal
import org.pocketnutrition.model.SlotFood
import org.pocketnutrition.model.YesterdayOffer
import org.pocketnutrition.model.addingFoods
import org.pocketnutrition.model.answering
import org.pocketnutrition.model.asMealIngredient
import org.pocketnutrition.model.asMealItem
import org.pocketnutrition.model.copyingMeals
import org.pocketnutrition.model.editingFood
import org.pocketnutrition.model.isAwaitingFigures
import org.pocketnutrition.model.mealHolding
import org.pocketnutrition.model.removingFood
import org.pocketnutrition.model.requestedFoods
import org.pocketnutrition.model.sameAsYesterday
import org.pocketnutrition.model.slotTime
import org.pocketnutrition.model.undoing

/** Where a food's figures stand: its row's kcal, "calcul…", or a cloud and "à calculer". */
internal enum class FoodFigures {
    /** Known: the row shows its kcal. */
    COMPUTED,

    /** A change waits for its debounce or for `POST /nutrition` ("calcul…"). */
    COMPUTING,

    /** Saved without its figures, the server out of reach: asked again every 30 s while the app is in front ("à calculer"). */
    TO_COMPUTE,
}

/** Where the food sheet's last change stands, after its P/G/L line. */
internal sealed interface FoodSheetStatus {
    /** Nothing pending: what the sheet shows is what the journal holds ("enregistré"). */
    data object Saved : FoodSheetStatus
    data object Computing : FoodSheetStatus
    data object ToCompute : FoodSheetStatus
    /** A change that needs the server first (an older meal without per-food figures) failed: nothing was written. */
    data class Failed(val message: String) : FoodSheetStatus
}

/**
 * What the person does to the foods of a slot, on Aujourd'hui, in the Journal and in the add screen (website#201):
 * add foods, open a food's sheet, change its portion or cooking, delete it with "Annuler", and copy a slot of
 * yesterday into an empty one. Each action goes through the rules of `SlotFoods.kt` (shared with iOS) and lands in
 * the journal at once; a record whose figures changed is written `pending` and computed by `POST /nutrition` right
 * after, or later by [pending]'s retries when the server could not be reached.
 *
 * One instance for the app, with the app's [scope]: closing the sheet, the add screen or switching tab never
 * cancels a request whose answer is still to be written, and the snackbars live in the one [snackbar] host
 * whichever screen shows it.
 */
internal class SlotFoodActions(
    private val store: JournalStore,
    private val scope: CoroutineScope,
    val snackbar: SnackbarHostState,
    private val analyse: suspend (List<FoodItemRequest>) -> List<NutritionalProfile> = { PocketNutritionApi.analyse(it) },
    private val now: () -> Long = System::currentTimeMillis,
    private val newId: () -> String = { UUID.randomUUID().toString() },
    private val zone: () -> ZoneId = ZoneId::systemDefault,
    wait: suspend (Long) -> Unit = { delay(it) },
) {
    /** The pending records' figures and their retries: the line under a slot reads it (website#212). */
    val pending = PendingFigures(store, scope, analyse, now, wait)

    /** The food whose sheet is open, by its item id: the sheet follows it across a split out of an older meal. */
    var openItemId by mutableStateOf<String?>(null)
        private set

    /** The open food as the sheet edits it; ahead of the journal until its debounce ends. */
    var editingRow by mutableStateOf<MealIngredient?>(null)
        private set

    /** Why the open food's last change could not be written, if it could not. */
    private var failure by mutableStateOf<String?>(null)

    /** Records whose figures `POST /nutrition` is computing now: never two requests for one record. */
    val computing: Set<String> get() = pending.computing

    /** Foods whose sheet change waits for its debounce. */
    private var debouncing by mutableStateOf(emptySet<String>())

    /** One debounced save per food, so editing another food never drops the first one's change. */
    private val editJobs = mutableMapOf<String, Job>()
    private var snackbarJob: Job? = null

    // ── Figures ─────────────────────────────────────────────────────────────

    /** Where [food]'s figures stand, for its row. */
    fun figuresOf(food: SlotFood): FoodFigures = when {
        food.item.id in debouncing -> FoodFigures.COMPUTING
        !food.isAwaitingFigures -> FoodFigures.COMPUTED
        food.mealId in computing -> FoodFigures.COMPUTING
        else -> FoodFigures.TO_COMPUTE
    }

    // ── Adding ──────────────────────────────────────────────────────────────

    /**
     * Foods put into [slot] at once, one record each, dated from [savedAtEpochMs] (the add screen's day and slot,
     * a capture's time), their figures asked right after. Then "« Riz » ajouté · Annuler" or "N aliments ajoutés ·
     * Annuler" for 5 s, one undo for the whole action, unless [offersUndo] is false: the add screen carries its own
     * "Annuler" in the slot bar's strip (website#211) and hands the returned patch back to [undoAdd].
     */
    fun add(items: List<MealItem>, slot: MealSlot, savedAtEpochMs: Long, offersUndo: Boolean = true): JournalPatch? {
        if (items.isEmpty()) return null
        val patch = addingFoods(items, slot, savedAtEpochMs, now(), newId)
        store.commitPatch(patch)
        if (offersUndo) {
            val strings = Strings.active
            val message = items.singleOrNull()?.let { strings.slotFoodAdded(it.label) } ?: strings.slotFoodsAdded(items.size)
            offerUndo(message) { undoAdd(patch) }
        }
        pending.compute(patch.toCompute)
        return patch
    }

    /**
     * Takes back the foods [patch] added, whatever their sheet or the strip changed since: an edit keeps a food's
     * record, so deleting the records the add created deletes them. A change still waiting for its debounce goes
     * with them.
     */
    fun undoAdd(patch: JournalPatch) {
        val itemIds = patch.upserts.flatMap { meal -> meal.items.map { it.id } }
        itemIds.forEach { id ->
            editJobs.remove(id)?.cancel()
            if (openItemId == id) close()
        }
        debouncing = debouncing - itemIds.toSet()
        commitAndCompute(undoing(patch, emptyList(), now()))
    }

    // ── The sheet ───────────────────────────────────────────────────────────

    /** The open food and the meal holding it, while both are still in the journal. */
    fun openFood(): Pair<SavedMeal, MealItem>? {
        val id = openItemId ?: return null
        val meal = mealHolding(id, store.meals) ?: return null
        return meal to (meal.items.firstOrNull { it.id == id } ?: return null)
    }

    fun open(itemId: String) {
        val item = mealHolding(itemId, store.meals)?.items?.firstOrNull { it.id == itemId } ?: return
        openItemId = itemId
        editingRow = if (item.isQuickAdd) null else item.asMealIngredient(id = item.id)
        failure = null
    }

    /** "OK", a swipe down or back: the sheet goes, a change still being saved is not dropped. */
    fun close() {
        openItemId = null
        editingRow = null
    }

    /** Where the open food's last change stands, for the sheet's status line. */
    fun sheetStatus(meal: SavedMeal, item: MealItem): FoodSheetStatus {
        failure?.let { return FoodSheetStatus.Failed(it) }
        return when (figuresOf(SlotFood(meal.id, item, isAwaitingFigures(item, meal)))) {
            FoodFigures.COMPUTED -> FoodSheetStatus.Saved
            FoodFigures.COMPUTING -> FoodSheetStatus.Computing
            FoodFigures.TO_COMPUTE -> FoodSheetStatus.ToCompute
        }
    }

    /** A portion or cooking change in the sheet: written 400 ms after the last one, then computed. */
    fun change(row: MealIngredient) {
        val itemId = openItemId ?: return
        editingRow = row
        failure = null
        edit(itemId, row)
    }

    /**
     * A portion change to the food [itemId], from its sheet or the add screen's strip (website#211): one writer for
     * both, written 400 ms after the last change, then computed.
     */
    fun edit(itemId: String, row: MealIngredient) {
        debouncing = debouncing + itemId
        editJobs.remove(itemId)?.cancel()
        editJobs[itemId] = scope.launch {
            val job = currentCoroutineContext()[Job]
            try {
                delay(EDIT_DEBOUNCE_MS)
                saveEdit(itemId, row)
            } finally {
                if (editJobs[itemId] === job) {
                    editJobs.remove(itemId)
                    debouncing = debouncing - itemId
                }
            }
        }
    }

    /**
     * The edited food written `pending` without figures (its own record, split out of an older meal if need be),
     * then computed. An older meal without per-food figures is asked first and written only with the answer.
     */
    private suspend fun saveEdit(itemId: String, row: MealIngredient) {
        val meal = mealHolding(itemId, store.meals) ?: return
        val edited = row.asMealItem().copy(id = itemId)
        val patch = editingFood(edited, meal, now(), newId(), zone()) ?: return
        if (patch.isExact) {
            commitAndCompute(patch)
        } else {
            askThenCommit(patch, listOf(meal)) { report(itemId, it) }
        }
    }

    /** A swipe, TalkBack's "Supprimer" or the sheet's "Supprimer l'aliment": the food goes, "Annuler" for 5 s. */
    fun delete(itemId: String) {
        val meal = mealHolding(itemId, store.meals) ?: return
        val label = meal.items.firstOrNull { it.id == itemId }?.label ?: return
        if (openItemId == itemId) close()
        editJobs.remove(itemId)?.cancel()
        debouncing = debouncing - itemId
        val patch = removingFood(itemId, meal, now()) ?: return
        write(patch, listOf(meal), onFailure = ::showMessage) { written ->
            offerUndo(Strings.active.slotFoodDeleted(label)) { commitAndCompute(undoing(written, listOf(meal), now())) }
        }
    }

    // ── The same as yesterday ───────────────────────────────────────────────

    /**
     * One line of the offer on Aujourd'hui's empty [slot] ("J'ai mangé la même chose qu'hier", "Comme hier midi",
     * "Comme hier soir"): yesterday's meals of [source] copied into today's [slot] at once, with the same figures,
     * then "N aliments ajoutés · Annuler".
     */
    fun copyYesterday(slot: MealSlot, source: MealSlot) {
        val offer = yesterdayOffers(slot).firstOrNull { it.source == source } ?: return
        val zone = zone()
        val nowMs = now()
        val copies = copyingMeals(offer.meals, slot, slotTime(slot, today(zone), nowMs, zone), nowMs, newId)
        val patch = JournalPatch(upserts = copies)
        commitAndCompute(patch)
        offerUndo(Strings.active.slotFoodsAdded(copies.sumOf { it.items.size })) {
            store.commitPatch(undoing(patch, emptyList(), now()))
        }
    }

    /** What Aujourd'hui's empty [slot] offers from yesterday, one line per source slot; empty when not offered. */
    fun yesterdayOffers(slot: MealSlot): List<YesterdayOffer> {
        val zone = zone()
        val today = today(zone)
        return sameAsYesterday(mealsOn(today), mealsOn(today.minusDays(1)), slot, zone)
    }

    private fun today(zone: ZoneId): LocalDate = Instant.ofEpochMilli(now()).atZone(zone).toLocalDate()

    private fun mealsOn(day: LocalDate): List<SavedMeal> =
        store.meals.filter { Instant.ofEpochMilli(it.savedAtEpochMs).atZone(zone()).toLocalDate() == day }

    // ── Writing ─────────────────────────────────────────────────────────────

    /**
     * Writes [patch]. An exact one goes in at once and its pending records are computed after; one whose totals
     * are not known (a meal saved before per-food figures) is asked first and written only with the answer,
     * unless [originals] changed meanwhile. [onWritten] gets what was written.
     */
    private fun write(
        patch: JournalPatch,
        originals: List<SavedMeal>,
        onFailure: (String) -> Unit,
        onWritten: (JournalPatch) -> Unit = {},
    ) {
        if (patch.isExact) {
            commitAndCompute(patch)
            onWritten(patch)
            return
        }
        scope.launch { askThenCommit(patch, originals, onFailure)?.let(onWritten) }
    }

    private fun commitAndCompute(patch: JournalPatch) {
        store.commitPatch(patch)
        pending.compute(patch.toCompute)
    }

    /** [patch] with the server's answer for each of its pending records, written if [originals] are unchanged. */
    private suspend fun askThenCommit(
        patch: JournalPatch,
        originals: List<SavedMeal>,
        onFailure: (String) -> Unit,
    ): JournalPatch? {
        val answered = patch.upserts.map { meal -> if (!meal.isPending) meal else ask(meal, onFailure) ?: return null }
        if (originals.any { store.find(it.id) != it }) return null
        val written = patch.copy(upserts = answered, isExact = true)
        store.commitPatch(written)
        return written
    }

    /** [meal] with the server's answer for its foods, or null (and [onFailure] with why) when there is none. */
    private suspend fun ask(meal: SavedMeal, onFailure: (String) -> Unit): SavedMeal? {
        val requested = requestedFoods(meal)
        val profiles = try {
            if (requested.isEmpty()) emptyList() else analyse(requested.map { it.asRequest() })
        } catch (cancellation: CancellationException) {
            throw cancellation
        } catch (failure: Exception) {
            onFailure(Strings.active.error(Strings.active.failureText(failure).orEmpty()))
            return null
        }
        val answered = answering(meal, profiles.map(FoodAnswer::of), now())
        if (answered == null) onFailure(Strings.active.error(Strings.active.apiError(ApiException.Malformed)))
        return answered
    }

    /** The sheet shows a food's failure only while that food is the one open. */
    private fun report(itemId: String, message: String) {
        if (openItemId == itemId) failure = message
    }

    /**
     * "« Haricots verts » supprimé · Annuler", for [windowMs] (null: until the returned job is cancelled); a newer
     * snackbar replaces it. [onClosed] runs when it goes without "Annuler": timed out, replaced or cancelled. The
     * dictation's "Dictée envoyée" shares it, so one snackbar shows at a time (website#202).
     */
    fun offerUndo(message: String, windowMs: Long? = UNDO_WINDOW_MS, onClosed: () -> Unit = {}, undo: () -> Unit): Job {
        snackbarJob?.cancel()
        return scope.launch {
            var undone = false
            try {
                val show = suspend {
                    snackbar.showSnackbar(message, actionLabel = Strings.active.SLOT_FOOD_UNDO, duration = SnackbarDuration.Indefinite)
                }
                val result = if (windowMs == null) show() else withTimeoutOrNull(windowMs) { show() }
                undone = result == SnackbarResult.ActionPerformed
            } finally {
                if (undone) undo() else onClosed()
            }
        }.also { snackbarJob = it }
    }

    /** A plain message, for [durationMs] (null: the platform's short duration); a newer snackbar replaces it. */
    fun showMessage(message: String, durationMs: Long? = null) {
        snackbarJob?.cancel()
        snackbarJob = scope.launch {
            if (durationMs == null) {
                snackbar.showSnackbar(message, duration = SnackbarDuration.Short)
            } else {
                withTimeoutOrNull(durationMs) { snackbar.showSnackbar(message, duration = SnackbarDuration.Indefinite) }
            }
        }
    }

    /** Writes [patch]; a delete or an undo that leaves nothing pending stops the retries' countdown. */
    private fun JournalStore.commitPatch(patch: JournalPatch) {
        commit(patch.upserts, patch.deletes)
        pending.settle()
    }

    private companion object {
        /** As the add screen's total: a burst of steps costs one request. */
        const val EDIT_DEBOUNCE_MS = 400L
        const val UNDO_WINDOW_MS = 5_000L
    }
}
