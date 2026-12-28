// SPDX-License-Identifier: MPL-2.0
package org.pocketnutrition.model

import java.util.UUID
import org.pocketnutrition.api.FoodItemRequest
import org.pocketnutrition.core.AddItem
import org.pocketnutrition.core.IngredientSuggestion
import org.pocketnutrition.core.ItemPortion
import org.pocketnutrition.core.MealIngredient
import org.pocketnutrition.core.QuantityAnchor
import org.pocketnutrition.core.QuantityContext
import org.pocketnutrition.core.QuantityDescription
import org.pocketnutrition.core.ScaleStep
import org.pocketnutrition.core.applyMethodChange
import org.pocketnutrition.core.buildAnchors
import org.pocketnutrition.core.buildMealIngredient
import org.pocketnutrition.core.catalogueId
import org.pocketnutrition.core.describeQuantity
import org.pocketnutrition.core.pickLocalizedText
import org.pocketnutrition.core.resized
import org.pocketnutrition.core.roundHalfUp
import org.pocketnutrition.core.savedItemRow
import org.pocketnutrition.core.stepLabel
import org.pocketnutrition.core.stepRawWeight

// Bridges core's MealIngredient to the two app-layer shapes it has to become: a request the API
// understands, and the MealItem the journal persists.
//
// WHY THE BUILDER USES MealIngredient AND THE JOURNAL DOES NOT
// MealIngredient carries the whole portion model — base portion, serving units, serving mode, yield
// factors — because buildAnchors, shortcutProfile and describeQuantity all need it. A *saved* meal is a
// record of what was eaten, but editing it later has to reopen each row as it was entered,
// so the item keeps the portion part of the row as an ItemPortion: unit, ladder position, serving units
// and yield factors. The builder works in MealIngredient and converts once, at the save boundary; the
// on-disk schema stays at version 1, the field being optional.

/**
 * One item of a `POST /nutrition` request body.
 *
 * `unit` is the row's own unit rather than a hardcoded "g", which matters for millilitre foods: before
 * the ladder existed the app sent every quantity as grams, so 200 mL of milk was sent as 200 g. The two
 * differ by the density — 206 g for a 200 mL glass in Knowledge's own numbers.
 */
fun MealIngredient.asRequest() = FoodItemRequest(
    name = label,
    quantity = quantity,
    unit = unit,
    cookingMethod = cookingMethod,
    measuredState = measuredState,
    ingredientId = catalogueId,
)

/**
 * A quick-add row: an energy figure typed in the search field, with no ingredient behind it. Held in the
 * builder as a row whose unit is "kcal" and quantity the energy, and never sent to the server.
 */
val MealIngredient.isQuickAddRow: Boolean get() = unit == QUICK_ADD_UNIT

fun quickAddRow(kcal: Double, id: String = UUID.randomUUID().toString()) = MealIngredient(
    id = id,
    label = "${roundHalfUp(kcal)} kcal",
    ingredientId = "quick-add:$id",
    cookingMethod = "",
    quantity = kcal,
    unit = QUICK_ADD_UNIT,
    measuredState = "",
    basePortionG = kcal,
    portionFactor = 1.0,
    displayUnit = QUICK_ADD_UNIT,
)

private const val QUICK_ADD_UNIT = "kcal"

/** The journal's persisted shape, with the row's portion so the meal can be edited later. */
fun MealIngredient.asMealItem(): MealItem = if (isQuickAddRow) {
    MealItem(ingredientId = null, label = label, quantityG = 0.0, cookingMethod = "", measuredState = "", energyKcal = quantity)
} else MealItem(
    ingredientId = catalogueId,
    label = label,
    quantityG = quantity,
    cookingMethod = cookingMethod,
    measuredState = measuredState,
    portion = ItemPortion.of(this),
)

/** The food a row puts into a slot, keeping the row's id so the add screen's ticks follow it. */
fun MealIngredient.asSlotItem(): MealItem = asMealItem().copy(id = id)

/**
 * Rebuilds a builder row from a saved entry, for editing: as it was entered when the item kept its portion,
 * else (a meal saved before the field existed) the saved weight as a single portion in grams, with no yield
 * factor to convert it on a method change. See [savedItemRow].
 */
fun MealItem.asMealIngredient(id: String = UUID.randomUUID().toString()): MealIngredient =
    if (isQuickAdd && energyKcal != null) quickAddRow(energyKcal, id) else savedItemRow(
        id = id,
        label = label,
        ingredientId = ingredientId ?: id,
        cookingMethod = cookingMethod,
        quantity = quantityG,
        measuredState = measuredState,
        portion = portion,
    )

/**
 * The ladder's rungs.
 *
 * [buildAnchors] returns [ScaleStep]s and [describeQuantity] wants [QuantityAnchor]s; the bridge is
 * [stepRawWeight] and [stepLabel], both corpus functions. Resolving the weight here rather than in the
 * composable is what keeps `step-raw-weight`'s rule — unit steps ignore the base portion entirely —
 * from being re-derived by hand somewhere it would be got wrong.
 */
fun MealIngredient.ladder(lang: String): List<ScaleStep> =
    buildAnchors(basePortionG = basePortionG, servingUnits = servingUnits, servingMode = servingMode, lang = lang)

fun MealIngredient.anchors(lang: String): List<QuantityAnchor> = ladder(lang).map {
    QuantityAnchor(label = stepLabel(it, lang), grams = stepRawWeight(it, basePortionG))
}

/** The collapsed summary — "≈ 1,3 portion"/"≈ 1.3 servings" and the weight beneath it. */
fun MealIngredient.summary(lang: String): QuantityDescription {
    val itemUnit = servingUnits.firstOrNull { it.isItem }
    return describeQuantity(
        currentG = quantity,
        anchors = anchors(lang),
        context = QuantityContext(
            servingMode = servingMode,
            // describeQuantity keys its item branch on these rather than on servingMode — the corpus has
            // a case with no servingMode that still takes that branch — so passing them is what makes
            // "≈ 2 carottes" possible at all.
            itemUnitG = itemUnit?.grams,
            itemLabel = itemUnit?.let { pickLocalizedText(it.labels, lang) },
            portionG = basePortionG,
            displayUnit = displayUnit,
        ),
        lang = lang,
    )
}

/**
 * Builds a meal row, falling back when the corpus function refuses.
 *
 * **This is a deliberate, documented divergence and the one place it lives.**
 * [buildMealIngredient] returns null rather than invent food data the server did not send — the right
 * call for the sandbox, which is a reference implementation. Knowledge no longer emits a generic
 * `typicalState: "cooked"` (every ingredient now names a specific method, or "raw" / "processed"), but
 * the corpus can still refuse for other reasons — most commonly a `typicalState` the client's known
 * method set does not recognise — and the fallback below is what keeps that ingredient addable rather
 * than a dead end.
 *
 * So the corpus function is tried first and used whenever it succeeds, which keeps every pinned
 * behaviour — the yield conversions, the millilitre handling, the raw/cooked weight semantics — exactly
 * as verified. Only its refusals are overridden, and the fallback does not *invent* a weight: it seeds
 * an editable field with a visible number the user is expected to correct. It defaults the method to
 * "grilled" — a visible, correctable guess rather than the retired generic "cuit (générique)" bucket,
 * which is no longer a value this app ever produces.
 */
fun IngredientSuggestion.asMealRow(id: String = UUID.randomUUID().toString()): MealIngredient {
    buildMealIngredient(AddItem(this), id)?.let { return it.lockedToRawIfIndustrial(isProduct) }

    val base = servingG ?: FALLBACK_PORTION_G
    val unit = if (displayUnit == "ml") "ml" else "g"
    val fallback = MealIngredient(
        id = id,
        label = label,
        ingredientId = ingredientId,
        cookingMethod = if (typicalState == "raw") "raw" else "grilled",
        quantity = base,
        unit = unit,
        measuredState = portionMeasuredState ?: typicalState ?: "cooked",
        basePortionG = base,
        portionFactor = 1.0,
        servingUnits = servingUnits ?: emptyList(),
        selectedUnit = null,
        unitCount = 1.0,
        displayUnit = unit,
        canEatRaw = canEatRaw,
        yieldFactors = yieldFactors ?: emptyMap(),
        imageUrl = imageUrl,
        servingMode = servingMode,
    )
    // `resized` gives the base portion as the raw weight it has to be when the portion is weighed cooked.
    return (if (unit == "g") fallback.resized(to = base) else fallback).lockedToRawIfIndustrial(isProduct)
}

/**
 * Locks a row to "raw" the moment it wraps an Open Food Facts product — the backend now always
 * analyses these rows at their own values (source "off_direct", cookingMethod "raw") regardless of
 * what is requested, so offering a cooking-method choice here would be a UI lie. Goes through
 * [applyMethodChange] rather than re-deriving the raw-weight math, so that conversion stays the one
 * place it is pinned. Idempotent for a row that is already raw.
 */
fun MealIngredient.lockedToRawIfIndustrial(isProduct: Boolean): MealIngredient {
    if (!isProduct) return this
    return applyMethodChange(this, "raw").copy(isIndustrialProduct = true)
}

/**
 * The weight to seed a row with when the server sent no reference portion. 100 g because it is the unit
 * every nutrition table is quoted per, so it is the number a user can most easily reason about when
 * correcting it.
 */
private const val FALLBACK_PORTION_G = 100.0
