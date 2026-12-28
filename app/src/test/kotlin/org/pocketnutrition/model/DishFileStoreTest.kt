// SPDX-License-Identifier: MPL-2.0
package org.pocketnutrition.model

import java.io.File
import java.nio.file.Files
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.pocketnutrition.core.NutrientSum
import org.pocketnutrition.core.DishFileDish
import org.pocketnutrition.core.DishFileRead
import org.pocketnutrition.core.DishItem
import org.pocketnutrition.core.FavouriteFood
import org.pocketnutrition.core.dishFavouriteKey
import org.pocketnutrition.core.encodeDishFile
import org.pocketnutrition.core.exportDishFile
import org.pocketnutrition.core.importDishFile
import org.pocketnutrition.core.readDishFile

/**
 * The shared dish file end to end through two shortcuts files (meal-logging step 7): one phone exports, another
 * that already has a dish and a favourite imports, and what it wrote reads back.
 */
class DishFileStoreTest {

    private val dir: File = Files.createTempDirectory("dish-file").toFile()

    @After
    fun tearDown() {
        dir.deleteRecursively()
    }

    private val oats = DishItem(ingredientId = "rolled_oat", label = "Flocons d’avoine", quantity = 50.0, unit = "g", cookingMethod = "boiled", measuredState = "raw")
    private val milk = DishItem(ingredientId = "semi_skimmed_milk", label = "Lait demi-écrémé", quantity = 200.0, unit = "ml", cookingMethod = "boiled", measuredState = "raw")
    private val beans = DishItem(ingredientId = "kidney_bean", label = "Haricots rouges", quantity = 480.0, unit = "g", cookingMethod = "boiled", measuredState = "cooked")
    private val lemon = DishItem(ingredientId = null, label = "Jus de citron", quantity = 30.0, unit = "ml", cookingMethod = "raw", measuredState = "raw")
    private val yoghurt = FavouriteFood("plain_yogurt", "Yaourt nature", 125.0, "g", "raw", "raw")
    private val apple = FavouriteFood("apple", "Pomme", 150.0, "g", "raw", "raw")

    @Test
    fun `a phone with a dish and a favourite imports another's file and keeps it across a reload`() {
        val sender = MealShortcutsStore(File(dir, "sender.json"))
        val porridge = sender.saveDish("Porridge du matin", 1, listOf(oats, milk), kcalTotal = NutrientSum(382.0, minimum = false))
        sender.toggleFavourite(porridge.id)
        sender.saveDish("Chili", 4, listOf(beans, lemon), kcalTotal = NutrientSum(1200.0, minimum = false))
        sender.toggleFavourite(yoghurt)
        sender.toggleFavourite(apple)
        val text = encodeDishFile(exportDishFile(sender.dishes, sender.favouritesState, 0L))
        assertFalse("no nutrition leaves the phone", "kcal" in text.lowercase())

        val receiverFile = File(dir, "receiver.json")
        val receiver = MealShortcutsStore(receiverFile)
        val own = receiver.saveDish("porridge du matin", 2, listOf(milk.copy(id = "m"), oats.copy(id = "o")))
        receiver.toggleFavourite(yoghurt)

        val file = (readDishFile(text) as DishFileRead.Valid).file
        // The receiving catalogue no longer knows the beans' id.
        val imported = importDishFile(
            file,
            mapOf("rolled_oat" to "flocon d'avoine", "semi_skimmed_milk" to "lait", "plain_yogurt" to "yaourt", "apple" to "pomme"),
            receiver.dishes.map { DishFileDish.of(it, receiver.isFavourite(dishFavouriteKey(it.id))) },
            receiver.pinned,
        )
        assertEquals(listOf(true, false), imported.dishes.map { it.alreadyHere })
        receiver.importDishes(imported.dishes.filterNot { it.alreadyHere }, imported.favourites)

        val reloaded = MealShortcutsStore(receiverFile)
        assertEquals(listOf("porridge du matin", "Chili"), reloaded.dishes.map { it.name })
        assertEquals(own, reloaded.dishes[0])
        val chili = reloaded.dishes[1]
        assertNull("kcal come from the API", chili.kcalPerPortion)
        assertFalse("the chili was not starred", reloaded.isFavourite(dishFavouriteKey(chili.id)))
        val importedBeans = chili.items.first { it.label == "Haricots rouges" }
        assertTrue(importedBeans.ingredientId == null && importedBeans.toCheck)
        val importedLemon = chili.items.first { it.label == "Jus de citron" }
        assertTrue(importedLemon.unit == "ml" && !importedLemon.toCheck)
        assertEquals(listOf("Yaourt nature", "Pomme"), reloaded.starredFoods.map { it.label })
        assertTrue("toCheck is in the file", receiverFile.readText().contains("\"toCheck\": true"))
    }
}
