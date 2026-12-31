// SPDX-License-Identifier: MPL-2.0
package org.pocketnutrition.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import org.pocketnutrition.core.UNKNOWN_FIGURE
import org.pocketnutrition.R
import org.pocketnutrition.api.LanguageSettings
import org.pocketnutrition.core.MealIngredient
import org.pocketnutrition.core.applyMethodChange
import org.pocketnutrition.core.design.PnCooking
import org.pocketnutrition.core.design.PnRadius
import org.pocketnutrition.core.formatNumber
import org.pocketnutrition.core.resolveYield
import org.pocketnutrition.core.roundHalfUp
import org.pocketnutrition.core.switchMeasuredState

// One food of the meal in the pulled-up tray, with its cooking sheet and the "OK" that closes it. Moved out
// of the add screen's file. As iOS `MealIngredientRow`.

/**
 * One row of the meal in the pulled-up tray: collapsed to a name, "130 g · rôti" and its kcal until tapped
 * open, then the cooking pill, the full portion ladder, "Signaler" and "Retirer", and "OK". The method
 * picker and weighed-state toggle live in a bottom sheet opened from the pill, below.
 *
 * THE ACCORDION MATCHES THE SANDBOX (`docs/SPECIFICATION.md` §7.6-7.8), which this row used not to:
 * every ingredient used to show its full portion ladder at once, so composing a five-item meal meant
 * scrolling past five stepper rows to reach the sixth ingredient. Expanding is the tray's `openRow`
 * ([org.pocketnutrition.core.MealTray]), not local state, because only one row may be open at a time, same
 * as the sandbox's `expandedId`.
 *
 * THE METHOD CHIPS ARE ALSO COLLAPSED, as they are in the sandbox. Seven always-visible chips cost a
 * horizontal scroller and most of the row's height to answer a question the API's `typicalState`
 * usually gets right. Collapsing them behind a pill that *states the current answer* trades one tap for
 * the room the weighed-state toggle needs, and that toggle matters far more.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun MealItemRow(
    item: MealIngredient,
    /** The catalogue holds no nutrient values for this row: say so rather than let it read as 0 kcal. */
    isUnavailable: Boolean,
    /** The server answered without the row's energy, protein, fat or carbohydrate: "Données incomplètes". */
    isIncomplete: Boolean,
    /**
     * The row's energy from the meal's last `POST /nutrition` answer, shown on its right. Null while the
     * answer is pending, and for an unavailable row.
     */
    kcal: Double?,
    isExpanded: Boolean,
    /** A tap on the header: opens this row (closing any other) or closes it. */
    onToggleExpand: () -> Unit,
    /** The open row's "OK": closes it, keeping what was set in it. */
    onConfirm: () -> Unit,
    onChange: (MealIngredient) -> Unit,
    onRemove: () -> Unit,
    onEditingWeightChange: (Boolean) -> Unit,
    /** The vault screen, for a report started without an account. */
    vaultSetup: @Composable (onClose: () -> Unit) -> Unit,
) {
    val theme = LocalPnTheme.current
    // Only reachable from the expanded row, same visibility rule as the sandbox's "Signaler" button
    // in IngredientCard: it belongs with the detail view, not the compact summary line.
    var reportingFeedback by remember { mutableStateOf(false) }
    val feedbackSheetState = rememberModalBottomSheetState()
    val focusManager = LocalFocusManager.current
    val keyboardController = LocalSoftwareKeyboardController.current
    // While the weight is typed, "OK" is scrolled above the keyboard, so the button that ends the typing
    // stays in sight; the ladder folds to the field meanwhile, as on iOS.
    var typingWeight by remember { mutableStateOf(false) }
    val confirmInView = remember { BringIntoViewRequester() }
    LaunchedEffect(typingWeight) {
        if (typingWeight) {
            delay(KEYBOARD_SETTLE_MS)
            confirmInView.bringIntoView()
        }
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            // The open row on the soft surface, as in the mockup: the rows share the tray's one white card.
            .background(if (isExpanded) theme.surfaceSoft else theme.cardBackground)
            // Only the closed row opens on a tap anywhere; an open row closes from its header or its
            // "OK", so a finger missing a stepper does not fold it away.
            .then(
                if (isExpanded) Modifier
                else Modifier
                    .clickable(role = Role.Button, onClick = onToggleExpand)
                    .semantics { stateDescription = Strings.active.rowCollapsed },
            )
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        if (isExpanded) {
            // The name and an up chevron, then the cooking pill on its own line, the ladder, "Signaler"
            // and "Retirer", and "OK" — as on iOS and in the validated mockup. The name line is the
            // header: tapping it closes the row, and a screen reader hears "Déplié". The chevron is
            // drawn, not a button of its own. An open row keeps an explicit "Retirer": collapsed rows
            // delete via MealBuilderScreen's LazyColumn item, but an open row is no longer one line.
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .clickable(role = Role.Button, onClick = onToggleExpand)
                    .semantics { stateDescription = Strings.active.rowExpanded },
            ) {
                Text(
                    text = item.label,
                    color = theme.foreground,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.weight(1f),
                )
                KcalText(kcal.takeUnless { isUnavailable }, isIncomplete, FontWeight.SemiBold)
                PnIcon(R.drawable.ic_expand_less, tint = theme.foreground, size = 22.dp, modifier = Modifier.padding(start = 10.dp))
            }
            CookingMethodControl(item = item, onChange = onChange)
            if (isUnavailable) UnavailableNote() else if (isIncomplete) IncompleteNote()

            PortionLadder(
                row = item,
                onChange = onChange,
                onEditingWeightChange = {
                    typingWeight = it
                    onEditingWeightChange(it)
                },
            )

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                TextButton(onClick = { reportingFeedback = true }) {
                    PnIcon(R.drawable.ic_flag, tint = theme.foregroundSoft, size = 14.dp, modifier = Modifier.padding(end = 4.dp))
                    Text(Strings.active.ingredientCardReport, color = theme.foregroundSoft, fontSize = 12.sp)
                }
                TextButton(onClick = onRemove) {
                    Text(Strings.active.mealBuilderRemove, color = theme.foregroundSoft, fontSize = 12.sp)
                }
            }

            // "OK" at the bottom of the open row (proposals/meal-logging.md, topic 3, "Closing an open
            // row"): closes the row and, when the weight is being typed, the keyboard too. It saves
            // nothing: the row's values are already the meal's.
            RowConfirmButton(
                modifier = Modifier.bringIntoViewRequester(confirmInView),
                onClick = {
                    focusManager.clearFocus()
                    keyboardController?.hide()
                    onConfirm()
                },
            )
        } else {
            // "Saumon" / "130 g · rôti" / "233 kcal" ⌄, as the tray's rows are drawn (meal-logging topic 3).
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.heightIn(min = 40.dp)) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = item.label,
                        color = theme.foreground,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Medium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (isUnavailable) {
                        UnavailableNote()
                    } else {
                        Text(
                            text = trayRowDetail(item),
                            color = theme.foregroundSoft,
                            fontSize = 13.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        if (isIncomplete) IncompleteNote()
                    }
                }
                Spacer(Modifier.width(8.dp))
                KcalText(kcal.takeUnless { isUnavailable }, isIncomplete, FontWeight.Normal)
                PnIcon(R.drawable.ic_expand_more, tint = theme.foreground, size = 22.dp, modifier = Modifier.padding(start = 10.dp))
            }
        }
    }

    // The guided-correction form: pick a category, pick the specific error, fill the typed value it
    // needs, repeat, then send the pending list plus an optional free comment. Mirrors the sandbox's
    // FeedbackDialog accordion — see FEEDBACK_CATEGORIES for the taxonomy this walks.
    if (reportingFeedback) {
        PnBottomSheet(
            onDismissRequest = { reportingFeedback = false },
            sheetState = feedbackSheetState,
        ) {
            FeedbackSheetContent(item = item, vaultSetup = vaultSetup, onClose = { reportingFeedback = false })
        }
    }
}

/**
 * The cooking pill and the method sheet it opens: the tray's open row and the meal page's editor
 * both use it.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun CookingMethodControl(item: MealIngredient, onChange: (MealIngredient) -> Unit) {
    // Closed by default: the pill's whole purpose is that the row stays short until asked otherwise.
    var pickingMethod by remember { mutableStateOf(false) }
    val sheetState = rememberModalBottomSheetState()
    MethodPill(item = item, onClick = { pickingMethod = true })

    // The method picker that replaces the sandbox's drag-between-lanes, and replaces this row's own
    // former inline chip-scroller: a sheet gives the seven options and the weighed-state toggle the full
    // screen width instead of squeezing both into whatever room the row had left, and — being modal —
    // it also means only one row's picker can ever be open at a time, so opening a search or another
    // row's picker cannot leave a stale one expanded behind it.
    //
    // Selecting an option runs applyMethodChange, so the weight follows the method: switch a grillé row
    // to cru and the grams move back to the raw equivalent. That is the corpus function, vector-verified,
    // rather than arithmetic repeated here. The sheet stays open after a tap — closing it is a separate,
    // deliberate action — because the weighed-state toggle below the list is often the next thing to
    // check, and dismissing on every method tap would cost a re-open for that.
    //
    // No generic "cuit (générique)" row: Knowledge now names a specific method for every ingredient, and
    // asMealRow's own fallback defaults to "grilled" rather than that retired bucket, so an item's
    // cookingMethod is always one of PnCooking.Methods here.
    if (pickingMethod) {
        PnBottomSheet(
            onDismissRequest = { pickingMethod = false },
            sheetState = sheetState,
        ) {
            Column(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Text(
                    text = Strings.active.mealBuilderCooking,
                    color = pnTheme.foreground,
                    fontSize = 17.sp,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.padding(bottom = 6.dp),
                )

                PnCooking.Methods.forEach { method ->
                    MethodOptionRow(
                        emoji = method.emoji,
                        label = Strings.active.cookingMethod(method.id),
                        subtitle = yieldHint(item, method.id),
                        selected = method.id == item.cookingMethod,
                        onClick = { onChange(applyMethodChange(item, method.id)) },
                    )
                }

                // Whether the weight is a pre- or post-cooking measurement. The copy deck calls this
                // "the most consequential control in the UI": it is the only control in the product
                // that can be wrong by 15-40% while every screen still looks correct. Listed as two
                // rows rather than the two side-by-side pills this used to be, so it reads the same way
                // as the method list above it instead of switching shape halfway down the sheet. Hidden
                // for raw rows, where there is nothing to convert and the question has no answer, and
                // when Knowledge has no yield for the food: the grams could not be
                // converted, so offering the choice would only pretend to.
                if (item.cookingMethod != "raw" && resolveYield(item.yieldFactors, item.cookingMethod) != null) {
                    Spacer(Modifier.height(8.dp))
                    Text(Strings.active.ingredientCardWeighedLabel, color = pnTheme.foregroundSoft, fontSize = 12.sp)
                    MethodOptionRow(
                        emoji = "🌿",
                        label = Strings.active.measuredStateBeforeLong,
                        selected = item.measuredState == "raw",
                        onClick = { onChange(switchMeasuredState(item, "raw")) },
                    )
                    MethodOptionRow(
                        emoji = "🍽️",
                        label = Strings.active.measuredStateAfterLong,
                        selected = item.measuredState == "cooked",
                        onClick = { onChange(switchMeasuredState(item, "cooked")) },
                    )
                }

                Spacer(Modifier.height(12.dp))
            }
        }
    }
}

/** How long the keyboard takes to finish sliding up before "OK" is scrolled above it. */
private const val KEYBOARD_SETTLE_MS = 350L

/**
 * The open meal row's "OK", full width at its bottom, drawn as in the validated mockup: the soft "ok"
 * surface with its ink, pill-shaped like the design system's buttons. A screen reader hears
 * [Strings.ROW_CONFIRM_A11Y], which starts with the visible "OK".
 */
@Composable
private fun RowConfirmButton(modifier: Modifier = Modifier, onClick: () -> Unit) {
    val theme = LocalPnTheme.current
    val shape = RoundedCornerShape(PnRadius.Pill)
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .clip(shape)
            .background(theme.okSoft, shape)
            .clickable(role = Role.Button, onClick = onClick)
            .semantics { contentDescription = Strings.active.rowConfirmA11y },
    ) {
        Text(
            text = Strings.active.rowConfirm,
            color = theme.onOkSoft,
            fontSize = 14.sp,
            fontWeight = FontWeight.SemiBold,
        )
    }
}

/**
 * Why the weight moves when this method is chosen — "Cet aliment pèse 2,4x plus lourd une fois cuit"
 * for rice, which gains water as it boils, or the "moins lourd" counterpart for a food that loses
 * moisture, like grilled meat. Answers the question the picker itself cannot: which of these six is
 * worth tapping.
 *
 * Goes through [resolveYield], the corpus resolution [applyMethodChange] relies on, rather than
 * reading `yieldFactors` directly — so this always describes the ratio that will actually apply,
 * generic-`cooked`-key fallback included. Null rather than "1x" when Knowledge has no data at all: a
 * fabricated "no change" reads as a measured fact, and the corpus does not invent yields.
 */
private fun yieldHint(item: MealIngredient, methodId: String): String? {
    val resolved = resolveYield(item.yieldFactors, methodId) ?: return null
    val factor = resolved.factor
    if (factor == 1.0) return null
    val ratio = if (factor > 1) factor else 1 / factor
    val lang = LanguageSettings.effective
    val number = formatNumber(kotlin.math.round(ratio * 10) / 10, lang)
    // A factor borrowed from a neighbouring method reads "≈2,2x", as on iOS.
    val display = if (resolved.estimated) "≈$number" else number
    return Strings.active.yieldHint(display = display, heavier = factor > 1)
}

/**
 * One row of the sheet's method list: emoji, label, an optional yield subtitle, and a trailing check
 * mark on the current answer.
 */
@Composable
private fun MethodOptionRow(
    emoji: String,
    label: String,
    subtitle: String? = null,
    selected: Boolean,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .semantics { this.selected = selected }
            .padding(vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Text(text = emoji, fontSize = 18.sp)
        Column(modifier = Modifier.weight(1f)) {
            Text(text = label, color = pnTheme.foreground, fontSize = 15.sp)
            if (subtitle != null) {
                Text(text = subtitle, color = pnTheme.foregroundSoft, fontSize = 11.sp)
            }
        }
        if (selected) {
            PnIcon(R.drawable.ic_check, tint = pnTheme.tint)
        }
    }
}

/**
 * Copy deck `results.unavailable`, on a meal row: the food is in the meal, its nutrients are unknown.
 * In the colour iOS gives the same note.
 */
@Composable
private fun UnavailableNote() {
    IconLabel(R.drawable.ic_warning, Strings.active.resultsUnavailable, color = pnTheme.onBadSoft, fontSize = 11.sp, iconSize = 14.dp)
}

/**
 * States the current cooking answer rather than being a bare chevron — "🔥 Grillé (pesé après cuisson)".
 * A disclosure arrow alone would hide two decisions that change the numbers, and the point of
 * collapsing is to save room, not to keep the user from knowing.
 *
 * Absent entirely for an Open Food Facts product: the backend always analyses it at its own values
 * regardless of cooking method, so there is no cooking-method state worth showing.
 */
@Composable
private fun MethodPill(item: MealIngredient, onClick: () -> Unit) {
    val theme = LocalPnTheme.current
    if (item.isIndustrialProduct) return
    val method = PnCooking.Methods.firstOrNull { it.id == item.cookingMethod }
    val emoji = if (item.cookingMethod == "raw") "🌿" else (method?.emoji ?: "🍲")
    // The weighed state only means something once something has been cooked: a raw weight of a raw food
    // is the same number either way, so appending "(pesé avant cuisson)" there would be noise dressed as
    // information. The sandbox and iOS make the same call.
    val text = if (item.cookingMethod == "raw") {
        "$emoji ${Strings.active.cookingMethod(item.cookingMethod)}"
    } else {
        "$emoji ${Strings.active.cookingMethod(item.cookingMethod)} " +
            Strings.active.weighedInline(item.measuredState)
    }

    // The trailing mark is iOS's chevron.up.chevron.down: this opens a list of choices.
    Row(
        modifier = Modifier
            .background(method?.soft(theme) ?: theme.surfaceSoft, RoundedCornerShape(PnRadius.Pill))
            .clickable(onClick = onClick)
            .semantics(mergeDescendants = true) { contentDescription = "${Strings.active.ingredientCardChangeCooking} — $text" }
            .padding(horizontal = 10.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Text(
            text = text,
            color = method?.onSoft(theme) ?: theme.foregroundSoft,
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold,
        )
        PnIcon(R.drawable.ic_unfold_more, tint = method?.onSoft(theme) ?: theme.foregroundSoft, size = 14.dp)
    }
}

/** "130 g · rôti": the weight in its unit, then the cooking method unless the food is eaten raw. */
internal fun trayRowDetail(item: MealIngredient): String {
    val weight = "${formatNumber(item.quantity, LanguageSettings.effective)} ${if (item.displayUnit == "ml") "mL" else "g"}"
    if (item.cookingMethod.isEmpty() || item.cookingMethod == "raw" || item.isIndustrialProduct) return weight
    return "$weight · ${Strings.active.cookingMethod(item.cookingMethod).lowercase()}"
}

/** "233 kcal", in whole kilocalories (`roundHalfUp`); "—" when the answer has no energy, nothing while it is pending. */
@Composable
private fun KcalText(kcal: Double?, isIncomplete: Boolean, weight: FontWeight) {
    if (kcal == null) {
        if (isIncomplete) Text(UNKNOWN_FIGURE, color = pnTheme.foregroundSoft, fontSize = 15.sp, fontWeight = weight)
        return
    }
    Text(
        "${roundHalfUp(kcal)} kcal",
        color = pnTheme.foreground,
        fontSize = 15.sp,
        fontWeight = weight,
        style = LocalTextStyle.current.copy(fontFeatureSettings = "tnum"),
    )
}
