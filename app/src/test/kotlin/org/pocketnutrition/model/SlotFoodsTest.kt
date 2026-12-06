// SPDX-License-Identifier: MPL-2.0
package org.pocketnutrition.model

import java.io.File
import java.nio.file.Files
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import java.util.UUID
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.pocketnutrition.core.MealSlot

/**
 * One slot view (website#201): flattening a slot's meals into one list of foods, mapping an add (one record per
 * food, `pending` until computed), an edit and a delete of one food back to the meal records (older multi-food
 * meals and undo included), and what an empty slot offers from yesterday (website#222). The same cases as iOS
 * `SlotFoodsTests`, one for one, then the store's write.
 */
class SlotFoodsTest {

    private val zone = ZoneOffset.UTC

    /** 2026-12-02 00:00 UTC, a Wednesday. */
    private val day = 1_796_169_600_000L

    private fun at(hour: Int, minute: Int = 0, dayOffset: Int = 0): Long =
        day + dayOffset * 86_400_000L + hour * 3_600_000L + minute * 60_000L

    private fun macros(kcal: Double, p: Double = 1.0, c: Double = 2.0, f: Double = 3.0) = Macros(kcal, p, c, f)

    private fun food(id: String, kcal: Double?) = MealItem(
        id = id, ingredientId = "ing-$id", label = id, quantityG = 100.0, cookingMethod = "raw", measuredState = "raw",
        macros = kcal?.let { macros(it) },
    )

    private fun quickAdd(id: String, kcal: Double) = MealItem(
        id = id, ingredientId = null, label = "${kcal.toInt()} kcal", quantityG = 0.0, cookingMethod = "", measuredState = "",
        energyKcal = kcal,
    )

    private fun meal(
        id: String,
        time: Long,
        slot: MealSlot?,
        items: List<MealItem>,
        nutrients: Map<String, Double>? = mapOf("energyKcal" to 1.0, "fiberG" to 2.0),
    ) = SavedMeal(
        id = id,
        savedAtEpochMs = time,
        updatedAtEpochMs = time,
        items = items,
        totals = items.mapNotNull { it.macros }.fold(Macros.Zero, Macros::plus),
        slot = slot,
        nutrients = nutrients,
    )

    // ── Flattening ──

    @Test
    fun `a slot lists every food of its meals, oldest meal first, each meal's foods in order`() {
        val meals = listOf(
            meal("late", at(12, 40), MealSlot.LUNCH, listOf(food("pomme", 77.0))),
            meal("snack", at(16), MealSlot.SNACK, listOf(food("yaourt", 98.0))),
            meal("early", at(12), MealSlot.LUNCH, listOf(food("saumon", 233.0), food("riz", 236.0))),
            // Saved before slots: filed by its time, 13:00 is lunch.
            meal("legacy", at(13), null, listOf(food("pain", 80.0))),
            // Moved to lunch from its own header: the slot wins over the time.
            meal("moved", at(19), MealSlot.LUNCH, listOf(food("fromage", 120.0))),
        )
        val lunch = slotFoods(meals, MealSlot.LUNCH, zone)
        assertEquals(listOf("saumon", "riz", "pomme", "pain", "fromage"), lunch.map { it.item.id })
        assertEquals(listOf("early", "early", "late", "legacy", "moved"), lunch.map { it.mealId })
        assertTrue(slotFoods(meals, MealSlot.DINNER, zone).isEmpty())
    }

    @Test
    fun `two meals saved at the same second keep their saving order`() {
        val meals = listOf(
            meal("b", at(8), MealSlot.BREAKFAST, listOf(food("pain", 80.0))),
            meal("a", at(8), MealSlot.BREAKFAST, listOf(food("café", 2.0))),
        )
        assertEquals(listOf("pain", "café"), slotFoods(meals, MealSlot.BREAKFAST, zone).map { it.item.id })
    }

    @Test
    fun `a pending food awaits its figures, a computed food and an older food without macros do not`() {
        val pending = meal("p", at(12), MealSlot.LUNCH, listOf(food("riz", null)), nutrients = null).copy(pending = true)
        val older = meal("o", at(12, 30), MealSlot.LUNCH, listOf(food("pain", null), food("pomme", 77.0)))
        val lunch = slotFoods(listOf(pending, older), MealSlot.LUNCH, zone)
        assertEquals(listOf(true, false, false), lunch.map { it.isAwaitingFigures })
    }

    @Test
    fun `the P-G-L line shows only when a counted food of its own brings macros, never for a quick add alone`() {
        val quick = quickAdd("q", 1234.0)
        val pending = meal("p", at(12, 10), MealSlot.LUNCH, listOf(food("pain", null)), nutrients = null).copy(pending = true)
        val gone = food("algue", null).copy(available = false)
        val quickMeal = meal("q", at(12), MealSlot.LUNCH, listOf(quick))
        val goneMeal = meal("g", at(12, 20), MealSlot.LUNCH, listOf(gone))
        fun lunch(meals: List<SavedMeal>) = slotFoods(meals, MealSlot.LUNCH, zone)
        // website#207: a quick add and a food still "en calcul…": no "P 0 g · G 0 g · L 0 g".
        assertFalse(showsMacros(lunch(listOf(quickMeal, pending))))
        assertFalse(showsMacros(lunch(listOf(pending))))
        assertFalse(showsMacros(lunch(listOf(quickMeal))))
        assertFalse(showsMacros(lunch(listOf(quickMeal, goneMeal))))
        assertFalse(showsMacros(emptyList()))
        // Once the food is computed, or an older food counted from its meal's totals, the line is back.
        val computed = meal("c", at(12, 30), MealSlot.LUNCH, listOf(food("riz", 236.0)))
        assertTrue(showsMacros(lunch(listOf(quickMeal, pending, computed))))
        assertTrue(showsMacros(lunch(listOf(meal("o", at(12, 30), MealSlot.LUNCH, listOf(food("pain", null)))))))
    }

    // ── Add ──

    @Test
    fun `adding foods writes one pending record per food in the slot, in order, a quick add counts at once`() {
        val quick = quickAdd("q", 120.0)
        val yaourt = food("yaourt", 98.0).copy(available = false)
        var next = 0
        val patch = addingFoods(listOf(yaourt, quick, food("pomme", null)), MealSlot.SNACK, at(16), at(16, 1)) {
            next += 1
            "r$next"
        }
        assertTrue(patch.deletes.isEmpty() && patch.isExact)
        assertEquals(listOf("r1", "r2", "r3"), patch.upserts.map { it.id })
        assertEquals(listOf(at(16), at(16) + 1_000L, at(16) + 2_000L), patch.upserts.map { it.savedAtEpochMs })
        assertTrue(patch.upserts.all { it.slot == MealSlot.SNACK && it.updatedAtEpochMs == at(16, 1) && it.items.size == 1 })
        assertEquals(listOf("yaourt", "q", "pomme"), patch.upserts.map { it.items[0].id })
        assertEquals(listOf("r1", "r3"), patch.toCompute)
        val first = patch.upserts[0]
        assertTrue(first.items[0].macros == null && first.items[0].available)
        assertTrue(first.totals == Macros.Zero && first.nutrients == null)
        val typed = patch.upserts[1]
        assertTrue(typed.pending == null && typed.items == listOf(quick))
        assertEquals(Macros(120.0, 0.0, 0.0, 0.0), typed.totals)
        assertEquals(mapOf("energyKcal" to 120.0), typed.nutrients)
    }

    @Test
    fun `foods added from a past day's slot are dated on that day, in that slot`() {
        val monday = LocalDate.of(2026, 11, 30)
        val now = at(12, 30)
        val savedAt = slotTime(MealSlot.BREAKFAST, monday, now, zone)
        val patch = addingFoods(listOf(food("pain", null)), MealSlot.BREAKFAST, savedAt, now) { "r" }
        val record = patch.upserts[0]
        assertEquals(monday, Instant.ofEpochMilli(record.savedAtEpochMs).atZone(zone).toLocalDate())
        assertEquals(MealSlot.BREAKFAST, record.effectiveSlot(zone))
        assertEquals(listOf("pain"), slotFoods(patch.upserts, MealSlot.BREAKFAST, zone).map { it.item.id })
    }

    @Test
    fun `undoing an add deletes the records it created`() {
        val patch = addingFoods(listOf(food("a", null), food("b", null)), MealSlot.LUNCH, at(12), at(12)) {
            UUID.randomUUID().toString()
        }
        val undo = undoing(patch, emptyList(), at(12, 1))
        assertTrue(undo.upserts.isEmpty())
        assertEquals(patch.upserts.map { it.id }, undo.deletes)
    }

    // ── Edit ──

    @Test
    fun `editing the food of a one-food record rewrites that record, pending, the food without figures`() {
        val original = meal("m", at(12), MealSlot.LUNCH, listOf(food("riz", 236.0)))
        val riz = original.items[0].copy(quantityG = 200.0)
        val patch = checkNotNull(editingFood(riz, original, at(14), "new", zone))
        assertTrue(patch.deletes.isEmpty() && patch.isExact)
        assertEquals(listOf("m"), patch.toCompute)
        val edited = patch.upserts.first()
        assertEquals(1, patch.upserts.size)
        assertTrue(edited.id == "m" && edited.savedAtEpochMs == original.savedAtEpochMs && edited.updatedAtEpochMs == at(14))
        assertTrue(edited.items.map { it.quantityG } == listOf(200.0) && edited.items[0].macros == null)
        assertTrue(edited.totals == Macros.Zero && edited.nutrients == null)
        assertNull(editingFood(food("absent", 1.0), original, at(14), "n"))
    }

    @Test
    fun `editing a food of an older meal splits it into its own pending record, the meal goes on without it`() {
        val original = meal("m", at(12), MealSlot.LUNCH, listOf(food("saumon", 233.0), food("riz", 236.0)))
        val riz = original.items[1].copy(quantityG = 200.0)
        val patch = checkNotNull(editingFood(riz, original, at(14), "new", zone))
        assertTrue(patch.isExact && patch.deletes.isEmpty())
        assertEquals(listOf("m", "new"), patch.upserts.map { it.id })
        assertEquals(listOf("m", "new"), patch.toCompute)
        assertTrue(patch.upserts[0].items.map { it.id } == listOf("saumon") && patch.upserts[0].totals == macros(233.0))
        val split = patch.upserts[1]
        assertTrue(split.slot == MealSlot.LUNCH && split.savedAtEpochMs == original.savedAtEpochMs && split.updatedAtEpochMs == at(14))
        assertTrue(split.items.map { it.id } == listOf("riz") && split.items[0].quantityG == 200.0 && split.items[0].macros == null)
        assertTrue(split.totals == Macros.Zero && split.nutrients == null)
        val lunch = slotFoods(patch.upserts, MealSlot.LUNCH, zone)
        assertEquals(listOf("saumon", "riz"), lunch.map { it.item.id })
        assertEquals(listOf(false, true), lunch.map { it.isAwaitingFigures })
    }

    @Test
    fun `editing a food of a meal without per-food figures needs the server first, a quick add is not edited`() {
        val older = meal("m", at(12), MealSlot.LUNCH, listOf(food("a", null), food("b", null)))
            .copy(totals = macros(300.0, 10.0, 20.0, 30.0))
        val patch = checkNotNull(editingFood(older.items[0], older, at(14), "n", zone))
        assertFalse(patch.isExact)
        val quick = quickAdd("q", 350.0)
        val typed = meal("t", at(12), MealSlot.LUNCH, listOf(quick))
        assertNull(editingFood(quick, typed, at(14), "n"))
    }

    @Test
    fun `the server's answer fills the food's figures and clears the pending mark`() {
        val original = meal("m", at(12), MealSlot.LUNCH, listOf(food("saumon", 233.0), food("riz", 236.0)))
        val edited = original.copy(
            items = original.items.mapIndexed { i, item -> if (i == 1) item.copy(quantityG = 200.0) else item },
            pending = true,
        )

        val answers = listOf(
            FoodAnswer(true, macros(233.0, 26.0, 0.0, 14.0), mapOf("energyKcal" to 233.0)),
            FoodAnswer(true, macros(314.0, 6.0, 70.0, 1.0), mapOf("energyKcal" to 314.0, "fiberG" to 1.0)),
        )
        val answered = checkNotNull(answering(edited, answers, at(14)))
        assertEquals(listOf(macros(233.0, 26.0, 0.0, 14.0), macros(314.0, 6.0, 70.0, 1.0)), answered.items.map { it.macros })
        assertEquals(macros(547.0, 32.0, 70.0, 15.0), answered.totals)
        assertEquals(mapOf("energyKcal" to 547.0, "fiberG" to 1.0), answered.nutrients)
        assertEquals(at(14), answered.updatedAtEpochMs)
        assertTrue(answered.id == original.id && answered.savedAtEpochMs == original.savedAtEpochMs)
        assertNull(answered.pending)
    }

    @Test
    fun `a quick add is not asked about and counts its typed energy, an unavailable answer counts nothing`() {
        val quick = quickAdd("q", 350.0)
        val m = meal("m", at(12), MealSlot.LUNCH, listOf(food("a", 100.0), quick, food("b", 50.0)))
        assertEquals(listOf("a", "b"), requestedFoods(m).map { it.id })
        val answers = listOf(
            FoodAnswer(false, Macros.Zero, emptyMap()),
            FoodAnswer(true, macros(60.0), mapOf("energyKcal" to 60.0)),
        )
        val answered = checkNotNull(answering(m, answers, at(13)))
        assertTrue(!answered.items[0].available && answered.items[0].macros == null)
        assertEquals(quick, answered.items[1])
        assertEquals(macros(60.0), answered.items[2].macros)
        assertEquals(macros(410.0, 1.0, 2.0, 3.0), answered.totals)
        assertEquals(mapOf("energyKcal" to 410.0), answered.nutrients)
        assertNull(answering(m, listOf(answers[0]), at(13)))
    }

    // ── Delete ──

    @Test
    fun `deleting a food rewrites its meal from the other foods' figures, pending its nutrients`() {
        val m = meal("m", at(12), MealSlot.LUNCH, listOf(food("saumon", 233.0), food("haricots", 37.0), food("riz", 236.0)))
        val patch = checkNotNull(removingFood("haricots", m, at(14)))
        assertTrue(patch.deletes.isEmpty())
        assertTrue(patch.isExact)
        assertEquals(listOf("m"), patch.toCompute)
        val kept = patch.upserts.first()
        assertTrue(kept.id == "m" && kept.savedAtEpochMs == m.savedAtEpochMs && kept.updatedAtEpochMs == at(14))
        assertEquals(listOf("saumon", "riz"), kept.items.map { it.id })
        assertEquals(macros(469.0, 2.0, 4.0, 6.0), kept.totals)
        assertNull(kept.nutrients)
        assertNull(removingFood("absent", m, at(14)))
    }

    @Test
    fun `deleting a meal's last food deletes the meal, and undo puts it back exactly`() {
        val m = meal("m", at(12), MealSlot.LUNCH, listOf(food("pomme", 77.0)))
        val patch = checkNotNull(removingFood("pomme", m, at(14)))
        assertTrue(patch.upserts.isEmpty() && patch.deletes == listOf("m") && patch.toCompute.isEmpty())

        val undo = undoing(patch, listOf(m), at(14, 1))
        assertTrue(undo.deletes.isEmpty())
        assertEquals(listOf(m.copy(updatedAtEpochMs = at(14, 1))), undo.upserts)
    }

    @Test
    fun `undoing a delete inside a meal restores its foods, totals and nutrients`() {
        val m = meal("m", at(12), MealSlot.LUNCH, listOf(food("saumon", 233.0), food("haricots", 37.0)))
        val patch = checkNotNull(removingFood("haricots", m, at(14)))
        val undo = undoing(patch, listOf(m), at(14, 1))
        val restored = undo.upserts.first()
        assertTrue(undo.deletes.isEmpty())
        assertTrue(restored.items == m.items && restored.totals == m.totals && restored.nutrients == m.nutrients)
        assertTrue(restored.updatedAtEpochMs == at(14, 1) && restored.pending == null)
    }

    @Test
    fun `a meal saved before per-food macros - the deleted food's share comes off when known, else the server decides`() {
        val older = meal("m", at(12), MealSlot.LUNCH, listOf(food("a", null), food("b", 40.0), food("c", null)))
            .copy(totals = macros(300.0, 10.0, 20.0, 30.0))
        val knownShare = checkNotNull(removingFood("b", older, at(14)))
        assertTrue(knownShare.isExact)
        assertEquals(macros(260.0, 9.0, 18.0, 27.0), knownShare.upserts.first().totals)

        val unknownShare = checkNotNull(removingFood("a", older, at(14)))
        assertFalse(unknownShare.isExact)
        assertEquals(listOf("m"), unknownShare.toCompute)
    }

    // ── Holding ──

    @Test
    fun `a food is found in its meal by its own id`() {
        val meals = listOf(
            meal("a", at(8), MealSlot.BREAKFAST, listOf(food("pain", 80.0))),
            meal("b", at(12), MealSlot.LUNCH, listOf(food("riz", 236.0))),
        )
        assertEquals("b", mealHolding("riz", meals)?.id)
        assertNull(mealHolding("absent", meals))
    }

    // ── The same as yesterday ──

    @Test
    fun `Déjeuner and Dîner offer yesterday's lunch then yesterday's dinner - Petit-déjeuner and En-cas their own slot`() {
        assertEquals(listOf(MealSlot.BREAKFAST), sameAsYesterdaySources(MealSlot.BREAKFAST))
        assertEquals(listOf(MealSlot.LUNCH, MealSlot.DINNER), sameAsYesterdaySources(MealSlot.LUNCH))
        assertEquals(listOf(MealSlot.LUNCH, MealSlot.DINNER), sameAsYesterdaySources(MealSlot.DINNER))
        assertEquals(listOf(MealSlot.SNACK), sameAsYesterdaySources(MealSlot.SNACK))
    }

    @Test
    fun `an empty Dîner offers yesterday's lunch and dinner as two named lines, each with its meals in order`() {
        val yesterday = listOf(
            meal("y2", at(20, dayOffset = -1), MealSlot.DINNER, listOf(food("pâtes", 232.0))),
            meal("y1", at(19, 30, dayOffset = -1), MealSlot.DINNER, listOf(food("poulet", 331.0), food("courgette", 24.0))),
            meal("yl", at(12, dayOffset = -1), MealSlot.LUNCH, listOf(food("riz", 236.0))),
            meal("yb", at(8, dayOffset = -1), MealSlot.BREAKFAST, listOf(food("pain", 80.0))),
        )
        val today = listOf(meal("t", at(12), MealSlot.LUNCH, listOf(food("saumon", 233.0))))
        val offers = sameAsYesterday(today, yesterday, MealSlot.DINNER, zone)
        assertEquals(listOf(MealSlot.LUNCH, MealSlot.DINNER), offers.map { it.source })
        assertTrue(offers.all { it.namesSource })
        assertEquals(listOf(listOf("yl"), listOf("y1", "y2")), offers.map { offer -> offer.meals.map { it.id } })
    }

    @Test
    fun `an empty Déjeuner shows only the line whose source held foods, still named`() {
        val yesterday = listOf(meal("yd", at(20, dayOffset = -1), MealSlot.DINNER, listOf(food("pâtes", 232.0))))
        val offers = sameAsYesterday(emptyList(), yesterday, MealSlot.LUNCH, zone)
        assertEquals(listOf(YesterdayOffer(MealSlot.DINNER, namesSource = true, meals = yesterday)), offers)
    }

    @Test
    fun `Petit-déjeuner and En-cas offer yesterday's same slot, one unnamed line`() {
        val yesterday = listOf(
            meal("yb", at(8, dayOffset = -1), MealSlot.BREAKFAST, listOf(food("pain", 80.0))),
            meal("yd", at(20, dayOffset = -1), MealSlot.DINNER, listOf(food("pâtes", 232.0))),
        )
        val offers = sameAsYesterday(emptyList(), yesterday, MealSlot.BREAKFAST, zone)
        assertEquals(listOf(YesterdayOffer(MealSlot.BREAKFAST, namesSource = false, meals = listOf(yesterday[0]))), offers)
        assertTrue(sameAsYesterday(emptyList(), yesterday, MealSlot.SNACK, zone).isEmpty())
    }

    @Test
    fun `not offered once the slot holds something today, nor when no source slot held foods yesterday`() {
        val yesterday = listOf(meal("yl", at(12, dayOffset = -1), MealSlot.LUNCH, listOf(food("riz", 236.0))))
        val today = listOf(meal("t", at(12, 30), MealSlot.LUNCH, listOf(food("saumon", 233.0))))
        assertTrue(sameAsYesterday(today, yesterday, MealSlot.LUNCH, zone).isEmpty())
        assertTrue(sameAsYesterday(today, yesterday, MealSlot.BREAKFAST, zone).isEmpty())
        assertTrue(sameAsYesterday(emptyList(), emptyList(), MealSlot.DINNER, zone).isEmpty())
        val emptyMeals = listOf(
            meal("e", at(12, dayOffset = -1), MealSlot.LUNCH, emptyList()),
            meal("f", at(20, dayOffset = -1), MealSlot.DINNER, emptyList()),
        )
        assertTrue(sameAsYesterday(emptyList(), emptyMeals, MealSlot.DINNER, zone).isEmpty())
    }

    @Test
    fun `the copy has new ids, the same foods and figures, today's slot and keeps its order`() {
        val yesterday = listOf(
            meal("y1", at(19, 30, dayOffset = -1), MealSlot.DINNER, listOf(food("poulet", 331.0), food("courgette", 24.0))),
            meal("y2", at(20, dayOffset = -1), null, listOf(food("pâtes", 232.0))),
        )
        var next = 0
        val copies = copyingMeals(yesterday, MealSlot.DINNER, at(19, 30), at(9)) {
            next += 1
            "new-$next"
        }
        assertEquals(listOf("new-1", "new-4"), copies.map { it.id })
        assertEquals(listOf("new-2", "new-3"), copies[0].items.map { it.id })
        assertEquals(listOf(at(19, 30), at(19, 30) + 1_000L), copies.map { it.savedAtEpochMs })
        assertTrue(copies.all { it.slot == MealSlot.DINNER && it.updatedAtEpochMs == at(9) })
        copies.zip(yesterday).forEach { (copy, original) ->
            assertEquals(original.items.map { it.label }, copy.items.map { it.label })
            assertEquals(original.items.map { it.macros }, copy.items.map { it.macros })
            assertTrue(copy.totals == original.totals && copy.nutrients == original.nutrients)
        }
        assertEquals(3, copies.flatMap { it.items }.size)
    }

    @Test
    fun `a food put into a slot is dated now in the slot of the moment, else at the slot's usual time`() {
        val today = LocalDate.of(2026, 12, 2)
        val now = at(12, 30)
        assertEquals(now, slotTime(MealSlot.LUNCH, today, now, zone))
        assertEquals(at(19, 30), slotTime(MealSlot.DINNER, today, now, zone))
        val yesterday = today.minusDays(1)
        assertEquals(at(12, 30, dayOffset = -1), slotTime(MealSlot.LUNCH, yesterday, now, zone))
    }

    // ── The store (Android only: iOS writes through its own store) ──

    @Test
    fun `the journal counts one meal per day and slot, whatever the number of food records (website#226)`() {
        assertEquals(0, journalMealCount(emptyList(), zone))
        // The store screenshots' day: 4 foods at breakfast, 3 at lunch, 2 as a snack, each its own record.
        val day = listOf("pain", "beurre", "confiture", "yaourt").map { meal(it, at(8), MealSlot.BREAKFAST, listOf(food(it, 50.0))) } +
            listOf("riz", "poulet", "brocoli").map { meal(it, at(12, 30), MealSlot.LUNCH, listOf(food(it, 50.0))) } +
            listOf("pomme", "yaourt-2").map { meal(it, at(16), MealSlot.SNACK, listOf(food(it, 50.0))) }
        assertEquals(3, journalMealCount(day, zone))
        // An older record holding several foods is one meal; the same slot on another day is another meal.
        val older = meal("older", at(12, dayOffset = -1), MealSlot.LUNCH, listOf(food("saumon", 233.0), food("riz", 236.0)))
        assertEquals(4, journalMealCount(day + older, zone))
        // A record saved before slots is filed by its time: 13:00 is lunch, the same meal as today's lunch.
        val legacy = meal("legacy", at(13), null, listOf(food("pain", 80.0)))
        assertEquals(3, journalMealCount(day + legacy, zone))
    }

    @Test
    fun `the store writes a patch in one go and tells the vault sync about each meal`() {
        val directory = Files.createTempDirectory("slot-foods").toFile()
        try {
            val store = JournalStore(File(directory, "journal.json")) { at(14) }
            val m = meal("m", at(12), MealSlot.LUNCH, listOf(food("saumon", 233.0), food("pomme", 77.0)))
            store.commit(listOf(m), emptyList())
            val changes = mutableListOf<RecordChange>()
            store.onChange = { changes += it }

            val patch = checkNotNull(editingFood(m.items[1].copy(quantityG = 150.0), m, at(14), "new", zone))
            store.commit(patch.upserts, patch.deletes)
            assertEquals(listOf(RecordChange.Saved("m"), RecordChange.Saved("new")), changes)
            assertEquals(listOf("saumon"), store.find("m")?.items?.map { it.id })

            changes.clear()
            val undo = undoing(patch, listOf(m), at(14, 1))
            store.commit(undo.upserts, undo.deletes)
            assertEquals(listOf(RecordChange.Saved("m"), RecordChange.Deleted("new")), changes)
            assertNull(store.find("new"))
            assertEquals(m.items, JournalStore(File(directory, "journal.json")).find("m")?.items)
        } finally {
            directory.deleteRecursively()
        }
    }
}
