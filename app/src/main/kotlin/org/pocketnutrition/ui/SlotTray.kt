// SPDX-License-Identifier: MPL-2.0
package org.pocketnutrition.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import org.pocketnutrition.R
import org.pocketnutrition.api.LanguageSettings
import org.pocketnutrition.core.Sums
import org.pocketnutrition.core.daySums
import org.pocketnutrition.core.design.PnColor
import org.pocketnutrition.core.design.PnRadius
import org.pocketnutrition.core.design.PnRole
import org.pocketnutrition.core.formatGroupedNumber
import org.pocketnutrition.model.SavedMeal
import org.pocketnutrition.model.asSlotItem
import org.pocketnutrition.model.isAwaitingFigures
import org.pocketnutrition.model.showsMacros
import org.pocketnutrition.model.slotTime

// The add screen's tray in meal mode (website#201 part C): the slot itself, live. Every add is already in the
// journal, so there is nothing to save: the collapsed bar sums up the slot ("Déjeuner · 3 aliments", its kcal and
// P/G/L, "+ 1 en calcul…"), and pulled up it lists the slot's foods with the very rows of Aujourd'hui and the
// Journal (a tap opens the food's sheet, a swipe deletes with "Annuler"). As iOS `MealBuilderView+Tray`.

/**
 * The add screen's link to the journal for the slots of [day]: what a slot holds, adding to it at once with
 * [actions] (one record per food), dated by `slotTime` (now in the current slot today, else the slot's usual
 * time that day), and opening a food's sheet.
 */
internal fun liveSlot(actions: SlotFoodActions, meals: () -> List<SavedMeal>, day: LocalDate): LiveSlot {
    val zone = ZoneId.systemDefault()
    return LiveSlot(
        meals = { slot ->
            meals().filter { Instant.ofEpochMilli(it.savedAtEpochMs).atZone(zone).toLocalDate() == day && it.effectiveSlot(zone) == slot }
        },
        // No snackbar: the slot bar's strip shows the add, with its own "Annuler" (website#211).
        add = { rows, slot ->
            actions.add(rows.map { it.asSlotItem() }, slot, slotTime(slot, day, System.currentTimeMillis(), zone), offersUndo = false)
        },
        undo = actions::undoAdd,
        open = actions::open,
    )
}

/** The slot's sums, from its meals' totals: a record still waiting for its figures counts nothing yet. */
private fun AddScreenState.slotSums(): Sums {
    val zone = ZoneId.systemDefault()
    val meals = live?.meals(slot).orEmpty()
    return daySums(meals.filterNot { it.isAwaitingFigures }.map { it.slotMeal(zone) }).day
}

/** "+ 1 en calcul…" while the server computes some foods, else "+ 2 à calculer" for foods saved offline. */
private fun AddScreenState.pendingNote(callbacks: SlotCallbacks): String? {
    val figures = slotFoods.map(callbacks.figuresOf)
    val computing = figures.count { it == FoodFigures.COMPUTING }
    val toCompute = figures.count { it == FoodFigures.TO_COMPUTE }
    return when {
        computing > 0 -> Strings.active.slotTrayComputing(computing)
        toCompute > 0 -> Strings.active.slotTrayToCompute(toCompute)
        else -> null
    }
}

/**
 * The collapsed slot bar: a tap on its summary or figure, or an upward drag, pulls it up. "Terminé" closes the add
 * screen like the back arrow (website#204): everything is saved already, the button only says "I'm done". As the
 * dish's [CollapsedTray], the summary line has the whole width, the figure and the button share the line under it,
 * and the figure gives way first.
 *
 * After an add, the strip of the last add ([AddStripView], website#211) takes the summary's place, "Terminé"
 * included, until its "OK" (website#223). While its weight is typed the bar keeps only the strip, which then sits
 * on the keyboard.
 */
@Composable
internal fun SlotTrayBar(
    state: AddScreenState,
    callbacks: SlotCallbacks,
    actions: SlotFoodActions,
    onDone: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val isTypingWeight = state.lastAdd.isTypingWeight
    val shape = RoundedCornerShape(topStart = 22.dp, topEnd = 22.dp)
    val expand = { state.tray = state.tray.expand(state.trayCount) }
    Column(
        modifier = modifier
            .fillMaxWidth()
            .shadow(12.dp, shape, clip = false)
            .background(PnColor.SurfaceCard, shape)
            .pointerInput(Unit) {
                var dragged = 0f
                detectVerticalDragGestures(
                    onDragStart = { dragged = 0f },
                    onDragEnd = { if (dragged < -DRAG_THRESHOLD_PX) expand() },
                ) { _, amount -> dragged += amount }
            }
            .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Bottom + WindowInsetsSides.Horizontal))
            .padding(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 12.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        if (!isTypingWeight) TrayHandle()
        if (state.stripFoods.isNotEmpty()) AddStripView(state, actions) else SlotSummary(state, callbacks, onDone, expand)
    }
}

/** "Déjeuner · 3 aliments ⌃", then the slot's figure and "Terminé". */
@Composable
private fun SlotSummary(state: AddScreenState, callbacks: SlotCallbacks, onDone: () -> Unit, expand: () -> Unit) {
    val strings = Strings.active
    Column(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(PnRadius.Small))
                .clickable(role = Role.Button, onClickLabel = strings.ADD_TRAY_EXPAND_A11Y, onClick = expand)
                .semantics(mergeDescendants = true) {}
                .padding(vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Text(
                state.traySummary,
                color = PnColor.InkSoft,
                fontSize = 14.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f, fill = false),
            )
            PnIcon(R.drawable.ic_expand_less, tint = PnColor.InkSoft, size = 20.dp)
        }
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(PnRadius.Small))
                    .clickable(role = Role.Button, onClickLabel = strings.ADD_TRAY_EXPAND_A11Y, onClick = expand),
            ) {
                SlotFigure(state, callbacks)
            }
            TrayButton(strings.ADD_DONE, onClick = onDone)
        }
    }
}

/** The pulled-up slot, over the screen with a scrim; a tap on the scrim, "Réduire" or a downward drag lowers it. */
@Composable
internal fun SlotTraySheet(state: AddScreenState, callbacks: SlotCallbacks, modifier: Modifier = Modifier) {
    val strings = Strings.active
    val collapse = { state.tray = state.tray.collapse() }
    Box(modifier = modifier.fillMaxSize()) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(PnRole.DialogScrim)
                .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = collapse)
                .clearAndSetSemantics {},
        )
        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .fillMaxHeight(EXPANDED_HEIGHT_FRACTION)
                .background(PnColor.SurfacePaper, RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp))
                // Taps inside the sheet are its own, never the scrim's.
                .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = {})
                .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal)),
        ) {
            SheetHeader(state, onCollapse = collapse)
            Column(
                modifier = Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 16.dp),
            ) {
                SlotFoodCard(state.slotFoods, LanguageSettings.effective, callbacks)
            }
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(PnColor.SurfaceCard)
                    .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Bottom))
                    .padding(horizontal = 16.dp, vertical = 14.dp)
                    .semantics(mergeDescendants = true) {},
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Text(strings.ADD_MEAL_TOTAL, color = PnColor.InkSoft, fontSize = 14.sp)
                SlotFigure(state, callbacks)
            }
        }
    }
}

/** "Mon déjeuner", "3 aliments" and "Réduire", on the handle a downward drag pulls. */
@Composable
private fun SheetHeader(state: AddScreenState, onCollapse: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .pointerInput(Unit) {
                var dragged = 0f
                detectVerticalDragGestures(
                    onDragStart = { dragged = 0f },
                    onDragEnd = { if (dragged > DRAG_THRESHOLD_PX) onCollapse() },
                ) { _, amount -> dragged += amount }
            }
            .padding(top = 8.dp, start = 20.dp, end = 12.dp, bottom = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        TrayHandle()
        Row(modifier = Modifier.fillMaxWidth().padding(top = 10.dp), verticalAlignment = Alignment.Top) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    state.trayHeading,
                    color = PnColor.InkDefault,
                    fontFamily = FontFamily.Serif,
                    fontSize = 28.sp,
                    modifier = Modifier.semantics { heading() },
                )
                Text(Strings.active.addTrayFoods(state.trayCount), color = PnColor.InkSoft, fontSize = 15.sp)
            }
            TextButton(onClick = onCollapse) {
                Text(Strings.active.ADD_TRAY_COLLAPSE, color = PnColor.BrandLeaf, fontSize = 16.sp, fontWeight = FontWeight.Medium)
            }
        }
    }
}

/**
 * "512 kcal + 1 en calcul…" in the serif, then "P 37 g · G 78 g · L 14 g": the slot's computed foods, as its header
 * on Aujourd'hui sums them. No macros for a slot of quick adds only (typed energy, unknown macros) or of foods
 * still waiting for theirs.
 */
@Composable
private fun SlotFigure(state: AddScreenState, callbacks: SlotCallbacks) {
    val strings = Strings.active
    val lang = LanguageSettings.effective
    val sums = state.slotSums()
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        // Beside "Terminé" on a narrow phone, "+ 1 en calcul…" moves under the figure rather than breaking mid-word.
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), itemVerticalAlignment = Alignment.Bottom) {
            Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    formatGroupedNumber(sums.energyKcal.toDouble(), lang),
                    color = PnColor.InkDefault,
                    fontFamily = FontFamily.Serif,
                    fontSize = 30.sp,
                    style = LocalTextStyle.current.copy(fontFeatureSettings = "tnum"),
                )
                Text("kcal", color = PnColor.InkDefault, fontSize = 15.sp, fontWeight = FontWeight.Medium, modifier = Modifier.padding(bottom = 5.dp))
            }
            state.pendingNote(callbacks)?.let {
                Text(it, color = PnColor.InkSoft, fontSize = 13.sp, modifier = Modifier.padding(bottom = 6.dp))
            }
        }
        // P/G/L once a counted food brings macros of its own: "P 0 g" would read as known (website#207).
        if (sums.meals > 0 && showsMacros(state.slotFoods)) {
            Text(
                strings.journalDayMacroSummary(
                    protein = formatGroupedNumber(sums.proteinG.toDouble(), lang),
                    carbs = formatGroupedNumber(sums.carbohydratesG.toDouble(), lang),
                    fat = formatGroupedNumber(sums.fatG.toDouble(), lang),
                ),
                color = PnColor.InkSoft,
                fontSize = 12.sp,
            )
        }
    }
}

/** Whether the slot tray shows at all: the slot holds a food. */
internal val AddScreenState.showsSlotTray: Boolean get() = live != null && slotFoods.isNotEmpty()

/** Whether a tray shows: the slot's in meal mode, the dish's in dish mode. */
internal val AddScreenState.showsAnyTray: Boolean get() = if (live != null) showsSlotTray else showsTray
