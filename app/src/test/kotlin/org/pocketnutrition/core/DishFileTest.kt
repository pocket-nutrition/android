// SPDX-License-Identifier: MPL-2.0
package org.pocketnutrition.core

import java.time.Instant
import java.time.ZoneId
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.double
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.pocketnutrition.FR_TEXTS

/**
 * The shared dish file (meal-logging step 7) against the `dish-file`, `dish-file-duplicate`, `dish-file-export`
 * and `dish-file-round-trip` suites, every case, plus the import into a store that already has dishes and
 * favourites. iOS `DishFileTests` runs the same cases.
 */
class DishFileTest {

    private fun cases(name: String): List<VectorCorpus.Case> {
        val suite = VectorCorpus.load(name)
        assertEquals("$name case count disagrees with index.json", VectorCorpus.index().suites[name], suite.cases.size)
        return suite.cases
    }

    // ── The four suites ─────────────────────────────────────────────────────

    @Test
    fun `dish-file - every case, the 7 samples among them`() {
        val cases = cases("dish-file")
        assertEquals(IMPORT_IDS, cases.map { it.id }.toSet())
        assertEquals(7, cases.count { it.id.startsWith("sample-") })
        val failures = cases.mapNotNull { case ->
            val input = case.input
            val text = input.optionalString("text")
                ?: Json.encodeToString(JsonElement.serializer(), requireNotNull(input["file"]) { "${case.id}: no file" })
            val catalogue = (input["catalogue"] as? JsonObject).orEmpty().mapValues { it.value.jsonPrimitive.content }
            val existing = (input["existingDishes"] as? JsonArray).orEmpty().map(::dish)
            val keys = (input["existingFavouriteKeys"] as? JsonArray).orEmpty().map { it.jsonPrimitive.content }
            val actual: Any? = when (val read = readDishFile(text)) {
                is DishFileRead.Refused -> mapOf("status" to "refused", "reason" to read.reason.id)
                is DishFileRead.Valid -> {
                    val imported = importDishFile(read.file, catalogue, existing, keys)
                    mapOf(
                        "status" to "ok",
                        "dishes" to imported.dishes.map(::json),
                        "favourites" to imported.favourites.map(::json),
                    )
                }
            }
            val expected = canon(case.expected)
            if (actual == expected) null else "${case.id}: got $actual, want $expected — ${case.why}"
        }
        assertEquals("dish-file vectors that do not hold", emptyList<String>(), failures)
    }

    @Test
    fun `dish-file-duplicate - every case`() {
        val cases = cases("dish-file-duplicate")
        assertEquals(DUPLICATE_IDS, cases.map { it.id }.toSet())
        val failures = cases.mapNotNull { case ->
            val a = dish(case.input.getValue("a"))
            val b = dish(case.input.getValue("b"))
            val expected = case.expected.jsonPrimitive.booleanOrNull
            when {
                isSameDish(a, b) != expected -> "${case.id}: got ${isSameDish(a, b)} — ${case.why}"
                isSameDish(b, a) != isSameDish(a, b) -> "${case.id}: the rule is not symmetric"
                else -> null
            }
        }
        assertEquals("dish-file-duplicate vectors that do not hold", emptyList<String>(), failures)
    }

    @Test
    fun `dish-file-export - every case, from the phone's own dishes and favourites`() {
        val cases = cases("dish-file-export")
        assertEquals(setOf("mockup-phone", "dish-without-food-left-out", "name-trimmed", "empty-store"), cases.map { it.id }.toSet())
        val failures = cases.mapNotNull { case ->
            val (dishes, favourites) = store(case.input.getValue("store"))
            val exportedAt = Instant.parse(case.input.getValue("exportedAt").jsonPrimitive.content).toEpochMilli()
            val text = encodeDishFile(exportDishFile(dishes, favourites, exportedAt))
            val written = canon(Json.parseToJsonElement(text))
            when {
                text.startsWith("\uFEFF") -> "${case.id}: wrote a byte order mark"
                written != canon(case.expected) -> "${case.id}: wrote $written — ${case.why}"
                else -> null
            }
        }
        assertEquals("dish-file-export vectors that do not hold", emptyList<String>(), failures)
    }

    @Test
    fun `dish-file-round-trip - export, then import into an empty store, gives the same store`() {
        val cases = cases("dish-file-round-trip")
        assertEquals(
            setOf("mockup-phone", "decimals-units-and-text", "dish-without-food-dropped", "empty-store-is-refused-as-empty"),
            cases.map { it.id }.toSet(),
        )
        val failures = cases.mapNotNull { case ->
            val (dishes, favourites) = store(case.input.getValue("store"))
            val exportedAt = Instant.parse(case.input.getValue("exportedAt").jsonPrimitive.content).toEpochMilli()
            val text = encodeDishFile(exportDishFile(dishes, favourites, exportedAt))
            val catalogue = buildMap {
                dishes.flatMap { it.items }.forEach { item -> item.ingredientId?.let { put(it, item.label) } }
                favourites.favourites.forEach { put(it.ingredientId, it.label) }
            }
            val actual: Any? = when (val read = readDishFile(text)) {
                is DishFileRead.Refused -> read.reason.id
                is DishFileRead.Valid -> {
                    val imported = importDishFile(read.file, catalogue, emptyList(), emptyList())
                    val result = applyDishImport(
                        imported.dishes, imported.favourites, emptyList(), FavouritesState(emptyList(), emptyList()), exportedAt,
                    )
                    storeJson(result.dishes, result.favourites)
                }
            }
            val expected = canon(case.expected)
            if (actual == expected) null else "${case.id}: got $actual, want $expected — ${case.why}"
        }
        assertEquals("dish-file-round-trip vectors that do not hold", emptyList<String>(), failures)
    }

    // ── Into a phone that already has dishes and favourites ─────────────────

    @Test
    fun `import into a store with dishes and favourites appends, pins, skips what is already there`() {
        val now = 1_796_000_000_000L
        val porridge = Dish.new(
            "Porridge du matin", 1,
            listOf(
                DishItem(ingredientId = "rolled_oat", label = "Flocons d’avoine", quantity = 50.0, unit = "g", cookingMethod = "boiled", measuredState = "raw"),
                DishItem(ingredientId = "semi_skimmed_milk", label = "Lait demi-écrémé", quantity = 200.0, unit = "ml", cookingMethod = "boiled", measuredState = "raw"),
                DishItem(ingredientId = "banana", label = "Banane", quantity = 120.0, unit = "g", cookingMethod = "raw", measuredState = "raw"),
            ),
            now, kcalTotal = NutrientSum(382.0, minimum = false),
        )
        val yoghurt = FavouriteFood("plain_yogurt", "Yaourt nature", 125.0, "g", "raw", "raw")
        val state = FavouritesState(listOf(dishFavouriteKey(porridge.id), yoghurt.key, "food:old_pin|raw|raw"), listOf(yoghurt))

        val sample = cases("dish-file").first { it.id == "sample-mes-plats-2026-12-02" }
        val file = (readDishFile(sample.input.getValue("text").jsonPrimitive.content) as DishFileRead.Valid).file
        // The catalogue of the receiving phone no longer knows "onion": that food falls back to its label.
        val catalogue = sample.input.getValue("catalogue").jsonObject.mapValues { it.value.jsonPrimitive.content } - "onion"
        val imported = importDishFile(file, catalogue, listOf(DishFileDish.of(porridge, true)), state.pinned)

        assertEquals(listOf("Chili sin carne", "Taboulé", "Porridge du matin"), imported.dishes.map { it.name })
        assertEquals(listOf(false, false, true), imported.dishes.map { it.alreadyHere })
        assertEquals(listOf(true, false, false, false), imported.favourites.map { it.alreadyHere })

        // The sheet's default: every dish not already here.
        val ticked = imported.dishes.filterNot { it.alreadyHere }
        val result = applyDishImport(ticked, imported.favourites, listOf(porridge), state, now)

        assertEquals(3, result.dishes.size)
        assertEquals("the dishes already there are untouched", porridge, result.dishes[0])
        val chili = result.dishes[1]
        val taboule = result.dishes[2]
        assertEquals(listOf("Chili sin carne", "Taboulé"), listOf(chili.name, taboule.name))
        assertEquals("new ids", 3, result.dishes.map { it.id }.toSet().size)
        assertTrue(chili.useCount == 0 && chili.lastUsedAtEpochMs == null && chili.createdAtEpochMs == now)
        assertNull("kcal come from the API after import", chili.kcalPerPortion)
        assertEquals(4, chili.servings)

        val onion = chili.items.first { it.label == "Oignon" }
        assertTrue("an unknown id falls back to its label, flagged", onion.ingredientId == null && onion.toCheck)
        assertEquals(1, chili.items.count { it.toCheck })
        val lemon = taboule.items.first { it.label == "Jus de citron" }
        assertTrue("a label-only food is not flagged", lemon.ingredientId == null && !lemon.toCheck)
        assertTrue("a millilitre food keeps its unit", lemon.unit == "ml" && lemon.quantity == 30.0)
        assertEquals("ml", lemon.row("r").unit)

        assertEquals(
            listOf(
                dishFavouriteKey(porridge.id), yoghurt.key, "food:old_pin|raw|raw",
                "food:apple|raw|raw", "food:almond|raw|raw", "food:egg|boiled|cooked",
            ),
            result.favourites.pinned,
        )
        assertEquals(listOf("Yaourt nature", "Pomme", "Amandes", "Œuf"), result.favourites.starredFoods.map { it.label })
        assertTrue(result.favourites.starredFoods.all { it.portion == null })
    }

    @Test
    fun `a starred dish in the file is pinned under its new id, a favourite without an id is skipped`() {
        val soup = DishFileDish(
            "Soupe", 2, true,
            listOf(DishFileFood("carrot", "Carotte", 300.0, "g", "boiled", "raw")),
        )
        val bread = DishFileFood(null, "Pain aux céréales", 40.0, "g", "raw", "raw")
        val rice = DishFileFood("rice", "Riz", 180.0, "g", "boiled", "cooked")
        val file = DishFile(null, listOf(soup), listOf(bread, rice, rice))
        val imported = importDishFile(file, mapOf("carrot" to "carotte", "rice" to "riz"), emptyList(), emptyList())
        val result = applyDishImport(
            imported.dishes, imported.favourites, emptyList(), FavouritesState(emptyList(), emptyList()), 0L,
        )
        assertEquals(
            "the same favourite twice in a file is starred once",
            listOf(dishFavouriteKey(result.dishes.single().id), "food:rice|boiled|cooked"),
            result.favourites.pinned,
        )
    }

    // ── The "À vérifier" flag, the row id and the unit ──────────────────────

    @Test
    fun `À vérifier survives the shortcuts file and edits of the same food, not a replaced one`() {
        val flagged = DishItem(ingredientId = null, label = "Oignon", quantity = 150.0, unit = "g", cookingMethod = "fried", measuredState = "raw", toCheck = true)
        val plain = DishItem(ingredientId = "tomato", label = "Tomate", quantity = 200.0, unit = "g", cookingMethod = "raw", measuredState = "raw")
        val json = Json { ignoreUnknownKeys = true }
        val flaggedText = json.encodeToString(DishItem.serializer(), flagged)
        val plainText = json.encodeToString(DishItem.serializer(), plain)
        assertEquals(true, json.parseToJsonElement(flaggedText).jsonObject["toCheck"]?.jsonPrimitive?.booleanOrNull)
        assertFalse("written only when true", "toCheck" in json.parseToJsonElement(plainText).jsonObject)
        assertEquals(flagged, json.decodeFromString(DishItem.serializer(), flaggedText))

        val dish = Dish.new("Chili", 4, listOf(flagged, plain), 0L)
        // The add screen's rows come back without the flag.
        val reweighed = flagged.copy(toCheck = false, quantity = 200.0)
        assertTrue("the same food, re-weighed, is still to check", dish.withItems(listOf(reweighed, plain), 0L).items[0].toCheck)
        val replaced = reweighed.copy(ingredientId = "onion", label = "oignon")
        assertFalse("a food picked again is not", dish.withItems(listOf(replaced, plain), 0L).items[0].toCheck)
    }

    @Test
    fun `a row of a food without an id sends no id, and keeps its own unit`() {
        val lemon = DishItem(ingredientId = null, label = "Jus de citron", quantity = 30.0, unit = "ml", cookingMethod = "raw", measuredState = "raw")
        val row = lemon.row("row-1")
        assertNull(row.catalogueId)
        assertEquals("ml", row.unit)
        assertNull("saving that row back into a dish keeps no id", DishItem.of(row).ingredientId)
        val oats = DishItem(ingredientId = "rolled_oat", label = "Flocons", quantity = 50.0, unit = "g", cookingMethod = "boiled", measuredState = "raw")
        assertEquals("rolled_oat", oats.row("row-2").catalogueId)
    }

    @Test
    fun `Récents show a millilitre food in millilitres`() {
        assertEquals("200 mL", recentQuantityText(200.0, "ml"))
        assertEquals("100 mL", recentQuantityText(100.0, "ML"))
        assertEquals("113 g", recentQuantityText(112.5, "g"))
        assertEquals("125 g", recentQuantityText(125.0, null))
    }

    @Test
    fun `the file name carries the day as YYYY-MM-DD, and the export date is UTC to the second`() {
        // 2 December 2026, 23:30 UTC, already the 3rd in Paris.
        val epochMs = 1_796_254_200_000L
        assertEquals("Mes plats 2026-12-03.pndishes", dishFileName(epochMs, ZoneId.of("Europe/Paris")) { FR_TEXTS.dishFileFileName(it) })
        assertEquals("2026-12-02T23:30:00Z", dishFileTimestamp(epochMs + 400))
        assertEquals("pndishes", DISH_FILE_EXTENSION)
        assertEquals("application/vnd.pocketnutrition.dishes+json", DISH_FILE_MEDIA_TYPE)
    }

    @Test
    fun `a bare favourite pin, with no portion, is not exported`() {
        val apple = FavouriteFood("apple", "Pomme", 150.0, "g", "raw", "raw")
        val state = FavouritesState(listOf("food:gone|raw|raw", apple.key), listOf(apple))
        assertEquals(listOf("apple"), exportDishFile(emptyList(), state, 0L).favourites.map { it.ingredientId })
    }

    // ── Shapes ──────────────────────────────────────────────────────────────

    private fun JsonObject.optionalString(key: String): String? {
        val value = this[key]
        return if (value == null || value == JsonNull) null else (value as JsonPrimitive).content
    }

    private fun food(element: JsonElement): DishFileFood {
        val food = element.jsonObject
        return DishFileFood(
            ingredientId = food.optionalString("ingredientId"),
            label = food.optionalString("label"),
            quantity = food.getValue("quantity").jsonPrimitive.double,
            unit = food.getValue("unit").jsonPrimitive.content,
            cookingMethod = food.getValue("cookingMethod").jsonPrimitive.content,
            measuredState = food.getValue("measuredState").jsonPrimitive.content,
        )
    }

    private fun dish(element: JsonElement): DishFileDish {
        val dish = element.jsonObject
        return DishFileDish(
            name = dish.getValue("name").jsonPrimitive.content,
            servings = dish["servings"]?.jsonPrimitive?.int ?: 1,
            favourite = dish["favourite"]?.jsonPrimitive?.booleanOrNull ?: false,
            ingredients = dish["ingredients"]?.jsonArray.orEmpty().map(::food),
        )
    }

    private fun foodFields(food: DishFileFood): MutableMap<String, Any?> = buildMap<String, Any?> {
        food.ingredientId?.let { put("ingredientId", it) }
        food.label?.let { put("label", it) }
        put("quantity", food.quantity)
        put("unit", food.unit)
        put("cookingMethod", food.cookingMethod)
        put("measuredState", food.measuredState)
    }.toMutableMap()

    private fun json(dish: ImportedDish): Map<String, Any?> = mapOf(
        "name" to dish.name,
        "servings" to dish.servings.toDouble(),
        "favourite" to dish.favourite,
        "alreadyHere" to dish.alreadyHere,
        "ingredients" to dish.ingredients.map { foodFields(it.food).apply { put("resolution", it.resolution.id) } },
    )

    private fun json(favourite: ImportedFavourite): Map<String, Any?> = foodFields(favourite.food.food).apply {
        put("resolution", favourite.food.resolution.id)
        put("key", favourite.key)
        put("alreadyHere", favourite.alreadyHere)
    }

    /** The vectors' store as the phone keeps it: dishes with their star as a "dish:<id>" pin, and starred foods. */
    private fun store(element: JsonElement): Pair<List<Dish>, FavouritesState> {
        val pinned = mutableListOf<String>()
        val dishes = element.jsonObject["dishes"]?.jsonArray.orEmpty().map { raw ->
            val items = raw.jsonObject["ingredients"]?.jsonArray.orEmpty().map { item ->
                val food = food(item)
                DishItem(
                    ingredientId = food.ingredientId, label = food.label ?: "", quantity = food.quantity, unit = food.unit,
                    cookingMethod = food.cookingMethod, measuredState = food.measuredState,
                )
            }
            val dish = Dish(
                name = raw.jsonObject.getValue("name").jsonPrimitive.content,
                servings = raw.jsonObject["servings"]?.jsonPrimitive?.int ?: 1,
                items = items, createdAtEpochMs = 0L, updatedAtEpochMs = 0L, useCount = 3, kcalPerPortion = 412.0,
            )
            if (raw.jsonObject["favourite"]?.jsonPrimitive?.booleanOrNull == true) pinned += dishFavouriteKey(dish.id)
            dish
        }
        val favourites = element.jsonObject["favourites"]?.jsonArray.orEmpty().map { item ->
            val food = food(item)
            FavouriteFood(
                requireNotNull(food.ingredientId), food.label ?: "", food.quantity, food.unit, food.cookingMethod, food.measuredState,
            )
        }
        return dishes to FavouritesState(pinned + favourites.map { it.key }, favourites)
    }

    private fun storeFood(id: String?, label: String, quantity: Double, unit: String, method: String, state: String) = mapOf(
        "ingredientId" to id, "label" to label, "quantity" to quantity, "unit" to unit,
        "cookingMethod" to method, "measuredState" to state,
    )

    private fun storeJson(dishes: List<Dish>, favourites: FavouritesState): Map<String, Any?> = mapOf(
        "dishes" to dishes.map { dish ->
            mapOf(
                "name" to dish.name,
                "servings" to dish.servings.toDouble(),
                "favourite" to favourites.isStarred(dishFavouriteKey(dish.id)),
                "ingredients" to dish.items.map {
                    storeFood(it.ingredientId, it.label, it.quantity, it.unit, it.cookingMethod, it.measuredState)
                },
            )
        },
        "favourites" to favourites.starredFoods.map {
            storeFood(it.ingredientId, it.label, it.quantity, it.unit, it.cookingMethod, it.measuredState)
        },
    )

    /** JSON as plain values: numbers as Double, so 480 and 480.0 compare equal, as the vectors require. */
    private fun canon(element: JsonElement): Any? = when (element) {
        is JsonNull -> null
        is JsonObject -> element.mapValues { canon(it.value) }
        is JsonArray -> element.map(::canon)
        is JsonPrimitive -> when {
            element.isString -> element.content
            element.booleanOrNull != null -> element.booleanOrNull
            else -> element.double
        }
    }

    private companion object {
        val IMPORT_IDS = setOf(
            "sample-mes-plats-2026-12-02", "sample-invalid-truncated", "sample-invalid-format", "sample-newer-version",
            "sample-empty", "sample-invalid-no-food-identity", "sample-future-fields",
            "unknown-id-falls-back-to-label", "unknown-id-without-label-is-unresolved",
            "known-id-without-label-takes-the-catalogue-name", "known-id-keeps-the-file-label",
            "label-only-is-not-flagged", "favourite-without-id-has-no-key", "favourite-key-includes-cooking-and-state",
            "duplicate-ignores-case-and-food-order", "same-name-other-quantity-is-new", "byte-order-mark-is-skipped",
            "null-optionals-are-absent", "missing-favourites-is-no-favourite", "favourites-only-is-not-empty",
            "favourite-star-is-read", "name-is-trimmed", "unknown-cooking-method-is-kept",
            "later-version-with-v1-shape-is-still-newer", "format-is-checked-before-version",
            "missing-version-is-invalid", "version-as-text-is-invalid", "version-zero-is-invalid",
            "fractional-version-is-invalid", "top-level-array-is-invalid", "missing-dishes-is-invalid",
            "exported-at-must-be-text", "one-bad-dish-refuses-the-file", "dish-without-food-is-invalid",
            "blank-name-is-invalid", "zero-servings-is-invalid", "fractional-servings-is-invalid",
            "favourite-as-text-is-invalid", "zero-quantity-is-invalid", "negative-quantity-is-invalid",
            "item-unit-is-invalid", "unknown-measured-state-is-invalid", "capitalised-cooking-method-is-invalid",
            "empty-ingredient-id-is-invalid", "bad-favourite-refuses-the-file",
        )

        val DUPLICATE_IDS = setOf(
            "identical", "name-case-ignored", "name-accents-ignored", "name-spaces-ignored", "food-order-ignored",
            "other-name-is-new", "other-quantity-is-new", "other-cooking-is-new", "other-measured-state-is-new",
            "other-unit-is-new", "one-more-food-is-new", "repeated-food-counts", "labels-compare-folded",
            "id-never-equals-label", "label-ignored-when-ids-match",
        )
    }
}
