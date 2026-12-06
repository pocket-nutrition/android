// SPDX-License-Identifier: MPL-2.0
package org.pocketnutrition.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.TextStyle
import java.util.Locale
import org.pocketnutrition.api.LanguageSettings
import org.pocketnutrition.core.MealSlot
import org.pocketnutrition.core.Sums
import org.pocketnutrition.core.design.PnColor
import org.pocketnutrition.core.formatGroupedNumber
import org.pocketnutrition.core.formatKcal
import org.pocketnutrition.model.JournalStore
import org.pocketnutrition.model.WeekStripDay
import org.pocketnutrition.model.loggedDays
import org.pocketnutrition.model.weekStrip
import org.pocketnutrition.recognition.Entry

/**
 * The Journal tab's content (meal-logging topic 2): one day at a time, picked from a week strip, then the
 * day's figures and its four slots, each with its foods. As iOS `JournalDayView`.
 *
 * The day's meals and sums and the slot itself ([SlotSection]) are in JournalSlots.kt, shared with Aujourd'hui
 * (website#201). The figures follow the `day-slot-totals` rule (each rounded once from its own sum) and print
 * through [formatGroupedNumber]. No time is shown (decision 13): a meal's time stays stored, for order and the
 * vault record, and a food moves to another slot from its sheet.
 */
@Composable
internal fun JournalDayList(
    store: JournalStore,
    captures: List<Entry>,
    selectedDay: LocalDate,
    onSelectDay: (LocalDate) -> Unit,
    onAdd: (MealSlot, LocalDate) -> Unit,
    /** A food's sheet, its delete, the slot menu: the same as on Aujourd'hui. */
    callbacks: SlotCallbacks,
    onOpenCapture: (Entry) -> Unit,
    onSendCapture: (Entry) -> Unit,
    onResendCapture: (Entry) -> Unit,
    onDeleteCapture: (Entry) -> Unit,
    /** Between the day line and the slots: the storage banner and the vault card, when shown. */
    header: (@Composable () -> Unit)?,
    /** The day's watch-list rings when daily targets are on. */
    dayExtras: (@Composable (LocalDate) -> Unit)?,
    modifier: Modifier = Modifier,
) {
    val zone = ZoneId.systemDefault()
    val today = LocalDate.now(zone)
    val lang = LanguageSettings.effective
    val allMeals = store.meals
    val day = DayMeals(selectedDay, allMeals, captures, zone)
    val sums = day.sums
    val captureActions = CaptureActions(onOpenCapture, onSendCapture, onResendCapture, onDeleteCapture)

    LazyColumn(
        modifier = modifier,
        // Room for the extended FAB over the last row.
        contentPadding = PaddingValues(bottom = 88.dp),
    ) {
        item(key = "week") {
            WeekStrip(
                days = weekStrip(selectedDay, today, loggedDays(allMeals.map { it.savedAtEpochMs }, zone)),
                lang = lang,
                onSelect = onSelectDay,
            )
        }
        item(key = "day") { DayLine(selectedDay, sums.day, day.showsDayMacros, lang) }
        if (header != null) item(key = "header") { header() }
        if (dayExtras != null) item(key = "targets-$selectedDay") { dayExtras(selectedDay) }
        sums.slots.forEach { slotSums ->
            val slot = slotSums.slot
            item(key = "slot-${slot.id}") {
                SlotSection(
                    slot = slot,
                    sums = slotSums.sums,
                    meals = day.mealsIn(slot),
                    foods = day.foodsIn(slot),
                    captures = day.capturesIn(slot),
                    lang = lang,
                    onAdd = { onAdd(slot, selectedDay) },
                    callbacks = callbacks,
                    captureActions = captureActions,
                )
            }
        }
    }
}

@Composable
private fun DayLine(day: LocalDate, sums: Sums, showsMacros: Boolean, lang: String) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 12.dp, bottom = 6.dp)
            .semantics(mergeDescendants = true) {},
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                journalLongDate(day, lang),
                color = PnColor.InkDefault,
                fontSize = 15.sp,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.weight(1f),
            )
            if (sums.meals > 0) Text(formatKcal(sums.energyKcal, lang), color = PnColor.InkDefault, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
        }
        if (sums.meals > 0 && showsMacros) MacroLine(sums, lang)
    }
}

/**
 * Seven days, Monday first, each centred in its own column: the letter, the number and the dot of a day with
 * meals. The selected day sits in a filled pill; days after today are dimmed and cannot be picked.
 */
@Composable
private fun WeekStrip(days: List<WeekStripDay>, lang: String, onSelect: (LocalDate) -> Unit) {
    val locale = if (lang == "en") Locale.US else Locale.FRANCE
    Row(modifier = Modifier.fillMaxWidth().padding(top = 4.dp)) {
        days.forEach { day ->
            Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.Center) {
                val label = journalLongDate(day.date, lang).let { if (day.isLogged) Strings.active.journalDayLoggedA11y(it) else it }
                val pill = RoundedCornerShape(50)
                Column(
                    modifier = Modifier
                        .width(40.dp)
                        .clip(pill)
                        .background(if (day.isSelected) PnColor.BrandLeafDeep else PnColor.SurfacePaper, pill)
                        .clickable(enabled = !day.isFuture, role = Role.Tab) { onSelect(day.date) }
                        .padding(vertical = 7.dp)
                        .semantics(mergeDescendants = true) {
                            contentDescription = label
                            selected = day.isSelected
                        },
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(3.dp),
                ) {
                    val ink = when {
                        day.isSelected -> PnColor.InkOnInverse
                        else -> PnColor.InkDefault
                    }
                    Text(
                        day.date.dayOfWeek.getDisplayName(TextStyle.NARROW_STANDALONE, locale).uppercase(locale),
                        color = if (day.isSelected) PnColor.InkOnInverse else PnColor.InkSoft,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.alpha(if (day.isFuture) 0.45f else 1f),
                    )
                    Text(
                        "${day.dayOfMonth}",
                        color = ink,
                        fontSize = 17.sp,
                        fontWeight = if (day.isSelected || day.isToday) FontWeight.Bold else FontWeight.Normal,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.alpha(if (day.isFuture) 0.45f else 1f),
                    )
                    Box(
                        modifier = Modifier
                            .size(5.dp)
                            .alpha(if (day.isLogged) 1f else 0f)
                            .background(if (day.isSelected) PnColor.InkOnInverse else PnColor.BrandLeaf, CircleShape),
                    )
                }
            }
        }
    }
}
