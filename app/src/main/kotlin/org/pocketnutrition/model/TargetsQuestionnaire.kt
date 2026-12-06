// SPDX-License-Identifier: MPL-2.0
package org.pocketnutrition.model

import org.pocketnutrition.core.CalculationBasis
import org.pocketnutrition.core.ProfileVersion

/**
 * The steps of the daily-targets questionnaire (spec 05 §4), in the order both apps ask them: birth year,
 * weight then height, the calculation basis, the situation (only with the female basis), activity, then the
 * "Vos objectifs" summary. Same steps and rule as iOS's `QuestionnaireStep`.
 */
enum class QuestionnaireStep(private val position: Int) {
    BIRTH_YEAR(1),
    BODY(2),
    BASIS(3),
    SITUATION(4),
    ACTIVITY(5),
    SUMMARY(6);

    /**
     * The step's number among the questions [basis] asks, so a skipped situation leaves no gap; null for the
     * summary.
     */
    fun number(basis: CalculationBasis): Int? = when {
        this == SUMMARY -> null
        this == ACTIVITY && basis != CalculationBasis.FEMALE -> position - 1
        else -> position
    }

    /** The step after this one; pregnancy and breastfeeding are only asked with the female basis. Null after the summary. */
    fun next(basis: CalculationBasis): QuestionnaireStep? {
        val next = entries.getOrNull(ordinal + 1) ?: return null
        return if (next == SITUATION && basis != CalculationBasis.FEMALE) ACTIVITY else next
    }

    /** The step before this one, skipping the situation as [next] does. Null on the first step. */
    fun previous(basis: CalculationBasis): QuestionnaireStep? {
        val previous = entries.getOrNull(ordinal - 1) ?: return null
        return if (previous == SITUATION && basis != CalculationBasis.FEMALE) BASIS else previous
    }

    companion object {
        /** How many questions [basis] asks ("Étape n sur 5"): the situation is only asked with the female basis. */
        fun questionCount(basis: CalculationBasis): Int = if (basis == CalculationBasis.FEMALE) 5 else 4
    }
}

/**
 * What the summary step shows: the targets [answers] give from their day on, as saving them would make them —
 * today's profile replaced by the answers (or the answers added), the weight log and the overrides still
 * applying. iOS's `questionnaireSummary` computes the same.
 */
fun questionnaireSummary(inputs: TargetInputs, answers: ProfileVersion): DayTargetsState =
    targetsForDay(inputs.copy(profiles = TargetSettingsRules.saveProfile(inputs.profiles, answers)), answers.effectiveFrom)
