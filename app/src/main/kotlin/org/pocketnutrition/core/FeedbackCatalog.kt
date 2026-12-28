// SPDX-License-Identifier: MPL-2.0
package org.pocketnutrition.core

import org.pocketnutrition.api.IngredientDetail
import org.pocketnutrition.core.strings.AppTexts

/**
 * A text of the form, read in the language on screen: `error.label(texts)`. The deck holds the words
 * (`feedback.category.*`, `feedback.error.*`, `feedback.placeholder.*`, `feedback.option.*`), this file the codes.
 */
typealias FeedbackLabel = (AppTexts) -> String

/** One option in a `select` input: the code sent to the server and its label. */
data class FeedbackOption(val code: String, val label: FeedbackLabel)

/** The typed value an error needs. */
sealed interface FeedbackInput {
    data class Number(val suffix: String? = null) : FeedbackInput
    data class NumberUnit(val units: List<String>) : FeedbackInput
    data class Select(val options: List<FeedbackOption>) : FeedbackInput
    data class Text(val placeholder: FeedbackLabel? = null) : FeedbackInput
}

/**
 * One error a category can report.
 *
 * [code] MUST match the API allowlist (`FeedbackController ALLOWED_CATEGORIES` / `ALLOWED_CODES`)
 * — see [FEEDBACK_CATEGORIES]. [hint] names the [MealIngredient] value shown beside the row so the
 * reporter can see what they are correcting; resolved by [feedbackCurrentValue].
 */
data class FeedbackErrorDef(
    val code: String,
    val label: FeedbackLabel,
    val input: FeedbackInput,
    val hint: String? = null,
)

/** One category of the guided-correction form, and the errors it groups. */
data class FeedbackCategory(val code: String, val label: FeedbackLabel, val errors: List<FeedbackErrorDef>)

// Closed vocabularies: do not extend any of these client-side, the server allowlist will reject an invented code anyway.

private val FOOD_GROUP_OPTIONS = listOf(
    FeedbackOption("meat", AppTexts::feedbackOptionFoodGroupMeat),
    FeedbackOption("fish", AppTexts::feedbackOptionFoodGroupFish),
    FeedbackOption("shellfish", AppTexts::feedbackOptionFoodGroupShellfish),
    FeedbackOption("vegetable", AppTexts::feedbackOptionFoodGroupVegetable),
    FeedbackOption("cereal", AppTexts::feedbackOptionFoodGroupCereal),
    FeedbackOption("dairy", AppTexts::feedbackOptionFoodGroupDairy),
    FeedbackOption("beverage", AppTexts::feedbackOptionFoodGroupBeverage),
    FeedbackOption("egg", AppTexts::feedbackOptionFoodGroupEgg),
    FeedbackOption("fat", AppTexts::feedbackOptionFoodGroupFat),
    FeedbackOption("fruit", AppTexts::feedbackOptionFoodGroupFruit),
    FeedbackOption("legume", AppTexts::feedbackOptionFoodGroupLegume),
    FeedbackOption("nut_seed", AppTexts::feedbackOptionFoodGroupNutSeed),
    FeedbackOption("spice_herb", AppTexts::feedbackOptionFoodGroupSpiceHerb),
    FeedbackOption("sweetener", AppTexts::feedbackOptionFoodGroupSweetener),
    FeedbackOption("baked_good", AppTexts::feedbackOptionFoodGroupBakedGood),
    FeedbackOption("sauce", AppTexts::feedbackOptionFoodGroupSauce),
    FeedbackOption("processed_meat", AppTexts::feedbackOptionFoodGroupProcessedMeat),
    FeedbackOption("prepared_dish", AppTexts::feedbackOptionFoodGroupPreparedDish),
    FeedbackOption("seaweed", AppTexts::feedbackOptionFoodGroupSeaweed),
    FeedbackOption("alcohol", AppTexts::feedbackOptionFoodGroupAlcohol),
    FeedbackOption("other", AppTexts::feedbackOptionFoodGroupOther),
)

private val SERVING_UNIT_OPTIONS = listOf(
    FeedbackOption("pinch", AppTexts::feedbackOptionServingUnitPinch),
    FeedbackOption("teaspoon", AppTexts::feedbackOptionServingUnitTeaspoon),
    FeedbackOption("tablespoon", AppTexts::feedbackOptionServingUnitTablespoon),
    FeedbackOption("cup", AppTexts::feedbackOptionServingUnitCup),
    FeedbackOption("handful", AppTexts::feedbackOptionServingUnitHandful),
    FeedbackOption("small_handful", AppTexts::feedbackOptionServingUnitSmallHandful),
    FeedbackOption("glass", AppTexts::feedbackOptionServingUnitGlass),
)

/** Lowercase forms, used in the feedback form only: the method picker has its own capitalised labels. */
private val COOKING_METHOD_OPTIONS = listOf(
    FeedbackOption("raw", AppTexts::feedbackOptionCookingMethodRaw),
    FeedbackOption("boiled", AppTexts::feedbackOptionCookingMethodBoiled),
    FeedbackOption("steamed", AppTexts::feedbackOptionCookingMethodSteamed),
    FeedbackOption("grilled", AppTexts::feedbackOptionCookingMethodGrilled),
    FeedbackOption("roasted", AppTexts::feedbackOptionCookingMethodRoasted),
    FeedbackOption("fried", AppTexts::feedbackOptionCookingMethodFried),
    FeedbackOption("cooked", AppTexts::feedbackOptionCookingMethodCooked),
)

private val SERVING_MODE_OPTIONS = listOf(
    FeedbackOption("item", AppTexts::feedbackOptionServingModeItem),
    FeedbackOption("weight", AppTexts::feedbackOptionServingModeWeight),
    FeedbackOption("volume", AppTexts::feedbackOptionServingModeVolume),
    FeedbackOption("measure", AppTexts::feedbackOptionServingModeMeasure),
)

private val DISPLAY_UNIT_OPTIONS = listOf(
    FeedbackOption("g", AppTexts::feedbackOptionDisplayUnitG),
    FeedbackOption("ml", AppTexts::feedbackOptionDisplayUnitMl),
)

private val RAW_COOKED_OPTIONS = listOf(
    FeedbackOption("raw", AppTexts::feedbackOptionRawCookedRaw),
    FeedbackOption("cooked", AppTexts::feedbackOptionRawCookedCooked),
    FeedbackOption("both", AppTexts::feedbackOptionRawCookedBoth),
)

/**
 * The guided-correction taxonomy shown in the feedback sheet: 5 categories, each with a set of
 * common errors and the input each one needs.
 *
 * CODES ARE NOT COPY: every `code` here must match the server's allowlist, or a submission built from it is
 * rejected with 400. Order is UI order.
 */
val FEEDBACK_CATEGORIES: List<FeedbackCategory> = listOf(
    FeedbackCategory(
        code = "nutrition",
        label = AppTexts::feedbackCategoryNutrition,
        errors = listOf(
            FeedbackErrorDef("energy", AppTexts::feedbackErrorEnergy, FeedbackInput.Number("kcal"), hint = "energy"),
            FeedbackErrorDef("protein", AppTexts::feedbackErrorProtein, FeedbackInput.Number("g"), hint = "protein"),
            FeedbackErrorDef("fat", AppTexts::feedbackErrorFat, FeedbackInput.Number("g"), hint = "fat"),
            FeedbackErrorDef("carbs", AppTexts::feedbackErrorCarbs, FeedbackInput.Number("g"), hint = "carbs"),
            FeedbackErrorDef("fiber", AppTexts::feedbackErrorFiber, FeedbackInput.Number("g"), hint = "fiber"),
            FeedbackErrorDef(
                "other_nutrient",
                AppTexts::feedbackErrorOtherNutrient,
                FeedbackInput.Text(AppTexts::feedbackPlaceholderOtherNutrient),
            ),
        ),
    ),
    FeedbackCategory(
        code = "identity",
        label = AppTexts::feedbackCategoryIdentity,
        errors = listOf(
            FeedbackErrorDef(
                "name_fr",
                AppTexts::feedbackErrorNameFr,
                FeedbackInput.Text(AppTexts::feedbackPlaceholderNameFr),
                hint = "name_fr",
            ),
            FeedbackErrorDef(
                "name_en",
                AppTexts::feedbackErrorNameEn,
                FeedbackInput.Text(AppTexts::feedbackPlaceholderNameEn),
                hint = "name_en",
            ),
            FeedbackErrorDef(
                "food_group",
                AppTexts::feedbackErrorFoodGroup,
                FeedbackInput.Select(FOOD_GROUP_OPTIONS),
                hint = "food_group",
            ),
            FeedbackErrorDef(
                "aliases",
                AppTexts::feedbackErrorAliases,
                FeedbackInput.Text(AppTexts::feedbackPlaceholderAliases),
            ),
            FeedbackErrorDef(
                "wrong_ingredient",
                AppTexts::feedbackErrorWrongIngredient,
                FeedbackInput.Text(AppTexts::feedbackPlaceholderWrongIngredient),
            ),
        ),
    ),
    FeedbackCategory(
        code = "measures",
        label = AppTexts::feedbackCategoryMeasures,
        errors = listOf(
            FeedbackErrorDef(
                code = "reference_weight",
                label = AppTexts::feedbackErrorReferenceWeight,
                input = FeedbackInput.NumberUnit(listOf("g", "ml")),
                hint = "reference_weight",
            ),
            FeedbackErrorDef(
                code = "serving_unit",
                label = AppTexts::feedbackErrorServingUnit,
                input = FeedbackInput.Select(SERVING_UNIT_OPTIONS),
                hint = "serving_units",
            ),
            FeedbackErrorDef(
                code = "display_unit",
                label = AppTexts::feedbackErrorDisplayUnit,
                input = FeedbackInput.Select(DISPLAY_UNIT_OPTIONS),
                hint = "display_unit",
            ),
            FeedbackErrorDef("serving_mode", AppTexts::feedbackErrorServingMode, FeedbackInput.Select(SERVING_MODE_OPTIONS)),
            FeedbackErrorDef("density", AppTexts::feedbackErrorDensity, FeedbackInput.Number("g/ml")),
        ),
    ),
    FeedbackCategory(
        code = "cooking",
        label = AppTexts::feedbackCategoryCooking,
        errors = listOf(
            FeedbackErrorDef("yield", AppTexts::feedbackErrorYield, FeedbackInput.Number("%")),
            FeedbackErrorDef(
                code = "cooking_method",
                label = AppTexts::feedbackErrorCookingMethod,
                input = FeedbackInput.Select(COOKING_METHOD_OPTIONS),
                hint = "cooking_method",
            ),
            FeedbackErrorDef(
                code = "raw_cooked",
                label = AppTexts::feedbackErrorRawCooked,
                input = FeedbackInput.Select(RAW_COOKED_OPTIONS),
                hint = "raw_cooked",
            ),
        ),
    ),
    FeedbackCategory(
        code = "other",
        label = AppTexts::feedbackCategoryOther,
        errors = listOf(
            FeedbackErrorDef(
                "free",
                AppTexts::feedbackErrorFree,
                FeedbackInput.Text(AppTexts::feedbackPlaceholderFree),
            ),
        ),
    ),
)

/**
 * The ingredient's current value for an error's [FeedbackErrorDef.hint], shown beside the error row
 * so the reporter can see what they would be correcting. Mirrors the sandbox's `currentValue()`.
 *
 * The first five hints resolve from [item] alone — data the row already holds from
 * `/ingredients/search`, so they render instantly and never depend on [detail]. The nutrition/identity
 * hints below need the fuller `GET /ingredients/{id}` payload the row never fetched on its own, so
 * they resolve from [detail] instead and are simply absent (not an error) until it loads: [detail] is
 * `null` until then. Nothing here is ever sent to the server — only `category`/`code`/`value`/`unit` are.
 */
fun feedbackCurrentValue(
    hint: String?, item: MealIngredient, detail: IngredientDetail?, texts: AppTexts,
): String? =
    when (hint) {
        "reference_weight" -> "${roundHalfUp(portionWeight(item, 1.0))} g"
        "display_unit" -> item.displayUnit
        "serving_units" ->
            if (item.servingUnits.isEmpty()) texts.feedbackNoUnits
            else item.servingUnits.joinToString(", ") { pickLocalized(it.labels, texts.language) ?: it.unit }
        "raw_cooked" -> feedbackEatability(texts, detail?.canEatRaw ?: item.canEatRaw, detail?.canEatCooked)
        "cooking_method" -> item.cookingMethod
        "energy" -> detail?.referenceNutrition?.energyKcal?.let { "${Math.round(it)} kcal" }
        "protein" -> detail?.referenceNutrition?.proteinG?.let { "${formatNumber(it, texts.language)} g" }
        "fat" -> detail?.referenceNutrition?.fatG?.let { "${formatNumber(it, texts.language)} g" }
        "carbs" -> detail?.referenceNutrition?.carbohydratesG?.let { "${formatNumber(it, texts.language)} g" }
        "fiber" -> detail?.referenceNutrition?.fiberG?.let { "${formatNumber(it, texts.language)} g" }
        // A strict lookup, not `pickLocalized`: this hint asks specifically "what French/English
        // name does Knowledge have", and `pickLocalized`'s fallback would show the other language's
        // name mislabelled — the opposite of what the hint is asking.
        "name_fr" -> detail?.names?.firstOrNull { it.lang == "fr" }?.text
        "name_en" -> detail?.names?.firstOrNull { it.lang == "en" }?.text
        "food_group" -> detail?.foodGroup?.let { code ->
            FOOD_GROUP_OPTIONS.firstOrNull { it.code == code }?.label?.invoke(texts) ?: code
        }
        else -> null
    }

/** "raw or cooked", as far as Knowledge says. Null when it says nothing. */
fun feedbackEatability(texts: AppTexts, raw: Boolean?, cooked: Boolean?): String? = when {
    raw == true && cooked == true -> texts.feedbackEatenRawOrCooked
    raw == true -> texts.feedbackEatenRaw
    raw == false || cooked == true -> texts.feedbackEatenCookedOnly
    else -> null
}
