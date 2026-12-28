// SPDX-License-Identifier: MPL-2.0
package org.pocketnutrition.model

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import org.pocketnutrition.api.NutritionalProfile
import org.pocketnutrition.core.MealSlot
import org.pocketnutrition.core.defaultTimeFor
import org.pocketnutrition.core.mealSlotAt
import org.pocketnutrition.core.sumNutrients

// One slot view: a slot of a day is one list of foods, whatever saved meal each food came from.
// These functions map what the person does to a food (add, edit, delete, undo) and the "J'ai mangé la même
// chose qu'hier" copy back to the meal records the journal stores, without changing the record's shape
// (meal record v2, per-food `macros` and the local `pending` mark optional). Mirrors iOS `SlotFoods.swift`,
// with the same test cases (`SlotFoodsTest`).
//
// Every food added is saved at once as its own record (part C), marked `pending` until `POST /nutrition`
// answers. Older meals may hold several foods: editing one of them splits it out into its own record,
// deleting one rewrites the meal, and a meal whose last food goes is deleted. A record whose figures changed
// is written `pending`, and the caller asks the server for it (now, or when the connection returns).

/**
 * One food of a slot, with the meal record it lives in. [isAwaitingFigures]: its record is `pending` and its own
 * figures are not known yet; the row shows "calcul…" or "à calculer" instead of kcal, and the slot's total
 * leaves it out.
 */
data class SlotFood(val mealId: String, val item: MealItem, val isAwaitingFigures: Boolean = false)

/**
 * How many meals [meals] hold: one per local day and slot with at least one record. Since every food
 * is saved as its own record, the record count is a food count; an older record holding several foods is one meal.
 */
fun journalMealCount(meals: List<SavedMeal>, zone: ZoneId = ZoneId.systemDefault()): Int =
    meals.map { Instant.ofEpochMilli(it.savedAtEpochMs).atZone(zone).toLocalDate() to it.effectiveSlot(zone) }.toSet().size

/**
 * The foods of [slot] among one day's [meals], as one list: meals oldest first (saving order on a tie), each
 * meal's foods in their order. A meal saved before slots is filed by its time. There is no meal level on screen.
 */
fun slotFoods(meals: List<SavedMeal>, slot: MealSlot, zone: ZoneId = ZoneId.systemDefault()): List<SlotFood> =
    meals
        .filter { it.effectiveSlot(zone) == slot }
        // sortedBy is stable: meals saved at the same instant keep their input order.
        .sortedBy { it.savedAtEpochMs }
        .flatMap { meal -> meal.items.map { SlotFood(meal.id, it, isAwaitingFigures(it, meal)) } }

/**
 * A record still waiting for its figures (`pending`, totals unknown: a food just added or edited, not computed
 * yet; an older version wrote zeros). Left out of the day's and the slot's sums, so a slot holding only such foods shows no "0 kcal" and no
 * "P 0 g". As iOS `MealRecordPayload.isAwaitingFigures`.
 */
val SavedMeal.isAwaitingFigures: Boolean get() = isPending && (totals == Macros.Unknown || totals == Macros.Zero)

/** Whether a food waits for the server: its record is `pending` and the food has no figures of its own. */
fun isAwaitingFigures(item: MealItem, meal: SavedMeal): Boolean = meal.isPending && foodFigures(item) == null

/**
 * Whether a slot (or a day) prints its "P 37 g · G 78 g · L 14 g" line: only when one of [foods] brings macros of
 * its own into the sums. A quick add's macros are unknown, a food awaiting its figures is left out of the sums, and
 * an unavailable food counts nothing: with only those, the line would print "P 0 g" as if it were known.
 * As iOS `showsMacros`.
 */
fun showsMacros(foods: List<SlotFood>): Boolean =
    foods.any { !it.item.isQuickAdd && it.item.available && !it.isAwaitingFigures }

/** The meal holding the food [itemId], if any. Item ids are unique across the journal. */
fun mealHolding(itemId: String, meals: List<SavedMeal>): SavedMeal? =
    meals.firstOrNull { meal -> meal.items.any { it.id == itemId } }

// ── Figures ──────────────────────────────────────────────────────────────────

/**
 * What a food knows of its own energy and macros: the server's figures, a quick add's typed energy only,
 * nothing for a food the server could not compute. Null for a computed food saved without per-food macros (a
 * meal saved before them): its share of the meal is not known.
 */
fun foodFigures(item: MealItem): Macros? {
    if (!item.available) return Macros.Unknown
    if (item.ingredientId == null && item.energyKcal != null) return Macros(energyKcal = item.energyKcal)
    return item.macros
}

/** A meal's totals summed from its foods' own figures; null when one food's share is not known. */
fun figureTotals(items: List<MealItem>): Macros? {
    var sum = Macros.Unknown
    for (item in items) sum += foodFigures(item) ?: return null
    return sum
}

/**
 * A meal's energy and macros: from its foods' own figures, so that a quick add saved with zeros by an older version
 * still knows its energy only, else its saved totals. As iOS `recordTotals`.
 */
fun recordTotals(meal: SavedMeal): Macros =
    if (meal.items.isEmpty()) meal.totals else figureTotals(meal.items) ?: meal.totals

/**
 * Whether a food carries the note "Données incomplètes": the server answered, but its energy, protein, fat or
 * carbohydrate is unknown. Never a quick add, nor an unavailable food, which has its own text.
 */
val MealItem.hasIncompleteFigures: Boolean get() = available && !isQuickAdd && macros?.isIncomplete == true

/** The server answered and does not know this food's energy: "—", not "calcul…" nor nothing. */
val MealItem.isEnergyUnknown: Boolean get() = available && !isQuickAdd && macros != null && macros.energyKcal == null

/** The server's answer for one food of a meal (`POST /nutrition`, per item). */
data class FoodAnswer(val isAvailable: Boolean, val macros: Macros, val nutrients: Map<String, Double>) {
    companion object {
        fun of(profile: NutritionalProfile) = FoodAnswer(profile.available, Macros.of(profile), profile.nutrients())
    }
}

/** The foods of a meal the server is asked about: every one but quick adds, in order. */
fun requestedFoods(meal: SavedMeal): List<MealItem> = meal.items.filterNot { it.isQuickAdd }

/**
 * The meal with the server's answers written in: each food's macros (or `available = false`), the totals and the
 * nutrients summed over the countable foods, a quick add counting its typed energy, and the `pending` mark
 * cleared. [answers] are for [requestedFoods], in order; null when they do not line up.
 */
fun answering(meal: SavedMeal, answers: List<FoodAnswer>, updatedAtEpochMs: Long): SavedMeal? {
    if (answers.size != requestedFoods(meal).size) return null
    val remaining = answers.iterator()
    var totals = Macros.Unknown
    var nutrients = emptyMap<String, Double>()
    val items = meal.items.map { item ->
        if (item.isQuickAdd) {
            val energy = item.energyKcal ?: 0.0
            totals += Macros(energyKcal = energy)
            nutrients = sumNutrients(nutrients, mapOf("energyKcal" to energy))
            return@map item
        }
        val answer = remaining.next()
        if (answer.isAvailable) {
            totals += answer.macros
            nutrients = sumNutrients(nutrients, answer.nutrients)
            item.copy(available = true, macros = answer.macros)
        } else {
            item.copy(available = false, macros = null)
        }
    }
    return meal.copy(items = items, totals = totals, nutrients = nutrients, updatedAtEpochMs = updatedAtEpochMs, pending = null)
}

// ── Changes ──────────────────────────────────────────────────────────────────

/**
 * What one action does to the journal: meals to write (new or replaced) and meals to delete. The written meals
 * marked `pending` are the ones the caller asks the server about ([toCompute]).
 */
data class JournalPatch(
    val upserts: List<SavedMeal> = emptyList(),
    val deletes: List<String> = emptyList(),
    /**
     * False when a meal's totals could not be worked out from its foods' figures (a meal saved before per-food
     * macros): the caller must ask the server first and write only its answer.
     */
    val isExact: Boolean = true,
) {
    /** The meals written `pending`: their figures are to be asked from the server. */
    val toCompute: List<String> get() = upserts.filter { it.isPending }.map { it.id }
}

// ── Adding ───────────────────────────────────────────────────────────────────

/**
 * Foods put into [slot] at once (a search result, a recent, a dish, a scan, a dictation): one record per food,
 * dated [savedAtEpochMs] one second apart so they keep their order. A food to compute is written `pending` with
 * no figures; a quick add counts its typed energy at once. Item ids are kept; [newId] names the records.
 */
fun addingFoods(
    items: List<MealItem>,
    slot: MealSlot,
    savedAtEpochMs: Long,
    nowEpochMs: Long,
    newId: () -> String,
): JournalPatch = JournalPatch(
    upserts = items.mapIndexed { index, item ->
        val savedAt = savedAtEpochMs + index * MS_PER_SECOND
        if (item.isQuickAdd) {
            val energy = item.energyKcal ?: 0.0
            SavedMeal(
                id = newId(), savedAtEpochMs = savedAt, updatedAtEpochMs = nowEpochMs, items = listOf(item),
                totals = Macros(energyKcal = energy), slot = slot, nutrients = mapOf("energyKcal" to energy),
            )
        } else {
            SavedMeal(
                id = newId(), savedAtEpochMs = savedAt, updatedAtEpochMs = nowEpochMs, items = listOf(item.awaitingFigures()),
                totals = Macros.Unknown, slot = slot, nutrients = null, pending = true,
            )
        }
    },
)

// ── Editing, deleting ────────────────────────────────────────────────

/**
 * A food's portion or cooking changed in its editor. In a record of that one food, the record is rewritten
 * `pending`, the food without figures. In an older meal of several foods, the food is split out into its own
 * `pending` record [newMealId], in the same slot and at the same time, and the meal goes on without it (as
 * [removingFood]). Null when the food is not in the meal, or is a quick add (nothing to compute).
 */
fun editingFood(
    item: MealItem,
    meal: SavedMeal,
    nowEpochMs: Long,
    newMealId: String,
    zone: ZoneId = ZoneId.systemDefault(),
): JournalPatch? {
    if (meal.items.none { it.id == item.id } || item.isQuickAdd) return null
    val edited = item.awaitingFigures()
    if (meal.items.size == 1) {
        val rewritten = meal.copy(
            items = listOf(edited), totals = Macros.Unknown, nutrients = null, updatedAtEpochMs = nowEpochMs, pending = true,
        )
        return JournalPatch(upserts = listOf(rewritten))
    }
    val patch = removingFood(item.id, meal, nowEpochMs) ?: return null
    val split = SavedMeal(
        id = newMealId, savedAtEpochMs = meal.savedAtEpochMs, updatedAtEpochMs = nowEpochMs, items = listOf(edited),
        totals = Macros.Unknown, slot = meal.effectiveSlot(zone), nutrients = null, pending = true,
    )
    return patch.copy(upserts = patch.upserts + split)
}

/**
 * Deleting one food: the meal without it, or no meal at all when it was the last one. The meal's totals are
 * worked out from its foods' figures, or from the old totals less the deleted food's; it is written `pending`,
 * its nutrients to be asked again. Null when the food is not in the meal.
 */
fun removingFood(itemId: String, meal: SavedMeal, nowEpochMs: Long): JournalPatch? {
    val removed = meal.items.firstOrNull { it.id == itemId } ?: return null
    val rest = meal.items.filter { it.id != itemId }
    if (rest.isEmpty()) return JournalPatch(deletes = listOf(meal.id))
    val totals = figureTotals(rest) ?: foodFigures(removed)?.let { meal.totals.minusFloored(it) }
    val kept = meal.copy(
        items = rest, totals = totals ?: meal.totals, nutrients = null, updatedAtEpochMs = nowEpochMs, pending = true,
    )
    return JournalPatch(upserts = listOf(kept), isExact = totals != null)
}

/**
 * Undoing [patch]: the meals it rewrote or deleted put back as they were in [originals], and the meals it
 * created deleted. Restored meals are dated [nowEpochMs], so the vault takes them over the change it may
 * already hold; their foods and figures are exactly as before.
 */
fun undoing(patch: JournalPatch, originals: List<SavedMeal>, nowEpochMs: Long): JournalPatch {
    val originalIds = originals.map { it.id }.toSet()
    return JournalPatch(
        upserts = originals.map { it.copy(updatedAtEpochMs = nowEpochMs) },
        deletes = patch.upserts.map { it.id }.filter { it !in originalIds },
    )
}

// ── The same as yesterday ────────────────────────────────────────────────────

/**
 * The slots of yesterday an empty slot of today offers to copy, in the order of their lines.
 * Déjeuner and Dîner offer yesterday's lunch and yesterday's dinner, since people eat the evening's leftovers the
 * next day at lunch; Petit-déjeuner and En-cas offer yesterday's same slot.
 */
fun sameAsYesterdaySources(slot: MealSlot): List<MealSlot> = when (slot) {
    MealSlot.LUNCH, MealSlot.DINNER -> listOf(MealSlot.LUNCH, MealSlot.DINNER)
    MealSlot.BREAKFAST, MealSlot.SNACK -> listOf(slot)
}

/**
 * One line of an empty slot's offer: yesterday's [meals] of [source], which one tap copies into today's slot.
 * [namesSource]: the line names its source ("Comme hier midi", "Comme hier soir") when the slot offers several;
 * otherwise it reads "J'ai mangé la même chose qu'hier". [meals] are oldest first (saving order on a tie), never
 * empty.
 */
data class YesterdayOffer(val source: MealSlot, val namesSource: Boolean, val meals: List<SavedMeal>)

/**
 * What an empty [slot] of today offers from yesterday ([sameAsYesterdaySources]): one line per source slot that
 * held at least one food yesterday. Empty once today's [slot] holds a meal, or when no source held a food.
 */
fun sameAsYesterday(
    today: List<SavedMeal>,
    yesterday: List<SavedMeal>,
    slot: MealSlot,
    zone: ZoneId = ZoneId.systemDefault(),
): List<YesterdayOffer> {
    if (today.any { it.effectiveSlot(zone) == slot }) return emptyList()
    val sources = sameAsYesterdaySources(slot)
    return sources.mapNotNull { source ->
        // sortedBy is stable: meals saved at the same instant keep their input order.
        val meals = yesterday
            .filter { it.effectiveSlot(zone) == source && it.items.isNotEmpty() }
            .sortedBy { it.savedAtEpochMs }
        if (meals.isEmpty()) null else YesterdayOffer(source, namesSource = sources.size > 1, meals = meals)
    }
}

/**
 * Copies of [meals] filed under [slot]: new meal and food ids, the same foods and figures (no new
 * calculation), dated [savedAtEpochMs] one second apart so they keep their order.
 */
fun copyingMeals(
    meals: List<SavedMeal>,
    slot: MealSlot,
    savedAtEpochMs: Long,
    nowEpochMs: Long,
    newId: () -> String,
): List<SavedMeal> = meals.mapIndexed { index, meal ->
    val id = newId()
    meal.copy(
        id = id,
        items = meal.items.map { it.copy(id = newId()) },
        savedAtEpochMs = savedAtEpochMs + index * MS_PER_SECOND,
        updatedAtEpochMs = nowEpochMs,
        slot = slot,
    )
}

/**
 * When a food put into [slot] on [day] is dated: now, when that is the day and the slot of the moment;
 * otherwise the slot's usual time on that day (`defaultMinutes`).
 */
fun slotTime(slot: MealSlot, day: LocalDate, nowEpochMs: Long, zone: ZoneId = ZoneId.systemDefault()): Long {
    val today = Instant.ofEpochMilli(nowEpochMs).atZone(zone).toLocalDate()
    if (day == today && mealSlotAt(nowEpochMs, zone) == slot) return nowEpochMs
    return defaultTimeFor(slot, day.atStartOfDay(zone).toInstant().toEpochMilli(), zone)
}

// ── Helpers ──────────────────────────────────────────────────────────────────

private const val MS_PER_SECOND = 1_000L

/** A food whose figures are to be asked again: no macros, and not yet known to be unavailable. */
private fun MealItem.awaitingFigures(): MealItem = copy(macros = null, available = true)

/** Never below zero: a meal's figures, rounded when they were saved, can be a hair under one food's. */
private fun Macros.minusFloored(other: Macros) = Macros(
    energyKcal = minusFloored(energyKcal, other.energyKcal),
    proteinG = minusFloored(proteinG, other.proteinG),
    carbohydratesG = minusFloored(carbohydratesG, other.carbohydratesG),
    fatG = minusFloored(fatG, other.fatG),
)

private fun minusFloored(value: Double?, other: Double?): Double? = value?.let { maxOf(0.0, it - (other ?: 0.0)) }
