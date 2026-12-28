// SPDX-License-Identifier: MPL-2.0
package org.pocketnutrition.ui

import androidx.compose.material3.SnackbarHostState
import java.io.File
import java.nio.file.Files
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import java.util.UUID
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.cancelChildren
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.yield
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.pocketnutrition.api.ApiException
import org.pocketnutrition.api.FoodItemRequest
import org.pocketnutrition.api.NutritionalProfile
import org.pocketnutrition.core.MealSlot
import org.pocketnutrition.model.JournalStore
import org.pocketnutrition.model.MealItem
import org.pocketnutrition.model.SlotFood
import org.pocketnutrition.model.asMealIngredient
import org.pocketnutrition.model.SavedMeal
import org.pocketnutrition.model.isAwaitingFigures
import org.pocketnutrition.model.slotFoods
import org.pocketnutrition.model.slotTime

/**
 * The app's one writer of slot foods, against a real journal file and a fake
 * `POST /nutrition`: an add lands at once in the day and slot it was made for, `pending` until the server
 * answers; offline it stays "à calculer" and is computed on the next attempt; an answer to a record that
 * changed meanwhile is not written; and one record is never computed twice at once.
 */
class SlotFoodActionsTest {

    private val zone = ZoneOffset.UTC
    private val directory: File = Files.createTempDirectory("slot-food-actions").toFile()
    private val store = JournalStore(File(directory, "journal.json"))

    /** 2026-12-02 12:30 UTC, a Wednesday. */
    private val now = 1_796_215_800_000L

    /** What the fake server does with the next request; every request it receives is kept. */
    private var server: suspend (List<FoodItemRequest>) -> List<NutritionalProfile> = { requests -> requests.map(::profile) }
    private val requests = mutableListOf<List<FoodItemRequest>>()

    @After
    fun cleanUp() {
        directory.deleteRecursively()
    }

    private fun CoroutineScope.actions() = SlotFoodActions(
        store = store,
        scope = this,
        snackbar = SnackbarHostState(),
        analyse = { body ->
            requests += body
            server(body)
        },
        now = { now },
        zone = { zone },
    )

    private fun profile(request: FoodItemRequest) = NutritionalProfile(
        name = request.name.orEmpty(), quantity = request.quantity, unit = request.unit, cookingMethod = request.cookingMethod,
        measuredState = request.measuredState, energyKcal = request.quantity * 2, proteinG = 1.0, fatG = 2.0, carbohydratesG = 3.0,
    )

    private fun food(label: String, grams: Double = 100.0) = MealItem(
        id = UUID.randomUUID().toString(), ingredientId = label, label = label, quantityG = grams, cookingMethod = "raw",
        measuredState = "raw",
    )

    /** Runs [block], lets the launched work settle, then drops what is left (the snackbars' 5 s). */
    private fun scenario(block: suspend CoroutineScope.(SlotFoodActions) -> Unit) = runBlocking {
        block(actions())
        coroutineContext.cancelChildren()
    }

    private suspend fun settle() = repeat(SETTLE_ROUNDS) { yield() }

    private fun dayOf(meal: SavedMeal): LocalDate = Instant.ofEpochMilli(meal.savedAtEpochMs).atZone(zone).toLocalDate()

    @Test
    fun `adding from a past day's slot writes to that day`() = scenario { actions ->
        val monday = LocalDate.of(2026, 11, 30)
        actions.add(listOf(food("pain")), MealSlot.BREAKFAST, slotTime(MealSlot.BREAKFAST, monday, now, zone))
        settle()

        val meal = store.meals.single()
        assertEquals(monday, dayOf(meal))
        assertEquals(MealSlot.BREAKFAST, meal.effectiveSlot(zone))
        val foods = slotFoods(store.meals, MealSlot.BREAKFAST, zone)
        assertEquals(listOf("pain"), foods.map { it.item.label })
        // Computed right after: its own figures, no longer pending.
        assertFalse(meal.isPending)
        assertEquals(200.0, meal.items.single().macros?.energyKcal ?: 0.0, 0.0)
        assertEquals(FoodFigures.COMPUTED, actions.figuresOf(foods.single()))
    }

    @Test
    fun `an add made offline stays to compute, and is computed once the server answers again`() = scenario { actions ->
        server = { throw ApiException.Offline }
        actions.add(listOf(food("riz"), food("pomme")), MealSlot.LUNCH, now)
        settle()

        assertEquals(2, store.meals.size)
        // Left out of the day's and the slot's sums until computed: no "0 kcal", no "P 0 g".
        assertTrue(store.meals.all { it.isAwaitingFigures })
        val waiting = slotFoods(store.meals, MealSlot.LUNCH, zone)
        assertEquals(listOf(FoodFigures.TO_COMPUTE, FoodFigures.TO_COMPUTE), waiting.map(actions::figuresOf))
        // Not started (the app is not in front): one request per record, and nothing more.
        assertEquals(2, requests.size)

        server = { body -> body.map(::profile) }
        actions.pending.retryNow()
        settle()
        assertTrue(store.meals.none { it.isPending || it.isAwaitingFigures })
        assertEquals(400.0, store.meals.sumOf { it.totals.energyKcal!! }, 0.0)
    }

    @Test
    fun `Comme hier soir copies yesterday's Dîner into today's empty Déjeuner, with the same figures`() = scenario { actions ->
        val yesterday = LocalDate.of(2026, 12, 1)
        actions.add(listOf(food("riz")), MealSlot.LUNCH, slotTime(MealSlot.LUNCH, yesterday, now, zone))
        actions.add(listOf(food("pâtes"), food("courgette")), MealSlot.DINNER, slotTime(MealSlot.DINNER, yesterday, now, zone))
        settle()
        requests.clear()

        assertEquals(listOf(MealSlot.LUNCH, MealSlot.DINNER), actions.yesterdayOffers(MealSlot.LUNCH).map { it.source })
        actions.copyYesterday(MealSlot.LUNCH, MealSlot.DINNER)
        settle()

        val today = store.meals.filter { dayOf(it) == LocalDate.of(2026, 12, 2) }
        assertEquals(listOf("pâtes", "courgette"), slotFoods(today, MealSlot.LUNCH, zone).map { it.item.label })
        assertTrue(today.none { it.isPending } && requests.isEmpty())
        assertTrue(actions.yesterdayOffers(MealSlot.LUNCH).isEmpty())
    }

    @Test
    fun `undoing an add deletes what it wrote`() = scenario { actions ->
        actions.add(listOf(food("riz")), MealSlot.LUNCH, now)
        settle()
        assertEquals(1, store.meals.size)
        actions.snackbar.currentSnackbarData?.performAction()
        settle()
        assertTrue(store.meals.isEmpty())
    }

    @Test
    fun `an add from the add screen offers no snackbar, and its patch takes back exactly that add`() = scenario { actions ->
        val rice = requireNotNull(actions.add(listOf(food("riz")), MealSlot.LUNCH, now, offersUndo = false))
        actions.add(listOf(food("pomme")), MealSlot.LUNCH, now + 1_000, offersUndo = false)
        settle()
        assertNull(actions.snackbar.currentSnackbarData)
        assertEquals(2, store.meals.size)

        actions.undoAdd(rice)
        settle()
        assertEquals(listOf("pomme"), slotFoods(store.meals, MealSlot.LUNCH, zone).map { it.item.label })
    }

    @Test
    fun `the strip's portion goes through the editor's writer, and its undo still deletes the edited food`() = scenario { actions ->
        val patch = requireNotNull(actions.add(listOf(food("pizza", grams = 200.0)), MealSlot.LUNCH, now, offersUndo = false))
        settle()
        val item = store.meals.single().items.single()
        actions.edit(item.id, item.asMealIngredient(id = item.id).copy(quantity = 100.0, portionFactor = 0.0))
        delay(EDIT_SETTLE_MS)
        settle()
        val edited = store.meals.single().items.single()
        assertEquals(item.id, edited.id)
        assertEquals(100.0, edited.quantityG, 0.0)
        assertEquals(200.0, edited.macros?.energyKcal ?: 0.0, 0.0)

        actions.undoAdd(patch)
        settle()
        assertTrue(store.meals.isEmpty())
    }

    @Test
    fun `selecting the food already selected keeps its edit, and deleting it closes the editor`() = scenario { actions ->
        actions.add(listOf(food("pizza", grams = 200.0)), MealSlot.LUNCH, now, offersUndo = false)
        settle()
        val item = store.meals.single().items.single()
        actions.open(item.id)
        val edited = item.asMealIngredient(id = item.id).copy(quantity = 100.0, portionFactor = 0.0)
        actions.change(edited)
        actions.open(item.id)
        assertEquals(edited, actions.editingRow)
        actions.delete(item.id)
        settle()
        assertNull(actions.openItemId)
        assertTrue(store.meals.isEmpty())
    }

    @Test
    fun `undoing an add drops a portion change still waiting for its debounce`() = scenario { actions ->
        val patch = requireNotNull(actions.add(listOf(food("pizza", grams = 200.0)), MealSlot.LUNCH, now, offersUndo = false))
        settle()
        val item = store.meals.single().items.single()
        actions.edit(item.id, item.asMealIngredient(id = item.id).copy(quantity = 100.0, portionFactor = 0.0))
        actions.undoAdd(patch)
        delay(EDIT_SETTLE_MS)
        settle()
        assertTrue(store.meals.isEmpty())
        assertEquals(FoodFigures.COMPUTED, actions.figuresOf(SlotFood("gone", item)))
    }

    @Test
    fun `an answer to a record changed meanwhile is not written, and the record is asked again`() = scenario { actions ->
        val gate = CompletableDeferred<Unit>()
        var first = true
        server = { body ->
            if (first) {
                first = false
                gate.await()
            }
            body.map(::profile)
        }
        actions.add(listOf(food("riz", grams = 100.0)), MealSlot.LUNCH, now)
        settle()
        val record = store.meals.single()
        // Edited while the first request runs: the record is rewritten pending, 200 g, with a newer time.
        store.commit(listOf(record.copy(items = record.items.map { it.copy(quantityG = 200.0) }, updatedAtEpochMs = now + 1)), emptyList())
        gate.complete(Unit)
        settle()

        val computed = store.meals.single()
        assertFalse(computed.isPending)
        assertEquals(400.0, computed.totals.energyKcal!!, 0.0)
        assertEquals(listOf(100.0, 200.0), requests.map { it.single().quantity })
    }

    @Test
    fun `one record is never computed twice at once`() = scenario { actions ->
        val gate = CompletableDeferred<Unit>()
        server = { body ->
            gate.await()
            body.map(::profile)
        }
        actions.add(listOf(food("riz")), MealSlot.LUNCH, now)
        settle()
        val id = store.meals.single().id
        assertTrue(id in actions.computing)
        actions.pending.retryNow()
        actions.pending.retryNow()
        settle()
        assertEquals(1, requests.size)
        gate.complete(Unit)
        settle()
        assertNull(store.find(id)?.pending)
        assertNotNull(store.find(id)?.items?.single()?.macros)
    }

    private companion object {
        /** Enough turns of the event loop for an add, its request and its write. */
        const val SETTLE_ROUNDS = 20

        /** Past the 400 ms debounce of a portion change. */
        const val EDIT_SETTLE_MS = 500L
    }
}
