// SPDX-License-Identifier: MPL-2.0
package org.pocketnutrition.core

import java.time.LocalDateTime
import java.time.ZoneId
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.double
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** The add screen's Récents sections, meal tray and favourites. iOS's `AddScreenTests` runs the same cases. */
class AddScreenTest {

    // ── Récents ─────────────────────────────────────────────────────────────

    private val paris: ZoneId = ZoneId.of("Europe/Paris")

    /** Epoch milliseconds of a local time in Paris on 2026-12-03 (`day` 0) or a day before. */
    private fun at(day: Int, hour: Int, minute: Int = 0): Double =
        LocalDateTime.of(2026, 12, 3, hour, minute).plusDays(day.toLong())
            .atZone(paris).toInstant().toEpochMilli().toDouble()

    private val now: Long = at(0, 12, 40).toLong()

    private fun sections(uses: List<LoggedUse>, slot: MealSlot, limit: Int = 8) =
        recentSections(uses, slot, nowEpochMs = now, zone = paris, limit = limit)

    @Test
    fun `yesterday's foods for the slot come first, in the order they were logged`() {
        val uses = listOf(
            LoggedUse("food:rice|boiled|cooked", MealSlot.LUNCH, at(-1, 12, 29)),
            LoggedUse("food:salmon|roasted|cooked", MealSlot.LUNCH, at(-1, 12, 30)),
            LoggedUse("food:beans|steamed|cooked", MealSlot.LUNCH, at(-1, 12, 31)),
            LoggedUse("food:apple|raw|raw", MealSlot.SNACK, at(-1, 16)),
            LoggedUse("food:yogurt|raw|raw", MealSlot.LUNCH, at(-3, 12)),
            LoggedUse("food:yogurt|raw|raw", MealSlot.LUNCH, at(-4, 12)),
        )
        val sections = sections(uses, MealSlot.LUNCH)
        assertEquals(
            listOf("food:rice|boiled|cooked", "food:salmon|roasted|cooked", "food:beans|steamed|cooked"),
            sections.yesterday,
        )
        assertEquals(listOf("food:yogurt|raw|raw", "food:apple|raw|raw"), sections.usually)
    }

    @Test
    fun `a food eaten twice yesterday is listed once, and today's meals are not yesterday`() {
        val uses = listOf(
            LoggedUse("food:bread|raw|raw", MealSlot.BREAKFAST, at(-1, 7)),
            LoggedUse("food:bread|raw|raw", MealSlot.BREAKFAST, at(-1, 9)),
            LoggedUse("food:tea|raw|raw", MealSlot.BREAKFAST, at(0, 7)),
            LoggedUse("food:jam|raw|raw", MealSlot.BREAKFAST, at(-2, 23, 59)),
        )
        val sections = sections(uses, MealSlot.BREAKFAST)
        assertEquals(listOf("food:bread|raw|raw"), sections.yesterday)
        // Tea and jam each have one breakfast use; tea's is the more recent.
        assertEquals(listOf("food:tea|raw|raw", "food:jam|raw|raw"), sections.usually)
    }

    @Test
    fun `the limit caps the usual section, not yesterday's`() {
        val uses = (0 until 5).map { LoggedUse("food:f$it|raw|raw", MealSlot.DINNER, at(-1, 19, it)) } +
            (5 until 9).map { LoggedUse("food:f$it|raw|raw", MealSlot.DINNER, at(-5, 19, it)) }
        val sections = sections(uses, MealSlot.DINNER, limit = 2)
        assertEquals(5, sections.yesterday.size)
        assertEquals(listOf("food:f8|raw|raw", "food:f7|raw|raw"), sections.usually)
    }

    @Test
    fun `no meal yesterday - only the usual section`() {
        val uses = listOf(LoggedUse("food:rice|boiled|cooked", MealSlot.LUNCH, at(-2, 12)))
        val sections = sections(uses, MealSlot.LUNCH)
        assertTrue(sections.yesterday.isEmpty())
        assertEquals(listOf("food:rice|boiled|cooked"), sections.usually)
    }

    // ── Tray ────────────────────────────────────────────────────────────────

    @Test
    fun `the tray shows only with a row, and an empty meal cannot be pulled up`() {
        assertFalse(MealTray.isShown(0))
        assertTrue(MealTray.isShown(1))
        var tray = MealTray()
        tray = tray.expand(0)
        assertFalse(tray.isExpanded)
        tray = tray.expand(2)
        assertTrue(tray.isExpanded)
    }

    @Test
    fun `one row open at a time - OK and the header close it`() {
        var tray = MealTray(isExpanded = true)
        tray = tray.tapRow("rice")
        assertEquals("rice", tray.openRow)
        tray = tray.tapRow("salmon")
        assertEquals("salmon", tray.openRow)
        tray = tray.tapRow("salmon")
        assertNull(tray.openRow)
        tray = tray.tapRow("rice").confirmRow()
        assertNull(tray.openRow)
        assertTrue(tray.isExpanded)
    }

    @Test
    fun `collapsing closes the open row - so does focusing the search`() {
        assertEquals(MealTray(), MealTray(isExpanded = true, openRow = "rice").collapse())
        assertEquals(MealTray(), MealTray(isExpanded = true, openRow = "rice").searchFocused())
    }

    @Test
    fun `removing the open row closes it - emptying the meal folds the tray`() {
        var tray = MealTray(isExpanded = true, openRow = "rice")
        tray = tray.rowsChanged(listOf("salmon", "rice"))
        assertEquals("rice", tray.openRow)
        tray = tray.rowsChanged(listOf("salmon"))
        assertNull(tray.openRow)
        assertTrue(tray.isExpanded)
        tray = tray.rowsChanged(emptyList())
        assertFalse(tray.isExpanded)
    }

    @Test
    fun `a result already in the meal shows a tick`() {
        assertTrue(isInMeal("rice", listOf("salmon", "rice")))
        assertFalse(isInMeal("beans", listOf("salmon", "rice")))
    }

    // ── Favourites ──────────────────────────────────────────────────────────

    private val yogurt = FavouriteFood("yogurt", "Yaourt nature", 125.0, "g", "raw", "raw")
    private val milk = FavouriteFood("milk", "Lait demi-écrémé", 200.0, "ml", "raw", "raw")

    @Test
    fun `a favourite's key is the pin key recents already use`() {
        assertEquals("food:yogurt|raw|raw", yogurt.key)
        assertEquals("food:rice|boiled|cooked", favouriteKey("rice", "boiled", "cooked"))
    }

    @Test
    fun `the star adds a food with its portion, at the end, and removes it`() {
        val dishKey = "dish:6f1c"
        var state = FavouritesState(listOf(dishKey), emptyList())
        state = state.toggled(yogurt).toggled(milk)
        assertEquals(listOf(dishKey, "food:yogurt|raw|raw", "food:milk|raw|raw"), state.pinned)
        assertEquals(listOf(yogurt, milk), state.starredFoods)
        assertEquals("ml", state.starredFoods[1].unit)
        state = state.toggled(yogurt)
        assertEquals(listOf(dishKey, "food:milk|raw|raw"), state.pinned)
        assertEquals(listOf(milk), state.starredFoods)
        assertFalse(state.isStarred("food:yogurt|raw|raw"))
    }

    @Test
    fun `old pins get the portion of the food's latest use - dish pins and lost foods keep their key`() {
        val state = FavouritesState(listOf("dish:6f1c", "food:gone|raw|raw", "food:yogurt|raw|raw"), emptyList())
        val migrated = state.migrated(mapOf("food:yogurt|raw|raw" to yogurt, "food:milk|raw|raw" to milk))
        assertEquals(state.pinned, migrated.pinned)
        assertEquals(listOf(yogurt), migrated.favourites)
        assertEquals(listOf(yogurt), migrated.starredFoods)
        assertEquals(migrated, migrated.migrated(mapOf("food:yogurt|raw|raw" to yogurt)))
    }

    @Test
    fun `a favourite round-trips through JSON with its label, quantity and unit`() {
        val json = Json { ignoreUnknownKeys = true }
        val text = json.encodeToString(listOf(milk))
        assertEquals(listOf(milk), json.decodeFromString<List<FavouriteFood>>(text))
        val favourite = json.parseToJsonElement(text).jsonArray.first().jsonObject
        assertEquals("Lait demi-écrémé", favourite["label"]?.jsonPrimitive?.content)
        assertEquals(200.0, requireNotNull(favourite["quantity"]).jsonPrimitive.double, 0.0)
        assertEquals("ml", favourite["unit"]?.jsonPrimitive?.content)
    }
}
