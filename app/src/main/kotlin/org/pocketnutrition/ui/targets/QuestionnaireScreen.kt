// SPDX-License-Identifier: MPL-2.0
package org.pocketnutrition.ui.targets

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.pocketnutrition.core.CalculationBasis
import org.pocketnutrition.core.LactationPeriod
import org.pocketnutrition.core.ProfileVersion
import org.pocketnutrition.core.Situation
import org.pocketnutrition.model.DailyTargetsController
import org.pocketnutrition.model.DayTargetsState
import org.pocketnutrition.model.targets
import org.pocketnutrition.model.QuestionnaireStep
import org.pocketnutrition.model.questionnaireSummary
import org.pocketnutrition.ui.PrimaryButton
import org.pocketnutrition.ui.Strings
import org.pocketnutrition.ui.pnHeaderColors
import org.pocketnutrition.ui.pnTheme

// The optional questionnaire of spec 05 §4: five short steps, then the "Vos objectifs" summary, in the order
// of [QuestionnaireStep] (iOS asks the same). It asks only what changes the numbers — never a gender — and
// every step offers to skip to entering one's own values.

/** EFSA's PAL grid for the four activity levels: one of the constants spec 05 §0 allows, labelled as ours. */
internal val ACTIVITY_PALS = listOf(1.4, 1.6, 1.8, 2.0)

/** EFSA only uses menopause status from 40. */
private const val MENOPAUSE_QUESTION_FROM_AGE = 40
private const val MIN_BIRTH_YEAR = 1900
private val WEIGHT_RANGE_KG = 20.0..400.0
private val HEIGHT_RANGE_CM = 50.0..260.0

private fun parseDecimal(text: String): Double? = text.trim().replace(',', '.').toDoubleOrNull()?.takeIf { it.isFinite() }

@Composable
fun QuestionnaireScreen(controller: DailyTargetsController, onDone: () -> Unit, onSkip: () -> Unit) {
    val s = Strings.active
    val today = controller.today()
    val existing = controller.store.profiles.lastOrNull()

    var step by rememberSaveable { mutableStateOf(QuestionnaireStep.BIRTH_YEAR) }
    var birthYear by rememberSaveable { mutableStateOf(existing?.birthYear?.toString().orEmpty()) }
    var height by rememberSaveable { mutableStateOf(controller.store.heightCm?.let { formatValue(it) }.orEmpty()) }
    var weight by rememberSaveable {
        mutableStateOf((controller.store.weights.lastOrNull()?.kg ?: existing?.weightKg)?.let { formatValue(it) }.orEmpty())
    }
    var basis by rememberSaveable { mutableStateOf(existing?.basis ?: CalculationBasis.AVERAGE) }
    var postmenopausal by rememberSaveable { mutableStateOf(existing?.postmenopausal ?: false) }
    var situation by rememberSaveable { mutableStateOf(existing?.situation ?: Situation.NONE) }
    var trimester by rememberSaveable { mutableIntStateOf(existing?.trimester ?: 1) }
    var lactation by rememberSaveable { mutableStateOf(existing?.lactation ?: LactationPeriod.FIRST_6_MONTHS) }
    var pal by rememberSaveable { mutableStateOf(existing?.pal ?: 1.6) }

    val year = birthYear.trim().toIntOrNull()?.takeIf { it in MIN_BIRTH_YEAR..today.year }
    val weightKg = parseDecimal(weight)?.takeIf { it in WEIGHT_RANGE_KG }
    val heightCm = parseDecimal(height)?.takeIf { it in HEIGHT_RANGE_CM }
    val heightOk = height.isBlank() || heightCm != null
    val age = year?.let { today.year - it }
    val asksMenopause = basis != CalculationBasis.MALE && (age ?: 0) >= MENOPAUSE_QUESTION_FROM_AGE
    // Pregnancy and breastfeeding are only offered with the female basis.
    val effectiveSituation = if (basis == CalculationBasis.FEMALE) situation else Situation.NONE

    fun version(): ProfileVersion? {
        if (year == null || weightKg == null) return null
        return ProfileVersion(
            effectiveFrom = today.toString(),
            birthYear = year,
            basis = basis,
            situation = effectiveSituation,
            trimester = if (effectiveSituation == Situation.PREGNANT) trimester else null,
            lactation = if (effectiveSituation == Situation.LACTATING) lactation else null,
            postmenopausal = if (asksMenopause) postmenopausal else null,
            pal = pal,
            weightKg = weightKg,
        )
    }

    val canContinue = when (step) {
        QuestionnaireStep.BIRTH_YEAR -> year != null
        QuestionnaireStep.BODY -> weightKg != null && heightOk
        else -> true
    }

    val stepNumber = step.number(basis)
    TargetsPage(
        title = s.targetsSetMine,
        onBack = onDone,
        lead = stepNumber?.let {
            { Text(s.questionnaireStep(it, QuestionnaireStep.questionCount(basis)), color = pnHeaderColors.foregroundSoft, fontSize = 12.sp) }
        },
    ) {
        when (step) {
            QuestionnaireStep.BIRTH_YEAR -> {
                Question(s.questionnaireBirthYear)
                NumberField(birthYear, s.questionnaireBirthYear, KeyboardType.Number, isError = birthYear.isNotBlank() && year == null) { birthYear = it }
            }
            QuestionnaireStep.BODY -> {
                Question(s.questionnaireBody)
                NumberField(weight, s.weightKg, KeyboardType.Decimal, isError = weight.isNotBlank() && weightKg == null) { weight = it }
                NumberField(height, s.questionnaireHeight, KeyboardType.Decimal, isError = !heightOk) { height = it }
                Note(s.questionnaireHeightNote)
            }
            QuestionnaireStep.BASIS -> {
                Question(s.questionnaireBasis)
                Note(s.questionnaireBasisNote)
                ChoiceRow(s.questionnaireBasisFemale, selected = basis == CalculationBasis.FEMALE) { basis = CalculationBasis.FEMALE }
                ChoiceRow(s.questionnaireBasisMale, selected = basis == CalculationBasis.MALE) { basis = CalculationBasis.MALE }
                ChoiceRow(s.questionnaireBasisAverage, selected = basis == CalculationBasis.AVERAGE) { basis = CalculationBasis.AVERAGE }
                if (asksMenopause) {
                    Question(s.questionnairePostmenopausal)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        ChoicePill(s.questionnaireYes, postmenopausal) { postmenopausal = true }
                        ChoicePill(s.questionnaireNo, !postmenopausal) { postmenopausal = false }
                    }
                }
            }
            QuestionnaireStep.SITUATION -> {
                // Only reached with the female basis (see [QuestionnaireStep.next]).
                Question(s.questionnaireSituation)
                ChoiceRow(s.questionnaireSituationNone, selected = situation == Situation.NONE) { situation = Situation.NONE }
                ChoiceRow(s.questionnaireSituationPregnant, selected = situation == Situation.PREGNANT) { situation = Situation.PREGNANT }
                if (situation == Situation.PREGNANT) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        (1..3).forEach { n -> ChoicePill(s.trimesterName(n), trimester == n) { trimester = n } }
                    }
                }
                ChoiceRow(s.questionnaireSituationLactating, selected = situation == Situation.LACTATING) { situation = Situation.LACTATING }
                if (situation == Situation.LACTATING) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        ChoicePill(s.questionnaireLactationFirstSixMonths, lactation == LactationPeriod.FIRST_6_MONTHS) { lactation = LactationPeriod.FIRST_6_MONTHS }
                        ChoicePill(s.questionnaireLactationAfterSixMonths, lactation == LactationPeriod.AFTER_6_MONTHS) { lactation = LactationPeriod.AFTER_6_MONTHS }
                    }
                }
            }
            QuestionnaireStep.ACTIVITY -> {
                Question(s.questionnaireActivity)
                ACTIVITY_PALS.forEach { level ->
                    ChoiceRow(s.activityName(level), s.activityExample(level), selected = pal == level) { pal = level }
                }
            }
            QuestionnaireStep.SUMMARY -> Summary(controller, version())
        }

        if (step != QuestionnaireStep.SUMMARY) {
            PrimaryButton(text = s.questionnaireNext, enabled = canContinue, onClick = { step = step.next(basis) ?: QuestionnaireStep.SUMMARY })
        } else {
            PrimaryButton(text = s.questionnaireSave, enabled = version() != null, onClick = {
                version()?.let { controller.store.saveProfile(it, heightCm) }
                onDone()
            })
        }
        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            step.previous(basis)?.let { previous -> LinkAction(s.questionnaireBack) { step = previous } }
            LinkAction(s.questionnaireSkip, onClick = onSkip)
        }
    }
}

@Composable
private fun Question(text: String) {
    Text(text, color = pnTheme.foreground, fontSize = 18.sp, fontWeight = FontWeight.Medium)
}

@Composable
private fun NumberField(value: String, label: String, type: KeyboardType, isError: Boolean, onChange: (String) -> Unit) {
    OutlinedTextField(
        value = value,
        onValueChange = onChange,
        label = { Text(label) },
        singleLine = true,
        isError = isError,
        supportingText = if (isError) ({ Text(Strings.active.questionnaireInvalidNumber) }) else null,
        keyboardOptions = KeyboardOptions(keyboardType = type),
        modifier = Modifier.fillMaxWidth(),
    )
}

/**
 * "Vos objectifs": the targets the answers give, before saving (iOS shows the same). Unsupported answers point
 * to a professional; saving still works.
 */
@Composable
private fun Summary(controller: DailyTargetsController, version: ProfileVersion?) {
    val s = Strings.active
    if (version == null) return
    val state = questionnaireSummary(controller.inputs(), version)
    Text(s.questionnairePreview, color = pnTheme.foreground, fontSize = 18.sp, fontWeight = FontWeight.Medium)
    when (state) {
        DayTargetsState.NeedsConnection -> Note(s.targetsNeedConnection)
        is DayTargetsState.Unsupported -> Note(s.targetsUnsupported(state.reason))
        else -> {
            Note(s.questionnairePreviewBody)
            TargetsCard(null) {
                state.targets.forEach { t ->
                    Row(modifier = Modifier.fillMaxWidth()) {
                        Text(displayName(t.nutrientKey), color = pnTheme.foreground, fontSize = 14.sp, modifier = Modifier.weight(1f))
                        Text("${targetText(t)} · ${kindOf(t)}", color = pnTheme.foregroundSoft, fontSize = 13.sp)
                    }
                }
            }
        }
    }
}
