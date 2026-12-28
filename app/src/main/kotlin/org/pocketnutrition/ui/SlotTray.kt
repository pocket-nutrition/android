// SPDX-License-Identifier: MPL-2.0
package org.pocketnutrition.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import org.pocketnutrition.core.formatWhole
import org.pocketnutrition.api.LanguageSettings
import org.pocketnutrition.core.Sums
import org.pocketnutrition.core.daySums
import org.pocketnutrition.core.design.PnColor
import org.pocketnutrition.model.SavedMeal
import org.pocketnutrition.model.asSlotItem
import org.pocketnutrition.model.isAwaitingFigures
import org.pocketnutrition.model.showsMacros
import org.pocketnutrition.model.slotTime

// The add screen's slot bar in meal mode: the slot itself, live. Every add is already in the journal, so there is
// nothing to save: the bar sums up the slot ("Déjeuner · 3 aliments", its kcal and P/G/L, "+ 1 en calcul…") beside
// "Terminé". It never pulls up (proposal E): the slot's foods, their cooking, report and delete are on the meal's
// page, which the add screen sits over. As iOS `MealBuilderView+Tray`.

/**
 * The add screen's link to the journal for the slots of [day]: what a slot holds, adding to it at once with
 * [actions] (one record per food), dated by `slotTime` (now in the current slot today, else the slot's usual
 * time that day).
 */
internal fun liveSlot(actions: SlotFoodActions, meals: () -> List<SavedMeal>, day: LocalDate): LiveSlot {
    val zone = ZoneId.systemDefault()
    return LiveSlot(
        meals = { slot ->
            meals().filter { Instant.ofEpochMilli(it.savedAtEpochMs).atZone(zone).toLocalDate() == day && it.effectiveSlot(zone) == slot }
        },
        day = day,
        // No snackbar: the slot bar's strip shows the add, with its own "Annuler".
        add = { rows, meal, atEpochMs ->
            val savedAt = atEpochMs ?: slotTime(meal.slot, meal.day, System.currentTimeMillis(), zone)
            actions.add(rows.map { it.asSlotItem() }, meal.slot, savedAt, offersUndo = false)
        },
        undo = actions::undoAdd,
    )
}

/** The slot's sums, from its meals' totals: a record still waiting for its figures counts nothing yet. */
private fun AddScreenState.slotSums(): Sums {
    val zone = ZoneId.systemDefault()
    val meals = live?.meals(slot).orEmpty()
    return daySums(meals.filterNot { it.isAwaitingFigures }.map { it.slotMeal(zone) }).day
}

/** "+ 1 en calcul…" while the server computes some foods, else "+ 2 à calculer" for foods saved offline. */
private fun AddScreenState.pendingNote(actions: SlotFoodActions): String? {
    val figures = slotFoods.map(actions::figuresOf)
    val computing = figures.count { it == FoodFigures.COMPUTING }
    val toCompute = figures.count { it == FoodFigures.TO_COMPUTE }
    return when {
        computing > 0 -> Strings.active.slotFoodsTrayComputing(computing)
        toCompute > 0 -> Strings.active.slotFoodsTrayToCompute(toCompute)
        else -> null
    }
}

/**
 * The slot bar: "Déjeuner · 3 aliments", then the slot's figure and "Terminé", which closes the add screen like the
 * back arrow: everything is saved already, the button only says "I'm done". As the dish's [CollapsedTray], the
 * summary line has the whole width, the figure and the button share the line under it, and the figure gives way
 * first. No handle and no pull-up (proposal E).
 *
 * After an add, the strip of the last add ([AddStripView]) takes the summary's place, "Terminé" included, until its
 * "OK". While its weight is typed the bar keeps only the strip, which then sits on the keyboard.
 */
@Composable
internal fun SlotTrayBar(
    state: AddScreenState,
    actions: SlotFoodActions,
    onDone: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val shape = RoundedCornerShape(topStart = 22.dp, topEnd = 22.dp)
    Column(
        modifier = modifier
            .fillMaxWidth()
            .shadow(12.dp, shape, clip = false)
            .background(PnColor.SurfaceCard, shape)
            .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Bottom + WindowInsetsSides.Horizontal))
            .padding(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 12.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        if (state.stripFoods.isNotEmpty()) AddStripView(state, actions) else SlotSummary(state, actions, onDone)
    }
}

/** "Déjeuner · 3 aliments", then the slot's figure and "Terminé". */
@Composable
private fun SlotSummary(state: AddScreenState, actions: SlotFoodActions, onDone: () -> Unit) {
    Column(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(
            state.traySummary,
            color = PnColor.InkSoft,
            fontSize = 14.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(vertical = 2.dp),
        )
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Box(modifier = Modifier.weight(1f).semantics(mergeDescendants = true) {}) { SlotFigure(state, actions) }
            TrayButton(Strings.active.addScreenDone, onClick = onDone)
        }
    }
}

/**
 * "512 kcal + 1 en calcul…" in the serif, then "P 37 g · G 78 g · L 14 g": the slot's computed foods, as its header
 * on Aujourd'hui sums them. No macros for a slot of quick adds only (typed energy, unknown macros) or of foods
 * still waiting for theirs.
 */
@Composable
private fun SlotFigure(state: AddScreenState, actions: SlotFoodActions) {
    val lang = LanguageSettings.effective
    val sums = state.slotSums()
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        // Beside "Terminé" on a narrow phone, "+ 1 en calcul…" moves under the figure rather than breaking mid-word.
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), itemVerticalAlignment = Alignment.Bottom) {
            Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    formatWhole(sums.energyKcal, lang, "energyKcal" in sums.minimum),
                    color = PnColor.InkDefault,
                    fontFamily = FontFamily.Serif,
                    fontSize = 30.sp,
                    style = LocalTextStyle.current.copy(fontFeatureSettings = "tnum"),
                )
                Text("kcal", color = PnColor.InkDefault, fontSize = 15.sp, fontWeight = FontWeight.Medium, modifier = Modifier.padding(bottom = 5.dp))
            }
            state.pendingNote(actions)?.let {
                Text(it, color = PnColor.InkSoft, fontSize = 13.sp, modifier = Modifier.padding(bottom = 6.dp))
            }
        }
        // P/G/L once a counted food brings macros of its own: "P 0 g" would read as known.
        if (sums.meals > 0 && showsMacros(state.slotFoods)) {
            Text(
                sums.macroText(lang),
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
