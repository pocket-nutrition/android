// SPDX-License-Identifier: MPL-2.0
package org.pocketnutrition.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.pocketnutrition.core.UNKNOWN_FIGURE
import org.pocketnutrition.model.hasIncompleteFigures
import org.pocketnutrition.model.isEnergyUnknown
import org.pocketnutrition.R
import org.pocketnutrition.core.design.PnColor
import org.pocketnutrition.core.design.PnRadius
import org.pocketnutrition.core.formatKcal
import org.pocketnutrition.model.SlotFood

/**
 * The food editor docked at the bottom of a meal's page (proposal E), while a food is selected: not modal, no scrim,
 * always at the same place. Its name and kcal (live while its weight changes), the cooking pill (its Cuisson sheet
 * opens over the page) and the portion ladder, the status line ("enregistré", "calcul…", "à calculer"), "OK" (back to the meal's
 * summary), then "Signaler" with its flag (the report sheet over the page) and "Supprimer l'aliment" (with "Annuler").
 * A quick add shows its name, "Saisi manuellement", "OK" and "Supprimer l'aliment".
 *
 * Every change goes to [SlotFoodActions.change], written 400 ms after the last step and computed by the server, as
 * the strip of the add screen does. As iOS `MealFoodEditor`.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun MealFoodEditor(
    food: SlotFood,
    actions: SlotFoodActions,
    kcal: Int?,
    lang: String,
    /** The vault screen, for a report started without an account. */
    vaultSetup: @Composable (onClose: () -> Unit) -> Unit,
    modifier: Modifier = Modifier,
) {
    val strings = Strings.active
    val item = food.item
    val row = actions.editingRow
    val focusManager = LocalFocusManager.current
    var reporting by remember { mutableStateOf(false) }
    val shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
    Column(
        modifier = modifier
            .fillMaxWidth()
            .shadow(12.dp, shape, clip = false)
            .background(PnColor.SurfacePaper, shape)
            .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Bottom + WindowInsetsSides.Horizontal))
            .padding(start = 20.dp, end = 20.dp, top = 18.dp, bottom = 6.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                item.label,
                color = PnColor.InkDefault,
                fontSize = 18.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 2,
                modifier = Modifier.weight(1f).semantics { heading() },
            )
            if (kcal != null) {
                Text(formatKcal(kcal, lang), color = PnColor.InkDefault, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
            } else if (item.isEnergyUnknown) {
                Text(UNKNOWN_FIGURE, color = PnColor.InkSoft, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
            }
        }
        if (item.isQuickAdd) {
            Text(strings.quickAddNote, color = PnColor.InkSoft, fontSize = 14.sp)
        }
        if (!item.available) {
            IconLabel(R.drawable.ic_warning, strings.resultsUnavailable, color = PnColor.OnSoftBad, fontSize = 12.sp)
        } else if (item.hasIncompleteFigures) {
            IncompleteNote()
        }
        if (!item.isQuickAdd && row != null) {
            CookingMethodControl(item = row, onChange = actions::change)
            PortionLadder(row = row, onChange = actions::change)
            Text(statusWord(actions.figuresOf(food)), color = PnColor.InkSoft, fontSize = 12.sp)
        }
        actions.failure?.let { Text(it, color = PnColor.StatusBad, fontSize = 12.sp) }
        PendingRetryLine(listOf(food), actions.pending)
        OkButton(modifier = Modifier.padding(top = 4.dp)) {
            focusManager.clearFocus()
            actions.close()
        }
        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            if (row != null) {
                TextButton(onClick = { reporting = true }, modifier = Modifier.heightIn(min = 48.dp)) {
                    IconLabel(
                        R.drawable.ic_flag,
                        strings.ingredientCardReport,
                        color = PnColor.BrandLeafDeep,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Medium,
                    )
                }
            }
            Spacer(Modifier.weight(1f))
            TextButton(onClick = { actions.delete(item.id) }, modifier = Modifier.heightIn(min = 48.dp)) {
                Text(strings.slotFoodsDeleteFood, color = PnColor.StatusBad, fontSize = 15.sp, fontWeight = FontWeight.Medium)
            }
        }
    }
    if (reporting && row != null) {
        ModalBottomSheet(onDismissRequest = { reporting = false }, sheetState = rememberModalBottomSheetState()) {
            FeedbackSheetContent(item = row, vaultSetup = vaultSetup, onClose = { reporting = false })
        }
    }
}

/** "enregistré", "calcul…" while the server answers, or "à calculer" with the retry line under it, as iOS. */
private fun statusWord(figures: FoodFigures): String {
    val strings = Strings.active
    return when (figures) {
        FoodFigures.COMPUTED -> strings.slotFoodsSaved
        FoodFigures.COMPUTING -> strings.slotFoodsComputing
        FoodFigures.TO_COMPUTE -> strings.slotFoodsToCompute
    }
}

/**
 * "OK", full width and filled: closes the meal page's editor, or the add screen's strip. Nothing to save, every
 * change already is.
 */
@Composable
internal fun OkButton(modifier: Modifier = Modifier, onClick: () -> Unit) {
    LeafPillButton(Strings.active.rowConfirm, modifier = modifier, onClick = onClick)
}

/** The page's dark pill: "OK", or "+ Ajouter un aliment" with its [icon]. */
@Composable
internal fun LeafPillButton(text: String, modifier: Modifier = Modifier, icon: Int? = null, onClick: () -> Unit) {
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
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            icon?.let { PnIcon(it, tint = PnColor.InkOnInverse, size = 20.dp) }
            Text(text, color = PnColor.InkOnInverse, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
        }
    }
}
