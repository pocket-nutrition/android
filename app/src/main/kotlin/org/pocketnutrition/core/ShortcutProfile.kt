// SPDX-License-Identifier: MPL-2.0
package org.pocketnutrition.core

/**
 * One quick button under the value field.
 *
 * [Increment.emoji] is nullable and genuinely absent rather than empty for an unrecognised unit — the
 * corpus emits no `emoji` key at all in that case, and the distinction matters: a port that
 * substitutes "" or a placeholder glyph renders a gap where the design expects nothing.
 */
sealed interface Shortcut {
    data class Multiplier(val label: String, val factor: Double) : Shortcut
    data class Increment(val label: String, val emoji: String?, val grams: Int) : Shortcut

    /** The product's whole pack, "Le paquet": sets the portion to [grams], in the display unit (website#215). */
    data class Pack(val label: String, val grams: Int) : Shortcut
}

/**
 * The row of at most four quick buttons under the value field.
 *
 * Two shapes:
 *
 * - **No usable serving unit** → the three base-portion multipliers, Demi / 1 Part / Double. Three
 *   entries, not four: no anchor is added on this path, because the multipliers already include 1.
 * - **At least one** → a single "1 Part" anchor followed by up to three Knowledge increments, in
 *   whatever order Knowledge returned them. They are deliberately not sorted by weight.
 *
 * Either shape may end with a [Shortcut.Pack] chip, "Le paquet", which takes one of the four places.
 *
 * Two filters decide "usable". The item, pack and manufacturer's-serving units are excluded: the first is
 * already covered by the multipliers, and the other two are what the server resolved [basePortionG]
 * ("1 Part", the API's `servingG`) from, so a chip of their own would repeat it. And a unit whose weight
 * rounds below 1 is dropped, because a 0,2 g pinch is a button that adds nothing. Either filter can empty
 * the list, and when it does the multipliers come back — which is how the stated invariant holds: **the
 * result always has between 2 and 4 entries.**
 *
 * The pack comes back as its own chip when it weighs at least 1 and differs from [basePortionG] after
 * rounding — a 125 g yoghurt has none. Null [basePortionG] (no row yet) always gives the pack its chip.
 *
 * Pinned by the `shortcut-profile`/`shortcut-profile-en` suites of the shared behavioural corpus.
 */
fun shortcutProfile(
    servingUnits: List<ServingUnit>,
    displayUnit: String,
    lang: String,
    basePortionG: Double? = null,
): List<Shortcut> {
    val pack = packShortcut(servingUnits, displayUnit, lang, basePortionG)
    val tail = listOfNotNull(pack)
    val increments = servingUnits
        .filterNot { it.unit in PORTION_UNITS }
        .map { it to roundHalfUp(measure(it, displayUnit)) }
        .filter { (_, grams) -> grams >= 1 }
        .take(MAXIMUM_INCREMENTS - tail.size)
        .map { (unit, grams) ->
            Shortcut.Increment(
                label = pickLocalized(unit.labels, lang) ?: unit.unit,
                emoji = servingUnitEmoji(unit.unit),
                grams = grams,
            )
        }

    if (increments.isEmpty()) return baseMultipliers(lang) + tail
    val onePartLabel = if (lang == "en") "1 Serving" else "1 Part"
    return listOf(Shortcut.Multiplier(label = onePartLabel, factor = 1.0)) + increments + tail
}

/** The "Le paquet" chip, or null without a pack, with an empty one, or when it already is "1 Part". */
private fun packShortcut(
    servingUnits: List<ServingUnit>,
    displayUnit: String,
    lang: String,
    basePortionG: Double?,
): Shortcut.Pack? {
    val pack = servingUnits.firstOrNull { it.unit == PACKAGE_UNIT } ?: return null
    val amount = roundHalfUp(measure(pack, displayUnit))
    if (amount < 1) return null
    if (basePortionG != null && amount == roundHalfUp(basePortionG)) return null
    return Shortcut.Pack(label = if (lang == "en") "Whole pack" else "Le paquet", grams = amount)
}

private const val PACKAGE_UNIT = "package"

/** Units that are the base portion itself rather than an amount to add to it: never increments. */
private val PORTION_UNITS = setOf("item", PACKAGE_UNIT, "serving")

/**
 * Which of the two weights a unit contributes.
 *
 * **A naming wart worth knowing before porting.** For a volume food the increment comes from
 * `volumeMl` while the output field is still called `grams`. Reading `grams` for a millilitre food
 * gives 0, the unit is then dropped as sub-gram, and the row silently degrades to the multipliers —
 * no error anywhere.
 */
private fun measure(unit: ServingUnit, displayUnit: String): Double =
    if (displayUnit == "ml") unit.volumeMl else unit.grams

/**
 * The fallback path when nothing is usable, per language.
 *
 * These three labels differ from the anchor ladder's — `portionAnchors.half` is "Demi" and `.onePart`
 * is "1 Part", where the ladder uses "Petite" and "1 part" with a lowercase p. Two similar-looking
 * sets that are not the same set, in either language.
 */
private fun baseMultipliers(lang: String): List<Shortcut> =
    if (lang == "en") BASE_MULTIPLIERS_EN else BASE_MULTIPLIERS_FR

private val BASE_MULTIPLIERS_FR = listOf(
    Shortcut.Multiplier("Demi", 0.5),
    Shortcut.Multiplier("1 Part", 1.0),
    Shortcut.Multiplier("Double", 2.0),
)

private val BASE_MULTIPLIERS_EN = listOf(
    Shortcut.Multiplier("Half", 0.5),
    Shortcut.Multiplier("1 Serving", 1.0),
    Shortcut.Multiplier("Double", 2.0),
)

/** One anchor plus three increments fills the row. */
private const val MAXIMUM_INCREMENTS = 3

/**
 * Cosmetic icon per serving-unit type, hardcoded because this is a pure function over a closed
 * vocabulary — and pinned entry by entry by the `serving-unit-emoji` suite, so drift fails a test.
 *
 * Seven of the ten units in `pocket-nutrition-knowledge/serving_unit_types.yaml` carry a glyph.
 * `shot`, `bowl` and `scoop` deliberately do not: none has an unambiguous glyph, 🥣 is already the cup,
 * and a wrong icon is worse than none. A unit outside the vocabulary is treated the same way, so
 * nothing here ever needs a placeholder.
 *
 * Before contracts 1.3.0 the corpus pinned only three of these entries, so this table shipped
 * incomplete. Filling it in from the sandbox was not an option — that repo was AGPL-3.0 to this one's
 * MPL-2.0 — so the map was pinned upstream as its own suite instead. Adding a glyph still means a
 * vector first.
 */
fun servingUnitEmoji(unit: String): String? = when (unit) {
    "pinch" -> "🤏"
    "teaspoon", "tablespoon" -> "🥄"
    "cup" -> "🥣"
    "handful" -> "✊"
    "small_handful" -> "🤲"
    "glass" -> "🥛"
    else -> null
}
