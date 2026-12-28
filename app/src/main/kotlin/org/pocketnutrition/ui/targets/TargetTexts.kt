// SPDX-License-Identifier: MPL-2.0
package org.pocketnutrition.ui.targets

import org.pocketnutrition.core.ProgressStatus
import org.pocketnutrition.core.UnsupportedReason
import org.pocketnutrition.core.strings.AppTexts

// Which text goes with which case of the app's own types. The words are the deck's: a function here only chooses
// between keys, so that a translator sees each case as its own entry.

fun AppTexts.targetsUnsupported(reason: UnsupportedReason): String = when (reason) {
    UnsupportedReason.INFANT -> targetsUnsupportedInfant
    UnsupportedReason.PREGNANCY_UNDER_18, UnsupportedReason.LACTATION_UNDER_18 -> targetsUnsupportedUnder18
}

fun AppTexts.trimesterName(trimester: Int): String = when (trimester) {
    1 -> questionnaireTrimester1
    2 -> questionnaireTrimester2
    else -> questionnaireTrimester3
}

fun AppTexts.presetName(preset: String): String = when (preset) {
    "standard" -> presetsStandard
    "sport" -> presetsSport
    "kidney" -> presetsKidney
    "hypertension" -> presetsHypertension
    "diabetes" -> presetsDiabetes
    "everything" -> presetsEverything
    else -> presetsCustom
}

fun AppTexts.statusName(status: ProgressStatus): String = when (status) {
    ProgressStatus.NO_TARGET -> targetsStatusNone
    ProgressStatus.UNDER -> targetsStatusUnder
    ProgressStatus.OK -> targetsStatusOk
    ProgressStatus.OVER -> targetsStatusOver
}

fun AppTexts.nutrientName(key: String): String = when (key) {
    "energyKcal" -> nutrientsNameEnergyKcal
    "proteinG" -> nutrientsNameProteinG
    "fatG" -> nutrientsNameFatG
    "carbohydratesG" -> nutrientsNameCarbohydratesG
    "fiberG" -> nutrientsNameFiberG
    "waterG" -> nutrientsNameWaterG
    "sugarsG" -> nutrientsNameSugarsG
    "calciumMg" -> nutrientsNameCalciumMg
    "ironMg" -> nutrientsNameIronMg
    "magnesiumMg" -> nutrientsNameMagnesiumMg
    "sodiumMg" -> nutrientsNameSodiumMg
    "vitaminCMg" -> nutrientsNameVitaminCMg
    "saturatedFatG" -> nutrientsNameSaturatedFatG
    "monounsaturatedFatG" -> nutrientsNameMonounsaturatedFatG
    "polyunsaturatedFatG" -> nutrientsNamePolyunsaturatedFatG
    "cholesterolMg" -> nutrientsNameCholesterolMg
    "potassiumMg" -> nutrientsNamePotassiumMg
    "phosphorusMg" -> nutrientsNamePhosphorusMg
    "zincMg" -> nutrientsNameZincMg
    "vitaminAUg" -> nutrientsNameVitaminAUg
    "vitaminDUg" -> nutrientsNameVitaminDUg
    "vitaminB6Mg" -> nutrientsNameVitaminB6Mg
    "vitaminB12Ug" -> nutrientsNameVitaminB12Ug
    "niacinMg" -> nutrientsNameNiacinMg
    "alcoholG" -> nutrientsNameAlcoholG
    else -> key
}

/** The four activity levels, by EFSA's PAL value (spec 05 §4). */
fun AppTexts.activityName(pal: Double): String = when (pal) {
    1.4 -> questionnaireActivitySedentary
    1.6 -> questionnaireActivityModerate
    1.8 -> questionnaireActivityActive
    else -> questionnaireActivityVeryActive
}

fun AppTexts.activityExample(pal: Double): String = when (pal) {
    1.4 -> questionnaireExampleSedentary
    1.6 -> questionnaireExampleModerate
    1.8 -> questionnaireExampleActive
    else -> questionnaireExampleVeryActive
}

fun AppTexts.explanationInputs(
    age: Int, population: String, pal: String, weight: String, basis: String, situation: String?,
): String =
    if (situation == null) {
        explanationInputsLine(age = age, population = population, pal = pal, weight = weight, basis = basis)
    } else {
        explanationInputsLineWithSituation(
            age = age, population = population, pal = pal, weight = weight, basis = basis, situation = situation,
        )
    }

val AppTexts.explanationChoices: List<String>
    get() = listOf(
        explanationChoicePal, explanationChoiceZinc, explanationChoiceBasis, explanationChoiceWeight, explanationChoiceSalt,
    )
