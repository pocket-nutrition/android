// SPDX-License-Identifier: MPL-2.0
package org.pocketnutrition.model

import java.nio.file.Files
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.pocketnutrition.core.NutrientsShown
import org.pocketnutrition.core.WatchList
import org.pocketnutrition.core.WatchListPreset

/**
 * "Nutriments affichés": one ordered list, the targets' watch list when targets are on, the person's own list when
 * they are off. iOS asserts the same cases in `NutrientsShownTests`.
 */
class NutrientsShownTest {

    private val standard = listOf("energyKcal", "proteinG", "carbohydratesG", "fatG", "fiberG", "sugarsG")

    @Test
    fun `the default is the three macros, with nothing stored`() {
        val shown = NutrientsShown(targetsOn = false, watchKeys = standard, ownKeys = null)
        assertEquals(listOf("proteinG", "carbohydratesG", "fatG"), shown.chosen)
        assertTrue(shown.isDefault)
        assertFalse("energyKcal" in shown.others)
        assertEquals(NutrientsShown.CATALOGUE.size - 3, shown.others.size)
    }

    @Test
    fun `ticking appends, unticking removes, and the others keep the catalogue's order`() {
        val shown = NutrientsShown(false, standard, null).toggling("ironMg").toggling("fiberG").toggling("carbohydratesG")
        assertEquals(listOf("proteinG", "fatG", "ironMg", "fiberG"), shown.chosen)
        assertEquals(listOf("proteinG", "fatG", "ironMg", "fiberG"), shown.ownKeys)
        assertEquals("carbohydratesG", shown.others.first())
    }

    @Test
    fun `reordering moves one nutrient and stops at either end`() {
        val shown = NutrientsShown(false, standard, listOf("proteinG", "carbohydratesG", "fatG", "ironMg"))
        assertEquals(listOf("proteinG", "carbohydratesG", "ironMg", "fatG"), shown.moving("ironMg", -1).chosen)
        assertEquals(listOf("carbohydratesG", "proteinG", "fatG", "ironMg"), shown.moving("proteinG", 1).chosen)
        assertEquals(shown, shown.moving("proteinG", -1))
        assertEquals(shown, shown.moving("ironMg", 1))
        assertEquals(shown, shown.moving("zincMg", -1))
    }

    @Test
    fun `Par défaut goes back to the three macros`() {
        val shown = NutrientsShown(false, standard, listOf("ironMg", "zincMg", "fatG", "sodiumMg"))
        assertFalse(shown.isDefault)
        val reset = shown.resetting()
        assertEquals(NutrientsShown.DEFAULT_KEYS, reset.chosen)
        assertTrue(reset.isDefault)
    }

    @Test
    fun `with targets on, the list is the watch list, and editing it edits the watch list, energy kept`() {
        val shown = NutrientsShown(true, standard, listOf("ironMg"))
        assertEquals(listOf("proteinG", "carbohydratesG", "fatG", "fiberG", "sugarsG"), shown.chosen)
        val edited = shown.toggling("sugarsG").moving("fiberG", -3)
        assertEquals(listOf("fiberG", "proteinG", "carbohydratesG", "fatG"), edited.chosen)
        assertEquals(listOf("energyKcal", "fiberG", "proteinG", "carbohydratesG", "fatG"), edited.watchKeys)
        assertEquals("the own list is not touched with targets on", listOf("ironMg"), edited.ownKeys)
        assertEquals(listOf("energyKcal", "proteinG", "carbohydratesG", "fatG"), edited.resetting().watchKeys)
    }

    @Test
    fun `with targets off, the own list is edited and the watch list is not`() {
        val shown = NutrientsShown(false, standard, null).toggling("calciumMg")
        assertEquals(standard, shown.watchKeys)
        assertEquals(listOf("proteinG", "carbohydratesG", "fatG", "calciumMg"), shown.ownKeys)
        // Turning targets on shows the watch list; turning them off again shows the own list, unchanged.
        val on = shown.copy(targetsOn = true)
        assertEquals(listOf("proteinG", "carbohydratesG", "fatG", "fiberG", "sugarsG"), on.chosen)
        assertEquals(listOf("proteinG", "carbohydratesG", "fatG", "calciumMg"), on.copy(targetsOn = false).chosen)
    }

    @Test
    fun `an existing watch list is kept as it is - read without a write, custom order and energy place kept`() {
        val kidney = listOf("energyKcal", "proteinG", "potassiumMg", "phosphorusMg", "sodiumMg")
        val shown = NutrientsShown(true, kidney, null)
        assertEquals(listOf("proteinG", "potassiumMg", "phosphorusMg", "sodiumMg"), shown.chosen)
        assertEquals("choosing the same list writes the same watch list", kidney, shown.choosing(shown.chosen).watchKeys)
        // Energy moved by hand to the middle stays there; a watch list without energy gets none.
        assertEquals(
            listOf("proteinG", "energyKcal", "fiberG", "ironMg"),
            NutrientsShown(true, listOf("proteinG", "energyKcal", "fiberG"), null).toggling("ironMg").watchKeys,
        )
        assertEquals(listOf("fiberG", "ironMg"), NutrientsShown(true, listOf("fiberG"), null).toggling("ironMg").watchKeys)
    }

    @Test
    fun `unknown keys, energy and repeats are dropped`() {
        assertEquals(listOf("ironMg", "fatG"), NutrientsShown.clean(listOf("energyKcal", "ironMg", "nope", "ironMg", "fatG")))
    }

    @Test
    fun `the store writes the watch list with targets on and its own file with targets off`() {
        val dir = Files.createTempDirectory("nutrients").toFile()
        val targets = TargetsStore(dir.resolve("daily_targets.json")) { 100L }
        targets.setWatchList(WatchList.of(WatchListPreset.KIDNEY))
        val store = NutrientsShownStore(dir.resolve("nutrients_shown.json"))
        assertNull(store.ownKeys)

        // On: an existing watch list is the list, nothing written until the person changes it.
        val on = store.state(targetsOn = true, targets = targets)
        assertEquals(listOf("proteinG", "potassiumMg", "phosphorusMg", "sodiumMg"), on.chosen)
        assertFalse(dir.resolve("nutrients_shown.json").exists())
        store.apply(on.moving("sodiumMg", -3), targets)
        assertEquals(listOf("energyKcal", "sodiumMg", "proteinG", "potassiumMg", "phosphorusMg"), targets.watchList.keys)
        assertEquals(WatchListPreset.CUSTOM, targets.watchList.preset)
        assertNull("the own list is not written with targets on", store.ownKeys)

        // Off: the own list, from the macros, written to its file and read back.
        store.apply(store.state(targetsOn = false, targets = targets).toggling("ironMg"), targets)
        assertEquals(listOf("proteinG", "carbohydratesG", "fatG", "ironMg"), store.ownKeys)
        assertEquals(listOf("energyKcal", "sodiumMg", "proteinG", "potassiumMg", "phosphorusMg"), targets.watchList.keys)
        val reread = NutrientsShownStore(dir.resolve("nutrients_shown.json"))
        assertEquals(listOf("proteinG", "carbohydratesG", "fatG", "ironMg"), reread.ownKeys)
    }

    @Test
    fun `a missing or unreadable file reads as never changed`() {
        val dir = Files.createTempDirectory("nutrients").toFile()
        val file = dir.resolve("nutrients_shown.json")
        assertNull(NutrientsShownStore(file).ownKeys)
        file.writeText("not json")
        assertNull(NutrientsShownStore(file).ownKeys)
        file.writeText("""{"version":1,"keys":["zincMg","energyKcal","unknown"]}""")
        assertEquals(listOf("zincMg"), NutrientsShownStore(file).ownKeys)
    }
}
