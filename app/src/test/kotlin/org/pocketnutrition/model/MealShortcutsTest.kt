// SPDX-License-Identifier: MPL-2.0
package org.pocketnutrition.model

import java.io.File
import java.nio.file.Files
import java.time.ZoneOffset
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.After
import org.junit.Test
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.pocketnutrition.core.NutrientSum
import org.pocketnutrition.core.Dish
import org.pocketnutrition.core.DishItem
import org.pocketnutrition.core.FavouriteFood
import org.pocketnutrition.core.ItemPortion
import org.pocketnutrition.api.NutritionalProfile
import org.pocketnutrition.core.MealSlot
import org.pocketnutrition.core.NUTRIENT_KEYS
import org.pocketnutrition.core.sumNutrients
import org.pocketnutrition.ui.mergeQuickAdd
import org.pocketnutrition.ui.scaled

class NutrientTotalsTest {

    @Test
    fun `unknown stays unknown when summing, known values add up`() {
        val total = sumNutrients(mapOf("energyKcal" to 100.0, "ironMg" to 1.5), mapOf("energyKcal" to 50.0, "vitaminCMg" to 10.0))
        assertEquals(mapOf("energyKcal" to 150.0, "ironMg" to 1.5, "vitaminCMg" to 10.0), total)
        assertNull(total["zincMg"])
        assertEquals(25, NUTRIENT_KEYS.size)
    }

    @Test
    fun `alcohol is a nutrient like any other, 0 is known and null is absent`() {
        val json = Json { ignoreUnknownKeys = true }
        fun drink(alcohol: String) = json.decodeFromString<NutritionalProfile>(
            """{"name":"x","quantity":250,"unit":"ml","cookingMethod":"raw","measuredState":"raw",
               "energyKcal":90,"proteinG":1,"fatG":0,"carbohydratesG":7,"alcoholG":$alcohol,"alcoholVolPct":3.61}""",
        )
        assertEquals(7.12, drink("7.12").nutrients()["alcoholG"])
        assertEquals(0.0, drink("0").nutrients()["alcoholG"])
        assertNull(drink("null").nutrients()["alcoholG"])
        // changing the portion on the phone scales it like the other nutrients
        assertEquals(14.24, drink("7.12").scaled(to = 500.0, from = 250.0).nutrients()["alcoholG"])
    }

    @Test
    fun `an API profile keeps every nutrient it has and drops the null ones`() {
        val json = Json { ignoreUnknownKeys = true }
        val profile = json.decodeFromString<NutritionalProfile>(
            """{"name":"riz","quantity":150,"unit":"g","cookingMethod":"boiled","measuredState":"cooked",
               "energyKcal":195,"proteinG":4,"fatG":0.5,"carbohydratesG":42,"ironMg":null,"fiberG":0.6,
               "vitaminB12Ug":0.1,"confidence":0.9,"source":"ciqual","available":true}""",
        )
        assertEquals(
            mapOf("energyKcal" to 195.0, "proteinG" to 4.0, "fatG" to 0.5, "carbohydratesG" to 42.0, "fiberG" to 0.6, "vitaminB12Ug" to 0.1),
            profile.nutrients(),
        )
    }

    @Test
    fun `a quick-add profile has energy only`() {
        assertEquals(mapOf("energyKcal" to 450.0), NutritionalProfile.quickAdd("450 kcal", 450.0).nutrients())
    }
}

class QuickAddTest {

    private fun profile(name: String) = NutritionalProfile(name, 100.0, "g", "raw", "raw", 50.0, 1.0, 1.0, 1.0)

    @Test
    fun `quick-add rows are kept in place and the server answers fill the rest in order`() {
        val rows = listOf(
            MealItem(ingredientId = "a", label = "a", quantityG = 100.0, cookingMethod = "raw", measuredState = "raw").asMealIngredient(),
            quickAddRow(450.0),
            MealItem(ingredientId = "b", label = "b", quantityG = 100.0, cookingMethod = "raw", measuredState = "raw").asMealIngredient(),
        )
        val merged = mergeQuickAdd(rows, listOf(profile("a"), profile("b")))
        assertEquals(listOf("a", "450 kcal", "b"), merged.map { it.name })
        assertTrue(merged[1].isQuickAdd)
    }

    @Test
    fun `a quick-add row is saved as an item with no ingredient and its energy, and comes back`() {
        val item = quickAddRow(320.0).asMealItem()
        assertNull(item.ingredientId)
        assertEquals(320.0, item.energyKcal)
        assertTrue(item.isQuickAdd)
        assertTrue(item.asMealIngredient().isQuickAddRow)
        assertNull(foodKey(item))
    }
}

class JournalCompatibilityTest {

    @Test
    fun `a journal written before slots still loads, and its slot follows the time`() {
        val dir = Files.createTempDirectory("journal").toFile()
        val file = File(dir, "journal.json")
        // 2026-11-02 12:30 UTC, no slot and no nutrients.
        file.writeText(
            """{"version":1,"meals":[{"id":"m","savedAtEpochMs":1793622600000,"items":[{"id":"i",
               "ingredientId":"rice","label":"Rice","quantityG":150,"cookingMethod":"boiled","measuredState":"cooked"}],
               "totals":{"energyKcal":195,"proteinG":4,"carbohydratesG":42,"fatG":0.5}}]}""",
        )
        val meal = JournalStore(file).meals.single()
        assertNull(meal.slot)
        assertNull(meal.nutrients)
        assertEquals(MealSlot.LUNCH, meal.effectiveSlot(ZoneOffset.UTC))
        dir.deleteRecursively()
    }
}

class RecentsAndDishesTest {

    private fun item(id: String, grams: Double, method: String = "raw") =
        MealItem(ingredientId = id, label = id, quantityG = grams, cookingMethod = method, measuredState = "raw")

    private fun food(id: String, grams: Double) =
        DishItem(ingredientId = id, label = id, quantity = grams, unit = "g", cookingMethod = "raw", measuredState = "raw")

    @Test
    fun `recent foods rank by slot and carry their last quantity`() {
        val zone = ZoneOffset.UTC
        val nov2 = 1_793_577_600_000L
        val meals = listOf(
            SavedMeal(savedAtEpochMs = nov2 + 8 * 3_600_000L, items = listOf(item("coffee", 200.0)), totals = Macros.Zero),
            SavedMeal(savedAtEpochMs = nov2 + 9 * 3_600_000L, items = listOf(item("coffee", 250.0)), totals = Macros.Zero),
            SavedMeal(savedAtEpochMs = nov2 + 12 * 3_600_000L, items = listOf(item("rice", 150.0, "boiled")), totals = Macros.Zero),
        )
        val recents = recentFoods(meals, MealSlot.BREAKFAST, limit = 5, zone = zone)
        assertEquals(listOf("food:coffee|raw|raw", "food:rice|boiled|raw"), recents.map { it.key })
        assertEquals(250.0, recents.first().item.quantityG, 0.0)
    }

    @Test
    fun `an item the server could not compute is never offered as a recent food`() {
        val zone = ZoneOffset.UTC
        val nov2 = 1_793_577_600_000L
        val meals = listOf(
            SavedMeal(
                savedAtEpochMs = nov2 + 8 * 3_600_000L,
                items = listOf(item("coffee", 200.0), item("zzqx", 100.0).copy(available = false)),
                totals = Macros.Zero,
            ),
        )
        val recents = recentFoods(meals, MealSlot.BREAKFAST, limit = 5, zone = zone)
        assertEquals(listOf("food:coffee|raw|raw"), recents.map { it.key })
    }

    @Test
    fun `a dish applies one portion and rescales by parts`() {
        val dish = Dish(name = "Gratin", servings = 4, items = listOf(food("potato", 800.0), food("cream", 200.0)), createdAtEpochMs = 0, updatedAtEpochMs = 0)
        val (group, rows) = requireNotNull(applyDish(dish))
        assertEquals(listOf(200.0, 50.0), rows.map { it.quantity })
        val half = rescaleGroup(rows, group, 0.5)
        assertEquals(listOf(100.0, 25.0), half.map { it.quantity })
    }

    @Test
    fun `a folded dish shows its head only, an unfolded one its rows too`() {
        val dish = Dish(name = "Salad", servings = 1, items = listOf(food("a", 10.0), food("b", 20.0)), createdAtEpochMs = 0, updatedAtEpochMs = 0)
        val (group, rows) = requireNotNull(applyDish(dish))
        val loose = item("c", 5.0).asMealIngredient()
        val all = rows + loose
        assertEquals(2, builderEntries(all, listOf(group), emptySet()).size)
        assertEquals(4, builderEntries(all, listOf(group), setOf(group.id)).size)
        assertTrue(withoutRow(withoutRow(listOf(group), rows[0].id), rows[1].id).isEmpty())
    }

    @Test
    fun `dishes and favourites persist, starred dishes first, and the name is suggested from three labels`() {
        val dir = Files.createTempDirectory("shortcuts").toFile()
        val file = File(dir, "meal_shortcuts.json")
        val store = MealShortcutsStore(file)
        val logged = listOf(item("leek", 300.0), MealItem(ingredientId = null, label = "450 kcal", quantityG = 0.0, cookingMethod = "", measuredState = "", energyKcal = 450.0))
        val first = store.saveDish(" Soup ", 2, logged.mapNotNull(::dishItemOf))
        val second = store.saveDish("Pasta", 1, listOf(food("pasta", 100.0)))
        store.toggleFavourite(first.id)
        val reloaded = MealShortcutsStore(file)
        assertEquals(listOf("Soup", "Pasta"), reloaded.dishesByRelevance.map { it.name })
        assertEquals(1, reloaded.dishes.first { it.id == first.id }.items.size)
        assertTrue(reloaded.isFavourite(MealShortcutsStore.dishKey(first.id)))
        reloaded.delete(first.id)
        assertEquals(listOf(second.id), MealShortcutsStore(file).dishes.map { it.id })
        assertTrue(MealShortcutsStore(file).pinned.isEmpty())
        assertEquals("a, b, c", suggestedDishName(listOf(item("a", 1.0), item("b", 1.0), item("c", 1.0), item("d", 1.0))))
        dir.deleteRecursively()
    }
}

/** Favourites in the shortcuts file (meal-logging decision 4): version 1 files, version 2, and the pins' migration. */
class FavouritesStoreTest {

    private val dir: File = Files.createTempDirectory("favourites").toFile()
    private val file = File(dir, "meal_shortcuts.json")

    @After
    fun tearDown() {
        dir.deleteRecursively()
    }

    private val yogurt = FavouriteFood("plain_yogurt", "Yaourt nature", 125.0, "g", "raw", "raw")

    @Test
    fun `a version 1 shortcuts file reads with no favourite, its pins kept`() {
        file.writeText("""{"version":1,"dishes":[],"pinned":["food:plain_yogurt|raw|raw","dish:6f1c"]}""")
        val store = MealShortcutsStore(file)
        assertEquals(listOf("food:plain_yogurt|raw|raw", "dish:6f1c"), store.pinned)
        assertTrue(store.isFavourite("food:plain_yogurt|raw|raw"))
        assertTrue(store.starredFoods.isEmpty())
    }

    @Test
    fun `a version 2 file round-trips, the stars in starring order`() {
        val store = MealShortcutsStore(file)
        val milk = FavouriteFood("milk", "Lait demi-écrémé", 200.0, "ml", "raw", "raw")
        store.toggleFavourite(yogurt)
        store.toggleFavourite(milk)
        val reloaded = MealShortcutsStore(file)
        assertEquals(listOf(yogurt, milk), reloaded.starredFoods)
        assertEquals(listOf("food:plain_yogurt|raw|raw", "food:milk|raw|raw"), reloaded.pinned)
        val written = Json.parseToJsonElement(file.readText()).jsonObject
        // Written by today's store: version 3, which still holds favourites as version 2 did.
        assertEquals(3, written["version"]?.jsonPrimitive?.int)
        reloaded.toggleFavourite(yogurt)
        assertEquals(listOf(milk), MealShortcutsStore(file).starredFoods)
    }

    @Test
    fun `old pins get the portion of the food's latest use, and the file is written once`() {
        file.writeText("""{"version":1,"dishes":[],"pinned":["dish:6f1c","food:plain_yogurt|raw|raw","food:gone|raw|raw"]}""")
        val day = 1_793_577_600_000L
        fun meal(at: Long, grams: Double) = SavedMeal(
            savedAtEpochMs = at,
            items = listOf(MealItem(ingredientId = "plain_yogurt", label = "Yaourt nature", quantityG = grams, cookingMethod = "raw", measuredState = "raw")),
            totals = Macros.Zero,
        )
        val meals = listOf(meal(day, 100.0), meal(day + 86_400_000L, 125.0))
        val store = MealShortcutsStore(file)
        store.migrateFavourites(latestFoodUses(meals))
        assertEquals(listOf(yogurt), store.starredFoods)
        assertEquals(listOf("dish:6f1c", "food:plain_yogurt|raw|raw", "food:gone|raw|raw"), store.pinned)
        val written = file.readText()
        MealShortcutsStore(file).migrateFavourites(latestFoodUses(meals))
        assertEquals("a second run changes nothing", written, file.readText())
        assertEquals(listOf(yogurt), MealShortcutsStore(file).starredFoods)
    }

    @Test
    fun `a favourite adds the item it was starred from, portion kept, nutrition left out`() {
        val item = MealItem(ingredientId = "rice", label = "Riz", quantityG = 150.0, cookingMethod = "boiled", measuredState = "cooked")
        val favourite = requireNotNull(favouriteOf(item))
        assertEquals("food:rice|boiled|cooked", favourite.key)
        assertEquals("g", favourite.unit)
        val added = favourite.asMealItem()
        assertEquals(listOf("rice", "Riz", "boiled", "cooked"), listOf(added.ingredientId, added.label, added.cookingMethod, added.measuredState))
        assertEquals(150.0, added.quantityG, 0.0)
        assertNull(favouriteOf(item.copy(ingredientId = null, energyKcal = 300.0)))
    }
}

/** Mes plats in the shortcuts file (meal-logging step 6): version 3, older dishes, and every change a dish takes. */
class DishesStoreTest {

    private val dir: File = Files.createTempDirectory("dishes").toFile()
    private val file = File(dir, "meal_shortcuts.json")

    @After
    fun tearDown() {
        dir.deleteRecursively()
    }

    private val milk = DishItem(ingredientId = "milk", label = "Lait", quantity = 200.0, unit = "ml", cookingMethod = "raw", measuredState = "raw")
    private val oats = DishItem(ingredientId = "oats", label = "Avoine", quantity = 60.0, unit = "g", cookingMethod = "raw", measuredState = "raw")

    @Test
    fun `the file is version 3 and each food keeps its unit and the dish its kcal per portion`() {
        val dish = MealShortcutsStore(file).saveDish("Porridge", 2, listOf(milk, oats), kcalTotal = NutrientSum(382.0, minimum = false))
        val written = Json.parseToJsonElement(file.readText()).jsonObject
        assertEquals(3, written["version"]?.jsonPrimitive?.int)
        val reloaded = requireNotNull(MealShortcutsStore(file).dish(dish.id))
        assertEquals(listOf("ml", "g"), reloaded.items.map { it.unit })
        assertEquals(191.0, reloaded.kcalPerPortion)
        assertEquals(dish, reloaded)
    }

    @Test
    fun `a version 2 file reads its foods in millilitres from the portion, else in grams`() {
        file.writeText(
            """{"version":2,"pinned":["dish:d1"],"favourites":[],"dishes":[{"id":"d1","name":"Bol","servings":1,
               "createdAtEpochMs":1,"updatedAtEpochMs":1,"items":[
               {"id":"i1","ingredientId":"milk","label":"Lait","quantityG":250,"cookingMethod":"raw","measuredState":"raw",
                "portion":{"unit":"ml","display_unit":"ml","base_portion_g":250,"portion_factor":1,"unit_count":1}},
               {"id":"i2","ingredientId":"oats","label":"Avoine","quantityG":60,"cookingMethod":"raw","measuredState":"raw"}]}]}""",
        )
        val store = MealShortcutsStore(file)
        val dish = requireNotNull(store.dish("d1"))
        assertEquals(listOf("ml", "g"), dish.items.map { it.unit })
        assertEquals(ItemPortion("ml", "ml", 250.0, 1.0, 1.0), dish.items[0].portion)
        assertNull(dish.kcalPerPortion)
        assertTrue(store.isFavourite(MealShortcutsStore.dishKey("d1")))
        // Rewritten as version 3 on the next change.
        store.markUsed("d1")
        val written = Json.parseToJsonElement(file.readText()).jsonObject
        assertEquals(3, written["version"]?.jsonPrimitive?.int)
        assertEquals(listOf("ml", "g"), MealShortcutsStore(file).dish("d1")?.items?.map { it.unit })
    }

    @Test
    fun `a dish is renamed, resized, duplicated with its star, used, given its kcal, then deleted`() {
        val store = MealShortcutsStore(file)
        val dish = store.saveDish("Porridge", 2, listOf(milk, oats), kcalTotal = NutrientSum(400.0, minimum = false))
        store.toggleFavourite(dish.id)

        store.rename(dish.id, "  ")
        assertEquals("Porridge", store.dish(dish.id)?.name)
        store.rename(dish.id, " Bol du matin ")
        assertEquals("Bol du matin", store.dish(dish.id)?.name)

        store.setServings(dish.id, 4)
        assertEquals(4, store.dish(dish.id)?.servings)
        assertEquals(100.0, store.dish(dish.id)?.kcalPerPortion)

        val copy = requireNotNull(store.duplicate(dish.id, "Bol du matin (copie)"))
        assertTrue(store.isFavourite(MealShortcutsStore.dishKey(copy.id)))
        assertEquals(listOf("Bol du matin", "Bol du matin (copie)"), store.dishes.map { it.name })

        store.markUsed(copy.id)
        assertEquals(1, store.dish(copy.id)?.useCount)
        assertEquals(listOf(copy.id, dish.id), store.dishesByRelevance.map { it.id })

        // Other foods: the figure is unknown until the API answers for those foods and servings.
        store.updateItems(dish.id, listOf(oats))
        assertNull(store.dish(dish.id)?.kcalPerPortion)
        store.cacheKcal(dish.id, NutrientSum(228.0, minimum = false), listOf(milk, oats), 4)
        assertNull(store.dish(dish.id)?.kcalPerPortion)
        store.cacheKcal(dish.id, NutrientSum(228.0, minimum = false), listOf(oats), 4)
        assertEquals(57.0, store.dish(dish.id)?.kcalPerPortion)

        store.delete(dish.id)
        val reloaded = MealShortcutsStore(file)
        assertEquals(listOf(copy.id), reloaded.dishes.map { it.id })
        assertEquals(listOf(MealShortcutsStore.dishKey(copy.id)), reloaded.pinned)
    }

    @Test
    fun `a logged meal's foods become a dish with its kcal when every food kept its answer`() {
        val rice = MealItem(ingredientId = "rice", label = "Riz", quantityG = 150.0, cookingMethod = "boiled", measuredState = "cooked", macros = Macros(195.0, 4.0, 42.0, 0.5))
        val quick = MealItem(ingredientId = null, label = "100 kcal", quantityG = 0.0, cookingMethod = "", measuredState = "", energyKcal = 100.0)
        assertEquals(NutrientSum(195.0, minimum = false), listOf(rice, quick).loggedKcalTotal())
        assertNull(listOf(rice, rice.copy(macros = null)).loggedKcalTotal())
        assertNull(dishItemOf(quick))
        assertEquals("g", dishItemOf(rice)?.unit)
    }
}
