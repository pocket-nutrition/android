// SPDX-License-Identifier: MPL-2.0
package org.pocketnutrition.model

import kotlin.math.floor

/**
 * The dictation panel's clock (website#202): the seconds it shows, when it warns, and when "Effacer" asks first.
 * iOS's `DictationClock` is the same rules, tested with the same cases.
 */
object DictationClock {
    /** A recording stops and is sent at this many seconds. */
    const val LIMIT_SECONDS = 60

    /** From here the ring and "encore N s" turn amber, and the hint says what happens at the limit. */
    const val WARNING_FROM_SECONDS = 50

    /** From here "Effacer" asks once before erasing: that much speech is worth a second tap. */
    const val CONFIRM_ERASE_FROM_SECONDS = 10

    /** The whole seconds shown, never below 0 nor past the limit. */
    fun shownSeconds(elapsed: Double): Int = floor(elapsed).coerceIn(0.0, LIMIT_SECONDS.toDouble()).toInt()

    fun phase(elapsed: Double): DictationPhase {
        if (elapsed >= LIMIT_SECONDS) return DictationPhase.LimitReached
        val shown = shownSeconds(elapsed)
        return if (shown >= WARNING_FROM_SECONDS) DictationPhase.NearLimit(LIMIT_SECONDS - shown) else DictationPhase.Recording
    }

    fun erasingAsksFirst(elapsed: Double): Boolean = elapsed >= CONFIRM_ERASE_FROM_SECONDS
}

sealed interface DictationPhase {
    data object Recording : DictationPhase

    /** [remaining] whole seconds before the limit. */
    data class NearLimit(val remaining: Int) : DictationPhase

    /** The limit is reached: the recording stops and goes the way of "Arrêter et envoyer". */
    data object LimitReached : DictationPhase
}

/** What a [DictationSendHold] step asks of the app. */
sealed interface DictationHoldAction {
    /** Upload the clip now. */
    data class Send(val clipId: String) : DictationHoldAction

    /** Delete the clip from the phone: nothing was sent. */
    data class Erase(val clipId: String) : DictationHoldAction
}

/** A [DictationSendHold] after a step, and what that step asks of the app. */
data class DictationHoldStep(val next: DictationSendHold, val actions: List<DictationHoldAction>)

/**
 * "Dictée envoyée · Annuler" (website#202): a stopped clip waits [WINDOW_SECONDS] on the phone before it is
 * uploaded, so "Annuler" can still delete it with nothing sent. At most one clip waits; the snackbar is visible
 * exactly while [held] is not null. Times are seconds on any monotonic clock. iOS's `DictationSendHold` is the
 * same rules, tested with the same cases.
 */
data class DictationSendHold(
    /** The clip waiting to be sent, if any. */
    val held: String? = null,
    /** When [held] started waiting. */
    val since: Double = 0.0,
) {
    /** A newly stopped clip waits from [now]; one still waiting is sent first. */
    fun hold(clipId: String, now: Double): DictationHoldStep =
        DictationHoldStep(DictationSendHold(clipId, now), listOfNotNull(held?.let(DictationHoldAction::Send)))

    /** "Annuler": the waiting clip is erased. */
    fun undo(): DictationHoldStep = released(held?.let(DictationHoldAction::Erase))

    /** The window has passed for the waiting clip: it is sent. */
    fun tick(now: Double): DictationHoldStep {
        val clip = held ?: return DictationHoldStep(this, emptyList())
        return if (now - since >= WINDOW_SECONDS) released(DictationHoldAction.Send(clip)) else DictationHoldStep(this, emptyList())
    }

    /** The app goes to the background or the screen closes: the waiting clip is sent at once. */
    fun flush(): DictationHoldStep = released(held?.let(DictationHoldAction::Send))

    private fun released(action: DictationHoldAction?): DictationHoldStep =
        DictationHoldStep(DictationSendHold(), listOfNotNull(action))

    companion object {
        const val WINDOW_SECONDS = 5.0
    }
}
