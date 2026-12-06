// SPDX-License-Identifier: MPL-2.0
package org.pocketnutrition.core

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * What a meal builder row needs to reopen as it was entered: its unit, its place on the portion ladder (base
 * portion, factor, serving unit and count), and the yield factors that convert its weight when its cooking
 * method changes. Saved on each item of a journal meal, so editing the meal later shows "2 filets" rather
 * than "1 portion" and still converts the weight (website#133).
 *
 * Every value here came from the API when the row was built; the app stores it with the meal, as it stores
 * the meal's nutrients, and never makes one up. Optional on the item: a meal saved before the field existed
 * reopens as before, its weight as a single portion with nothing to convert with.
 *
 * The JSON is the same in the local journal file and in the vault `meal` record (snake_case, the record's
 * style), and the same as iOS `ItemPortion`. Additive, so the record's `v` does not change: an older reader
 * ignores the field.
 */
@Serializable
data class ItemPortion(
    /** The row's quantity unit: "g" or "ml". The item's `quantity_g` holds the quantity in this unit. */
    val unit: String,
    @SerialName("display_unit") val displayUnit: String,
    @SerialName("base_portion_g") val basePortionG: Double,
    @SerialName("portion_factor") val portionFactor: Double,
    @SerialName("unit_count") val unitCount: Double,
    /** The `unit` key of the serving unit picked on the ladder, one of [servingUnits]; absent when none. */
    @SerialName("selected_unit") val selectedUnit: String? = null,
    @SerialName("serving_units") val servingUnits: List<PortionUnit> = emptyList(),
    @SerialName("serving_mode") val servingMode: String? = null,
    @SerialName("yield_factors") val yieldFactors: Map<String, Double> = emptyMap(),
    @SerialName("can_eat_raw") val canEatRaw: Boolean? = null,
    /** Written only as `true`: an Open Food Facts product, locked to raw. */
    val industrial: Boolean? = null,
    @SerialName("image_url") val imageUrl: String? = null,
) {
    /** A serving unit as the record stores it: [ServingUnit] in snake_case. */
    @Serializable
    data class PortionUnit(
        val unit: String,
        val labels: List<LocalizedText>,
        @SerialName("volume_ml") val volumeMl: Double,
        val grams: Double,
    ) {
        fun toServingUnit() = ServingUnit(unit, labels, volumeMl, grams)

        companion object {
            fun of(unit: ServingUnit) = PortionUnit(unit.unit, unit.labels, unit.volumeMl, unit.grams)
        }
    }

    /** The builder row a saved item reopens as: its own method, weighed state and quantity, on this portion. */
    fun row(id: String, label: String, ingredientId: String, cookingMethod: String, quantity: Double, measuredState: String): MealIngredient {
        val units = servingUnits.map { it.toServingUnit() }
        return MealIngredient(
            id = id,
            label = label,
            ingredientId = ingredientId,
            cookingMethod = cookingMethod,
            quantity = quantity,
            unit = unit,
            measuredState = measuredState,
            basePortionG = basePortionG,
            portionFactor = portionFactor,
            servingUnits = units,
            selectedUnit = selectedUnit?.let { key -> units.firstOrNull { it.unit == key } },
            unitCount = unitCount,
            displayUnit = displayUnit,
            canEatRaw = canEatRaw,
            yieldFactors = yieldFactors,
            imageUrl = imageUrl,
            servingMode = servingMode,
            isIndustrialProduct = industrial ?: false,
        )
    }

    companion object {
        /** A builder row's portion, to save with its item. */
        fun of(row: MealIngredient) = ItemPortion(
            unit = row.unit,
            displayUnit = row.displayUnit,
            basePortionG = row.basePortionG,
            portionFactor = row.portionFactor,
            unitCount = row.unitCount,
            selectedUnit = row.selectedUnit?.unit,
            servingUnits = row.servingUnits.map(PortionUnit::of),
            servingMode = row.servingMode,
            yieldFactors = row.yieldFactors,
            canEatRaw = row.canEatRaw,
            industrial = if (row.isIndustrialProduct) true else null,
            imageUrl = row.imageUrl,
        )
    }
}

/**
 * The builder row a saved item reopens as. With its [portion], exactly as it was entered. Without one (a meal
 * saved before the field existed), the saved weight becomes a single portion in grams with no serving unit
 * and no yield factor, so a method change cannot convert it: the old behaviour, kept for old meals.
 *
 * [unit] is that single portion's unit: grams for a meal item, the food's own unit for a dish food (an
 * imported `ml` food has no portion and must stay in millilitres).
 */
fun savedItemRow(
    id: String,
    label: String,
    ingredientId: String,
    cookingMethod: String,
    quantity: Double,
    measuredState: String,
    portion: ItemPortion?,
    unit: String = "g",
): MealIngredient = portion?.row(id, label, ingredientId, cookingMethod, quantity, measuredState) ?: MealIngredient(
    id = id,
    label = label,
    ingredientId = ingredientId,
    cookingMethod = cookingMethod,
    quantity = quantity,
    unit = unit,
    measuredState = measuredState,
    basePortionG = quantity,
    portionFactor = 1.0,
    servingUnits = emptyList(),
    selectedUnit = null,
    unitCount = 1.0,
    displayUnit = unit,
    canEatRaw = null,
    yieldFactors = emptyMap(),
    imageUrl = null,
    servingMode = null,
)
