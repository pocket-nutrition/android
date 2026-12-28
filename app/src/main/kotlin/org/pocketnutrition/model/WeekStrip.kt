// SPDX-License-Identifier: MPL-2.0
package org.pocketnutrition.model

import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.WeekFields
import java.util.Locale
import org.pocketnutrition.core.appLocale

// The Journal's week strip (meal-logging topic 2): seven days, Monday first, on a strict seven-column grid.
// Pure so the unit tests cover which days it shows, which one is selected, which ones are dimmed and which
// ones carry a dot. iOS implements the same rules (`WeekStrip.swift`) and asserts the same cases.

data class WeekStripDay(
    val date: LocalDate,
    val isSelected: Boolean,
    val isToday: Boolean,
    /** After today: dimmed and not selectable. */
    val isFuture: Boolean,
    /** At least one meal saved that day: a dot under the number. */
    val isLogged: Boolean,
) {
    val dayOfMonth: Int get() = date.dayOfMonth
}

/** The Monday-to-Sunday week holding [selected], in both languages (one grid for both apps). */
fun weekStrip(selected: LocalDate, today: LocalDate, loggedDays: Set<LocalDate>): List<WeekStripDay> {
    val monday = selected.minusDays((selected.dayOfWeek.value - DayOfWeek.MONDAY.value).toLong())
    return (0L until 7L).map { offset ->
        val date = monday.plusDays(offset)
        WeekStripDay(
            date = date,
            isSelected = date == selected,
            isToday = date == today,
            isFuture = date.isAfter(today),
            isLogged = date in loggedDays,
        )
    }
}

/**
 * The date pickers' locale for the app language [lang]: its usual one (en-US, fr-FR), with weeks starting on
 * Monday as in the week strip. en-US alone starts them on Sunday. The `fw` extension keeps US formats; a
 * system that ignores it gets en-GB, whose weeks start on Monday. Another language gets the same extension.
 */
fun mondayFirstPickerLocale(lang: String): Locale {
    if (lang == "fr") return Locale.FRANCE
    val mondayFirst = Locale.Builder().setLocale(appLocale(lang)).setUnicodeLocaleKeyword("fw", "mon").build()
    if (lang != "en") return mondayFirst
    return if (WeekFields.of(mondayFirst).firstDayOfWeek == DayOfWeek.MONDAY) mondayFirst else Locale.UK
}

/** The local day of each saved meal time. */
fun loggedDays(epochMs: List<Long>, zone: ZoneId = ZoneId.systemDefault()): Set<LocalDate> =
    epochMs.mapTo(HashSet()) { Instant.ofEpochMilli(it).atZone(zone).toLocalDate() }
