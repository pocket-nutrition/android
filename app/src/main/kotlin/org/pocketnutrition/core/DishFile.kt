// SPDX-License-Identifier: MPL-2.0
package org.pocketnutrition.core

import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import kotlin.math.abs
import kotlin.math.floor
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.put

// The shared dish file (meal-logging topic 6, step 7): one `.pndishes` file, the same on iOS and Android, that
// carries Mes plats and the favourite foods from one phone to another through the system share and open
// flows. The format is contracts `schemas/dish-file.v1.json` and `docs/dish-file.md`; the suites `dish-file`,
// `dish-file-duplicate`, `dish-file-export` and `dish-file-round-trip` are the contract, and iOS
// `DishFile.swift` is the same rules, tested with the same suites (`DishFileTest` here, `DishFileTests` there).
//
// The file never carries nutrition: after import, the kcal per portion come from `POST /nutrition`, as for any
// dish ([Dish.kcalPerPortion] stays null until the Mes plats tab asks).

/** `format` of every dish file. */
const val DISH_FILE_FORMAT = "pocket-nutrition/dishes"

/** The highest `version` this reader knows. A higher one is refused, never half-read. */
const val DISH_FILE_VERSION = 1

/** The file's extension and media type, declared by the app (intent filters). */
const val DISH_FILE_EXTENSION = "pndishes"
const val DISH_FILE_MEDIA_TYPE = "application/vnd.pocketnutrition.dishes+json"

/** A food as the file writes it: in a dish, or as a favourite food. [ingredientId] and/or [label]. */
data class DishFileFood(
    val ingredientId: String?,
    val label: String?,
    /** In [unit]. */
    val quantity: Double,
    /** "g" or "ml". */
    val unit: String,
    val cookingMethod: String,
    val measuredState: String,
) {
    companion object {
        /** A dish's food as the file writes it: never its portion (cached API data) nor any nutrition. */
        fun of(item: DishItem) = DishFileFood(
            ingredientId = item.ingredientId?.takeIf { it.isNotEmpty() },
            label = item.label,
            quantity = item.quantity,
            unit = item.unit,
            cookingMethod = item.cookingMethod,
            measuredState = item.measuredState,
        )

        /** A favourite food with the portion it was starred with. */
        fun of(food: FavouriteFood) = DishFileFood(
            ingredientId = food.ingredientId.takeIf { it.isNotEmpty() },
            label = food.label,
            quantity = food.quantity,
            unit = dishItemUnit(food.unit, null),
            cookingMethod = food.cookingMethod,
            measuredState = food.measuredState,
        )
    }
}

/** A dish as the file writes it. Also the shape the duplicate rule compares, for the phone's own dishes. */
data class DishFileDish(
    val name: String,
    val servings: Int,
    val favourite: Boolean,
    val ingredients: List<DishFileFood>,
) {
    companion object {
        /** A dish of the phone, starred or not. */
        fun of(dish: Dish, favourite: Boolean) =
            DishFileDish(dish.name, dish.servings, favourite, dish.items.map(DishFileFood::of))
    }
}

/** A whole file: what export writes and what a valid file reads as. */
data class DishFile(
    /** UTC, seconds, "Z". Informative: ignored on import. */
    val exportedAt: String?,
    val dishes: List<DishFileDish>,
    val favourites: List<DishFileFood>,
)

/** Why a file is refused. Each has its message (`dishFile.errorInvalid`, `errorNewer`, `errorEmpty`). */
enum class DishFileRefusal(val id: String) { INVALID("invalid"), NEWER_VERSION("newer-version"), EMPTY("empty") }

/** A file read: either the file, or why it is refused. */
sealed interface DishFileRead {
    data class Valid(val file: DishFile) : DishFileRead
    data class Refused(val reason: DishFileRefusal) : DishFileRead
}

// ── Export ──────────────────────────────────────────────────────────────────

/** The pin key of a dish's star, the one the shortcuts file has always used. */
fun dishFavouriteKey(id: String): String = "dish:${id.lowercase()}"

/** "2026-12-02T18:40:00Z": UTC, to the second. */
fun dishFileTimestamp(epochMs: Long): String =
    DateTimeFormatter.ISO_INSTANT.format(Instant.ofEpochSecond(Math.floorDiv(epochMs, 1000L)))

/**
 * The file for the phone's dishes and favourite foods, in the store's order (`dish-file-export`). A dish with
 * no food is left out, since the reader would refuse it. Favourites are the starred foods with their portion;
 * a bare pin (a food that left the journal before favourites carried a portion) has no label and is skipped.
 * Ids, dates, use counts, portions and the cached kcal stay on the phone.
 */
fun exportDishFile(dishes: List<Dish>, favourites: FavouritesState, exportedAtEpochMs: Long): DishFile = DishFile(
    exportedAt = dishFileTimestamp(exportedAtEpochMs),
    dishes = dishes
        .filter { it.items.isNotEmpty() }
        .map { DishFileDish.of(it, favourites.isStarred(dishFavouriteKey(it.id))).copy(name = it.name.trim()) },
    favourites = favourites.starredFoods.map(DishFileFood::of),
)

private val dishFileJson = Json { prettyPrint = true }

/** A whole number written without ".0", as the sample files and iOS write it. */
private fun number(value: Double): JsonPrimitive =
    if (value == floor(value) && abs(value) < 1e15) JsonPrimitive(value.toLong()) else JsonPrimitive(value)

private fun foodJson(food: DishFileFood): JsonObject = buildJsonObject {
    food.ingredientId?.let { put("ingredientId", it) }
    food.label?.let { put("label", it) }
    put("quantity", number(food.quantity))
    put("unit", food.unit)
    put("cookingMethod", food.cookingMethod)
    put("measuredState", food.measuredState)
}

/**
 * The file's text: UTF-8 JSON, no byte order mark. `favourite` is written only when true, `ingredientId` only
 * when present, `label` always.
 */
fun encodeDishFile(file: DishFile): String = dishFileJson.encodeToString(
    JsonElement.serializer(),
    buildJsonObject {
        put("format", DISH_FILE_FORMAT)
        put("version", DISH_FILE_VERSION)
        file.exportedAt?.let { put("exportedAt", it) }
        put(
            "dishes",
            buildJsonArray {
                for (dish in file.dishes) {
                    add(
                        buildJsonObject {
                            put("name", dish.name)
                            put("servings", dish.servings)
                            if (dish.favourite) put("favourite", true)
                            put("ingredients", JsonArray(dish.ingredients.map(::foodJson)))
                        },
                    )
                }
            },
        )
        put("favourites", JsonArray(file.favourites.map(::foodJson)))
    },
) + "\n"

// ── Reading ─────────────────────────────────────────────────────────────────

private val UNITS = setOf("g", "ml")
private val MEASURED_STATES = setOf("raw", "cooked")

/** A lower-case word: the known methods and any later one. */
private val COOKING_METHOD = Regex("^[a-z][a-z0-9_]*$")

/** An optional field: absent and `null` both mean "not given". */
private fun given(value: JsonElement?): JsonElement? = if (value == null || value is JsonNull) null else value

private fun JsonElement.text(): String? = (this as? JsonPrimitive)?.takeIf { it.isString }?.content

/** A JSON number, never a string or a boolean. */
private fun JsonElement.number(): Double? {
    val primitive = this as? JsonPrimitive ?: return null
    if (primitive.isString || primitive is JsonNull || primitive.booleanOrNull != null) return null
    return primitive.doubleOrNull?.takeIf { it.isFinite() }
}

private fun JsonElement.integer(): Int? {
    val value = number() ?: return null
    return if (value == floor(value) && abs(value) < Int.MAX_VALUE) value.toInt() else null
}

private fun JsonElement.flag(): Boolean? {
    val primitive = this as? JsonPrimitive ?: return null
    return if (primitive.isString) null else primitive.booleanOrNull
}

private fun nonBlank(value: JsonElement): String? = value.text()?.takeIf { it.isNotBlank() }

private fun readFood(value: JsonElement): DishFileFood? {
    val food = value as? JsonObject ?: return null
    var ingredientId: String? = null
    given(food["ingredientId"])?.let { ingredientId = it.text()?.takeIf(String::isNotEmpty) ?: return null }
    var label: String? = null
    given(food["label"])?.let { label = nonBlank(it) ?: return null }
    if (ingredientId == null && label == null) return null
    val quantity = food["quantity"]?.number()?.takeIf { it > 0 } ?: return null
    val unit = food["unit"]?.text()?.takeIf { it in UNITS } ?: return null
    val cookingMethod = food["cookingMethod"]?.text()?.takeIf { COOKING_METHOD.matches(it) } ?: return null
    val measuredState = food["measuredState"]?.text()?.takeIf { it in MEASURED_STATES } ?: return null
    return DishFileFood(ingredientId, label, quantity, unit, cookingMethod, measuredState)
}

private fun readDish(value: JsonElement): DishFileDish? {
    val dish = value as? JsonObject ?: return null
    val name = dish["name"]?.let(::nonBlank) ?: return null
    val servings = dish["servings"]?.integer()?.takeIf { it >= 1 } ?: return null
    val rawFoods = dish["ingredients"] as? JsonArray ?: return null
    if (rawFoods.isEmpty()) return null
    var favourite = false
    given(dish["favourite"])?.let { favourite = it.flag() ?: return null }
    val foods = rawFoods.mapNotNull(::readFood)
    if (foods.size != rawFoods.size) return null
    return DishFileDish(name, servings, favourite, foods)
}

/**
 * Reads and checks a file in the contract's order, so both apps give the same reason: JSON (after a leading
 * byte order mark), `format`, `version` an integer of at least 1, a newer version (before the shape, which may
 * have changed), the v1 shape (one bad dish or food refuses the whole file), then empty. Unknown fields are
 * ignored at every level.
 */
fun readDishFile(text: String): DishFileRead {
    val document = runCatching { Json.parseToJsonElement(text.removePrefix("\uFEFF")) }.getOrNull()
    val root = document as? JsonObject ?: return DishFileRead.Refused(DishFileRefusal.INVALID)
    if (root["format"]?.text() != DISH_FILE_FORMAT) return DishFileRead.Refused(DishFileRefusal.INVALID)
    val version = root["version"]?.integer()?.takeIf { it >= 1 } ?: return DishFileRead.Refused(DishFileRefusal.INVALID)
    if (version > DISH_FILE_VERSION) return DishFileRead.Refused(DishFileRefusal.NEWER_VERSION)

    var exportedAt: String? = null
    given(root["exportedAt"])?.let { exportedAt = it.text() ?: return DishFileRead.Refused(DishFileRefusal.INVALID) }
    val rawDishes = root["dishes"] as? JsonArray ?: return DishFileRead.Refused(DishFileRefusal.INVALID)
    val dishes = rawDishes.mapNotNull(::readDish)
    if (dishes.size != rawDishes.size) return DishFileRead.Refused(DishFileRefusal.INVALID)
    var favourites = emptyList<DishFileFood>()
    given(root["favourites"])?.let { value ->
        val rawFoods = value as? JsonArray ?: return DishFileRead.Refused(DishFileRefusal.INVALID)
        favourites = rawFoods.mapNotNull(::readFood)
        if (favourites.size != rawFoods.size) return DishFileRead.Refused(DishFileRefusal.INVALID)
    }
    if (dishes.isEmpty() && favourites.isEmpty()) return DishFileRead.Refused(DishFileRefusal.EMPTY)
    return DishFileRead.Valid(DishFile(exportedAt, dishes, favourites))
}

/** The same, from the file's bytes (decoded as UTF-8). */
fun readDishFile(bytes: ByteArray): DishFileRead = readDishFile(bytes.toString(Charsets.UTF_8))

// ── Duplicates ──────────────────────────────────────────────────────────────

/**
 * The import sheet's "Déjà dans vos plats" (`dish-file-duplicate`): the same name once folded as
 * `dish-name-match` folds it, and the same foods as a multiset, in any order. A food is its id (else its
 * folded label), its exact quantity, unit, cooking method and measured state. Servings and the star are not
 * compared.
 */
fun isSameDish(a: DishFileDish, b: DishFileDish): Boolean {
    if (foldDishName(a.name) != foldDishName(b.name) || a.ingredients.size != b.ingredients.size) return false
    return foodSignatures(a.ingredients) == foodSignatures(b.ingredients)
}

private data class FoodSignature(
    val identity: String,
    val quantity: Double,
    val unit: String,
    val cookingMethod: String,
    val measuredState: String,
)

private fun foodSignatures(foods: List<DishFileFood>): Map<FoodSignature, Int> =
    foods.groupingBy { food ->
        val identity = food.ingredientId?.takeIf { it.isNotEmpty() }?.let { "id:$it" }
            ?: "label:${foldDishName(food.label ?: "")}"
        FoodSignature(identity, food.quantity, food.unit, food.cookingMethod, food.measuredState)
    }.eachCount()

// ── Import ──────────────────────────────────────────────────────────────────

/** How an imported food is looked up. */
enum class FoodResolution(val id: String) {
    /** Its id is in the catalogue: kept, with the file's label or else the catalogue's name. */
    CATALOGUE("catalogue"),

    /** No id: kept as written; `POST /nutrition` reads the name, as on the phone that wrote it. */
    LABEL("label"),

    /** Its id is no longer in the catalogue: the id is dropped and the label used. Flagged "À vérifier". */
    LABEL_FALLBACK("label-fallback"),

    /** Unknown id and no label: kept by its id and flagged; the API reports it unavailable. */
    UNRESOLVED("unresolved"),
    ;

    /** Shown "À vérifier" on the dish's screen: nothing is guessed silently. */
    val needsCheck: Boolean get() = this == LABEL_FALLBACK || this == UNRESOLVED
}

data class ImportedFood(val food: DishFileFood, val resolution: FoodResolution)

data class ImportedDish(
    val name: String,
    val servings: Int,
    val favourite: Boolean,
    /** The same name and foods as a dish already on the phone: the row starts unticked. */
    val alreadyHere: Boolean,
    val ingredients: List<ImportedFood>,
)

data class ImportedFavourite(
    val food: ImportedFood,
    /** "food:<id>|<method>|<state>"; null without an id, which the phone cannot star. */
    val key: String?,
    val alreadyHere: Boolean,
)

/** What the import sheet shows for a valid file. */
data class DishFileImport(val dishes: List<ImportedDish>, val favourites: List<ImportedFavourite>)

/** Every ingredient id the file names, once each, in order: what the app asks the catalogue about. */
fun dishFileIngredientIds(file: DishFile): List<String> =
    (file.dishes.flatMap { it.ingredients } + file.favourites).mapNotNull { it.ingredientId }.distinct()

private fun resolve(food: DishFileFood, catalogue: Map<String, String>): ImportedFood {
    val id = food.ingredientId ?: return ImportedFood(food, FoodResolution.LABEL)
    val name = catalogue[id]
    return when {
        name != null -> ImportedFood(food.copy(label = food.label ?: name), FoodResolution.CATALOGUE)
        food.label != null -> ImportedFood(food.copy(ingredientId = null), FoodResolution.LABEL_FALLBACK)
        else -> ImportedFood(food, FoodResolution.UNRESOLVED)
    }
}

/**
 * The import sheet's content (`dish-file`): each food resolved against [catalogue] (id → the name the
 * catalogue gives it), and the dishes and favourites already on the phone marked. Duplicates are judged on the
 * foods as the file writes them, before resolution.
 */
fun importDishFile(
    file: DishFile,
    catalogue: Map<String, String>,
    existingDishes: List<DishFileDish>,
    existingFavouriteKeys: List<String>,
): DishFileImport {
    val pinned = existingFavouriteKeys.toSet()
    val dishes = file.dishes.map { dish ->
        ImportedDish(
            name = dish.name.trim(),
            servings = dish.servings,
            favourite = dish.favourite,
            alreadyHere = existingDishes.any { isSameDish(dish, it) },
            ingredients = dish.ingredients.map { resolve(it, catalogue) },
        )
    }
    val favourites = file.favourites.map { food ->
        val resolved = resolve(food, catalogue)
        val key = resolved.food.ingredientId?.let {
            favouriteKey(it, resolved.food.cookingMethod, resolved.food.measuredState)
        }
        ImportedFavourite(resolved, key, key != null && key in pinned)
    }
    return DishFileImport(dishes, favourites)
}

/**
 * An imported food: no portion (it never went through the add screen), its own unit, and flagged when its id
 * was not found. A food with no label shows its id.
 */
fun DishItem.Companion.imported(food: ImportedFood): DishItem = DishItem(
    ingredientId = food.food.ingredientId,
    label = food.food.label ?: food.food.ingredientId ?: "",
    quantity = food.food.quantity,
    unit = food.food.unit,
    cookingMethod = food.food.cookingMethod,
    measuredState = food.food.measuredState,
    toCheck = food.resolution.needsCheck,
)

/** The store after an import: [dishes] then [favourites]. */
data class DishImportResult(val dishes: List<Dish>, val favourites: FavouritesState)

/**
 * The store after "Importer N plats": the ticked dishes appended as new dishes (new ids and dates, never used,
 * kcal unknown until the API answers), each starred one pinned, then the file's favourite foods appended as
 * the ★ does, skipping those already starred and those without an id (no pin key).
 */
fun applyDishImport(
    selected: List<ImportedDish>,
    favourites: List<ImportedFavourite>,
    dishes: List<Dish>,
    state: FavouritesState,
    nowEpochMs: Long,
): DishImportResult {
    val newDishes = dishes.toMutableList()
    var newState = state
    for (dish in selected) {
        val created = Dish.new(dish.name, dish.servings, dish.ingredients.map(DishItem::imported), nowEpochMs)
        newDishes += created
        if (dish.favourite) newState = newState.copy(pinned = newState.pinned + dishFavouriteKey(created.id))
    }
    for (favourite in favourites) {
        val food = favourite.food.food
        val id = food.ingredientId ?: continue
        if (favourite.key == null) continue
        val starred = FavouriteFood(id, food.label ?: id, food.quantity, food.unit, food.cookingMethod, food.measuredState)
        if (newState.isStarred(starred.key)) continue
        newState = newState.toggled(starred)
    }
    return DishImportResult(newDishes, newState)
}

/**
 * The default file name, "Mes plats 2026-12-02.pndishes": the date as YYYY-MM-DD in the phone's time zone,
 * never localised, so files sort by name. [template] is `dishFile.fileName` with `{date}`.
 */
fun dishFileName(template: String, epochMs: Long, zone: ZoneId = ZoneId.systemDefault()): String =
    template.replace("{date}", Instant.ofEpochMilli(epochMs).atZone(zone).toLocalDate().toString())

/**
 * "200 mL", "125 g": a logged food's quantity in its own unit, whole, as the Récents rows show it. The unit is
 * the item's portion's, else grams (a meal item keeps its unit only in its portion).
 */
fun recentQuantityText(quantity: Double, portionUnit: String?): String =
    "${roundHalfUp(quantity)} ${if (dishItemUnit(null, portionUnit) == "ml") "mL" else "g"}"
