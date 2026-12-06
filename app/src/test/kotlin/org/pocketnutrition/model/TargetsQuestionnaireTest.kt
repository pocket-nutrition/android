// SPDX-License-Identifier: MPL-2.0
package org.pocketnutrition.model

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.pocketnutrition.core.CalculationBasis
import org.pocketnutrition.core.OverrideVersion
import org.pocketnutrition.core.ProfileVersion
import org.pocketnutrition.core.ReferenceRow
import org.pocketnutrition.core.Situation
import org.pocketnutrition.core.TargetOverride
import org.pocketnutrition.core.VectorCorpus
import org.pocketnutrition.core.WeightEntry

/** The questionnaire's order and its "Vos objectifs" summary. Same cases as iOS's `TargetsQuestionnaireTests`. */
class TargetsQuestionnaireTest {

    private fun walk(basis: CalculationBasis): List<QuestionnaireStep> =
        generateSequence(QuestionnaireStep.BIRTH_YEAR) { it.next(basis) }.toList()

    @Test
    fun `with the female basis every step is asked, weight and height second, the summary last`() {
        assertEquals(
            listOf(
                QuestionnaireStep.BIRTH_YEAR, QuestionnaireStep.BODY, QuestionnaireStep.BASIS,
                QuestionnaireStep.SITUATION, QuestionnaireStep.ACTIVITY, QuestionnaireStep.SUMMARY,
            ),
            walk(CalculationBasis.FEMALE),
        )
    }

    @Test
    fun `with the male or average basis the situation is skipped, going forward and back`() {
        val expected = listOf(
            QuestionnaireStep.BIRTH_YEAR, QuestionnaireStep.BODY, QuestionnaireStep.BASIS,
            QuestionnaireStep.ACTIVITY, QuestionnaireStep.SUMMARY,
        )
        assertEquals(expected, walk(CalculationBasis.MALE))
        assertEquals(expected, walk(CalculationBasis.AVERAGE))
        assertEquals(QuestionnaireStep.BASIS, QuestionnaireStep.ACTIVITY.previous(CalculationBasis.MALE))
        assertEquals(QuestionnaireStep.SITUATION, QuestionnaireStep.ACTIVITY.previous(CalculationBasis.FEMALE))
        assertNull(QuestionnaireStep.BIRTH_YEAR.previous(CalculationBasis.FEMALE))
        assertNull(QuestionnaireStep.SUMMARY.next(CalculationBasis.FEMALE))
    }

    @Test
    fun `the questions are numbered out of five and the summary is not`() {
        assertEquals(5, QuestionnaireStep.questionCount(CalculationBasis.FEMALE))
        assertEquals(5, QuestionnaireStep.ACTIVITY.number(CalculationBasis.FEMALE))
        assertEquals(4, QuestionnaireStep.SITUATION.number(CalculationBasis.FEMALE))
        assertNull(QuestionnaireStep.SUMMARY.number(CalculationBasis.FEMALE))
        // Without the situation step the numbers leave no gap: "Étape 3 sur 4", then "Étape 4 sur 4".
        for (basis in listOf(CalculationBasis.MALE, CalculationBasis.AVERAGE)) {
            assertEquals(4, QuestionnaireStep.questionCount(basis))
            assertEquals(3, QuestionnaireStep.BASIS.number(basis))
            assertEquals(4, QuestionnaireStep.ACTIVITY.number(basis))
            assertNull(QuestionnaireStep.SUMMARY.number(basis))
        }
    }

    // Summary. The reference table is the `adult-male-reference` case of the vendored corpus: test data only.

    private val json = Json { ignoreUnknownKeys = true }

    private val table: List<ReferenceRow> = VectorCorpus.load("daily-targets").cases
        .first { it.id == "adult-male-reference" }
        .input.getValue("table").jsonArray
        .map { json.decodeFromJsonElement(ReferenceRow.serializer(), it) }

    private fun answers(day: String, weightKg: Double, birthYear: Int = 1990) =
        ProfileVersion(day, birthYear, CalculationBasis.MALE, Situation.NONE, pal = 1.6, weightKg = weightKg)

    private fun protein(state: DayTargetsState): Double? = state.targets.firstOrNull { it.nutrientKey == "proteinG" }?.min

    @Test
    fun `the summary shows the answers' targets, in place of today's earlier answers`() {
        val earlier = listOf(answers("2026-11-01", 60.0), answers("2026-12-04", 90.0))
        val summary = questionnaireSummary(TargetInputs(table, earlier, emptyList(), emptyList()), answers("2026-12-04", 80.0))
        val fresh = questionnaireSummary(TargetInputs(table, emptyList(), emptyList(), emptyList()), answers("2026-12-04", 80.0))
        assertEquals(protein(fresh), protein(summary))
        assertTrue(protein(summary) != protein(questionnaireSummary(TargetInputs(table, emptyList(), emptyList(), emptyList()), answers("2026-12-04", 90.0))))
    }

    @Test
    fun `the summary keeps the overrides and the weight log, as saving would`() {
        val overrides = listOf(OverrideVersion("2026-11-01", mapOf("sugarsG" to TargetOverride(null, 50.0))))
        val withLog = questionnaireSummary(
            TargetInputs(table, emptyList(), listOf(WeightEntry("2026-12-04", 70.0)), overrides), answers("2026-12-04", 80.0),
        )
        val at70 = questionnaireSummary(TargetInputs(table, emptyList(), emptyList(), emptyList()), answers("2026-12-04", 70.0))
        assertEquals(protein(at70), protein(withLog))
        assertTrue(withLog.targets.any { it.nutrientKey == "sugarsG" && it.overridden })
    }

    @Test
    fun `without the reference table the summary needs a connection, and an infant is unsupported`() {
        assertEquals(
            DayTargetsState.NeedsConnection,
            questionnaireSummary(TargetInputs(null, emptyList(), emptyList(), emptyList()), answers("2026-12-04", 80.0)),
        )
        val infant = questionnaireSummary(TargetInputs(table, emptyList(), emptyList(), emptyList()), answers("2026-12-04", 8.0, birthYear = 2026))
        assertTrue(infant is DayTargetsState.Unsupported)
    }
}
