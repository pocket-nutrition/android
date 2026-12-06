// SPDX-License-Identifier: MPL-2.0
package org.pocketnutrition.core

// The day's figures as the Journal (and later Aujourd'hui) prints them: sums per slot and for the day, and
// numbers grouped by thousands. Ported from the sandbox reference (`todayCard.ts`), mirrored by iOS
// `DaySlotTotals.swift`; the `day-slot-totals` and `grouped-number` vector suites are the contract.

/** One saved meal as far as the day's sums go: its slot and its saved totals. */
data class SlotMeal(
    val slot: MealSlot,
    val energyKcal: Double,
    val proteinG: Double,
    val carbohydratesG: Double,
    val fatG: Double,
)

/** Whole kcal and whole grams, each rounded half-up once from its own unrounded sum. */
data class Sums(
    /** The number of meals summed. 0 means "Pas encore noté", never "0 kcal". */
    val meals: Int,
    val energyKcal: Int,
    val proteinG: Int,
    val carbohydratesG: Int,
    val fatG: Int,
)

data class SlotSums(val slot: MealSlot, val sums: Sums)

/** [slots] is always the four slots, in the order the screens list them. */
data class DaySums(val slots: List<SlotSums>, val day: Sums)

private fun sum(meals: List<SlotMeal>): Sums {
    fun add(pick: (SlotMeal) -> Double): Int = roundHalfUp(meals.fold(0.0) { total, meal -> total + pick(meal) })
    return Sums(meals.size, add { it.energyKcal }, add { it.proteinG }, add { it.carbohydratesG }, add { it.fatG })
}

/**
 * Sums per slot and for the day, summed in input order. The day is rounded once from the raw sum, not added
 * up from the rounded slots, so it can differ from them by one.
 */
fun daySums(meals: List<SlotMeal>): DaySums = DaySums(
    slots = MealSlot.inDayOrder.map { slot -> SlotSums(slot, sum(meals.filter { it.slot == slot })) },
    day = sum(meals),
)

/** U+202F NARROW NO-BREAK SPACE, the CLDR French grouping separator. */
private const val FRENCH_GROUP = " "

/**
 * A number already rounded, as the day line, the slot headers and the food rows print it: decimal comma (fr)
 * or point (en), and the integer part grouped by three from 1000 up, with a narrow no-break space (fr) or a
 * comma (en). Not a locale formatter, for the reason [formatFrenchNumber] gives: stringify, group, substitute.
 */
fun formatGroupedNumber(value: Double, lang: String): String {
    val text = formatEnglishNumber(value)
    val negative = text.startsWith("-")
    val unsigned = if (negative) text.drop(1) else text
    val whole = unsigned.substringBefore('.')
    val fraction = if ('.' in unsigned) unsigned.substringAfter('.') else null
    val french = lang != "en"
    // Groups of three from the right, so a leading group may be shorter: "1 234 567".
    val groups = ArrayDeque<String>()
    var end = whole.length
    while (end > 0) {
        groups.addFirst(whole.substring(maxOf(0, end - 3), end))
        end -= 3
    }
    val grouped = groups.joinToString(if (french) FRENCH_GROUP else ",")
    val decimal = fraction?.let { (if (french) "," else ".") + it } ?: ""
    return (if (negative) "-" else "") + grouped + decimal
}

/** U+00A0 NO-BREAK SPACE between a figure and its unit. */
private const val UNIT_SPACE = "\u00A0"

/**
 * "1 215 kcal": a whole kcal figure, grouped, then a no-break space so the figure and its unit never wrap apart
 * (`kcal-text`, website#225).
 */
fun formatKcal(value: Int, lang: String): String = "${formatGroupedNumber(value.toDouble(), lang)}${UNIT_SPACE}kcal"
