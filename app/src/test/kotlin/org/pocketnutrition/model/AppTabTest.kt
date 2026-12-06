// SPDX-License-Identifier: MPL-2.0
package org.pocketnutrition.model

import java.time.ZoneId
import java.time.ZonedDateTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.pocketnutrition.core.MealSlot

/**
 * The tab shell: four tabs in a fixed order, the add action on the two meal tabs only, opening on the slot
 * of the current time, and system back to Aujourd'hui. iOS: AppTabTests (all but back).
 */
class AppTabTest {

    private val paris = ZoneId.of("Europe/Paris")

    private fun at(hour: Int, minute: Int): Long =
        ZonedDateTime.of(2026, 12, 2, hour, minute, 0, 0, paris).toInstant().toEpochMilli()

    @Test
    fun `four tabs, Aujourd'hui first, then Journal, Mes plats and Parametres`() {
        assertEquals(listOf(AppTab.TODAY, AppTab.JOURNAL, AppTab.DISHES, AppTab.SETTINGS), AppTab.entries)
        assertEquals(AppTab.TODAY, AppTab.HOME)
    }

    @Test
    fun `the add action is on Aujourd'hui and Journal only`() {
        assertEquals(listOf(AppTab.TODAY, AppTab.JOURNAL), AppTab.entries.filter { it.hasAddMealAction })
    }

    @Test
    fun `the add action opens on the slot of the current time`() {
        assertEquals(MealSlot.BREAKFAST, AppTab.TODAY.addMealSlot(at(8, 0), paris))
        assertEquals(MealSlot.LUNCH, AppTab.JOURNAL.addMealSlot(at(13, 0), paris))
        assertEquals(MealSlot.SNACK, AppTab.TODAY.addMealSlot(at(16, 30), paris))
        assertEquals(MealSlot.DINNER, AppTab.JOURNAL.addMealSlot(at(19, 30), paris))
    }

    @Test
    fun `Mes plats and Parametres have no add action`() {
        assertNull(AppTab.DISHES.addMealSlot(at(13, 0), paris))
        assertNull(AppTab.SETTINGS.addMealSlot(at(13, 0), paris))
    }

    @Test
    fun `back from another tab returns to Aujourd'hui, back on Aujourd'hui leaves the app`() {
        assertEquals(AppTab.TODAY, AppTab.JOURNAL.backDestination)
        assertEquals(AppTab.TODAY, AppTab.DISHES.backDestination)
        assertEquals(AppTab.TODAY, AppTab.SETTINGS.backDestination)
        assertNull(AppTab.TODAY.backDestination)
    }
}
