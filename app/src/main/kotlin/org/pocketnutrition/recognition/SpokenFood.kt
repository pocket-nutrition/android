// SPDX-License-Identifier: MPL-2.0
package org.pocketnutrition.recognition

import org.pocketnutrition.api.IngredientDetail
import org.pocketnutrition.core.AddItem
import org.pocketnutrition.core.IngredientSuggestion
import org.pocketnutrition.core.MealIngredient
import org.pocketnutrition.core.buildMealIngredient
import org.pocketnutrition.core.cookingMethodFor
import org.pocketnutrition.core.pickLocalized
import org.pocketnutrition.core.resolveYieldFactor
import org.pocketnutrition.core.roundHalfUp
import org.pocketnutrition.core.withPortion
import org.pocketnutrition.core.portionWeight
import org.pocketnutrition.model.asMealRow

// From a food as it was dictated (or seen on a photo) to the row that goes into the meal: whether it may be
// added without asking, and what its spoken quantity and cooking do to the row. As iOS `SpokenFood.swift`.

private val KNOWN_COOKING_METHODS = setOf("raw", "boiled", "steamed", "grilled", "roasted", "fried")

/**
 * The position of the candidate that may be added without asking: the spoken name is exactly one of its names and
 * it is a plain ingredient. Anything else, a packaged product included, is a guess the person checks first. A
 * result from a worker that does not say so has none.
 */
val RecognizedItem.sureCandidateIndex: Int?
    get() = candidates
        .indexOfFirst { it.exactMatch == true && it.productType == "ingredient" && !it.isProduct }
        .takeIf { it >= 0 }

/** A dictated food as a meal row. [isUsualPortion]: no usable quantity was said, so it holds the usual portion. */
data class SpokenRow(val row: MealIngredient, val isUsualPortion: Boolean)

/**
 * The row of a dictated food: what the search's "+" adds, with the spoken cooking and quantity. Null when the
 * server's data is not enough to build it without inventing a weight or a cooking.
 */
fun spokenRow(item: RecognizedItem, suggestion: IngredientSuggestion, id: String): SpokenRow? {
    // A product is eaten as sold: its cooking is never asked, so a spoken one is not applied either.
    val method = item.cookingMethod.takeIf { !suggestion.isProduct && it in KNOWN_COOKING_METHODS }
    val row = buildMealIngredient(AddItem(suggestion.withPortionSaidAs(method), method), id) ?: return null
    return row.copy(isIndustrialProduct = suggestion.isProduct).withSpokenQuantity(item)
}

/**
 * The row of a dictated food. Where the server's data is not enough ([spokenRow] is null) it is the one the
 * search's "+" adds, visible and editable: only a food the person checks gets there.
 */
fun IngredientSuggestion.spokenMealRow(item: RecognizedItem, id: String): SpokenRow =
    spokenRow(item, this, id) ?: asMealRow(id).withSpokenQuantity(item)

/**
 * This row, at its usual portion, with the quantity said for it:
 *
 * - grams weigh the food in the state its usual portion is weighed in, the state of the row: "200 g de riz" is
 *   200 g of cooked rice;
 * - a count applies to a food counted by the piece;
 * - millilitres apply to a food measured by volume, or with a unit whose volume and weight are known.
 *
 * Any other quantity is as if none had been said.
 */
fun MealIngredient.withSpokenQuantity(item: RecognizedItem): SpokenRow {
    val usual = SpokenRow(this, isUsualPortion = true)
    val said = item.quantity?.takeIf { it.isFinite() && it > 0 } ?: return usual
    val spoken = when (item.unit) {
        "g" -> copy(quantity = said, unit = "g", displayUnit = "g", selectedUnit = null, portionFactor = 0.0)
        "piece" -> withPieces(said)
        "ml" -> withMillilitres(said)
        else -> null
    }
    return spoken?.let { SpokenRow(it, isUsualPortion = false) } ?: usual
}

private fun MealIngredient.withPieces(count: Double): MealIngredient? {
    if (servingMode != "item" || basePortionG <= 0 || unit != "g") return null
    val one = servingUnits.firstOrNull { it.isItem }?.grams?.takeIf { it > 0 } ?: return null
    return withPortion(this, count * one / portionWeight(this, 1.0))
}

private fun MealIngredient.withMillilitres(volume: Double): MealIngredient? {
    if (unit == "ml") return copy(quantity = volume, portionFactor = 0.0)
    val measure = servingUnits.firstOrNull { it.volumeMl > 0 && it.grams > 0 } ?: return null
    return copy(quantity = roundHalfUp(volume * measure.grams / measure.volumeMl).toDouble(), portionFactor = 0.0)
}

/**
 * The suggestion for a food said with [method]. Only a food said raw needs a change, when its usual portion is
 * weighed cooked: the row is then weighed raw, so the portion becomes the raw weight of the same food. In every
 * other case [buildMealIngredient] keeps the portion in the state the server gives it.
 */
private fun IngredientSuggestion.withPortionSaidAs(method: String?): IngredientSuggestion {
    val serving = servingG ?: return this
    if (method != "raw" || portionMeasuredState != "cooked" || displayUnit == "ml") return this
    val usual = cookingMethodFor(typicalState) ?: "raw"
    return copy(servingG = roundHalfUp(serving / resolveYieldFactor(yieldFactors ?: emptyMap(), usual)).toDouble())
}

/**
 * The food as a search result, so a dictated food is built the way the search builds one. Null when there is no
 * name to show.
 */
fun IngredientDetail.asSuggestion(lang: String, fallbackLabel: String? = null): IngredientSuggestion? {
    val label = pickLocalized(names, lang) ?: fallbackLabel?.takeIf { it.isNotBlank() } ?: return null
    return IngredientSuggestion(
        ingredientId = ingredientId,
        label = label,
        lang = lang,
        servingG = servingG ?: referenceWeightG,
        displayUnit = displayUnit,
        // The by-id answer leaves a product's state out; a product is eaten as sold, as its search result says.
        typicalState = typicalState ?: "raw".takeIf { productType == "off_product" },
        portionMeasuredState = portionMeasuredState,
        canEatRaw = canEatRaw,
        canEatCooked = canEatCooked,
        yieldFactors = yieldFactors,
        productType = productType,
        servingMode = servingMode,
        servingUnits = servingUnits,
        imageUrl = imageUrl,
        brand = brand,
        foodGroup = foodGroup,
        recipeComponents = recipeComponents,
    )
}
