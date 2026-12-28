// SPDX-License-Identifier: MPL-2.0
package org.pocketnutrition.recognition

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeParseException
import org.pocketnutrition.core.MealSlot
import org.pocketnutrition.core.mealSlotAt

// Where a capture belongs in the journal, and which of its foods still wait for the person. As iOS
// `RecognitionFiling.swift`.

/** The meal and the day an add screen is open on, which its captures keep. */
data class CaptureMeal(val slot: MealSlot, val day: LocalDate)

/** The meal it was made for. A capture kept from before that was stored goes by the time it was made. */
fun Entry.filedSlot(zone: ZoneId = ZoneId.systemDefault()): MealSlot =
    slot?.let(MealSlot::fromId) ?: mealSlotAt(createdAtEpochMs, zone)

/** The day it was made for; the day it was made when not stored. */
fun Entry.filedDay(zone: ZoneId = ZoneId.systemDefault()): LocalDate =
    day?.let(::parseDay) ?: dayMade(zone)

fun Entry.filedMeal(zone: ZoneId = ZoneId.systemDefault()): CaptureMeal = CaptureMeal(filedSlot(zone), filedDay(zone))

/**
 * When a food of this capture is dated in its meal: the capture's own time when that falls in the meal it is filed
 * under; null otherwise, for the usual rule of logging into another meal (`slotTime`).
 */
fun Entry.mealTime(zone: ZoneId = ZoneId.systemDefault()): Long? =
    createdAtEpochMs.takeIf { dayMade(zone) == filedDay(zone) && mealSlotAt(it, zone) == filedSlot(zone) }

/** The foods neither added nor ignored yet, by their position in the result. */
val Entry.openItems: List<Int> get() = result?.items.orEmpty().indices.filter { it !in handledItems }

/** The entry once the food at [index] was added or ignored. The capture is deleted when none is left. */
fun Entry.handlingItem(index: Int): Entry = if (index in openItems) copy(handledItems = handledItems + index) else this

private fun Entry.dayMade(zone: ZoneId): LocalDate = Instant.ofEpochMilli(createdAtEpochMs).atZone(zone).toLocalDate()

private fun parseDay(text: String): LocalDate? = try {
    LocalDate.parse(text)
} catch (e: DateTimeParseException) {
    null
}
