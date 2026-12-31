// SPDX-License-Identifier: MPL-2.0
package org.pocketnutrition.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.pocketnutrition.R
import org.pocketnutrition.core.MealIngredient
import org.pocketnutrition.core.design.PnRadius

// The portion ladder's weight row pieces (`PortionLadder`): the typed weight, and the add screen strip's "OK".

/** The weight as the field writes it: "200", or "12.5" for a fraction. */
private fun quantityText(quantity: Double): String =
    if (quantity % 1.0 == 0.0) quantity.toInt().toString() else quantity.toString()

/**
 * The editable weight: a large bold number, the unit, and a pencil saying it is typed, not only stepped. A tap
 * brings the number keyboard with the value selected, so typing replaces it rather than adding digits to it;
 * the keyboard's ✓ ends the typing, every keystroke being saved already.
 */
@Composable
internal fun WeightField(
    row: MealIngredient,
    onChange: (MealIngredient) -> Unit,
    onTypingChange: (Boolean) -> Unit,
    onDone: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val theme = LocalPnTheme.current
    var field by remember { mutableStateOf(TextFieldValue(quantityText(row.quantity))) }
    var isFocused by remember { mutableStateOf(false) }
    // The weight changed elsewhere (a quick button, a step, a method change): the field follows. A field emptied
    // or half typed ("" or "2,") while focused is left as it is, the row keeping its last number meanwhile.
    val typed = field.text.replace(',', '.').toDoubleOrNull()
    val shown = if (typed == row.quantity || (isFocused && typed == null)) {
        field
    } else {
        quantityText(row.quantity).let { TextFieldValue(it, selection = TextRange(it.length)) }
    }
    val current by rememberUpdatedState(shown)
    // Selected once the focus has landed: the tap that brought it places the cursor first, in the same gesture.
    LaunchedEffect(isFocused) {
        if (isFocused) field = current.copy(selection = TextRange(0, current.text.length))
    }
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
        modifier = modifier
            .background(theme.surfaceSoft, RoundedCornerShape(PnRadius.Default))
            .border(1.dp, theme.hairline, RoundedCornerShape(PnRadius.Default))
            .padding(vertical = 10.dp),
    ) {
        TextField(
            value = shown,
            onValueChange = { next ->
                field = next
                next.text.replace(',', '.').toDoubleOrNull()?.let {
                    // Typing a weight directly takes the row off the ladder, which is what portionFactor 0
                    // means. Leaving it at 1 would make applyMethodChange recompute from the base portion on
                    // the next method change and silently discard what was typed — the case `a zero portion
                    // factor does not recompute from the base`.
                    if (it != row.quantity) onChange(row.copy(quantity = it, portionFactor = 0.0))
                }
            },
            singleLine = true,
            textStyle = TextStyle(
                textAlign = TextAlign.End,
                color = theme.foreground,
                fontSize = 22.sp,
                fontWeight = FontWeight.Bold,
            ),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal, imeAction = ImeAction.Done),
            keyboardActions = KeyboardActions(onDone = { onDone() }),
            // No explicit colours beyond textStyle: PocketNutritionTheme maps the tokens onto Material3's slots,
            // so overriding the container here would be a second source of truth for the same colour.
            modifier = Modifier
                .weight(1f, fill = false)
                .onFocusChanged {
                    if (it.isFocused != isFocused) {
                        isFocused = it.isFocused
                        onTypingChange(it.isFocused)
                    }
                },
        )
        Text(
            text = if (row.displayUnit == "ml") "mL" else "g",
            color = theme.foregroundSoft,
            fontSize = 17.sp,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(start = 6.dp),
        )
        // iOS's pencil: the value is typed, not only stepped.
        PnIcon(R.drawable.ic_edit, tint = theme.foregroundSoft, size = 14.dp, modifier = Modifier.padding(start = 4.dp))
    }
}

/** The strip's "OK" right of the field while typing: ends the typing, as the keyboard's ✓ does. */
@Composable
internal fun DoneButton(onClick: () -> Unit) {
    val theme = LocalPnTheme.current
    val shape = RoundedCornerShape(PnRadius.Pill)
    Box(
        modifier = Modifier
            .heightIn(min = 48.dp)
            .clip(shape)
            .background(theme.actionBackground, shape)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 20.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(Strings.active.rowConfirm, color = theme.actionForeground, fontSize = 16.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
    }
}
