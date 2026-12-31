// SPDX-License-Identifier: MPL-2.0
package org.pocketnutrition.ui

import android.text.format.DateFormat
import androidx.compose.foundation.background
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.semantics.selected
import kotlinx.coroutines.delay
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
import kotlinx.coroutines.launch
import org.pocketnutrition.core.NutrientSum
import org.pocketnutrition.core.UNKNOWN_FIGURE
import org.pocketnutrition.core.appLocale
import org.pocketnutrition.core.design.PnTheme
import org.pocketnutrition.core.formatWhole
import org.pocketnutrition.model.hasIncompleteFigures
import org.pocketnutrition.model.isEnergyUnknown
import org.pocketnutrition.model.recordTotals
import org.pocketnutrition.R
import org.pocketnutrition.core.DaySums
import org.pocketnutrition.core.MealSlot
import org.pocketnutrition.core.SlotMeal
import org.pocketnutrition.core.Sums
import org.pocketnutrition.core.daySums
import org.pocketnutrition.core.design.PnColor
import org.pocketnutrition.core.design.PnRadius
import org.pocketnutrition.core.formatKcal
import org.pocketnutrition.core.roundHalfUp
import org.pocketnutrition.model.MealItem
import org.pocketnutrition.model.SavedMeal
import org.pocketnutrition.model.SlotFood
import org.pocketnutrition.model.isAwaitingFigures
import org.pocketnutrition.model.showsMacros
import org.pocketnutrition.model.slotFoods
import org.pocketnutrition.recognition.Entry
import org.pocketnutrition.recognition.filedDay
import org.pocketnutrition.recognition.filedSlot

// The pieces Aujourd'hui ([TodayScreen]) and the Journal ([JournalDayList]) share: one day's meals and
// captures, their slot and day sums, and the slot itself ([SlotSection]: header, P/G/L, one row per food).
// Both screens show a slot the same way, so it is built here once. As iOS `DaySlots.swift`.

/** One calendar day of the journal: its meals (oldest first), its captures still being analysed, and the sums. */
internal class DayMeals(day: LocalDate, allMeals: List<SavedMeal>, allCaptures: List<Entry>, private val zone: ZoneId) {
    val meals: List<SavedMeal> = allMeals
        .filter { Instant.ofEpochMilli(it.savedAtEpochMs).atZone(zone).toLocalDate() == day }
        .sortedBy { it.savedAtEpochMs }
    val captures: List<Entry> = allCaptures
        .filter { it.filedDay(zone) == day }
        .sortedBy { it.createdAtEpochMs }
    /** A record still waiting for its figures counts nothing yet, not even as a meal ("0 kcal"). */
    val sums: DaySums = daySums(meals.filterNot { it.isAwaitingFigures }.map { it.slotMeal(zone) })

    fun mealsIn(slot: MealSlot): List<SavedMeal> = meals.filter { it.effectiveSlot(zone) == slot }

    /** The slot's foods as one list, whatever meal each came from (`slotFoods`). */
    fun foodsIn(slot: MealSlot): List<SlotFood> = slotFoods(meals, slot, zone)

    /** A capture sits under the meal it was made for. */
    fun capturesIn(slot: MealSlot): List<Entry> = captures.filter { it.filedSlot(zone) == slot }

    /**
     * Whether the day line prints P/G/L ([showsMacros] over every slot): typed calorie figures and foods still
     * awaiting theirs have no macros to show, never "P 0 g".
     */
    val showsDayMacros: Boolean get() = showsMacros(MealSlot.inDayOrder.flatMap(::foodsIn))
}

internal fun SavedMeal.slotMeal(zone: ZoneId): SlotMeal {
    val totals = recordTotals(this)
    return SlotMeal(effectiveSlot(zone), totals.energyKcal, totals.proteinG, totals.carbohydratesG, totals.fatG)
}

/** "583 kcal", "≥ 583 kcal" when a food does not know its energy, "—" when none does. */
internal fun Sums.kcalText(lang: String): String = formatKcal(energyKcal, lang, "energyKcal" in minimum)

/** "P 37 g · G ≥ 78 g · L —": whole grams, as every total prints its macros. */
internal fun macroSummaryText(protein: NutrientSum, carbs: NutrientSum, fat: NutrientSum, lang: String): String {
    fun whole(sum: NutrientSum) = formatWhole(sum.rounded, lang, sum.minimum)
    return Strings.active.journalDayMacroSummary(protein = whole(protein), carbs = whole(carbs), fat = whole(fat))
        // The template puts the unit after every figure: an unknown one has none.
        .replace("$UNKNOWN_FIGURE\u00A0g", UNKNOWN_FIGURE)
}

/** A slot's or a day's P/G/L from its rounded sums. */
internal fun Sums.macroText(lang: String): String {
    fun sum(grams: Int?, key: String) = NutrientSum(grams?.toDouble(), key in minimum)
    return macroSummaryText(sum(proteinG, "proteinG"), sum(carbohydratesG, "carbohydratesG"), sum(fatG, "fatG"), lang)
}

/** "Mercredi 2 décembre": the long date in the active language, capitalised as a line start. */
internal fun journalLongDate(day: LocalDate, lang: String): String {
    val locale = appLocale(lang)
    val pattern = when (lang) {
        "en" -> "EEEE, MMMM d"
        "fr" -> "EEEE d MMMM"
        else -> DateFormat.getBestDateTimePattern(locale, "EEEEdMMMM")
    }
    val text = DateTimeFormatter.ofPattern(pattern, locale).format(day)
    return text.replaceFirstChar { it.titlecase(locale) }
}

/** A slot's name and, once something is logged, its kcal: the first line of a slot on both screens. */
@Composable
internal fun SlotTitleLine(slot: MealSlot, sums: Sums, lang: String, modifier: Modifier = Modifier) {
    Row(modifier = modifier, verticalAlignment = Alignment.CenterVertically) {
        Text(
            Strings.active.mealSlotName(slot),
            color = pnTheme.foreground,
            fontSize = 17.sp,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.weight(1f).semantics { heading() },
        )
        if (sums.meals > 0) {
            Text(sums.kcalText(lang), color = pnTheme.foreground, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
        }
    }
}

/** A slot's "+" (`mealSlots.addTo`): a filled circle in a 48 dp target. */
@Composable
internal fun SlotAddButton(slot: MealSlot, onClick: () -> Unit) {
    val theme = LocalPnTheme.current
    IconButton(onClick = onClick, modifier = Modifier.semantics { contentDescription = Strings.active.mealSlotAddTo(slot) }) {
        Box(
            modifier = Modifier.size(30.dp).background(theme.actionBackground, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            PnIcon(R.drawable.ic_add, tint = theme.actionForeground, size = 20.dp)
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
    if (available) label else Strings.active.resultsUnavailableLabel(label)

// ── One slot, the same on Aujourd'hui and in the Journal ───────────────────────────────────────────────────

/** What a slot's header, menu and food rows do; both screens hand in the same, and so does the meal's page. */
internal class SlotCallbacks(
    /**
     * The meal's page (proposal E): a tap on the slot's header ([itemId] null), or on a food, or TalkBack's
     * "Modifier" (that food selected).
     */
    val openMeal: (slot: MealSlot, itemId: String?) -> Unit,
    /** A swipe on a food, or TalkBack's "Supprimer": deleted at once, with "Annuler". */
    val deleteFood: (itemId: String) -> Unit,
    /** The slot menu's "Enregistrer comme plat", with every food of the slot. */
    val saveDish: (List<MealItem>) -> Unit,
    /** The slot menu's "Supprimer le déjeuner", once confirmed: every meal of the slot. */
    val deleteMeals: (List<SavedMeal>) -> Unit,
    /** Where a food's figures stand: its kcal, "calcul…" or "à calculer". */
    val figuresOf: (SlotFood) -> FoodFigures,
    /** The retries of foods saved without their figures, for the line under the card. */
    val pending: PendingFigures,
)

/**
 * One slot (topic 1): the header (name, kcal, "+", and "⋮" once something is logged), the P/G/L
 * line, then one card with one row per food, whatever saved meal each came from (no meal level on screen), or
 * "Pas encore noté". Captures still being analysed follow the card. A tap on the header opens the meal's page, a
 * tap on a food opens it with that food selected (proposal E); the header stays a heading for TalkBack.
 *
 * [emptyExtra] goes inside the empty card, under "Pas encore noté": Aujourd'hui's offer of yesterday's foods.
 * As iOS `SlotSection`.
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
    val theme = LocalPnTheme.current
    var confirmingDelete by remember { mutableStateOf(false) }
    Column(modifier = Modifier.fillMaxWidth().padding(top = topPadding), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(modifier = Modifier.heightIn(min = 48.dp), verticalAlignment = Alignment.CenterVertically) {
            SlotTitleLine(
                slot,
                sums,
                lang,
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 48.dp)
                    .clip(RoundedCornerShape(PnRadius.Small))
                    .clickable(role = Role.Button, onClickLabel = Strings.active.mealPageOpenA11y(slot)) { callbacks.openMeal(slot, null) },
            )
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
        // No P/G/L for typed calorie figures or foods still "en calcul…": never "P 0 g".
        if (sums.meals > 0 && showsMacros(foods)) {
            // Tucked under the header, as on iOS: the header row's touch height is not a visual gap.
            Box(Modifier.pullUp(8.dp)) { MacroLine(sums, lang) }
        }
        if (foods.isEmpty()) {
            Column(
                modifier = Modifier.slotCard(theme).padding(horizontal = 14.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text(Strings.active.todayNotLoggedYet, color = theme.foregroundSoft, fontSize = 15.sp)
                emptyExtra?.invoke()
            }
        } else {
            SlotFoodCard(foods, lang, callbacks, onTapFood = { callbacks.openMeal(slot, it) })
        }
        captures.forEach { SlotCaptureRow(it, captureActions) }
    }

    if (confirmingDelete) {
        SlotDeleteConfirmation(
            slot = slot,
            onConfirm = {
                confirmingDelete = false
                callbacks.deleteMeals(meals)
            },
            onDismiss = { confirmingDelete = false },
        )
    }
}

/** "Supprimer le déjeuner ?": the slot menu's delete asks first, on a slot and on the meal's page. */
@Composable
internal fun SlotDeleteConfirmation(slot: MealSlot, onConfirm: () -> Unit, onDismiss: () -> Unit) {
    val strings = Strings.active
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(strings.mealSlotDeleteConfirm(slot), color = pnTheme.foreground) },
        text = { Text(strings.slotMenuDeleteBody, color = pnTheme.foregroundSoft) },
        confirmButton = {
            TextButton(onClick = onConfirm) { Text(strings.slotMenuDeleteAction, color = pnTheme.danger) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(strings.slotMenuCancel, color = pnTheme.foregroundSoft) }
        },
        containerColor = pnTheme.cardBackground,
    )
}

/** The white card a slot's foods sit on. */
private fun Modifier.slotCard(theme: PnTheme): Modifier {
    val shape = RoundedCornerShape(PnRadius.Default)
    return fillMaxWidth().pnCard(theme, shape, clipsContent = true)
}

/**
 * A slot's foods on one card, one row each: the same rows on Aujourd'hui, in the Journal and on the meal's page. A
 * food saved without its figures adds the retry line under the card: why it waits, the countdown to the next attempt
 * and "Réessayer".
 *
 * On the meal's page the [selectedId] row is outlined in leaf and the others fade, a [liveKcal] figure replaces a
 * row's saved one while its weight changes, and the [freshIds] rows (added while the add screen was open) light up
 * in pale leaf, then fade to the card.
 */
@Composable
internal fun SlotFoodCard(
    foods: List<SlotFood>,
    lang: String,
    callbacks: SlotCallbacks,
    onTapFood: (itemId: String) -> Unit,
    selectedId: String? = null,
    freshIds: FreshRows = FreshRows(),
    liveKcal: (itemId: String) -> Int? = { null },
) {
    val theme = LocalPnTheme.current
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Column(modifier = Modifier.slotCard(theme)) {
            foods.forEachIndexed { index, food ->
                key(food.item.id) {
                    if (index > 0) HorizontalDivider(color = theme.hairline, modifier = Modifier.padding(start = 14.dp))
                    val look = RowLook(
                        selected = selectedId == food.item.id,
                        faded = selectedId != null && selectedId != food.item.id,
                        fresh = freshIds.takeIf { food.item.id in it.ids },
                        liveKcal = liveKcal(food.item.id),
                    )
                    SwipeToDeleteFood(food, lang, callbacks, onTapFood, look)
                }
            }
        }
        PendingRetryLine(foods, callbacks.pending, modifier = Modifier.padding(start = 4.dp))
    }
}

/** "P 37 g · G ≥ 78 g · L —": a day's or a slot's macros, in whole grams. */
@Composable
internal fun MacroLine(sums: Sums, lang: String) {
    Text(sums.macroText(lang), color = pnTheme.foregroundSoft, fontSize = 12.sp)
}

/** "Données incomplètes", under a food whose energy, protein, fat or carbohydrate is unknown. */
@Composable
internal fun IncompleteNote() {
    Text(Strings.active.resultsIncomplete, color = pnTheme.foregroundSoft, fontSize = 12.sp)
}

/** Drawn [by] higher and taking that much less height, so the content below follows it up. */
private fun Modifier.pullUp(by: Dp) = layout { measurable, constraints ->
    val placeable = measurable.measure(constraints)
    val shift = by.roundToPx()
    layout(placeable.width, (placeable.height - shift).coerceAtLeast(0)) { placeable.place(0, -shift) }
}

/**
 * The slot menu (DropdownMenu): Enregistrer comme plat, Supprimer (asks first). The meal's page keeps it in its top
 * bar, where an empty meal has nothing to delete ([canDelete] false).
 */
@Composable
internal fun SlotMenu(
    slot: MealSlot,
    canSaveDish: Boolean,
    onSaveDish: () -> Unit,
    onDelete: () -> Unit,
    canDelete: Boolean = true,
    /** The "⋮": ink beside a slot's name, the header's colour in the bar of the meal's page. */
    tint: Color = pnTheme.foreground,
) {
    val strings = Strings.active
    var expanded by remember { mutableStateOf(false) }
    Box {
        IconButton(onClick = { expanded = true }, modifier = Modifier.semantics { contentDescription = strings.mealSlotOptions(slot) }) {
            PnIcon(R.drawable.ic_more_vert, tint = tint)
        }
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }, containerColor = pnTheme.cardBackground) {
            DropdownMenuItem(
                text = { Text(strings.slotMenuSaveAsDish, color = if (canSaveDish) pnTheme.foreground else pnTheme.foregroundSoft) },
                leadingIcon = { PnIcon(R.drawable.ic_restaurant, tint = pnTheme.foregroundSoft) },
                enabled = canSaveDish,
                onClick = {
                    expanded = false
                    onSaveDish()
                },
            )
            DropdownMenuItem(
                text = { Text(strings.mealSlotDelete(slot), color = if (canDelete) pnTheme.danger else pnTheme.foregroundSoft) },
                leadingIcon = { PnIcon(R.drawable.ic_delete, tint = if (canDelete) pnTheme.danger else pnTheme.foregroundSoft) },
                enabled = canDelete,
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
private fun SwipeToDeleteFood(food: SlotFood, lang: String, callbacks: SlotCallbacks, onTap: (String) -> Unit, look: RowLook) {
    val theme = LocalPnTheme.current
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
                    PnIcon(R.drawable.ic_delete, tint = theme.inverseForeground, size = 18.dp)
                    Text(Strings.active.journalDelete, color = theme.inverseForeground, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                }
            }
        },
        onDismiss = {
            callbacks.deleteFood(item.id)
            scope.launch { state.reset() }
        },
    ) {
        FoodRow(food, lang, callbacks, onTap, look)
    }
}

/**
 * The rows to light up when the add screen closes over the meal's page (`freshFoodIds`); [generation] restarts their
 * fade each time it closes.
 */
internal data class FreshRows(val ids: Set<String> = emptySet(), val generation: Int = 0)

/** How the meal's page draws a row: selected, faded behind another's selection, freshly added, or live. */
private data class RowLook(val selected: Boolean = false, val faded: Boolean = false, val fresh: FreshRows? = null, val liveKcal: Int? = null)

/** How long a fresh row stays lit before it fades, and how long the fade takes (proposal E: about 1.5 s). */
private const val FRESH_HOLD_MS = 500L
private const val FRESH_FADE_MS = 1_500

/** A fresh row's pale leaf, 1 when lit, fading to 0 (the card). */
@Composable
private fun freshGlow(fresh: FreshRows?): Float {
    if (fresh == null) return 0f
    val glow = remember(fresh.generation) { Animatable(1f) }
    LaunchedEffect(fresh.generation) {
        delay(FRESH_HOLD_MS)
        glow.animateTo(0f, tween(FRESH_FADE_MS))
    }
    return glow.value
}

/**
 * One food of a slot: name, portion and cooking, then its own kcal when known (per-food `macros` in the record),
 * "calcul…" while the server computes it, or a cloud and "à calculer" when it was saved offline. Older meals show
 * no kcal rather than a recomputed one; a food with no known energy shows "—", an unavailable one says so. A tap opens the meal's page on it, or selects
 * it there; TalkBack offers "Modifier" and "Supprimer".
 */
@Composable
private fun FoodRow(food: SlotFood, lang: String, callbacks: SlotCallbacks, onTap: (String) -> Unit, look: RowLook) {
    val theme = LocalPnTheme.current
    val strings = Strings.active
    val item = food.item
    val glow = freshGlow(look.fresh)
    val outline = RoundedCornerShape(PnRadius.Small)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(lerp(theme.cardBackground, theme.okSoft, glow))
            .then(if (look.selected) Modifier.border(2.dp, PnColor.BrandLeaf, outline) else Modifier)
            .alpha(if (look.faded) FADED_ALPHA else 1f)
            .clickable(role = Role.Button, onClickLabel = strings.slotFoodsEditA11y) { onTap(item.id) }
            .padding(horizontal = 14.dp, vertical = 10.dp)
            .semantics(mergeDescendants = true) {
                if (look.selected) selected = true
                customActions = listOf(
                    CustomAccessibilityAction(strings.slotFoodsEditA11y) {
                        onTap(item.id)
                        true
                    },
                    CustomAccessibilityAction(strings.journalDelete) {
                        callbacks.deleteFood(item.id)
                        true
                    },
                )
            },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(item.label, color = theme.foreground, fontSize = 15.sp, maxLines = 2)
            if (!item.available) {
                IconLabel(R.drawable.ic_warning, strings.resultsUnavailable, color = theme.onBadSoft, fontSize = 12.sp)
            } else {
                Text(
                    if (item.isQuickAdd) strings.quickAddNote
                    else strings.journalFoodDetail(roundHalfUp(item.quantityG), item.portion?.unit ?: "g", item.cookingMethod),
                    color = theme.foregroundSoft,
                    fontSize = 12.sp,
                )
                if (item.hasIncompleteFigures) IncompleteNote()
            }
        }
        val live = look.liveKcal
        if (live != null) {
            Text(formatKcal(live, lang), color = theme.foreground, fontSize = 15.sp, modifier = Modifier.padding(start = 8.dp))
        } else {
            FoodFigure(food, callbacks.figuresOf(food), lang)
        }
    }
}

/** The other rows while one is selected on the meal's page (proposal E). */
private const val FADED_ALPHA = 0.4f

/** A food row's trailing figure: its kcal, "calcul…", or a cloud and "à calculer". */
@Composable
private fun FoodFigure(food: SlotFood, figures: FoodFigures, lang: String) {
    val strings = Strings.active
    val modifier = Modifier.padding(start = 8.dp)
    when (figures) {
        FoodFigures.COMPUTING -> Text(strings.slotFoodsComputing, color = pnTheme.foregroundSoft, fontSize = 13.sp, modifier = modifier)
        FoodFigures.TO_COMPUTE -> Row(modifier = modifier, verticalAlignment = Alignment.CenterVertically) {
            PnIcon(R.drawable.ic_cloud, tint = pnTheme.foregroundSoft, size = 16.dp, modifier = Modifier.padding(end = 4.dp))
            Text(strings.slotFoodsToCompute, color = pnTheme.foregroundSoft, fontSize = 13.sp)
        }
        FoodFigures.COMPUTED -> {
            val item = food.item
            val energy = if (item.isQuickAdd) item.energyKcal else item.macros?.energyKcal
            if (energy != null && item.available) {
                Text(formatKcal(roundHalfUp(energy), lang), color = pnTheme.foreground, fontSize = 15.sp, modifier = modifier)
            } else if (item.isEnergyUnknown) {
                Text(UNKNOWN_FIGURE, color = pnTheme.foregroundSoft, fontSize = 15.sp, modifier = modifier)
            }
        }
    }
}
