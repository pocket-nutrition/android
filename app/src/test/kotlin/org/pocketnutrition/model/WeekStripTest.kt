// SPDX-License-Identifier: MPL-2.0
package org.pocketnutrition.model

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.temporal.WeekFields
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** The Journal's week strip. iOS's `WeekStripTests` asserts the same cases. */
class WeekStripTest {

    @Test
    fun `the date pickers start the week on Monday in both languages, as the strip`() {
        for (lang in listOf("en", "fr")) {
            assertEquals(lang, DayOfWeek.MONDAY, WeekFields.of(mondayFirstPickerLocale(lang)).firstDayOfWeek)
        }
        assertEquals("en", mondayFirstPickerLocale("en").language)
        assertEquals("fr", mondayFirstPickerLocale("fr").language)
    }

    private val paris = ZoneId.of("Europe/Paris")

    private fun at(y: Int, m: Int, d: Int, hour: Int = 12) = ZonedDateTime.of(y, m, d, hour, 0, 0, 0, paris).toInstant().toEpochMilli()

    @Test
    fun `the mockups' week - Monday 30 November to Sunday 6 December, Wednesday 2 selected and today`() {
        val logged = loggedDays(listOf(at(2026, 11, 30, 8), at(2026, 12, 1, 13), at(2026, 12, 2, 9)), paris)
        val strip = weekStrip(LocalDate.of(2026, 12, 2), LocalDate.of(2026, 12, 2), logged)
        assertEquals(listOf(30, 1, 2, 3, 4, 5, 6), strip.map { it.dayOfMonth })
        assertEquals(LocalDate.of(2026, 11, 30), strip.first().date)
        assertEquals(LocalDate.of(2026, 12, 6), strip.last().date)
        assertEquals(listOf(false, false, true, false, false, false, false), strip.map { it.isSelected })
        assertEquals(listOf(false, false, true, false, false, false, false), strip.map { it.isToday })
        assertEquals(listOf(false, false, false, true, true, true, true), strip.map { it.isFuture })
        assertEquals(listOf(true, true, true, false, false, false, false), strip.map { it.isLogged })
    }

    @Test
    fun `a Sunday belongs to the week that started the Monday before`() {
        val strip = weekStrip(LocalDate.of(2026, 12, 6), LocalDate.of(2026, 12, 9), emptySet())
        assertEquals(LocalDate.of(2026, 11, 30), strip.first().date)
        assertEquals(LocalDate.of(2026, 12, 6), strip.last().date)
        assertTrue(strip.last().isSelected && strip.none { it.isFuture })
    }

    @Test
    fun `a Monday starts its own week`() {
        val strip = weekStrip(LocalDate.of(2026, 12, 7), LocalDate.of(2026, 12, 7), emptySet())
        assertEquals(listOf(7, 8, 9, 10, 11, 12, 13), strip.map { it.dayOfMonth })
        assertTrue(strip.first().isSelected && strip.first().isToday)
    }

    @Test
    fun `the week of a clock change still has seven distinct days`() {
        // Summer time ends on Sunday 25 October 2026 in Paris: that day lasts 25 hours.
        val strip = weekStrip(LocalDate.of(2026, 10, 25), LocalDate.of(2026, 12, 2), emptySet())
        assertEquals(listOf(19, 20, 21, 22, 23, 24, 25), strip.map { it.dayOfMonth })
        assertEquals(7, strip.map { it.date }.toSet().size)
    }

    @Test
    fun `a dot needs a meal that day - one late in the evening still marks its own day, not the next`() {
        val logged = loggedDays(listOf(at(2026, 12, 1, 23)), paris)
        val strip = weekStrip(LocalDate.of(2026, 12, 2), LocalDate.of(2026, 12, 2), logged)
        assertEquals(listOf(false, true, false, false, false, false, false), strip.map { it.isLogged })
    }
}
