// SPDX-License-Identifier: MPL-2.0
package org.pocketnutrition.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.pocketnutrition.R
import org.pocketnutrition.api.LanguageSettings
import org.pocketnutrition.core.design.PnColor
import org.pocketnutrition.core.design.PnRadius
import org.pocketnutrition.core.formatGroupedNumber
import org.pocketnutrition.core.formatKcal
import org.pocketnutrition.core.roundHalfUp
import org.pocketnutrition.model.MealItem
import org.pocketnutrition.model.SlotFood
import org.pocketnutrition.model.foodFigures
import org.pocketnutrition.model.isAwaitingFigures

/**
 * A food's sheet (website#201, topic 1), opened by a tap on its row on Aujourd'hui, in the Journal or in the add
 * screen's tray: its name and kcal, the cooking pill and the portion ladder, the P/G/L line with where the change
 * stands, "OK", "Signaler" (a secondary button, website#205) and "Supprimer l'aliment". No slot control: a food
 * stays in its slot (website#221).
 *
 * Every change is saved at once by [SlotFoodActions] (written 400 ms after the last step, then computed by the
 * server, or later when it cannot be reached); "OK" only closes. A quick add has no portion or cooking: its sheet
 * keeps the name, kcal and delete. The sheet follows the food by its id, so a split out of an older meal keeps it
 * open on the same food. As iOS `SlotFoodSheet`.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun SlotFoodSheet(actions: SlotFoodActions) {
    if (actions.openItemId == null) return
    val open = actions.openFood()
    if (open == null) {
        // The food went meanwhile (its slot deleted, the vault's copy won): nothing left to edit.
        LaunchedEffect(Unit) { actions.close() }
        return
    }
    val (meal, item) = open
    val strings = Strings.active
    val lang = LanguageSettings.effective
    val focusManager = LocalFocusManager.current
    var reporting by remember { mutableStateOf(false) }
    ModalBottomSheet(
        onDismissRequest = actions::close,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = PnColor.SurfacePaper,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(start = 20.dp, end = 20.dp, bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    item.label,
                    color = PnColor.InkDefault,
                    fontSize = 20.sp,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.weight(1f).semantics { heading() },
                )
                foodEnergy(item)?.let {
                    Text(formatKcal(roundHalfUp(it), lang), color = PnColor.InkDefault, fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
                }
            }
            val row = actions.editingRow
            if (!item.isQuickAdd && row != null) {
                CookingMethodControl(item = row, onChange = actions::change)
                PortionLadder(row = row, onChange = actions::change)
            }
            // A quick add has nothing to compute: no figures line, as it has no portion or cooking.
            if (!item.isQuickAdd) {
                StatusLine(item, actions.sheetStatus(meal, item), lang)
                PendingRetryLine(listOf(SlotFood(meal.id, item, isAwaitingFigures(item, meal))), actions.pending)
            }
            OkButton(modifier = Modifier.padding(top = 6.dp)) {
                focusManager.clearFocus()
                actions.close()
            }
            // "Signaler une imprécision", as the add screen's open row had it: the add screen's tray opens this
            // sheet too, so reporting stays one tap away wherever a food is.
            if (row != null) ReportButton { reporting = true }
            TextButton(
                onClick = { actions.delete(item.id) },
                modifier = Modifier.align(Alignment.CenterHorizontally).heightIn(min = 48.dp),
            ) {
                Text(strings.SLOT_FOOD_DELETE, color = PnColor.StatusBad, fontSize = 15.sp)
            }
        }
    }
    val reported = actions.editingRow
    if (reporting && reported != null) {
        ModalBottomSheet(onDismissRequest = { reporting = false }, sheetState = rememberModalBottomSheetState()) {
            FeedbackSheetContent(item = reported, onClose = { reporting = false })
        }
    }
}

/** The food's own kcal: its macros, a quick add's typed figure; none for an unavailable or older food. */
private fun foodEnergy(item: MealItem): Double? = if (!item.available) null else if (item.isQuickAdd) item.energyKcal else item.macros?.energyKcal

/**
 * "P 6 g · G 70 g · L 1 g · enregistré": the food's macros as the journal holds them, then where the last change
 * stands ("calcul…" while the server answers). A food saved offline reads a cloud and "à calculer"; the retry
 * line follows the status line. A failed request says why, under it, and changes nothing.
 */
@Composable
private fun StatusLine(item: MealItem, status: FoodSheetStatus, lang: String) {
    val strings = Strings.active
    val macros = if (item.isQuickAdd || !item.available) null else foodFigures(item)
    val figures = macros?.let {
        strings.journalDayMacroSummary(
            protein = formatGroupedNumber(roundHalfUp(it.proteinG).toDouble(), lang),
            carbs = formatGroupedNumber(roundHalfUp(it.carbohydratesG).toDouble(), lang),
            fat = formatGroupedNumber(roundHalfUp(it.fatG).toDouble(), lang),
        )
    }
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        if (!item.available) {
            IconLabel(R.drawable.ic_warning, strings.UNRECOGNISED_NOTE, color = PnColor.OnSoftBad, fontSize = 12.sp)
        }
        when (status) {
            FoodSheetStatus.ToCompute ->
                IconLabel(R.drawable.ic_cloud, strings.SLOT_FOOD_TO_COMPUTE, color = PnColor.InkSoft, fontSize = 12.sp, iconSize = 16.dp)
            FoodSheetStatus.Computing ->
                Text(listOfNotNull(figures, strings.SLOT_FOOD_COMPUTING).joinToString(" · "), color = PnColor.InkSoft, fontSize = 12.sp)
            FoodSheetStatus.Saved, is FoodSheetStatus.Failed ->
                Text(listOfNotNull(figures, strings.SLOT_FOOD_SAVED).joinToString(" · "), color = PnColor.InkSoft, fontSize = 12.sp)
        }
        if (status is FoodSheetStatus.Failed) {
            Text(status.message, color = PnColor.StatusBad, fontSize = 12.sp)
        }
    }
}

/**
 * "Signaler", full width under "OK": the design system's ghost button (`.btn-ghost`, a leaf-deep label and 1.5 dp
 * outline on no fill), so it reads as the sheet's second action rather than a footnote (website#205).
 */
@Composable
private fun ReportButton(onClick: () -> Unit) {
    val shape = RoundedCornerShape(PnRadius.Pill)
    val label = Strings.active.FEEDBACK_REPORT_A11Y
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .clip(shape)
            .border(1.5.dp, PnColor.BrandLeafDeep, shape)
            .clickable(role = Role.Button, onClick = onClick)
            .semantics { contentDescription = label },
        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        PnIcon(R.drawable.ic_flag, tint = PnColor.BrandLeafDeep, size = 18.dp)
        // TalkBack reads the fuller label above, not "Signaler" after it.
        Text(
            Strings.active.FEEDBACK_REPORT,
            color = PnColor.BrandLeafDeep,
            fontSize = 15.sp,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.clearAndSetSemantics {},
        )
    }
}

/**
 * "OK", full width and filled: closes the food sheet, or the add screen's strip (website#223). Nothing to save,
 * every change already is.
 */
@Composable
internal fun OkButton(modifier: Modifier = Modifier, onClick: () -> Unit) {
    val shape = RoundedCornerShape(PnRadius.Pill)
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .clip(shape)
            .background(PnColor.BrandLeafDeep, shape)
            .clickable(role = Role.Button, onClick = onClick),
    ) {
        Text(Strings.active.ROW_CONFIRM, color = PnColor.InkOnInverse, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
    }
}
