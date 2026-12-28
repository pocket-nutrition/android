// SPDX-License-Identifier: MPL-2.0
package org.pocketnutrition.core

import kotlinx.serialization.Serializable

/**
 * One piece of text in one language. The single shape every multilingual field on the wire uses —
 * [ServingUnit.labels], `IngredientDetail.names`/`.aliases`, [IngredientSuggestion.unitLabels] — in
 * place of what used to be a fixed `xxxFr`/`xxxEn` field pair per piece of text.
 *
 * The point of the shape: a third language is a knowledge-base data change only. Nothing that reads
 * a `List<LocalizedText>` needs to know how many languages exist or what their codes are.
 */
@Serializable
data class LocalizedText(val lang: String, val text: String)

/**
 * Picks the entry for [preferring], else English, else French, else the first there is, the same order as the
 * server. The one place this resolution rule is defined on this platform.
 */
fun pickLocalizedText(items: List<LocalizedText>, preferring: String): LocalizedText? =
    listOf(preferring, "en", "fr").firstNotNullOfOrNull { code -> items.firstOrNull { it.lang == code } }
        ?: items.firstOrNull()

/** The text of [pickLocalizedText], for a caller that does not need to know its language. */
fun pickLocalized(items: List<LocalizedText>, preferring: String): String? =
    pickLocalizedText(items, preferring)?.text
