// SPDX-License-Identifier: MPL-2.0
package org.pocketnutrition.model

import java.time.ZoneId
import org.pocketnutrition.core.MealSlot
import org.pocketnutrition.core.mealSlotAt

/**
 * The four tabs of the app, in the order the navigation bar shows them (design: meal-logging topic 5).
 *
 * iOS's `AppTab` is the same four tabs with the same rules, tested with the same cases; its last tab reads
 * "Réglages" where this one reads "Paramètres" (contract `tabs.settings`, `platforms.android`). System back
 * is Android's alone: see [backDestination].
 */
enum class AppTab {
    TODAY,
    JOURNAL,
    DISHES,
    SETTINGS,
    ;

    /**
     * Aujourd'hui and Journal carry the add action (the extended FAB here, "+" in the navigation bar on
     * iOS). Mes plats has its own, "Nouveau plat" (see `AppTabs`); Paramètres has none.
     */
    val hasAddMealAction: Boolean get() = this == TODAY || this == JOURNAL

    /**
     * The slot the add action opens today's meal builder on: the one of the current time, changeable in
     * the builder. Null on a tab without the action.
     */
    fun addMealSlot(atEpochMs: Long, zone: ZoneId = ZoneId.systemDefault()): MealSlot? =
        if (hasAddMealAction) mealSlotAt(atEpochMs, zone) else null

    /** System back on the tab bar: any other tab returns to Aujourd'hui; on Aujourd'hui, back leaves the app (null). */
    val backDestination: AppTab? get() = if (this == HOME) null else HOME

    companion object {
        /** The tab the app opens on. */
        val HOME = TODAY
    }
}
