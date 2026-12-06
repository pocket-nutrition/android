// SPDX-License-Identifier: MPL-2.0
package org.pocketnutrition.model

/**
 * When the foods saved without their figures are asked for again (website#212): while the app is in front, one
 * attempt 30 s after the last failure, never two attempts at once. Pure: the clock is passed in, epoch
 * milliseconds. As iOS Core `PendingRetry`, with the same test cases.
 *
 * An attempt asks every pending record and ends when all of them have finished. Failures inside it are remembered
 * and the countdown starts from its end; offline wins over unreachable, since requests running together may fail
 * differently and the phone without a connection is the better explanation.
 */
class PendingRetry {

    sealed interface Phase {
        /** Nothing waits for a retry. */
        data object Idle : Phase

        /** An attempt is running: the line reads "calcul…". */
        data object Attempting : Phase

        /** The last request failed for [reason]; the next attempt comes at [nextAttemptAtMs]. */
        data class Waiting(val reason: PendingReason, val nextAttemptAtMs: Long) : Phase
    }

    var phase: Phase = Phase.Idle
        private set

    /** The current attempt's failure, offline winning. */
    private var attemptFailure: PendingReason? = null

    /** Starts an attempt; false while one is running, which then goes on alone. */
    fun begin(): Boolean {
        if (phase == Phase.Attempting) return false
        phase = Phase.Attempting
        attemptFailure = null
        return true
    }

    /**
     * A request failed for [reason]. Inside an attempt it is remembered for [end]; while waiting, the newer reason
     * replaces the old one and the countdown goes on; otherwise the next attempt comes 30 s from [nowMs].
     */
    fun failed(reason: PendingReason, nowMs: Long) {
        when (val current = phase) {
            Phase.Attempting ->
                attemptFailure = if (attemptFailure == PendingReason.OFFLINE) PendingReason.OFFLINE else reason
            is Phase.Waiting -> phase = current.copy(reason = reason)
            Phase.Idle -> phase = Phase.Waiting(reason, nowMs + INTERVAL_MS)
        }
    }

    /** The attempt ended at [nowMs]: 30 s from now if one of its requests failed, else nothing more to do. */
    fun end(nowMs: Long) {
        if (phase != Phase.Attempting) return
        phase = attemptFailure?.let { Phase.Waiting(it, nowMs + INTERVAL_MS) } ?: Phase.Idle
        attemptFailure = null
    }

    /** Nothing is pending any more: the countdown stops. An attempt in flight ends on its own. */
    fun cleared() {
        if (phase is Phase.Waiting) phase = Phase.Idle
    }

    /** Whether the next attempt is due at [nowMs]. */
    fun isDue(nowMs: Long): Boolean = (phase as? Phase.Waiting)?.let { nowMs >= it.nextAttemptAtMs } ?: false

    /** The countdown at [nowMs], in whole seconds rounded up, within 0…30; null unless waiting. */
    fun secondsLeft(nowMs: Long): Int? = phase.secondsLeft(nowMs)

    companion object {
        const val INTERVAL_MS = 30_000L
    }
}

/** [PendingRetry.secondsLeft] for a phase read on its own, as the retry line does every second. */
fun PendingRetry.Phase.secondsLeft(nowMs: Long): Int? {
    val waiting = this as? PendingRetry.Phase.Waiting ?: return null
    val seconds = Math.floorDiv(waiting.nextAttemptAtMs - nowMs + MS_PER_SECOND - 1, MS_PER_SECOND)
    return seconds.coerceIn(0L, PendingRetry.INTERVAL_MS / MS_PER_SECOND).toInt()
}

private const val MS_PER_SECOND = 1_000L
