// SPDX-License-Identifier: MPL-2.0
package org.pocketnutrition.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.joinAll
import kotlinx.coroutines.launch
import org.pocketnutrition.api.ApiException
import org.pocketnutrition.api.FoodItemRequest
import org.pocketnutrition.api.NutritionalProfile
import org.pocketnutrition.model.FoodAnswer
import org.pocketnutrition.model.JournalStore
import org.pocketnutrition.model.Macros
import org.pocketnutrition.model.PendingOutcome
import org.pocketnutrition.model.PendingReason
import org.pocketnutrition.model.PendingRetry
import org.pocketnutrition.model.SavedMeal
import org.pocketnutrition.model.answering
import org.pocketnutrition.model.pendingOutcome
import org.pocketnutrition.model.requestedFoods

/**
 * The `pending` records' figures, asked from `POST /nutrition` (website#201 part C, website#212): right after an
 * add or an edit ([compute]), and again in attempts ([retryNow]) every 30 s while the app is in front ([start],
 * [stop]), at its return to the front, after any answer, and on "Réessayer". [PendingRetry] holds the rules; this
 * runs them. Nothing runs in the background and no network permission is needed: the error says whether the phone
 * is offline or the server unreachable ([pendingOutcome]).
 *
 * Owned by [SlotFoodActions], with the app's [scope]: never two requests for one record, never two attempts.
 */
internal class PendingFigures(
    private val store: JournalStore,
    private val scope: CoroutineScope,
    private val analyse: suspend (List<FoodItemRequest>) -> List<NutritionalProfile>,
    /** The clock, epoch milliseconds; the retry line counts down from it too. */
    val now: () -> Long,
    private val wait: suspend (Long) -> Unit = { delay(it) },
) {
    /** Records whose figures `POST /nutrition` is computing now: never two requests for one record. */
    var computing by mutableStateOf(emptySet<String>())
        private set

    /** Where the retries stand, for the line under a slot holding a food to compute. */
    var phase by mutableStateOf<PendingRetry.Phase>(PendingRetry.Phase.Idle)
        private set

    private val retry = PendingRetry()
    private var isInFront = false
    private var timer: Job? = null
    private var timerTarget: Long? = null

    /** The app came to the front: every pending record asked now, then every 30 s while one fails. */
    fun start() {
        isInFront = true
        retryNow()
        schedule()
    }

    /** The app left the front: no more timed attempts until [start]. Requests in flight still finish. */
    fun stop() {
        isInFront = false
        schedule()
    }

    /**
     * An attempt: every pending record asked, the countdown restarted from its end if one failed. Does nothing while
     * an attempt runs, so a timer, a return to the front and "Réessayer" never overlap.
     */
    fun retryNow() {
        if (!update { begin() }) return
        val jobs = launch(store.meals.filter { it.isPending }.map { it.id })
        if (jobs.isEmpty()) {
            update { end(now()) }
            return
        }
        scope.launch {
            jobs.joinAll()
            update { end(now()) }
        }
    }

    /** [ids] asked now, outside any attempt: an add or an edit just written. */
    fun compute(ids: List<String>) {
        launch(ids)
    }

    /** The journal changed: with nothing pending any more, the countdown stops. */
    fun settle() {
        if (store.meals.none { it.isPending }) update { cleared() }
    }

    private fun launch(ids: List<String>): List<Job> = ids.filterNot { it in computing }.map { id ->
        computing = computing + id
        scope.launch {
            val result = try {
                computeOne(id)
            } finally {
                computing = computing - id
            }
            when (result) {
                // The server answers: whatever else waits is asked now.
                Result.WRITTEN -> retryNow()
                Result.SKIPPED -> settle()
                Result.OFFLINE -> update { failed(PendingReason.OFFLINE, now()) }
                Result.UNREACHABLE -> update { failed(PendingReason.UNREACHABLE, now()) }
            }
        }
    }

    /**
     * Asks the server for one pending record and writes its answer only if the record did not change while the
     * request ran; one changed and still pending is asked again (each round needs a newer edit).
     */
    private suspend fun computeOne(id: String): Result {
        while (true) {
            val meal = store.find(id)?.takeIf { it.isPending } ?: return Result.SKIPPED
            val answered = when (val answer = answer(meal)) {
                is Answer.Figures -> answer.meal
                is Answer.Retry -> return if (answer.reason == PendingReason.OFFLINE) Result.OFFLINE else Result.UNREACHABLE
            }
            val current = store.find(id) ?: return Result.SKIPPED
            if (current.updatedAtEpochMs == meal.updatedAtEpochMs) {
                store.commit(listOf(answered), emptyList())
                return Result.WRITTEN
            }
            if (!current.isPending) return Result.SKIPPED
        }
    }

    /**
     * The server's answer for [meal], or why to ask again. A request the server rejects as wrong writes every
     * requested food unavailable; answers that do not line up with the request count as a body that is not ours.
     */
    private suspend fun answer(meal: SavedMeal): Answer {
        val requested = requestedFoods(meal)
        val answers = try {
            if (requested.isEmpty()) emptyList() else analyse(requested.map { it.asRequest() }).map(FoodAnswer::of)
        } catch (cancellation: CancellationException) {
            throw cancellation
        } catch (failure: Exception) {
            val outcome = (failure as? ApiException)?.let(::pendingOutcome) ?: PendingOutcome.Retry(PendingReason.UNREACHABLE)
            when (outcome) {
                is PendingOutcome.Retry -> return Answer.Retry(outcome.reason)
                PendingOutcome.Unavailable -> requested.map { UNAVAILABLE }
            }
        }
        return answering(meal, answers, now())?.let(Answer::Figures) ?: Answer.Retry(PendingReason.UNREACHABLE)
    }

    /** Runs [change] on the rules, then shows its phase and (re)arms the timer. */
    private inline fun <T> update(change: PendingRetry.() -> T): T = retry.change().also {
        phase = retry.phase
        schedule()
    }

    /** One timer while the app is in front and an attempt is due later; none otherwise. */
    private fun schedule() {
        val target = (retry.phase as? PendingRetry.Phase.Waiting)?.nextAttemptAtMs?.takeIf { isInFront }
        if (target == timerTarget && timer?.isActive == true) return
        timer?.cancel()
        timer = null
        timerTarget = target
        if (target == null) return
        timer = scope.launch {
            while (!retry.isDue(now())) wait((target - now()).coerceAtLeast(MIN_WAIT_MS))
            timer = null
            timerTarget = null
            retryNow()
        }
    }

    private sealed interface Answer {
        data class Figures(val meal: SavedMeal) : Answer
        data class Retry(val reason: PendingReason) : Answer
    }

    private enum class Result { WRITTEN, SKIPPED, OFFLINE, UNREACHABLE }

    private companion object {
        val UNAVAILABLE = FoodAnswer(isAvailable = false, macros = Macros.Zero, nutrients = emptyMap())

        /** A clock that has not reached the due time yet still waits a little, never a busy loop. */
        const val MIN_WAIT_MS = 50L
    }
}
