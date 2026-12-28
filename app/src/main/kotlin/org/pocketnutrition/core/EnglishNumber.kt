// SPDX-License-Identifier: MPL-2.0
package org.pocketnutrition.core

import java.text.NumberFormat
import java.util.Locale
import kotlin.math.floor

/**
 * Renders a number the way the English UI writes it: a decimal point, and no decimal part at all on
 * a whole number — the mirror image of [formatFrenchNumber].
 *
 * **Do not reach for a locale-aware formatter here**, for the same reason [formatFrenchNumber] does
 * not: it would insert thousands separators that vary by platform and by the user's chosen locale.
 * The rule is pinned as "stringify, then leave the dot alone", which needs no formatter at all.
 *
 * Pinned by the `english-number` suite of the shared behavioural corpus.
 */
fun formatEnglishNumber(value: Double): String {
    if (value == floor(value)) return value.toInt().toString()
    return value.toString()
}

/** Formats [value] in [lang]. The one dispatcher every call site routes through. */
fun formatNumber(value: Double, lang: String): String = when (lang) {
    "en" -> formatEnglishNumber(value)
    "fr" -> formatFrenchNumber(value)
    else -> formatLocaleNumber(value, lang, grouped = false)
}

/**
 * A number as the platform writes it in [lang], for the languages no vector pins. Every decimal is kept: the
 * caller has already rounded.
 */
internal fun formatLocaleNumber(value: Double, lang: String, grouped: Boolean): String =
    NumberFormat.getNumberInstance(Locale.forLanguageTag(lang)).apply {
        isGroupingUsed = grouped
        maximumFractionDigits = MAXIMUM_DECIMALS
    }.format(value)

private const val MAXIMUM_DECIMALS = 15
