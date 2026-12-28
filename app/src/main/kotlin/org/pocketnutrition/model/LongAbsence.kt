// SPDX-License-Identifier: MPL-2.0
package org.pocketnutrition.model

/** How long the app must have stayed in the background before it comes back on Aujourd'hui. */
const val LONG_ABSENCE_MS: Long = 5 * 60 * 60 * 1000L

/**
 * Whether the app, back in front, leaves the screen it was left on for Aujourd'hui's top. Left mid-meal on
 * Aujourd'hui or the Journal (a meal's page, the add screen, a day's detail) and reopened hours later, often the
 * next day, the person landed on yesterday's dinner with no clue where they were. After [LONG_ABSENCE_MS] in the
 * background, those two tabs give way to Aujourd'hui. Mes plats and Paramètres stay as they were left: a dish
 * being composed there is not thrown away. iOS applies the same rule (`LongAbsence.swift`).
 *
 * [leftAtEpochMs] is null (or 0) when the app has not been in the background.
 */
fun returnsToToday(leftAtEpochMs: Long?, nowEpochMs: Long, tab: AppTab): Boolean {
    if (leftAtEpochMs == null || leftAtEpochMs <= 0L) return false
    if (tab != AppTab.TODAY && tab != AppTab.JOURNAL) return false
    return nowEpochMs - leftAtEpochMs >= LONG_ABSENCE_MS
}
