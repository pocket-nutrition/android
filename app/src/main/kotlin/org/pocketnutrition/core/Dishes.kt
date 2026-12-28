// SPDX-License-Identifier: MPL-2.0
package org.pocketnutrition.core

import java.text.Collator
import java.time.ZoneId
import java.util.Locale
import java.util.UUID
import kotlinx.serialization.KSerializer
import kotlinx.serialization.Serializable
import kotlinx.serialization.descriptors.SerialDescriptor
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.encoding.Encoder

// Mes plats (meal-logging topic 4, step 6): the dishes saved on this phone, their foods, and the rules the
// tab, the detail editor and the add screen's dish mode share. Local only (decision 6); the shared dish file
// (step 7) moves them between phones. iOS `Dishes.swift` holds the same rules, tested with the same cases
// (`DishesTest` here, `DishesTests` there).

/**
 * One food of a dish: what it is, how much of it, and how it is cooked and weighed. Never its nutrition: a
 * dish's kcal come from `POST /nutrition` (see [Dish.kcalPerPortion]).
 *
 * The file keeps [quantity] under `quantityG`, the key dishes have always used (they were meal items), and
 * [unit] beside it since shortcuts file version 3 ([DishItemSerializer]).
 */
@Serializable(with = DishItemSerializer::class)
data class DishItem(
    val id: String = UUID.randomUUID().toString(),
    val ingredientId: String?,
    val label: String,
    /** In [unit]. */
    val quantity: Double,
    /**
     * "g" or "ml", on the item itself since file version 3. Before, the unit lived only inside [portion], and
     * a food without a portion was sent as grams, so 200 ml of milk came back as 200 g (the gap step 7a
     * found). An older item reads it from its portion, else grams ([dishItemUnit]).
     */
    val unit: String,
    val cookingMethod: String,
    val measuredState: String,
    /**
     * The row's portion ladder, cached API data, so the food reopens as it was entered. Absent on a food that
     * never went through the add screen (an imported one).
     */
    val portion: ItemPortion? = null,
    /**
     * "À vérifier" on the dish's screen: a food imported from a dish file whose id the catalogue no longer
     * knows (found again by its name, or kept by its id alone). Stays until the food is replaced or removed.
     * Written only when true.
     */
    val toCheck: Boolean = false,
) {
    /**
     * The add screen's row for this food, in its own unit: with its portion as it was entered, else the
     * quantity as a single portion.
     */
    fun row(id: String): MealIngredient = savedItemRow(
        id = id,
        label = label,
        ingredientId = ingredientId ?: id,
        cookingMethod = cookingMethod,
        quantity = quantity,
        measuredState = measuredState,
        portion = portion,
        unit = unit,
    ).copy(unit = unit)

    /** The same food, [parts] portions of a dish made for [servings] (`scale-dish-quantity`). */
    fun scaled(servings: Int, parts: Double): DishItem =
        copy(quantity = scaleDishQuantity(quantity, servings.toDouble(), parts))

    companion object {
        /**
         * A row of the add screen, saved into a dish: its quantity in its own unit, and its portion. A row
         * rebuilt from a dish food keeps that food's id, so saving unchanged foods changes nothing.
         */
        fun of(row: MealIngredient): DishItem = DishItem(
            id = row.id.takeIf(::isUuid) ?: UUID.randomUUID().toString(),
            ingredientId = row.catalogueId,
            label = row.label,
            quantity = row.quantity,
            unit = dishItemUnit(row.unit, null),
            cookingMethod = row.cookingMethod,
            measuredState = row.measuredState,
            portion = ItemPortion.of(row),
        )

        private fun isUuid(text: String): Boolean = runCatching { UUID.fromString(text) }.isSuccess
    }
}

/**
 * The unit of a dish food: its own when stored, else its portion's (a version 1 or 2 file), else grams.
 * Anything but "ml" reads as grams, the unit every older item was sent in.
 */
fun dishItemUnit(stored: String?, portionUnit: String?): String =
    if ((stored ?: portionUnit ?: "g").lowercase() == "ml") "ml" else "g"

/** A dish food as the shortcuts file writes it. Versions 1 and 2 wrote meal items: no `unit`, extra fields. */
@Serializable
private class DishItemFile(
    val id: String = UUID.randomUUID().toString(),
    val ingredientId: String? = null,
    val label: String,
    val quantityG: Double,
    val unit: String? = null,
    val cookingMethod: String,
    val measuredState: String,
    val portion: ItemPortion? = null,
    val toCheck: Boolean? = null,
)

/** Reads every dish food written so far, and gives each its unit ([dishItemUnit]); writes version 3. */
object DishItemSerializer : KSerializer<DishItem> {
    override val descriptor: SerialDescriptor = DishItemFile.serializer().descriptor

    override fun serialize(encoder: Encoder, value: DishItem) {
        encoder.encodeSerializableValue(
            DishItemFile.serializer(),
            DishItemFile(
                id = value.id,
                ingredientId = value.ingredientId,
                label = value.label,
                quantityG = value.quantity,
                unit = value.unit,
                cookingMethod = value.cookingMethod,
                measuredState = value.measuredState,
                portion = value.portion,
                toCheck = if (value.toCheck) true else null,
            ),
        )
    }

    override fun deserialize(decoder: Decoder): DishItem {
        val file = decoder.decodeSerializableValue(DishItemFile.serializer())
        return DishItem(
            id = file.id,
            ingredientId = file.ingredientId,
            label = file.label,
            quantity = file.quantityG,
            unit = dishItemUnit(file.unit, file.portion?.unit),
            cookingMethod = file.cookingMethod,
            measuredState = file.measuredState,
            portion = file.portion,
            toCheck = file.toCheck == true,
        )
    }
}

/**
 * A dish: its foods and quantities for [servings] portions (a gratin for 4 is saved once, eaten a quarter at a
 * time).
 */
@Serializable
data class Dish(
    val id: String = UUID.randomUUID().toString(),
    val name: String,
    val servings: Int,
    val items: List<DishItem>,
    val createdAtEpochMs: Long,
    val updatedAtEpochMs: Long,
    val lastUsedAtEpochMs: Long? = null,
    val useCount: Int = 0,
    /**
     * The kcal of one portion, from the API's last answer for these foods: a cache of an API result, like a
     * saved meal's totals, never embedded data and never exported. Null until known (shown "—"), cleared when
     * the foods change, rescaled when the servings change.
     */
    val kcalPerPortion: Double? = null,
    /** The answer had a food with no known energy: [kcalPerPortion] is only a minimum. Written only when true. */
    val kcalIsMinimum: Boolean = false,
) {
    /** One portion's kcal as a sum: unknown, exact or a minimum. */
    val portionKcal: NutrientSum get() = NutrientSum(kcalPerPortion, kcalIsMinimum)

    private fun withPortionKcal(total: NutrientSum?): Dish =
        copy(kcalPerPortion = total?.total?.let { it / servings }, kcalIsMinimum = total?.minimum == true)

    /**
     * Other foods: the cached kcal no longer describe them, unless the caller has the API's answer for the new
     * foods ([kcalTotal], the whole dish).
     */
    fun withItems(incoming: List<DishItem>, nowEpochMs: Long, kcalTotal: NutrientSum? = null): Dish {
        // The add screen's rows carry no "À vérifier": a food still the same one keeps its flag.
        val newItems = incoming.map { item ->
            val old = items.firstOrNull { it.id == item.id }
            if (old != null && old.toCheck && old.ingredientId == item.ingredientId && old.label == item.label) {
                item.copy(toCheck = true)
            } else {
                item
            }
        }
        val changed = copy(items = newItems, updatedAtEpochMs = nowEpochMs)
        return if (newItems != items || kcalTotal != null) changed.withPortionKcal(kcalTotal) else changed
    }

    /**
     * The same foods for another number of portions: one portion is a different share of the same total, so the
     * cached kcal are rescaled rather than asked again.
     */
    fun withServings(count: Int, nowEpochMs: Long): Dish {
        val portions = count.coerceAtLeast(1)
        if (portions == servings) return this
        return copy(
            servings = portions,
            updatedAtEpochMs = nowEpochMs,
            kcalPerPortion = kcalPerPortion?.let { it * servings / portions },
        )
    }

    /** Null when the trimmed name is empty: a dish always has a name. */
    fun renamed(newName: String, nowEpochMs: Long): Dish? {
        val trimmed = newName.trim()
        if (trimmed.isEmpty()) return null
        return copy(name = trimmed, updatedAtEpochMs = nowEpochMs)
    }

    /** "Dupliquer": a new dish with the same foods (new ids), never used yet. */
    fun duplicated(name: String, nowEpochMs: Long): Dish = Dish(
        name = name,
        servings = servings,
        items = items.map { it.copy(id = UUID.randomUUID().toString()) },
        createdAtEpochMs = nowEpochMs,
        updatedAtEpochMs = nowEpochMs,
        kcalPerPortion = kcalPerPortion,
        kcalIsMinimum = kcalIsMinimum,
    )

    fun markedUsed(nowEpochMs: Long): Dish = copy(lastUsedAtEpochMs = nowEpochMs, useCount = useCount + 1)

    /**
     * The API's answer for [answeredItems] at [answeredServings], kept only if the dish still has those foods
     * and portions: an answer that lands after an edit describes a dish that no longer exists.
     */
    fun withKcal(total: NutrientSum?, answeredItems: List<DishItem>, answeredServings: Int): Dish {
        if (answeredItems != items || answeredServings != servings) return this
        return withPortionKcal(total)
    }

    /** [parts] portions of the dish, as meal items: what "+" in the add screen and "Ajouter au dîner" add. */
    fun portion(parts: Double = 1.0): List<DishItem> = items.map { it.scaled(servings, parts) }

    companion object {
        /**
         * A new dish from the add screen's rows (dish mode, or "Enregistrer comme plat"): the name trimmed, at
         * least one portion, and the kcal per portion when the screen already has the API's answer.
         */
        fun new(name: String, servings: Int, items: List<DishItem>, nowEpochMs: Long, kcalTotal: NutrientSum? = null): Dish {
            val portions = servings.coerceAtLeast(1)
            return Dish(
                name = name.trim(),
                servings = portions,
                items = items,
                createdAtEpochMs = nowEpochMs,
                updatedAtEpochMs = nowEpochMs,
            ).withPortionKcal(kcalTotal)
        }
    }
}

/**
 * A dish's whole kcal from the API's per-food answer ([nutrientSum]; null entries are foods with no known energy).
 * Null when none is known.
 */
fun dishKcalTotal(itemKcal: List<Double?>): NutrientSum? =
    nutrientSum(itemKcal).takeIf { itemKcal.isNotEmpty() && it.total != null }

/**
 * Mes plats' order, which the add screen's Mes plats tab and pill share: starred dishes first, then the most
 * used, then the most recently used (or created), then by name.
 */
fun dishesInListOrder(dishes: List<Dish>, isStarred: (Dish) -> Boolean): List<Dish> {
    // Accents and case set apart only when the letters tie, as iOS's localizedStandardCompare does.
    val names = Collator.getInstance(Locale.ROOT).apply { strength = Collator.SECONDARY }
    return dishes.sortedWith(
        compareByDescending<Dish> { isStarred(it) }
            .thenByDescending { it.useCount }
            .thenByDescending { it.lastUsedAtEpochMs ?: it.createdAtEpochMs }
            .thenComparator { a, b -> names.compare(a.name, b.name) },
    )
}

/**
 * When a dish added from its detail ("Ajouter au dîner · 19:30") is eaten: now in the slot of the current
 * time, else today at the chosen slot's usual time, as the add screen does for a slot's "+".
 */
fun dishMealDate(slot: MealSlot, nowEpochMs: Long, zone: ZoneId = ZoneId.systemDefault()): Long =
    if (mealSlotAt(nowEpochMs, zone) == slot) nowEpochMs else defaultTimeFor(slot, nowEpochMs, zone)

/**
 * What the add screen composes: a meal for a slot, or a dish (meal-logging step 6, "dish mode"). In dish mode
 * the tray's button reads "Enregistrer le plat"; a new dish then asks for its name and servings, an existing
 * one takes the new foods.
 */
sealed interface AddScreenMode {
    data object Meal : AddScreenMode

    /** `null` for "Nouveau plat", else the dish whose foods are being edited. */
    data class Dish(val id: String?) : AddScreenMode

    val isDish: Boolean get() = this is Dish

    /** Saving asks for a name and servings: a new dish only. */
    val asksForName: Boolean get() = this is Dish && id == null

    /**
     * The tiles that make sense: a dish is foods and portions, so only the barcode adds to it. Photo and
     * dictation file a meal capture in the journal, which a dish has no place for.
     */
    val showsCaptureTiles: Boolean get() = this == Meal
}

/**
 * The catalogue id to send and to save, null for a food known only by its name. A row built from a saved food
 * without an id carries its own row id in `ingredientId` ([DishItem.row], `MealItem.asMealIngredient`);
 * sending that as an id would make the API look for a food that does not exist instead of reading the name.
 */
val MealIngredient.catalogueId: String? get() = ingredientId.takeUnless { it == id || it.isEmpty() }

/**
 * The row at [to], as one portion of that weight: how a dish's food is resized to the portion eaten, its
 * ladder restarting from there. [to] is in the state the row is weighed in, and the base portion is always
 * a raw weight, so a cooked weight is divided by its yield.
 */
fun MealIngredient.resized(to: Double): MealIngredient {
    val raw = if (measuredState == "cooked") to / resolveYieldFactor(yieldFactors, cookingMethod) else to
    return copy(quantity = to, basePortionG = raw, portionFactor = 1.0, unitCount = 1.0)
}
