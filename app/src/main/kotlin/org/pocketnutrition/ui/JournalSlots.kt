// SPDX-License-Identifier: MPL-2.0
package org.pocketnutrition.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.IconButton
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.layout
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlinx.coroutines.launch
import org.pocketnutrition.R
import org.pocketnutrition.core.DaySums
import org.pocketnutrition.core.MealSlot
import org.pocketnutrition.core.SlotMeal
import org.pocketnutrition.core.Sums
import org.pocketnutrition.core.daySums
import org.pocketnutrition.core.design.PnColor
import org.pocketnutrition.core.design.PnRadius
import org.pocketnutrition.core.formatGroupedNumber
import org.pocketnutrition.core.formatKcal
import org.pocketnutrition.core.mealSlotAt
import org.pocketnutrition.core.roundHalfUp
import org.pocketnutrition.model.MealItem
import org.pocketnutrition.model.SavedMeal
import org.pocketnutrition.model.SlotFood
import org.pocketnutrition.model.isAwaitingFigures
import org.pocketnutrition.model.showsMacros
import org.pocketnutrition.model.slotFoods
import org.pocketnutrition.recognition.Entry

// The pieces Aujourd'hui ([TodayScreen]) and the Journal ([JournalDayList]) share: one day's meals and
// captures, their slot and day sums, and the slot itself ([SlotSection]: header, P/G/L, one row per food).
// Both screens show a slot the same way, so it is built here once. As iOS `DaySlots.swift`.

/** One calendar day of the journal: its meals (oldest first), its captures still being analysed, and the sums. */
internal class DayMeals(day: LocalDate, allMeals: List<SavedMeal>, allCaptures: List<Entry>, private val zone: ZoneId) {
    val meals: List<SavedMeal> = allMeals
        .filter { Instant.ofEpochMilli(it.savedAtEpochMs).atZone(zone).toLocalDate() == day }
        .sortedBy { it.savedAtEpochMs }
    val captures: List<Entry> = allCaptures
        .filter { Instant.ofEpochMilli(it.createdAtEpochMs).atZone(zone).toLocalDate() == day }
        .sortedBy { it.createdAtEpochMs }
    /** A record still waiting for its figures counts nothing yet, not even as a meal ("0 kcal"). */
    val sums: DaySums = daySums(meals.filterNot { it.isAwaitingFigures }.map { it.slotMeal(zone) })

    fun mealsIn(slot: MealSlot): List<SavedMeal> = meals.filter { it.effectiveSlot(zone) == slot }

    /** The slot's foods as one list, whatever meal each came from (`slotFoods`). */
    fun foodsIn(slot: MealSlot): List<SlotFood> = slotFoods(meals, slot, zone)

    /** A capture sits under the slot of the time it was made. */
    fun capturesIn(slot: MealSlot): List<Entry> = captures.filter { mealSlotAt(it.createdAtEpochMs, zone) == slot }

    /** The day's unrounded kcal, for `kcalFigure` (which rounds it once, like [sums]'s day). */
    val energyKcal: Double get() = meals.sumOf { it.totals.energyKcal }

    /**
     * Whether the day line prints P/G/L ([showsMacros] over every slot): typed calorie figures and foods still
     * awaiting theirs have no macros to show, never "P 0 g" (website#207).
     */
    val showsDayMacros: Boolean get() = showsMacros(MealSlot.inDayOrder.flatMap(::foodsIn))
}

internal fun SavedMeal.slotMeal(zone: ZoneId) =
    SlotMeal(effectiveSlot(zone), totals.energyKcal, totals.proteinG, totals.carbohydratesG, totals.fatG)

/** "Mercredi 2 décembre": the long date in the active language, capitalised as a line start. */
internal fun journalLongDate(day: LocalDate, lang: String): String {
    val locale = if (lang == "en") Locale.US else Locale.FRANCE
    val text = DateTimeFormatter.ofPattern(if (lang == "en") "EEEE, MMMM d" else "EEEE d MMMM", locale).format(day)
    return text.replaceFirstChar { it.titlecase(locale) }
}

/** A slot's name and, once something is logged, its kcal: the first line of a slot on both screens. */
@Composable
internal fun SlotTitleLine(slot: MealSlot, sums: Sums, lang: String, modifier: Modifier = Modifier) {
    Row(modifier = modifier, verticalAlignment = Alignment.CenterVertically) {
        Text(
            Strings.active.mealSlotName(slot),
            color = PnColor.InkDefault,
            fontSize = 17.sp,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.weight(1f).semantics { heading() },
        )
        if (sums.meals > 0) {
            Text(formatKcal(sums.energyKcal, lang), color = PnColor.InkDefault, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
        }
    }
}

/** A slot's "+" (`mealSlots.addTo`): a filled circle in a 48 dp target. */
@Composable
internal fun SlotAddButton(slot: MealSlot, onClick: () -> Unit) {
    IconButton(onClick = onClick, modifier = Modifier.semantics { contentDescription = Strings.active.mealSlotAddTo(slot) }) {
        Box(
            modifier = Modifier.size(30.dp).background(PnColor.BrandLeafDeep, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            PnIcon(R.drawable.ic_add, tint = PnColor.InkOnInverse, size = 20.dp)
        }
    }
}

/** What a capture row under a slot can do: the actions of [JournalCaptureRow]. */
internal class CaptureActions(
    val open: (Entry) -> Unit,
    val sendNow: (Entry) -> Unit,
    val resend: (Entry) -> Unit,
    val delete: (Entry) -> Unit,
)

/** A dictation or photo still being analysed, under its slot: the outlined "meal in progress" row. */
@Composable
internal fun SlotCaptureRow(entry: Entry, actions: CaptureActions) {
    JournalCaptureRow(
        entry = entry,
        onOpen = { actions.open(entry) },
        onSendNow = { actions.sendNow(entry) },
        onResend = { actions.resend(entry) },
        onDelete = { actions.delete(entry) },
    )
}

/** An item's label in the journal, flagged when the server could not compute it (not in the totals). */
internal fun MealItem.journalLabel(): String =
    if (available) label else Strings.active.unrecognisedLabel(label)

// ── One slot, the same on Aujourd'hui and in the Journal (website#201) ─────────────────────────────────────

/** What a slot's header, menu and food rows do; both screens hand in the same. */
internal class SlotCallbacks(
    /** A tap on a food, or TalkBack's "Modifier": its sheet. */
    val openFood: (itemId: String) -> Unit,
    /** A swipe on a food, or TalkBack's "Supprimer": deleted at once, with "Annuler". */
    val deleteFood: (itemId: String) -> Unit,
    /** The slot menu's "Enregistrer comme plat", with every food of the slot. */
    val saveDish: (List<MealItem>) -> Unit,
    /** The slot menu's "Supprimer le déjeuner", once confirmed: every meal of the slot. */
    val deleteMeals: (List<SavedMeal>) -> Unit,
    /** Where a food's figures stand: its kcal, "calcul…" or "à calculer". */
    val figuresOf: (SlotFood) -> FoodFigures,
    /** The retries of foods saved without their figures, for the line under the card (website#212). */
    val pending: PendingFigures,
)

/**
 * One slot (website#201, topic 1): the header (name, kcal, "+", and "⋮" once something is logged), the P/G/L
 * line, then one card with one row per food, whatever saved meal each came from (no meal level on screen), or
 * "Pas encore noté". Captures still being analysed follow the card. The header is a heading, not a button.
 *
 * [emptyExtra] goes inside the empty card, under "Pas encore noté": Aujourd'hui's offer of yesterday's foods
 * (website#222). As iOS `SlotSection`.
 */
@Composable
internal fun SlotSection(
    slot: MealSlot,
    sums: Sums,
    meals: List<SavedMeal>,
    foods: List<SlotFood>,
    captures: List<Entry>,
    lang: String,
    onAdd: () -> Unit,
    callbacks: SlotCallbacks,
    captureActions: CaptureActions,
    emptyExtra: (@Composable () -> Unit)? = null,
    /** The room above the header: less under a section label. */
    topPadding: Dp = 14.dp,
) {
    var confirmingDelete by remember { mutableStateOf(false) }
    Column(modifier = Modifier.fillMaxWidth().padding(top = topPadding), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(modifier = Modifier.heightIn(min = 48.dp), verticalAlignment = Alignment.CenterVertically) {
            SlotTitleLine(slot, sums, lang, modifier = Modifier.weight(1f))
            SlotAddButton(slot, onAdd)
            if (foods.isNotEmpty()) {
                SlotMenu(
                    slot = slot,
                    canSaveDish = foods.any { !it.item.isQuickAdd },
                    onSaveDish = { callbacks.saveDish(foods.map { it.item }) },
                    onDelete = { confirmingDelete = true },
                )
            } else {
                // The menu's room, kept empty so every slot's "+" sits in one column.
                Spacer(Modifier.width(48.dp))
            }
        }
        // No P/G/L for typed calorie figures or foods still "en calcul…": never "P 0 g" (website#207).
        if (sums.meals > 0 && showsMacros(foods)) {
            // Tucked under the header, as on iOS: the header row's touch height is not a visual gap.
            Box(Modifier.pullUp(8.dp)) { MacroLine(sums, lang) }
        }
        if (foods.isEmpty()) {
            Column(
                modifier = Modifier.slotCard().padding(horizontal = 14.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text(Strings.active.TODAY_NOT_LOGGED_YET, color = PnColor.InkSoft, fontSize = 15.sp)
                emptyExtra?.invoke()
            }
        } else {
            SlotFoodCard(foods, lang, callbacks)
        }
        captures.forEach { SlotCaptureRow(it, captureActions) }
    }

    if (confirmingDelete) {
        val strings = Strings.active
        AlertDialog(
            onDismissRequest = { confirmingDelete = false },
            title = { Text(strings.mealSlotDeleteConfirm(slot), color = PnColor.InkDefault) },
            text = { Text(strings.SLOT_MENU_DELETE_BODY, color = PnColor.InkSoft) },
            confirmButton = {
                TextButton(onClick = {
                    confirmingDelete = false
                    callbacks.deleteMeals(meals)
                }) { Text(strings.SLOT_MENU_DELETE_ACTION, color = PnColor.StatusBad) }
            },
            dismissButton = {
                TextButton(onClick = { confirmingDelete = false }) { Text(strings.SLOT_MENU_CANCEL, color = PnColor.InkSoft) }
            },
            containerColor = PnColor.SurfaceCard,
        )
    }
}

/** The white card a slot's foods sit on. */
private fun Modifier.slotCard(): Modifier {
    val shape = RoundedCornerShape(PnRadius.Default)
    return fillMaxWidth().clip(shape).background(PnColor.SurfaceCard, shape).border(1.dp, PnColor.InkLine, shape)
}

/**
 * A slot's foods on one card, one row each: the same rows on Aujourd'hui, in the Journal and in the add screen's
 * tray (website#201). A food saved without its figures adds the retry line under the card: why it waits, the
 * countdown to the next attempt and "Réessayer" (website#212).
 */
@Composable
internal fun SlotFoodCard(foods: List<SlotFood>, lang: String, callbacks: SlotCallbacks) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Column(modifier = Modifier.slotCard()) {
            foods.forEachIndexed { index, food ->
                key(food.item.id) {
                    if (index > 0) HorizontalDivider(color = PnColor.InkLine, modifier = Modifier.padding(start = 14.dp))
                    SwipeToDeleteFood(food, lang, callbacks)
                }
            }
        }
        PendingRetryLine(foods, callbacks.pending, modifier = Modifier.padding(start = 4.dp))
    }
}

/** "P 37 g · G 78 g · L 14 g": a day's or a slot's macros, in whole grams. */
@Composable
internal fun MacroLine(sums: Sums, lang: String) {
    Text(
        Strings.active.journalDayMacroSummary(
            protein = formatGroupedNumber(sums.proteinG.toDouble(), lang),
            carbs = formatGroupedNumber(sums.carbohydratesG.toDouble(), lang),
            fat = formatGroupedNumber(sums.fatG.toDouble(), lang),
        ),
        color = PnColor.InkSoft,
        fontSize = 12.sp,
    )
}

/** Drawn [by] higher and taking that much less height, so the content below follows it up. */
private fun Modifier.pullUp(by: Dp) = layout { measurable, constraints ->
    val placeable = measurable.measure(constraints)
    val shift = by.roundToPx()
    layout(placeable.width, (placeable.height - shift).coerceAtLeast(0)) { placeable.place(0, -shift) }
}

/** The slot menu (DropdownMenu): Enregistrer comme plat, Supprimer (asks first). */
@Composable
private fun SlotMenu(slot: MealSlot, canSaveDish: Boolean, onSaveDish: () -> Unit, onDelete: () -> Unit) {
    val strings = Strings.active
    var expanded by remember { mutableStateOf(false) }
    Box {
        IconButton(onClick = { expanded = true }, modifier = Modifier.semantics { contentDescription = strings.mealSlotOptions(slot) }) {
            PnIcon(R.drawable.ic_more_vert, tint = PnColor.InkDefault)
        }
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }, containerColor = PnColor.SurfaceCard) {
            DropdownMenuItem(
                text = { Text(strings.SAVE_AS_DISH, color = if (canSaveDish) PnColor.InkDefault else PnColor.InkSoft) },
                leadingIcon = { PnIcon(R.drawable.ic_restaurant, tint = PnColor.InkSoft) },
                enabled = canSaveDish,
                onClick = {
                    expanded = false
                    onSaveDish()
                },
            )
            DropdownMenuItem(
                text = { Text(strings.mealSlotDelete(slot), color = PnColor.StatusBad) },
                leadingIcon = { PnIcon(R.drawable.ic_delete, tint = PnColor.StatusBad) },
                onClick = {
                    expanded = false
                    onDelete()
                },
            )
        }
    }
}

/**
 * A food row that a swipe towards the start deletes (Material 3 [SwipeToDismissBox], as in Gmail), over a red
 * "Supprimer". A delete that must wait for the server (a meal saved before per-food figures) snaps the row back
 * until it is done. No long press: nothing on screen would say it exists.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SwipeToDeleteFood(food: SlotFood, lang: String, callbacks: SlotCallbacks) {
    val item = food.item
    val state = rememberSwipeToDismissBoxState()
    val scope = rememberCoroutineScope()
    SwipeToDismissBox(
        state = state,
        enableDismissFromStartToEnd = false,
        backgroundContent = {
            Row(
                modifier = Modifier.fillMaxSize().background(PnColor.StatusBad).padding(horizontal = 20.dp),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    PnIcon(R.drawable.ic_delete, tint = PnColor.InkOnInverse, size = 18.dp)
                    Text(Strings.active.JOURNAL_DELETE, color = PnColor.InkOnInverse, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                }
            }
        },
        onDismiss = {
            callbacks.deleteFood(item.id)
            scope.launch { state.reset() }
        },
    ) {
        FoodRow(food, lang, callbacks)
    }
}

/**
 * One food of a slot: name, portion and cooking, then its own kcal when known (per-food `macros` in the record),
 * "calcul…" while the server computes it, or a cloud and "à calculer" when it was saved offline. Older meals show
 * no kcal rather than a recomputed one; an unavailable food says so. A tap opens its sheet; TalkBack offers
 * "Modifier" and "Supprimer".
 */
@Composable
private fun FoodRow(food: SlotFood, lang: String, callbacks: SlotCallbacks) {
    val strings = Strings.active
    val item = food.item
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(PnColor.SurfaceCard)
            .clickable(role = Role.Button, onClickLabel = strings.SLOT_FOOD_EDIT_A11Y) { callbacks.openFood(item.id) }
            .padding(horizontal = 14.dp, vertical = 10.dp)
            .semantics(mergeDescendants = true) {
                customActions = listOf(
                    CustomAccessibilityAction(strings.SLOT_FOOD_EDIT_A11Y) {
                        callbacks.openFood(item.id)
                        true
                    },
                    CustomAccessibilityAction(strings.JOURNAL_DELETE) {
                        callbacks.deleteFood(item.id)
                        true
                    },
                )
            },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(item.label, color = PnColor.InkDefault, fontSize = 15.sp, maxLines = 2)
            if (!item.available) {
                IconLabel(R.drawable.ic_warning, strings.UNRECOGNISED_NOTE, color = PnColor.OnSoftBad, fontSize = 12.sp)
            } else {
                Text(
                    if (item.isQuickAdd) strings.QUICK_ADD_NOTE
                    else strings.journalFoodDetail(roundHalfUp(item.quantityG), item.portion?.unit ?: "g", item.cookingMethod),
                    color = PnColor.InkSoft,
                    fontSize = 12.sp,
                )
            }
        }
        FoodFigure(food, callbacks.figuresOf(food), lang)
    }
}

/** A food row's trailing figure: its kcal, "calcul…", or a cloud and "à calculer". */
@Composable
private fun FoodFigure(food: SlotFood, figures: FoodFigures, lang: String) {
    val strings = Strings.active
    val modifier = Modifier.padding(start = 8.dp)
    when (figures) {
        FoodFigures.COMPUTING -> Text(strings.SLOT_FOOD_COMPUTING, color = PnColor.InkSoft, fontSize = 13.sp, modifier = modifier)
        FoodFigures.TO_COMPUTE -> Row(modifier = modifier, verticalAlignment = Alignment.CenterVertically) {
            PnIcon(R.drawable.ic_cloud, tint = PnColor.InkSoft, size = 16.dp, modifier = Modifier.padding(end = 4.dp))
            Text(strings.SLOT_FOOD_TO_COMPUTE, color = PnColor.InkSoft, fontSize = 13.sp)
        }
        FoodFigures.COMPUTED -> {
            val item = food.item
            val energy = if (item.isQuickAdd) item.energyKcal else item.macros?.energyKcal
            if (energy != null && item.available) {
                Text(formatKcal(roundHalfUp(energy), lang), color = PnColor.InkDefault, fontSize = 15.sp, modifier = modifier)
            }
        }
    }
}
