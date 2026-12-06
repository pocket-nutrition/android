// SPDX-License-Identifier: MPL-2.0
package org.pocketnutrition.core

import java.text.Normalizer

// The add screen's filters while typing (meal-logging topic 3, decision 12; website#211): the pills Tout ·
// Aliments · Vendu en magasin · Mes plats. Mes plats filters the phone's dishes by name; Aliments and Vendu en
// magasin filter the API results by their `productType`; Tout lists the foods, then two products (T3). The
// `search-filter`, `dish-name-match`, `search-filter-counts` and `tout-sections` suites are the contract; iOS
// `SearchFilter.swift` is the same rules.

/**
 * The pills shown while the search field holds text, in their on-screen order (website#211): the products pill
 * third, so its longer name is never cut by the screen edge.
 */
enum class SearchPill(val id: String) { ALL("all"), FOODS("foods"), PRODUCTS("products"), DISHES("dishes") }

/**
 * Which catalogue pill an API result belongs to: "ingredient" and "recipe" are Aliments, "off_product" is
 * Vendu en magasin. Anything else, including no value at all, is in neither and shows under Tout only.
 */
fun searchFilter(productType: String?): SearchPill? = when (productType) {
    "ingredient", "recipe" -> SearchPill.FOODS
    "off_product" -> SearchPill.PRODUCTS
    else -> null
}

private val COMBINING_MARKS = Regex("[\\u0300-\\u036f]")
// `\p{Z}` beside `\s` makes a no-break space typed or pasted count as whitespace too, as Swift's
// `isWhitespace` does. Not the `(?U)` flag: Android's ICU regex engine rejects it at runtime.
private val WHITESPACE = Regex("[\\s\\p{Z}]+")

/**
 * A dish name or a typed query, folded for matching: accents removed (NFD, combining marks U+0300–U+036F
 * dropped), lower case, œ → oe, æ → ae, ’ → ', whitespace runs collapsed to one space, trimmed.
 */
fun foldDishName(text: String): String =
    Normalizer.normalize(text, Normalizer.Form.NFD)
        .replace(COMBINING_MARKS, "")
        .lowercase()
        .replace("œ", "oe")
        .replace("æ", "ae")
        .replace("’", "'")
        .trim()
        .replace(WHITESPACE, " ")

/**
 * Whether a dish (or a favourite) matches the typed text: the whole folded query is a substring of the
 * folded name. The query is never split into terms, so a multi-food query finds no dish; a blank query
 * matches nothing.
 */
fun dishNameMatches(name: String, query: String): Boolean {
    val needle = foldDishName(query)
    return needle.isNotEmpty() && foldDishName(name).contains(needle)
}

/** The count shown on each pill. */
data class SearchFilterCounts(val all: Int, val dishes: Int, val foods: Int, val products: Int) {
    fun count(pill: SearchPill): Int = when (pill) {
        SearchPill.ALL -> all
        SearchPill.DISHES -> dishes
        SearchPill.FOODS -> foods
        SearchPill.PRODUCTS -> products
    }
}

/**
 * Tout counts every API result (the phone's matches are a section of it, not part of its count), Mes plats
 * the dishes whose name matches, Aliments and Vendu en magasin the API results by [searchFilter].
 */
fun searchFilterCounts(query: String, productTypes: List<String?>, dishNames: List<String>): SearchFilterCounts {
    val pills = productTypes.map(::searchFilter)
    return SearchFilterCounts(
        all = productTypes.size,
        dishes = dishNames.count { dishNameMatches(it, query) },
        foods = pills.count { it == SearchPill.FOODS },
        products = pills.count { it == SearchPill.PRODUCTS },
    )
}

/** How many products Tout shows before "Voir les N produits ›". */
const val TOUT_SHOWN_PRODUCTS = 2

/**
 * Tout as two sections (T3, website#211): "Aliments" (every result that is not a product, curated foods and
 * results in neither pill, in server order), then "Vendu en magasin" with the first two products, and the N of
 * "Voir les N produits ›", which selects the products pill. An empty section is hidden.
 */
data class ToutSections<T>(
    val foods: List<T>,
    val products: List<T>,
    /** The products pill's count when some product is left out of [products]; null otherwise. */
    val seeAllProducts: Int?,
)

fun <T> toutSections(results: List<T>, productType: (T) -> String?): ToutSections<T> {
    val (products, foods) = results.partition { searchFilter(productType(it)) == SearchPill.PRODUCTS }
    return ToutSections(
        foods = foods,
        products = products.take(TOUT_SHOWN_PRODUCTS),
        seeAllProducts = products.size.takeIf { it > TOUT_SHOWN_PRODUCTS },
    )
}

/**
 * The API results a pill lists: all of them under Tout, the matching ones under Aliments or Vendu en magasin,
 * none under Mes plats (its rows are the phone's dishes).
 */
fun <T> catalogueResults(results: List<T>, pill: SearchPill, productType: (T) -> String?): List<T> = when (pill) {
    SearchPill.ALL -> results
    SearchPill.DISHES -> emptyList()
    SearchPill.FOODS, SearchPill.PRODUCTS -> results.filter { searchFilter(productType(it)) == pill }
}

/** The largest `limit` `GET /ingredients/search` accepts. */
const val MAX_SEARCH_LIMIT = 50

/**
 * The `limit` the search asks for. The API keeps a fifth of its window for products when curated foods also
 * match, so the default window can leave Vendu en magasin with a handful of rows; with it selected the app
 * asks for the API's maximum, 50, which keeps a fifth at least ten.
 */
fun searchLimit(pill: SearchPill): Int = if (pill == SearchPill.PRODUCTS) MAX_SEARCH_LIMIT else MAX_SUGGESTIONS
