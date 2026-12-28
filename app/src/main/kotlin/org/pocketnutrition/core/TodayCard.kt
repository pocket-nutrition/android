// SPDX-License-Identifier: MPL-2.0
package org.pocketnutrition.core

import org.pocketnutrition.core.strings.AppTexts

// Aujourd'hui's figures (meal-logging topics 1, 1b and 1d): the day's key kcal figure, salt from sodium, the
// value text of each nutrient line of "Bilan du jour", and which lines the card draws. Ported from the
// sandbox reference (`todayCard.ts`), mirrored by iOS `TodayCard.swift`; the `kcal-figure`,
// `salt-from-sodium`, `nutrient-line` and `card-lines` vector suites are the contract. The day and slot
// sums are in DaySlotTotals.kt.

// ── Key figure ──────────────────────────────────────────────────────────────

data class KcalFigure(
    val kind: Kind,
    /** The figure shown big: kcal left, kcal past the target, or kcal eaten. Never negative. */
    val kcal: Int,
    /** The day's kcal as shown, rounded half-up once from the unrounded sum. */
    val consumedKcal: Int,
    /** The target as shown, whole kcal; null with targets off. */
    val targetKcal: Int?,
) {
    enum class Kind(val id: String) {
        /** The target is not reached yet: "885 kcal restantes". */
        REMAINING("remaining"),

        /** Past the target: "120 kcal au-delà", ink, never red. */
        BEYOND("beyond"),

        /** No energy target (targets off): "1 215 kcal aujourd'hui". */
        CONSUMED("consumed"),
    }

    /** How far round the ring goes: consumed over target, full past it, null without a target. */
    val ringFraction: Double?
        get() = targetKcal?.takeIf { it > 0 }?.let { minOf(consumedKcal.toDouble() / it, 1.0) }
}

/**
 * The day's key figure. Consumed and target are each rounded half-up to whole kcal first, and the remaining
 * figure is the difference of those two displayed numbers, so "885 restantes" and "1 215 / 2 100" always add
 * up on screen. A missing or non-positive target means targets are off.
 */
fun kcalFigure(consumedKcal: Double, targetKcal: Double?): KcalFigure {
    val consumed = roundHalfUp(consumedKcal)
    if (targetKcal == null || targetKcal <= 0) return KcalFigure(KcalFigure.Kind.CONSUMED, consumed, consumed, null)
    val target = roundHalfUp(targetKcal)
    val left = target - consumed
    return if (left >= 0) {
        KcalFigure(KcalFigure.Kind.REMAINING, left, consumed, target)
    } else {
        KcalFigure(KcalFigure.Kind.BEYOND, -left, consumed, target)
    }
}

/** The key figure's two numbers as they print, without their unit. */
data class KcalFigureTexts(val kcal: String, val consumed: String)

/**
 * "≥" goes on what was eaten, and on the kcal past the target, which are then a minimum too. The kcal left are a
 * difference, not a sum: they stay plain. Both are "—" when no food of the day knows its energy.
 */
fun kcalFigureTexts(figure: KcalFigure, eaten: NutrientSum, lang: String): KcalFigureTexts {
    if (eaten.total == null) return KcalFigureTexts(UNKNOWN_FIGURE, UNKNOWN_FIGURE)
    return KcalFigureTexts(
        kcal = formatWhole(figure.kcal, lang, eaten.minimum && figure.kind != KcalFigure.Kind.REMAINING),
        consumed = formatWhole(figure.consumedKcal, lang, eaten.minimum),
    )
}

// ── Salt ────────────────────────────────────────────────────────────────────

/** Salt in grams from sodium in mg: sodiumMg x 2.5 / 1000, in that order, rounded half-up to one decimal. */
fun saltFromSodium(sodiumMg: Double?): Double? {
    if (sodiumMg == null) return null
    return roundHalfUp((sodiumMg * 2.5 / 1000) * 10) / 10.0
}

// ── Nutrient lines ──────────────────────────────────────────────────────────

/** A line's target in the key's own unit. Both bounds null is no target. */
data class LineTarget(val min: Double?, val max: Double?)

data class NutrientLine(
    /** The value text on the right of the line: "62 / 75 g", "49 g", "0,5 g · limite 5 g", "—". */
    val text: String,
    /** Whether the line draws a thin bar: only when a target exists. */
    val bar: Boolean,
    /** A limit (max only): the bar is ink, and the text says "limite". */
    val limit: Boolean,
)

private fun lineUnit(key: String): String = when {
    key.endsWith("Kcal") -> "kcal"
    key.endsWith("Ug") -> "µg"
    key.endsWith("Mg") -> "mg"
    else -> "g"
}

/**
 * The value text of one card line, and whether it has a bar.
 *
 * kcal and g whole, mg and µg one decimal, all half-up; sodium becomes salt in g, one decimal (its target
 * too). Unknown total: "—". No target: "17 g". Limit (max only): "0,5 g · limite 5 g". Any other target:
 * "17 / 25 g" against min, else max, the same reference as day-progress's percent.
 * A total that is only a minimum ([nutrientSum]) gets "≥" in front: "≥ 17 / 25 g".
 */
fun nutrientLine(
    lang: String,
    nutrientKey: String,
    total: Double?,
    target: LineTarget?,
    minimum: Boolean = false,
): NutrientLine {
    val isSalt = nutrientKey == "sodiumMg"
    val unit = if (isSalt) "g" else lineUnit(nutrientKey)
    fun round(value: Double): Double = when {
        isSalt -> saltFromSodium(value) ?: 0.0
        unit == "kcal" || unit == "g" -> roundHalfUp(value).toDouble()
        else -> roundHalfUp(value * 10) / 10.0
    }
    fun show(value: Double) = formatGroupedNumber(round(value), lang)
    val min = target?.min
    val max = target?.max

    if (total == null) return NutrientLine(UNKNOWN_FIGURE, bar = false, limit = false)
    val eaten = minimumText(show(total), minimum)
    if (min == null && max == null) return NutrientLine("$eaten\u00A0$unit", bar = false, limit = false)
    if (min == null && max != null) {
        val text = AppTexts(lang).dayCardLineLimit(value = "$eaten\u00A0$unit", limit = "${show(max)}\u00A0$unit")
        return NutrientLine(text, bar = true, limit = true)
    }
    val reference = min ?: max ?: 0.0
    return NutrientLine("$eaten / ${show(reference)}\u00A0$unit", bar = true, limit = false)
}

// ── Card lines ──────────────────────────────────────────────────────────────

data class CardLines(
    val layout: Layout,
    /** The nutrients drawn on the card, in the person's order. */
    val shown: List<String>,
    /** Chosen nutrients left for Détail du jour. */
    val hidden: Int,
    /** The last row's label ("Voir les 4 autres"), null when nothing is hidden. */
    val more: String?,
) {
    enum class Layout(val id: String) {
        /** Topic 1's card: grams in three columns, or the macro bars beside the ring. */
        COMPACT("compact"),

        /** One line per nutrient, at most [MAX_CARD_LINES]. */
        LIST("list"),
    }
}

/** At most this many nutrient lines on the card. */
const val MAX_CARD_LINES = 6

/**
 * Which chosen nutrients the day card draws. kcal is always on top and never a line, so energyKcal is dropped
 * from the choice, as are repeats. Up to three: the compact card. More: the list, capped at six lines, then
 * "Voir les N autres" ("Voir l’autre" for one) for the rest.
 */
fun cardLines(chosen: List<String>, lang: String): CardLines {
    val keys = chosen.filter { it != "energyKcal" }.distinct()
    val shown = keys.take(MAX_CARD_LINES)
    val hidden = keys.size - shown.size
    val more = if (hidden == 0) null else AppTexts(lang).dayCardSeeOthers(hidden)
    return CardLines(if (keys.size <= 3) CardLines.Layout.COMPACT else CardLines.Layout.LIST, shown, hidden, more)
}
