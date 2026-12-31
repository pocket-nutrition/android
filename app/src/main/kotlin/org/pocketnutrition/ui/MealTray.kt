// SPDX-License-Identifier: MPL-2.0
package org.pocketnutrition.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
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
import org.pocketnutrition.api.LanguageSettings
import org.pocketnutrition.core.formatWhole
import org.pocketnutrition.model.MacroSums
import org.pocketnutrition.R
import org.pocketnutrition.core.MealTray
import org.pocketnutrition.core.design.PnColor
import org.pocketnutrition.core.design.PnRadius
import org.pocketnutrition.model.BuilderEntry
import org.pocketnutrition.model.isQuickAddRow

// The dish in progress, in a tray at the bottom of the add screen in dish mode (meal-logging step 6). As iOS
// `MealBuilderView+Tray`. Meal mode has no draft: its tray is the slot itself (`SlotTray`).
//
// Collapsed: "Gratin · 2 aliments ⌃", the live kcal and P/G/L, and "Enregistrer le plat". Pulled up (a tap on
// the summary, or dragging it up): the dish's title, its rows with their kcal, one open at a time with its
// cooking pill, portion ladder and "OK", the applied dishes with their ½ · 1 · 1½ · 2, then the total and
// "Enregistrer le plat". The open/closed rules are core's [MealTray].

/** How far a drag must go before it pulls the tray up or pushes it down. */
internal const val DRAG_THRESHOLD_PX = 40f

/** The pulled-up tray's share of the screen's height, as in the mockup. */
internal const val EXPANDED_HEIGHT_FRACTION = 0.86f

@Composable
internal fun CollapsedTray(state: AddScreenState, onSave: () -> Unit, modifier: Modifier = Modifier) {
    val strings = Strings.active
    val shape = RoundedCornerShape(topStart = 22.dp, topEnd = 22.dp)
    Column(
        modifier = modifier
            .fillMaxWidth()
            .shadow(12.dp, shape, clip = false)
            .background(pnTheme.cardBackground, shape)
            .pointerInput(Unit) {
                var dragged = 0f
                detectVerticalDragGestures(
                    onDragStart = { dragged = 0f },
                    onDragEnd = { if (dragged < -DRAG_THRESHOLD_PX) state.tray = state.tray.expand(state.items.size) },
                ) { _, amount -> dragged += amount }
            }
            .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Bottom + WindowInsetsSides.Horizontal))
            .padding(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        TrayHandle()
        TrayError(state)
        val expand = { state.tray = state.tray.expand(state.items.size) }
        // The summary line has the tray's whole width, above the figure and the button: beside "Enregistrer le
        // plat" on a 360 dp phone it was cut to "N… · 1 aliment", and the grams broke over two lines.
        Column(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(PnRadius.Small))
                    .clickable(role = Role.Button, onClickLabel = strings.addScreenTrayExpandA11y, onClick = expand)
                    .semantics(mergeDescendants = true) {}
                    .padding(vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                // A long dish name gives way before the count and the chevron do.
                Text(
                    state.dishTitle,
                    color = pnTheme.foregroundSoft,
                    fontSize = 14.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false),
                )
                Text("· " + strings.addScreenTrayFoods(state.items.size), color = pnTheme.foregroundSoft, fontSize = 14.sp, maxLines = 1, softWrap = false)
                PnIcon(R.drawable.ic_expand_less, tint = pnTheme.foregroundSoft, size = 20.dp)
            }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(PnRadius.Small))
                        .clickable(role = Role.Button, onClickLabel = strings.addScreenTrayExpandA11y, onClick = expand),
                ) {
                    TotalFigure(state)
                }
                SaveButton(state, onSave)
            }
        }
    }
}

/** The pulled-up tray, over the whole screen with a scrim; a tap on the scrim pushes it back down. */
@Composable
internal fun ExpandedTray(
    state: AddScreenState,
    vaultSetup: @Composable (onClose: () -> Unit) -> Unit,
    onSave: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val theme = LocalPnTheme.current
    val strings = Strings.active
    val collapse = { state.tray = state.tray.collapse() }
    Box(modifier = modifier.fillMaxSize()) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(theme.scrim)
                .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = collapse)
                .clearAndSetSemantics {},
        )
        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .fillMaxHeight(EXPANDED_HEIGHT_FRACTION)
                .background(theme.sheetGround, RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp))
                // Taps inside the sheet are its own, never the scrim's.
                .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = {})
                .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal)),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .pointerInput(Unit) {
                        var dragged = 0f
                        detectVerticalDragGestures(
                            onDragStart = { dragged = 0f },
                            onDragEnd = { if (dragged > DRAG_THRESHOLD_PX) collapse() },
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
                            color = theme.foreground,
                            fontFamily = FontFamily.Serif,
                            fontSize = 28.sp,
                            modifier = Modifier.semantics { heading() },
                        )
                        Text(strings.addScreenTrayFoods(state.items.size), color = theme.foregroundSoft, fontSize = 15.sp)
                    }
                    TextButton(onClick = collapse) {
                        Text(strings.addScreenTrayCollapse, color = theme.accent, fontSize = 16.sp, fontWeight = FontWeight.Medium)
                    }
                }
            }
            // The rows take what they need, scrolling past the sheet's height; the total stays at the bottom.
            Box(modifier = Modifier.weight(1f).padding(horizontal = 16.dp)) { TrayRows(state, vaultSetup) }
            if (state.isEditingWeight) {
                // The keyboard is up: the rows end above it, with nothing in between.
                Box(Modifier.windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Bottom)))
            } else {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(theme.cardBackground)
                        .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Bottom))
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    TrayError(state)
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        // A dish is not a meal: its figure stands alone, as on iOS.
                        Box(modifier = Modifier.weight(1f).semantics(mergeDescendants = true) {}) {
                            TotalFigure(state)
                        }
                        SaveButton(state, onSave)
                    }
                }
            }
        }
    }
}

/** The drag handle, a short capsule; TalkBack uses the summary and "Réduire" instead. */
@Composable
internal fun TrayHandle() {
    Box(
        Modifier
            .size(width = 36.dp, height = 5.dp)
            .background(pnTheme.hairline, RoundedCornerShape(PnRadius.Pill))
            .clearAndSetSemantics {},
    )
}

/**
 * "583 kcal" in the serif, then "P 37 g · G 78 g · L 14 g" in whole grams, as the Journal writes a meal; a
 * spinner while the total is refreshed. Unknown rather than 0 when not one row could be computed, and no
 * macros for a meal of quick adds only (typed energy, unknown macros, not zero grams).
 */
@Composable
private fun TotalFigure(state: AddScreenState) {
    val strings = Strings.active
    val results = state.results
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            when {
                hasNoCountableResult(results) ->
                    Text(strings.resultsTotalUnknown, color = pnTheme.foregroundSoft, fontSize = 22.sp, fontWeight = FontWeight.SemiBold)
                results == null -> CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp, color = pnTheme.foregroundSoft)
                else -> {
                    val energy = MacroSums.of(results).energyKcal
                    Text(
                        formatWhole(energy.rounded, LanguageSettings.effective, energy.minimum),
                        color = pnTheme.foreground,
                        fontFamily = FontFamily.Serif,
                        fontSize = 32.sp,
                        style = LocalTextStyle.current.copy(fontFeatureSettings = "tnum"),
                    )
                    Text("kcal", color = pnTheme.foreground, fontSize = 15.sp, fontWeight = FontWeight.Medium, modifier = Modifier.padding(bottom = 5.dp))
                    if (state.isComputingTotals) {
                        CircularProgressIndicator(
                            modifier = Modifier.padding(bottom = 7.dp).size(12.dp),
                            strokeWidth = 1.5.dp,
                            color = pnTheme.foregroundSoft,
                        )
                    }
                }
            }
        }
        if (results != null && !hasNoCountableResult(results) && state.items.any { !it.isQuickAddRow }) {
            val totals = MacroSums.of(results)
            Text(
                macroSummaryText(totals.proteinG, totals.carbohydratesG, totals.fatG, LanguageSettings.effective),
                color = pnTheme.foregroundSoft,
                // iOS's caption size: at 13 sp the line broke beside "Enregistrer le plat" on a 360 dp phone.
                fontSize = 12.sp,
            )
        }
    }
}

/** "Enregistrer le plat": nothing to save before the first total lands, and nothing to save twice. */
@Composable
private fun SaveButton(state: AddScreenState, onSave: () -> Unit) {
    TrayButton(
        Strings.active.addScreenSaveDish,
        onClick = onSave,
        enabled = state.results != null && !state.hasSaved,
        modifier = Modifier.widthIn(min = 150.dp),
    )
}

/**
 * The collapsed tray's filled pill: "Enregistrer le plat" in dish mode, "Terminé" in meal mode. Sized to its label
 * and never squeezed: in a [Row] it is measured before the weighted figure beside it.
 */
@Composable
internal fun TrayButton(label: String, onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true) {
    val theme = LocalPnTheme.current
    val shape = RoundedCornerShape(PnRadius.Pill)
    Box(
        modifier = modifier
            .heightIn(min = 54.dp)
            .clip(shape)
            .background(if (enabled) theme.actionBackground else theme.surfaceSoft, shape)
            .then(if (enabled) Modifier else Modifier.border(1.dp, theme.hairline, shape))
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .padding(horizontal = 24.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            label,
            color = if (enabled) theme.actionForeground else theme.foregroundSoft,
            fontSize = 17.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            softWrap = false,
        )
    }
}

/** A failed total, with "Réessayer". */
@Composable
private fun TrayError(state: AddScreenState) {
    val message = state.errorMessage ?: return
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(pnTheme.badSoft, RoundedCornerShape(PnRadius.Small))
            .padding(start = 12.dp, end = 4.dp, top = 2.dp, bottom = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(Strings.active.errorsPrefix(message), color = pnTheme.onBadSoft, fontSize = 13.sp, modifier = Modifier.weight(1f))
        TextButton(onClick = { state.totalsAttempt++ }) {
            Text(Strings.active.errorsRetry, color = pnTheme.tint, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
        }
    }
}

/** The meal's rows on one card: each dish's head just before its rows, a folded dish hiding them. */
@Composable
private fun TrayRows(state: AddScreenState, vaultSetup: @Composable (onClose: () -> Unit) -> Unit, modifier: Modifier = Modifier) {
    val theme = LocalPnTheme.current
    val shape = RoundedCornerShape(PnRadius.Default)
    val dishes = state.dishes
    val entries = dishes.entries
    LazyColumn(
        modifier = modifier
            .fillMaxWidth()
            .pnCard(theme, shape, clipsContent = true),
    ) {
        items(entries, key = { it.key }) { entry ->
            if (entry != entries.first()) HorizontalDivider(color = theme.hairline, thickness = 1.dp, modifier = Modifier.padding(start = 16.dp))
            when (entry) {
                is BuilderEntry.Group -> DishGroupHeader(
                    name = entry.group.name,
                    summary = dishes.members(entry.group).joinToString(" · ") { it.label },
                    kcal = state.groupKcal(entry.group),
                    servings = entry.group.servings,
                    parts = entry.group.parts,
                    isExpanded = dishes.isExpanded(entry.group),
                    onToggle = { dishes.toggle(entry.group) },
                    onParts = { dishes.setParts(entry.group, it) },
                    onRemove = { state.removeGroup(entry.group) },
                )
                is BuilderEntry.Row -> state.items.firstOrNull { it.id == entry.rowId }?.let { item ->
                    if (item.isQuickAddRow) {
                        QuickAddMealRow(kcal = item.quantity, onRemove = { state.remove(item.id) })
                    } else {
                        MealItemRow(
                            item = item,
                            isUnavailable = state.isUnavailable(item),
                            isIncomplete = state.isRowIncomplete(item.id),
                            kcal = state.rowKcal(item.id),
                            isExpanded = state.tray.openRow == item.id,
                            onToggleExpand = { state.tray = state.tray.tapRow(item.id) },
                            onConfirm = { state.tray = state.tray.confirmRow() },
                            // By id rather than index: a dish's head shifts the list's positions.
                            onChange = { changed ->
                                val index = state.items.indexOfFirst { it.id == item.id }
                                if (index >= 0) state.items[index] = changed
                            },
                            onRemove = { state.remove(item.id) },
                            onEditingWeightChange = { state.isEditingWeight = it },
                            vaultSetup = vaultSetup,
                        )
                    }
                }
            }
        }
    }
}

/** Whether the dish tray shows at all: a dish with rows. */
internal val AddScreenState.showsTray: Boolean get() = MealTray.isShown(items.size)
