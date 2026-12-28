// SPDX-License-Identifier: MPL-2.0
package org.pocketnutrition.recognition

import java.io.File
import java.time.LocalDate
import java.time.ZoneOffset
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.pocketnutrition.core.MealSlot

/** Mirrors iOS `RecognitionFilingTests`. */
class FilingTest {

    @get:Rule val folder = TemporaryFolder()

    private val utc = ZoneOffset.UTC
    private val nov2 = LocalDate.of(2026, 11, 2)

    /** 2026-11-02 at 13:57 UTC: lunch time. */
    private val made = 1_793_577_600_000L + (13 * 60 + 57) * 60_000L

    private fun entry(meal: CaptureMeal? = null, items: Int = 0) = Entry.pendingUpload("e", made, "e.m4a", meal).copy(
        state = EntryState.READY,
        result = RecognitionResult("t", null, List(items) { RecognizedItem("$it") }),
    )

    @Test
    fun `dictated at 13h57 from breakfast, it is filed under breakfast of that day`() {
        val filed = entry(CaptureMeal(MealSlot.BREAKFAST, nov2))
        assertEquals(CaptureMeal(MealSlot.BREAKFAST, nov2), filed.filedMeal(utc))
        assertNull(filed.mealTime(utc))
        assertNull(entry(CaptureMeal(MealSlot.LUNCH, nov2.minusDays(1))).mealTime(utc))
        assertEquals(made, entry(CaptureMeal(MealSlot.LUNCH, nov2)).mealTime(utc))
    }

    @Test
    fun `a capture from before goes by the time it was made`() {
        val file = File(folder.root, "entries.json")
        file.writeText("""{"version":1,"entries":[{"localId":"o","createdAtEpochMs":$made,"audioFile":"o.m4a","state":"PENDING_UPLOAD"}]}""")
        val old = loadEntriesFile(file).entries.single()
        assertNull(old.slot)
        assertEquals(CaptureMeal(MealSlot.LUNCH, nov2), old.filedMeal(utc))
        assertEquals(made, old.mealTime(utc))
    }

    @Test
    fun `the meal, the day and the handled foods survive storage`() {
        val file = File(folder.root, "entries.json")
        val kept = entry(CaptureMeal(MealSlot.BREAKFAST, nov2), items = 2).handlingItem(1)
        assertTrue(saveEntriesFile(file, listOf(kept)))
        assertEquals(listOf(kept), loadEntriesFile(file).entries)
        assertEquals(listOf(0), kept.openItems)
    }

    @Test
    fun `a capture is finished once each of its foods was added or ignored`() {
        val start = entry(items = 2)
        assertEquals(listOf(0, 1), start.openItems)
        assertEquals(start.handlingItem(0), start.handlingItem(0).handlingItem(0))
        assertEquals(start, start.handlingItem(5))
        assertEquals(emptyList<Int>(), start.handlingItem(0).handlingItem(1).openItems)
    }

    @Test
    fun `a late answer about the ticket neither forgets a handled food nor brings a deleted capture back`() {
        val store = EntryStore(File(folder.root, "entries.json"), File(folder.root, "audio"), made)
        val before = entry(items = 2)
        store.upsert(before)
        store.upsert(before.handlingItem(0))
        assertTrue(store.follow(before.copy(ticketDeletePending = false)))
        assertEquals(listOf(1), store.find("e")?.openItems)
        store.remove("e")
        assertFalse(store.follow(before))
        assertNull(store.find("e"))
    }
}
