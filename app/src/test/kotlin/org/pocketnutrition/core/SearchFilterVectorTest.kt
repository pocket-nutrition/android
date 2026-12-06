// SPDX-License-Identifier: MPL-2.0
package org.pocketnutrition.core

import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.boolean
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The add screen's pills against the `search-filter`, `dish-name-match`, `search-filter-counts` and
 * `tout-sections` suites. iOS asserts the same suites in `SearchFilterVectorTests`.
 */
class SearchFilterVectorTest {

    private fun cases(name: String): List<VectorCorpus.Case> {
        val suite = VectorCorpus.load(name)
        assertEquals("$name case count disagrees with index.json", VectorCorpus.index().suites[name], suite.cases.size)
        assertTrue("the $name suite is empty", suite.cases.isNotEmpty())
        return suite.cases
    }

    /** A JSON string, or null for an absent key or JSON null, kept apart from the string "null". */
    private fun JsonObject.optionalString(key: String): String? {
        val value = this[key]
        return if (value == null || value == JsonNull) null else (value as JsonPrimitive).content
    }

    @Test
    fun `every search-filter vector holds`() {
        val failures = cases("search-filter").mapNotNull { case ->
            val actual = searchFilter(case.input.optionalString("productType"))?.id
            val expected = if (case.expected == JsonNull) null else case.expected.jsonPrimitive.content
            if (actual == expected) null else "${case.id}: got $actual, want $expected — ${case.why}"
        }
        assertEquals("search-filter vectors that do not hold", emptyList<String>(), failures)
    }

    @Test
    fun `every dish-name-match vector holds`() {
        val failures = cases("dish-name-match").mapNotNull { case ->
            val actual = dishNameMatches(
                name = requireNotNull(case.input.optionalString("name")) { "${case.id}: no name" },
                query = requireNotNull(case.input.optionalString("query")) { "${case.id}: no query" },
            )
            val expected = case.expected.jsonPrimitive.boolean
            if (actual == expected) null else "${case.id}: got $actual, want $expected — ${case.why}"
        }
        assertEquals("dish-name-match vectors that do not hold", emptyList<String>(), failures)
    }

    @Test
    fun `every search-filter-counts vector holds`() {
        val failures = cases("search-filter-counts").mapNotNull { case ->
            val results = requireNotNull(case.input["results"]).jsonArray.map { it.jsonObject.optionalString("productType") }
            val dishes = requireNotNull(case.input["dishes"]).jsonArray.mapNotNull { it.jsonObject.optionalString("name") }
            val actual = searchFilterCounts(
                query = requireNotNull(case.input.optionalString("query")),
                productTypes = results,
                dishNames = dishes,
            )
            val expected = case.expected.jsonObject
            val want = SearchFilterCounts(
                all = requireNotNull(expected["all"]).jsonPrimitive.int,
                dishes = requireNotNull(expected["dishes"]).jsonPrimitive.int,
                foods = requireNotNull(expected["foods"]).jsonPrimitive.int,
                products = requireNotNull(expected["products"]).jsonPrimitive.int,
            )
            if (actual == want) null else "${case.id}: got $actual, want $want — ${case.why}"
        }
        assertEquals("search-filter-counts vectors that do not hold", emptyList<String>(), failures)
    }

    @Test
    fun `every tout-sections vector holds`() {
        val failures = cases("tout-sections").mapNotNull { case ->
            val rows = requireNotNull(case.input["results"]).jsonArray.map {
                val row = it.jsonObject
                row.optionalString("id").orEmpty() to row.optionalString("productType")
            }
            val sections = toutSections(rows) { it.second }
            val expected = case.expected.jsonObject
            val actual = Triple(sections.foods.map { it.first }, sections.products.map { it.first }, sections.seeAllProducts)
            val want = Triple(
                requireNotNull(expected["foods"]).jsonArray.map { it.jsonPrimitive.content },
                requireNotNull(expected["products"]).jsonArray.map { it.jsonPrimitive.content },
                expected["seeAllProducts"]?.takeIf { it != JsonNull }?.jsonPrimitive?.int,
            )
            if (actual == want) null else "${case.id}: got $actual, want $want — ${case.why}"
        }
        assertEquals("tout-sections vectors that do not hold", emptyList<String>(), failures)
    }

    @Test
    fun `the pills read Tout, Aliments, Vendu en magasin, Mes plats (website#211)`() {
        assertEquals(listOf(SearchPill.ALL, SearchPill.FOODS, SearchPill.PRODUCTS, SearchPill.DISHES), SearchPill.entries)
    }

    @Test
    fun `each pill lists its own results, and Mes plats none of the catalogue`() {
        val types: List<String?> = listOf("ingredient", "off_product", "recipe", null, "menu_item")
        assertEquals(5, catalogueResults(types, SearchPill.ALL) { it }.size)
        assertEquals(listOf("ingredient", "recipe"), catalogueResults(types, SearchPill.FOODS) { it })
        assertEquals(listOf("off_product"), catalogueResults(types, SearchPill.PRODUCTS) { it })
        assertTrue(catalogueResults(types, SearchPill.DISHES) { it }.isEmpty())
    }

    @Test
    fun `Produits asks the API for its largest window, every other pill for the usual one`() {
        assertEquals(50, searchLimit(SearchPill.PRODUCTS))
        listOf(SearchPill.ALL, SearchPill.DISHES, SearchPill.FOODS).forEach { assertEquals(30, searchLimit(it)) }
    }

    @Test
    fun `a no-break space folds like a space, as Swift's isWhitespace does`() {
        assertEquals("salade nicoise", foldDishName("Salade\u00A0 Niçoise"))
        assertTrue(dishNameMatches("Salade niçoise", "salade\u202Fnic"))
    }
}
