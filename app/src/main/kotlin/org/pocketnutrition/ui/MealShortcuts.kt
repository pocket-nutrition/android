// SPDX-License-Identifier: MPL-2.0
package org.pocketnutrition.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.pocketnutrition.api.LanguageSettings
import org.pocketnutrition.core.NutrientSum
import org.pocketnutrition.core.formatKcal
import org.pocketnutrition.R
import org.pocketnutrition.core.MealSlot
import org.pocketnutrition.core.design.PnColor
import org.pocketnutrition.core.roundHalfUp
import org.pocketnutrition.model.MealItem
import org.pocketnutrition.model.suggestedDishName

// The add screen's meal-logging pieces: its title (the slot), a dish's group header and a quick-add row in
// the tray, and the save-as-dish dialog. Mirrors iOS `MealShortcutsViews.swift`.

private const val MAX_SERVINGS = 12

/**
 * The add screen's title (meal-logging topic 3, decision 13): "Déjeuner ⌄", the slot only. The caller decides
 * what another slot does to the meal's time ([AddScreenState.chooseSlot]); the time is never shown. As iOS
 * `slotControl`.
 */
@Composable
fun MealSlotControl(slot: MealSlot, onPickSlot: (MealSlot) -> Unit) {
    val strings = Strings.active
    var expanded by remember { mutableStateOf(false) }
    Box {
        Row(
            modifier = Modifier
                .clickable(onClickLabel = strings.journalDaySlotPickerHint) { expanded = true }
                .padding(vertical = 4.dp)
                .semantics(mergeDescendants = true) { contentDescription = strings.journalDaySlotPickerA11y(strings.mealSlotName(slot)) },
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text(
                text = strings.mealSlotName(slot),
                color = pnHeaderColors.foreground,
                fontFamily = FontFamily.Serif,
                fontSize = 26.sp,
                fontWeight = FontWeight.Medium,
            )
            PnIcon(R.drawable.ic_expand_more, tint = pnHeaderColors.accent, size = 24.dp)
        }
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }, containerColor = pnTheme.cardBackground) {
            MealSlot.inDayOrder.forEach { candidate ->
                DropdownMenuItem(
                    text = { Text(strings.mealSlotName(candidate), color = pnTheme.foreground) },
                    trailingIcon = if (candidate == slot) ({ PnIcon(R.drawable.ic_check, tint = pnTheme.tint) }) else null,
                    onClick = {
                        expanded = false
                        onPickSlot(candidate)
                    },
                )
            }
        }
    }
}

/** A quick-add row in the tray: an energy figure typed by the person, with no ingredient behind it. */
@Composable
fun QuickAddMealRow(kcal: Double, onRemove: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(start = 16.dp, end = 6.dp, top = 4.dp, bottom = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        PnIcon(R.drawable.ic_bolt_fill, tint = pnTheme.foregroundSoft, size = 14.dp)
        Text("${roundHalfUp(kcal)} kcal", color = pnTheme.foreground, fontSize = 14.sp, fontWeight = FontWeight.Medium)
        Text(Strings.active.quickAddNote, color = pnTheme.foregroundSoft, fontSize = 12.sp, modifier = Modifier.weight(1f))
        TextButton(onClick = onRemove) {
            Text(Strings.active.mealBuilderRemove, color = pnTheme.foregroundSoft, fontSize = 12.sp)
        }
    }
}

/** Portion steps offered on a dish applied to the meal. */
private val DISH_PART_STEPS = listOf(0.5, 1.0, 1.5, 2.0)

private fun partLabel(step: Double): String = when (step) {
    0.5 -> "½"
    1.5 -> "1½"
    else -> step.toInt().toString()
}

/**
 * The head of a dish applied to the meal, in the tray: its name and energy, the portion chips that rescale
 * every ingredient at once, and (folded) the names of its ingredients. Tapping it shows or hides the
 * ingredient rows, which stay editable.
 */
@Composable
fun DishGroupHeader(
    name: String,
    summary: String,
    /** The sum of its rows' answers; null while the meal's answer is pending. */
    kcal: NutrientSum?,
    servings: Int,
    parts: Double,
    isExpanded: Boolean,
    onToggle: () -> Unit,
    onParts: (Double) -> Unit,
    onRemove: () -> Unit,
) {
    val theme = LocalPnTheme.current
    Column(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().clickable(onClick = onToggle),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            PnIcon(if (isExpanded) R.drawable.ic_expand_more else R.drawable.ic_chevron_right, tint = theme.foregroundSoft, size = 16.dp)
            Text(
                name,
                color = theme.foreground,
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.weight(1f),
            )
            kcal?.let { Text(formatKcal(it.rounded, LanguageSettings.effective, it.minimum), color = theme.foreground, fontSize = 15.sp, fontWeight = FontWeight.SemiBold) }
            TextButton(onClick = onRemove) {
                Text(Strings.active.mealBuilderRemove, color = theme.foregroundSoft, fontSize = 12.sp)
            }
        }
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            DISH_PART_STEPS.forEach { step ->
                val selected = step == parts
                Text(
                    partLabel(step),
                    color = if (selected) theme.tint else theme.foreground,
                    fontSize = 13.sp,
                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                    modifier = Modifier
                        .background(
                            if (selected) PnColor.BrandLeaf.copy(alpha = 0.18f) else theme.screenGround,
                            RoundedCornerShape(50),
                        )
                        .clickable { onParts(step) }
                        .padding(horizontal = 10.dp, vertical = 5.dp),
                )
            }
            Text(Strings.active.dishPartsUnit(servings), color = theme.foregroundSoft, fontSize = 12.sp)
        }
        if (!isExpanded) {
            Text(summary, color = theme.foregroundSoft, fontSize = 12.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
        }
    }
}

/**
 * Names a meal and saves it as a dish. The name is suggested from the main ingredients; "makes N
 * portions" is what lets a batch (a gratin for 4) be applied a quarter at a time later.
 */
@Composable
fun SaveDishDialog(items: List<MealItem>, onSave: (name: String, servings: Int) -> Unit, onDismiss: () -> Unit) {
    val strings = Strings.active
    var name by remember { mutableStateOf(suggestedDishName(items)) }
    var servings by remember { mutableIntStateOf(1) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(strings.slotMenuSaveAsDish, color = pnTheme.foreground) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text(strings.dishNameField) },
                    singleLine = true,
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(strings.dishServings(servings), color = pnTheme.foreground, fontSize = 14.sp, modifier = Modifier.weight(1f))
                    TextButton(onClick = { servings = (servings - 1).coerceAtLeast(1) }, enabled = servings > 1) {
                        PnIcon(R.drawable.ic_remove, tint = if (servings > 1) pnTheme.tint else pnTheme.foregroundSoft.copy(alpha = 0.4f), contentDescription = strings.portionDecrease)
                    }
                    TextButton(onClick = { servings = (servings + 1).coerceAtMost(MAX_SERVINGS) }, enabled = servings < MAX_SERVINGS) {
                        PnIcon(R.drawable.ic_add, tint = if (servings < MAX_SERVINGS) pnTheme.tint else pnTheme.foregroundSoft.copy(alpha = 0.4f), contentDescription = strings.portionIncrease)
                    }
                }
                Text(
                    items.filterNot { it.isQuickAdd }.joinToString(" · ") { it.label },
                    color = pnTheme.foregroundSoft,
                    fontSize = 12.sp,
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    onSave(name, servings)
                    onDismiss()
                },
                enabled = name.isNotBlank(),
            ) { Text(strings.dishSave, color = pnTheme.tint) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(strings.searchCancel, color = pnTheme.foregroundSoft) }
        },
        containerColor = pnTheme.cardBackground,
    )
}
