// SPDX-License-Identifier: MPL-2.0
package org.pocketnutrition.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.pocketnutrition.R
import org.pocketnutrition.core.design.PnRadius
import org.pocketnutrition.core.design.PnRole
import org.pocketnutrition.core.parseQuickAddKcal

// The add screen's header and search field: the back arrow (or dish mode's "Annuler"), the slot as the title,
// the "⋮" menu, and the field with its clear button. As iOS `MealBuilderView` (toolbar) and
// `MealBuilderView+Search`.

/**
 * "←" · "Déjeuner ⌄" · "⋮"; in dish mode "✕" ("Annuler") and the dish's title only. In meal mode every add is
 * already in the journal, so the arrow ("Fermer") closes and discards nothing; dish mode
 * still cancels a draft. The time is never shown (decision 13): the title switches the slot the screen shows.
 */
@Composable
internal fun AddHeader(
    state: AddScreenState,
    onClose: () -> Unit,
    canSaveDish: Boolean,
    onQuickAdd: () -> Unit,
    onSaveDish: () -> Unit,
) {
    val colors = pnHeaderColors
    Row(
        modifier = Modifier.fillMaxWidth().padding(start = 4.dp, end = 4.dp, top = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (state.mode.isDish) {
            IconButton(onClick = onClose) {
                PnIcon(R.drawable.ic_close, tint = colors.foreground, size = 26.dp, contentDescription = Strings.active.searchCancel)
            }
        } else {
            IconButton(onClick = onClose, modifier = Modifier.semantics { contentDescription = Strings.active.addScreenClose }) {
                PnIcon(R.drawable.ic_chevron_right, tint = colors.foreground, modifier = Modifier.rotate(180f), size = 26.dp)
            }
        }
        Box(modifier = Modifier.weight(1f).padding(start = 8.dp)) {
            if (state.mode.isDish) {
                Text(
                    state.dishTitle,
                    color = colors.foreground,
                    fontFamily = FontFamily.Serif,
                    fontSize = 26.sp,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(vertical = 4.dp).semantics { heading() },
                )
            } else {
                MealSlotControl(slot = state.slot, onPickSlot = state::chooseSlot)
            }
        }
        // Dish mode has nothing to put there: no quick add, and the screen already saves a dish.
        if (!state.mode.isDish) ScreenMenu(canSaveDish, onQuickAdd, onSaveDish)
    }
}

/** "⋮": Saisie rapide (typing "350" in the field also works) and Enregistrer comme plat (the slot's foods). */
@Composable
private fun ScreenMenu(canSaveDish: Boolean, onQuickAdd: () -> Unit, onSaveDish: () -> Unit) {
    val strings = Strings.active
    var expanded by remember { mutableStateOf(false) }
    Box {
        IconButton(onClick = { expanded = true }) {
            PnIcon(R.drawable.ic_more_vert, tint = pnHeaderColors.foreground, size = 26.dp, contentDescription = strings.mealBuilderMenuA11y)
        }
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }, containerColor = pnTheme.cardBackground) {
            DropdownMenuItem(
                text = { Text(strings.addScreenMenuQuickAdd, color = pnTheme.foreground) },
                leadingIcon = { PnIcon(R.drawable.ic_bolt_fill, tint = pnTheme.foregroundSoft) },
                onClick = {
                    expanded = false
                    onQuickAdd()
                },
            )
            DropdownMenuItem(
                text = { Text(strings.slotMenuSaveAsDish) },
                leadingIcon = { PnIcon(R.drawable.ic_download, tint = pnTheme.foregroundSoft) },
                enabled = canSaveDish,
                onClick = {
                    expanded = false
                    onSaveDish()
                },
            )
        }
    }
}

/** Dish mode, leaving with foods not saved: "Abandonner ce plat ?". */
@Composable
internal fun DishDiscardDialog(onDiscard: () -> Unit, onKeep: () -> Unit) {
    val strings = Strings.active
    AlertDialog(
        onDismissRequest = onKeep,
        title = { Text(strings.addScreenDishDiscardTitle, color = pnTheme.foreground) },
        text = { Text(strings.addScreenDishDiscardBody, color = pnTheme.foregroundSoft) },
        confirmButton = {
            TextButton(onClick = onDiscard) { Text(strings.addScreenDishDiscardConfirm, color = pnTheme.danger) }
        },
        dismissButton = {
            TextButton(onClick = onKeep) { Text(strings.addScreenDishDiscardKeep, color = pnTheme.tint) }
        },
        containerColor = pnTheme.cardBackground,
    )
}

/**
 * Puts the keyboard away and blurs the search field: a filter pill, a row's "+", a scroll of the
 * results and the keyboard's search key all mean "let me see the list", and on a small phone the keyboard hides
 * most of it. The query stays; a tap in the field brings the keyboard back. As iOS `isQueryFocused = false`.
 */
@Composable
internal fun rememberHideKeyboard(): () -> Unit {
    val focusManager = LocalFocusManager.current
    val keyboard = LocalSoftwareKeyboardController.current
    return remember(focusManager, keyboard) {
        {
            focusManager.clearFocus()
            keyboard?.hide()
        }
    }
}

/**
 * The search field, rendered from the design system's `input` role: white, the edge of a card on the ground
 * ([pnCard]: it sits on the ground, not in a card), the brand-green border once focused (`semantic-map.json` keeps green, not the carrot ring, for inputs), and an
 * explicit `InkSoft` placeholder (6.12:1) rather than a platform default. Pill-shaped, as the Android
 * mockup draws it.
 *
 * Inside it: a spinner while a search is in flight, and the clear button once something is typed. No
 * microphone: it did what the "Dicter" tile does and read as "dictate my search", which the
 * keyboard's own dictation already does.
 *
 * STILL SHORT OF WCAG 1.4.11 where a card's edge is the hairline, recorded rather than papered over: `ink.line`,
 * 14% ink, is 1.23:1 on paper. Closing that needs a stronger line token in `pocket-nutrition-design`.
 */
@Composable
internal fun SearchField(
    value: String,
    onValueChange: (String) -> Unit,
    isSearching: Boolean,
    onFocused: () -> Unit,
    modifier: Modifier = Modifier,
    /** A new value gives the field the keyboard. */
    focusRequest: Int = 0,
) {
    val focusRequester = remember { FocusRequester() }
    LaunchedEffect(focusRequest) { if (focusRequest > 0) focusRequester.requestFocus() }
    val strings = Strings.active
    val hideKeyboard = rememberHideKeyboard()
    val interactionSource = remember { MutableInteractionSource() }
    val focused by interactionSource.collectIsFocusedAsState()
    LaunchedEffect(focused) { if (focused) onFocused() }
    val shape = RoundedCornerShape(PnRadius.Pill)
    val theme = LocalPnTheme.current
    Row(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 52.dp)
            // On the ground, so a card: the theme's edge and shadow; the leaf border once focused, as any input.
            .pnCard(
                theme = theme,
                shape = shape,
                fill = theme.cardBackground,
                border = if (focused) BorderStroke(1.5.dp, PnRole.InputFocusBorderColor) else BorderStroke(1.dp, theme.fieldBorder),
            )
            .padding(start = 16.dp, end = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        PnIcon(R.drawable.ic_search, tint = theme.foregroundSoft, size = 22.dp)
        BasicTextField(
            value = value,
            onValueChange = onValueChange,
            singleLine = true,
            // The keyboard's search key only puts the keyboard away: the search already follows the text.
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
            keyboardActions = KeyboardActions(onSearch = { hideKeyboard() }),
            textStyle = TextStyle(color = theme.foreground, fontSize = 16.sp),
            cursorBrush = SolidColor(PnRole.InputFocusBorderColor),
            interactionSource = interactionSource,
            modifier = Modifier.weight(1f).focusRequester(focusRequester).padding(vertical = 14.dp),
            decorationBox = { inner ->
                Box {
                    if (value.isEmpty()) Text(strings.searchPlaceholder, color = theme.foregroundSoft, fontSize = 16.sp, maxLines = 1)
                    inner()
                }
            },
        )
        if (isSearching) CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = theme.foregroundSoft)
        if (value.isNotBlank()) {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(CircleShape)
                    .clickable(role = Role.Button, onClick = { onValueChange("") })
                    .semantics { contentDescription = strings.addScreenClearSearchA11y },
                contentAlignment = Alignment.Center,
            ) {
                PnIcon(R.drawable.ic_cancel_fill, tint = theme.foregroundSoft, size = 20.dp)
            }
        }
    }
}

/**
 * "Saisie rapide": an energy figure with no food behind it, for the times a food cannot be found. The same
 * bounds as typing "350" in the search field ([parseQuickAddKcal], 1 to 5000).
 */
@Composable
internal fun QuickAddDialog(onAdd: (Int) -> Unit, onDismiss: () -> Unit) {
    val strings = Strings.active
    var text by remember { mutableStateOf("") }
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { focus.requestFocus() }
    val kcal = parseQuickAddKcal(text)
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(strings.addScreenMenuQuickAdd, color = pnTheme.foreground) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = text,
                    onValueChange = { text = it },
                    label = { Text(strings.addScreenQuickAddField) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.focusRequester(focus),
                )
                Text(strings.quickAddNote, color = pnTheme.foregroundSoft, fontSize = 13.sp)
            }
        },
        confirmButton = {
            TextButton(onClick = { kcal?.let(onAdd) }, enabled = kcal != null) {
                Text(strings.feedbackAdd, color = if (kcal != null) pnTheme.tint else pnTheme.foregroundSoft)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(strings.searchCancel, color = pnTheme.foregroundSoft) }
        },
        containerColor = pnTheme.cardBackground,
    )
}
