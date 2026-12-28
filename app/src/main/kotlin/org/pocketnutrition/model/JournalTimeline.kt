// SPDX-License-Identifier: MPL-2.0
package org.pocketnutrition.model

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import org.pocketnutrition.core.MealSlot
import org.pocketnutrition.recognition.Entry
import org.pocketnutrition.recognition.filedDay
import org.pocketnutrition.recognition.filedSlot

// The journal shows saved meals and the captures (dictations, meal photos) that are not meals yet, side
// by side in the day they belong to. A capture is removed once its meal is saved, so every stored entry
// is a meal in progress. Pure and generic over the meal type so the ordering is unit-tested.

sealed interface TimelineItem<out M> {
    data class Meal<M>(val meal: M) : TimelineItem<M>
    data class Capture(val entry: Entry) : TimelineItem<Nothing>
}

data class TimelineDay<M>(val day: LocalDate, val items: List<TimelineItem<M>>)

/**
 * Days newest first; within a day, meals and captures by time, newest first. A capture sits in the day it was
 * made for ([filedDay]), at the time it was recorded or photographed.
 */
fun <M> journalTimeline(
    meals: List<M>,
    timeOf: (M) -> Long,
    captures: List<Entry>,
    zone: ZoneId = ZoneId.systemDefault(),
): List<TimelineDay<M>> {
    val dated: List<Triple<LocalDate, Long, TimelineItem<M>>> =
        meals.map { Triple(Instant.ofEpochMilli(timeOf(it)).atZone(zone).toLocalDate(), timeOf(it), TimelineItem.Meal(it)) } +
            captures.map { Triple(it.filedDay(zone), it.createdAtEpochMs, TimelineItem.Capture(it)) }
    return dated
        .groupBy { it.first }
        .map { (day, items) -> TimelineDay(day, items.sortedByDescending { it.second }.map { it.third }) }
        .sortedByDescending { it.day }
}

/** One part of a day in the journal: its slot and what was eaten then, oldest first. */
data class SlotGroup<M>(val slot: MealSlot, val items: List<TimelineItem<M>>)

/**
 * A day's entries grouped by slot, in day order (breakfast, lunch, snack, dinner), each oldest first.
 * A capture's slot is the one it was made for ([filedSlot]). With [includeEmptyMainSlots] (today), a main
 * meal with nothing logged yet still gets its group, empty, so the journal can offer to fill it; snacks
 * never do, since a day without one is not missing anything.
 */
fun <M> groupBySlot(
    day: TimelineDay<M>,
    slotOf: (M) -> MealSlot,
    timeOf: (M) -> Long,
    includeEmptyMainSlots: Boolean,
    zone: ZoneId = ZoneId.systemDefault(),
): List<SlotGroup<M>> {
    fun slot(item: TimelineItem<M>): MealSlot = when (item) {
        is TimelineItem.Meal -> slotOf(item.meal)
        is TimelineItem.Capture -> item.entry.filedSlot(zone)
    }
    fun time(item: TimelineItem<M>): Long = when (item) {
        is TimelineItem.Meal -> timeOf(item.meal)
        is TimelineItem.Capture -> item.entry.createdAtEpochMs
    }
    val bySlot = day.items.groupBy(::slot)
    return MealSlot.inDayOrder.mapNotNull { candidate ->
        val items = bySlot[candidate].orEmpty().sortedBy(::time)
        if (items.isEmpty() && !(includeEmptyMainSlots && candidate.isMain)) null else SlotGroup(candidate, items)
    }
}

/** The timeline with today always present, empty if nothing is logged yet, so its meals can be offered. */
fun <M> withToday(days: List<TimelineDay<M>>, today: LocalDate): List<TimelineDay<M>> =
    if (days.firstOrNull()?.day == today) days else listOf(TimelineDay<M>(today, emptyList())) + days
