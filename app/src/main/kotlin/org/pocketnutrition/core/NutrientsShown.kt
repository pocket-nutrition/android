// SPDX-License-Identifier: MPL-2.0
package org.pocketnutrition.core

// "Nutriments affichés" (meal-logging topic 1b, decision 11): the ordered nutrients the day card shows.
//
// One list, not two. With daily targets on, the list is the targets' watch list itself, so the picker and the
// Objectifs screen edit the same thing; energy stays in the watch list (its ring) but is never offered here,
// since kcal is always on top of the card. With targets off, the list is stored on its own, and until the
// person changes it, it is the three macros. Nothing is migrated: someone with targets on already sees their
// watch list, and their own list is untouched until they turn targets off. iOS has the same rules in
// `NutrientsShown.swift`.

/**
 * @property targetsOn the list is the targets' watch list (on), or the person's own list (off).
 * @property watchKeys the targets' watch list as stored there, energy included.
 * @property ownKeys the person's own list, null until they change it.
 */
data class NutrientsShown(val targetsOn: Boolean, val watchKeys: List<String>, val ownKeys: List<String>?) {

    /** The nutrients shown, in the person's order: no energy, no unknown key, no repeat. */
    val chosen: List<String> get() = clean(if (targetsOn) watchKeys else ownKeys ?: DEFAULT_KEYS)

    /** The nutrients not chosen, in the catalogue's order. */
    val others: List<String> get() = chosen.toSet().let { picked -> CATALOGUE.filter { it !in picked } }

    /** Whether "Par défaut" would change anything. */
    val isDefault: Boolean get() = chosen == DEFAULT_KEYS

    /**
     * The same lists with [keys] chosen, written where the list lives: the watch list with targets on (energy
     * kept where it was), the own list with targets off.
     */
    fun choosing(keys: List<String>): NutrientsShown {
        val picked = clean(keys)
        return if (targetsOn) copy(watchKeys = watchKeys(picked, keepingEnergyOf = watchKeys)) else copy(ownKeys = picked)
    }

    /** Ticking adds the nutrient at the end of the list; unticking removes it. */
    fun toggling(key: String): NutrientsShown = chosen.let { choosing(if (key in it) it - key else it + key) }

    /** Moves a chosen nutrient up (negative) or down (positive), stopping at either end. */
    fun moving(key: String, by: Int): NutrientsShown {
        val current = chosen
        val from = current.indexOf(key)
        if (from < 0) return this
        val to = (from + by).coerceIn(0, current.size - 1)
        if (to == from) return this
        val next = current.toMutableList().apply { removeAt(from); add(to, key) }
        return choosing(next)
    }

    /** "Par défaut": the three macros. */
    fun resetting(): NutrientsShown = choosing(DEFAULT_KEYS)

    companion object {
        /** The card's default choice, and what "Par défaut" goes back to. */
        val DEFAULT_KEYS = listOf("proteinG", "carbohydratesG", "fatG")

        /** Kept in the watch list, never offered in the list. */
        const val ENERGY_KEY = "energyKcal"

        /** Every nutrient the API returns, in the schema's order, energy left out. */
        val CATALOGUE: List<String> = NUTRIENT_KEYS.filter { it != ENERGY_KEY }

        /** Known keys only, energy dropped, first occurrence kept. */
        fun clean(keys: List<String>): List<String> = keys.filter { it in CATALOGUE }.distinct()

        /**
         * The watch list once [chosen] is picked: energy keeps its place (first, in every preset) when the watch
         * list had it, so the rings keep their kcal ring.
         */
        fun watchKeys(chosen: List<String>, keepingEnergyOf: List<String>): List<String> {
            val index = keepingEnergyOf.indexOf(ENERGY_KEY)
            if (index < 0) return chosen
            return chosen.toMutableList().apply { add(minOf(index, size), ENERGY_KEY) }
        }
    }
}
