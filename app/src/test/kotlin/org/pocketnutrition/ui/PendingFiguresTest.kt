// SPDX-License-Identifier: MPL-2.0
package org.pocketnutrition.ui

import androidx.compose.material3.SnackbarHostState
import java.io.File
import java.nio.file.Files
import java.time.ZoneOffset
import java.util.UUID
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.cancelChildren
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.yield
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.pocketnutrition.api.ApiException
import org.pocketnutrition.api.FoodItemRequest
import org.pocketnutrition.api.NutritionalProfile
import org.pocketnutrition.core.MealSlot
import org.pocketnutrition.model.JournalStore
import org.pocketnutrition.model.MealItem
import org.pocketnutrition.model.PendingReason
import org.pocketnutrition.model.PendingRetry.Phase
import org.pocketnutrition.model.isAwaitingFigures
import org.pocketnutrition.model.slotFoods

/**
 * Pending foods asked again every 30 s while the app is in front (website#212), against a real journal file, a
 * fake `POST /nutrition` and a fake clock whose timer fires only when the test says so: a food added offline is
 * computed when the timer fires once the network is back, without leaving the app; "Réessayer" never overlaps an
 * attempt; a 4xx writes the food unavailable; a 5xx waits as "Serveur injoignable".
 */
class PendingFiguresTest {

    private val zone = ZoneOffset.UTC
    private val directory: File = Files.createTempDirectory("pending-figures").toFile()
    private val store = JournalStore(File(directory, "journal.json"))

    /** 2026-12-02 12:30 UTC. */
    private var clock = 1_796_215_800_000L

    private var server: suspend (List<FoodItemRequest>) -> List<NutritionalProfile> = { requests -> requests.map(::profile) }
    private val requests = mutableListOf<List<FoodItemRequest>>()

    /** The timer's wait: returns when the test fires it. */
    private val timer = Channel<Unit>(Channel.UNLIMITED)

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
        now = { clock },
        zone = { zone },
        wait = { timer.receive() },
    )

    private fun profile(request: FoodItemRequest) = NutritionalProfile(
        name = request.name.orEmpty(), quantity = request.quantity, unit = request.unit, cookingMethod = request.cookingMethod,
        measuredState = request.measuredState, energyKcal = request.quantity * 2, proteinG = 1.0, fatG = 2.0, carbohydratesG = 3.0,
    )

    private fun food(label: String) = MealItem(
        id = UUID.randomUUID().toString(), ingredientId = label, label = label, quantityG = 100.0, cookingMethod = "raw",
        measuredState = "raw",
    )

    private fun scenario(block: suspend CoroutineScope.(SlotFoodActions) -> Unit) = runBlocking {
        block(actions())
        coroutineContext.cancelChildren()
    }

    private suspend fun settle() = repeat(SETTLE_ROUNDS) { yield() }

    /** 30 s pass and the timer fires. */
    private suspend fun timerFires() {
        clock += INTERVAL_MS
        timer.send(Unit)
        settle()
    }

    @Test
    fun `a food added offline waits offline, and is computed when the timer fires once the network is back`() = scenario { actions ->
        actions.pending.start()
        server = { throw ApiException.Offline }
        actions.add(listOf(food("riz")), MealSlot.LUNCH, clock, offersUndo = false)
        settle()
        assertEquals(Phase.Waiting(PendingReason.OFFLINE, clock + INTERVAL_MS), actions.pending.phase)
        assertEquals(FoodFigures.TO_COMPUTE, actions.figuresOf(slotFoods(store.meals, MealSlot.LUNCH, zone).single()))

        // Still offline at the first tick: one more request, 30 s more.
        timerFires()
        assertEquals(2, requests.size)
        assertEquals(Phase.Waiting(PendingReason.OFFLINE, clock + INTERVAL_MS), actions.pending.phase)

        server = { body -> body.map(::profile) }
        timerFires()
        assertEquals(3, requests.size)
        assertFalse(store.meals.single().isPending)
        assertEquals(200.0, store.meals.single().totals.energyKcal, 0.0)
        assertEquals(Phase.Idle, actions.pending.phase)
    }

    @Test
    fun `Reessayer during an attempt does nothing`() = scenario { actions ->
        server = { throw ApiException.Offline }
        actions.add(listOf(food("riz")), MealSlot.LUNCH, clock, offersUndo = false)
        settle()
        val gate = CompletableDeferred<Unit>()
        server = { body ->
            gate.await()
            body.map(::profile)
        }
        actions.pending.retryNow()
        settle()
        assertEquals(Phase.Attempting, actions.pending.phase)
        actions.pending.retryNow()
        actions.pending.retryNow()
        settle()
        assertEquals(2, requests.size)

        gate.complete(Unit)
        settle()
        assertEquals(Phase.Idle, actions.pending.phase)
        assertFalse(store.meals.single().isPending)
    }

    @Test
    fun `Reessayer restarts the countdown from the attempt's end`() = scenario { actions ->
        server = { throw ApiException.Unreachable }
        actions.add(listOf(food("riz")), MealSlot.LUNCH, clock, offersUndo = false)
        settle()
        clock += 10_000
        actions.pending.retryNow()
        settle()
        assertEquals(Phase.Waiting(PendingReason.UNREACHABLE, clock + INTERVAL_MS), actions.pending.phase)
    }

    @Test
    fun `a 400 writes the food unavailable and leaves the retries idle`() = scenario { actions ->
        actions.pending.start()
        server = { throw ApiException.BadStatus(400) }
        actions.add(listOf(food("riz")), MealSlot.LUNCH, clock, offersUndo = false)
        settle()
        val meal = store.meals.single()
        assertFalse(meal.isPending)
        assertFalse(meal.isAwaitingFigures)
        assertFalse(meal.items.single().available)
        assertEquals(Phase.Idle, actions.pending.phase)
        assertEquals(1, requests.size)
    }

    @Test
    fun `a 503 waits as unreachable`() = scenario { actions ->
        server = { throw ApiException.BadStatus(503) }
        actions.add(listOf(food("riz")), MealSlot.LUNCH, clock, offersUndo = false)
        settle()
        assertEquals(Phase.Waiting(PendingReason.UNREACHABLE, clock + INTERVAL_MS), actions.pending.phase)
        assertTrue(store.meals.single().isAwaitingFigures)
    }

    @Test
    fun `a failure that is not the API's own counts as unreachable`() = scenario { actions ->
        server = { throw IllegalStateException("decoder") }
        actions.add(listOf(food("riz")), MealSlot.LUNCH, clock, offersUndo = false)
        settle()
        assertEquals(Phase.Waiting(PendingReason.UNREACHABLE, clock + INTERVAL_MS), actions.pending.phase)
    }

    @Test
    fun `deleting the last pending food stops the countdown`() = scenario { actions ->
        server = { throw ApiException.Offline }
        actions.add(listOf(food("riz")), MealSlot.LUNCH, clock, offersUndo = false)
        settle()
        actions.delete(store.meals.single().items.single().id)
        settle()
        assertTrue(store.meals.isEmpty())
        assertEquals(Phase.Idle, actions.pending.phase)
    }

    @Test
    fun `no timed attempt while the app is not in front, and one at once on its return`() = scenario { actions ->
        actions.pending.start()
        server = { throw ApiException.Offline }
        actions.add(listOf(food("riz")), MealSlot.LUNCH, clock, offersUndo = false)
        settle()
        actions.pending.stop()
        server = { body -> body.map(::profile) }
        timerFires()
        assertEquals(1, requests.size)
        assertTrue(store.meals.single().isPending)

        actions.pending.start()
        settle()
        assertFalse(store.meals.single().isPending)
        assertEquals(Phase.Idle, actions.pending.phase)
    }

    private companion object {
        const val SETTLE_ROUNDS = 20
        const val INTERVAL_MS = 30_000L
    }
}
