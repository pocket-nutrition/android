// SPDX-License-Identifier: MPL-2.0
package org.pocketnutrition.ui

import androidx.annotation.DrawableRes
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.withTimeoutOrNull
import org.pocketnutrition.R
import org.pocketnutrition.api.LanguageSettings
import org.pocketnutrition.core.MealIngredient
import org.pocketnutrition.core.Shortcut
import org.pocketnutrition.core.design.PnColor
import org.pocketnutrition.core.design.PnRadius
import org.pocketnutrition.core.design.PnRole
import org.pocketnutrition.core.resolveYieldFactor
import org.pocketnutrition.core.roundHalfUp
import org.pocketnutrition.core.shortcutProfile

/**
 * The portion control: a row of quick buttons, then the stepper and the editable weight.
 *
 * ```
 * [ Demi ][ 1 Part ][ Double ][ Le paquet ]
 * [ − ][      150 g       ][ + ]
 * ```
 *
 * Sized to match the sandbox's `PortionScale` (`docs/SPECIFICATION.md` §7.10) rather than this app's
 * own former, much smaller controls: 48dp steppers and a bold, large-type weight field, because this
 * is the one row in the meal builder a user touches for every single ingredient, and small targets
 * there cost taps across the whole meal. The summary line this composable used to show — "≈ 1,3
 * portion" — now lives on the collapsed row instead (`MealBuilderScreen.kt`'s `MealItemRow`), which is
 * also where the sandbox puts it.
 *
 * Every label and every number here comes from a corpus function. Nothing is formatted locally —
 * `stepLabel` names each rung, `stepRawWeight` says what a rung weighs. That is the point: the sandbox
 * and the two apps show the same words for the same row, and a disagreement fails a vector test rather
 * than shipping.
 *
 * TWO TRAPS THE CORPUS ENCODES AND THIS COMPOSABLE MUST NOT UNDO
 * [shortcutProfile] guarantees **between two and four** entries, never a fixed count. Equal-width flex
 * (rather than the horizontal scroll this composable used before) matches the sandbox, and holds up
 * because the corpus caps this row at four short labels. And `stepRawWeight` **ignores the base
 * portion for unit steps** — recomputing a weight here instead of calling it would reintroduce exactly
 * the bug its vectors exist to catch.
 */
// Grams (or mL) moved per tap of the +/- buttons. One value for every ingredient rather than a
// step scaled to the current weight, so repeated taps stay predictable. Bounds match the
// sandbox's PortionScale so a weight typed on one client is always reachable by holding on another.
private const val STEP_AMOUNT = 5.0
private const val MINIMUM_QUANTITY = 1.0
private const val MAXIMUM_QUANTITY = 5000.0

// Press-and-hold cadence for the +/- buttons — mirrors the sandbox's useHoldRepeat hook: fire once
// on press, then repeat every REPEAT_INTERVAL_MS once held past INITIAL_DELAY_MS.
private const val INITIAL_DELAY_MS = 400L
private const val REPEAT_INTERVAL_MS = 75L

// A quick button's label, and the smallest it may shrink to (0.7 of it, iOS's minimumScaleFactor) to fit its chip.
private val LADDER_LABEL_SIZE = 14.sp
private val LADDER_LABEL_MIN_SIZE = 10.sp

private fun steppedQuantity(current: Double, delta: Double): Double =
    (current + delta).coerceIn(MINIMUM_QUANTITY, MAXIMUM_QUANTITY)

/**
 * What a multiplier's portion weighs on this row: the base portion times [factor], through the yield
 * when the row is weighed after cooking, since the base portion is always a raw weight. The one figure
 * both the tap and the lit state read, so a button that was just tapped is the one that lights up.
 */
internal fun portionWeight(row: MealIngredient, factor: Double): Double {
    val raw = row.basePortionG * factor
    return if (row.measuredState == "cooked") raw * resolveYieldFactor(row.yieldFactors, row.cookingMethod) else raw
}

/**
 * The row after a tap on a multiplier (`docs/SPECIFICATION.md` §7.10, `selectPortion`). It puts the row
 * back *on* the ladder, so the factor is recorded as well as the weight. The two must move together: a
 * weight without its factor is a row applyMethodChange can no longer rescale.
 */
internal fun withPortion(row: MealIngredient, factor: Double): MealIngredient =
    row.copy(portionFactor = factor, quantity = roundHalfUp(portionWeight(row, factor)).toDouble())

/**
 * Whether the current weight already *is* this multiplier's portion, within
 * `docs/SPECIFICATION.md` §7.10's tolerance — `max(2 g, 4 %)` of the target, so a grilled row's
 * "1 Part" lights up against the grilled weight, not the raw one.
 */
internal fun isFactorActive(row: MealIngredient, factor: Double): Boolean {
    val target = portionWeight(row, factor)
    val tolerance = maxOf(2.0, target * 0.04)
    return kotlin.math.abs(row.quantity - target) <= tolerance
}

@Composable
fun PortionLadder(
    row: MealIngredient,
    onChange: (MealIngredient) -> Unit,
    /** The weight field has the keyboard up, or no longer: the builder hides its total meanwhile. */
    onEditingWeightChange: (Boolean) -> Unit = {},
    /**
     * The add screen's strip (website#211) has no "OK" under it: with this, an "OK" sits right of the field while
     * the weight is typed, and ends the typing. False in the food sheet and the dish rows, whose own "OK" is below.
     */
    showsDoneWhileTyping: Boolean = false,
) {
    val focusManager = LocalFocusManager.current
    // While the weight is typed the ladder folds to the field: the quick buttons and the steps answer "what should
    // the weight be", which is not the question once someone is midway through typing an exact one. As iOS.
    var isTyping by remember { mutableStateOf(false) }
    val endTyping = { focusManager.clearFocus() }
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {

        // Equal width now rather than a horizontal scroller, since the corpus caps this row at four
        // entries and the sandbox's own layout assumes exactly that.
        if (!isTyping) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                shortcutProfile(
                    row.servingUnits,
                    row.displayUnit,
                    LanguageSettings.effective,
                    row.basePortionG,
                ).forEach { shortcut ->
                    when (shortcut) {
                        is Shortcut.Multiplier ->
                            // Active state, not on the increments below: a multiplier sets an absolute
                            // portion, so "is the current weight this portion" is a real, checkable fact.
                            LadderButton(shortcut.label, active = isFactorActive(row, shortcut.factor)) {
                                onChange(withPortion(row, shortcut.factor))
                            }
                        is Shortcut.Increment ->
                            // `active: null`, not `false` — an increment is a momentary trigger with no
                            // state of its own to show, not a toggle that merely happens to be off.
                            LadderButton(
                                listOfNotNull(shortcut.emoji, shortcut.label).joinToString(" "),
                                active = null,
                            ) {
                                // An increment *adds* a serving unit's worth rather than replacing the
                                // weight — one more spoonful, not "a spoonful in total" — so it leaves
                                // the ladder, same as typing.
                                onChange(
                                    row.copy(quantity = row.quantity + shortcut.grams, portionFactor = 0.0),
                                )
                            }
                        is Shortcut.Pack ->
                            // The whole pack is a portion like the others, a multiple of "1 Part" (website#215):
                            // same tap and same lit state as a multiplier, at the pack's own factor.
                            if (row.basePortionG > 0) {
                                val factor = shortcut.grams / row.basePortionG
                                LadderButton(shortcut.label, active = isFactorActive(row, factor)) {
                                    onChange(withPortion(row, factor))
                                }
                            }
                    }
                }
            }
        }

        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            if (!isTyping) {
                StepButton(
                    icon = R.drawable.ic_remove,
                    contentDescription = Strings.active.PORTION_DECREASE_A11Y,
                    enabled = row.quantity > MINIMUM_QUANTITY,
                ) {
                    // Adjusting off the ladder, same as typing directly — see WeightField.
                    val next = steppedQuantity(row.quantity, -STEP_AMOUNT)
                    if (next == row.quantity) {
                        false
                    } else {
                        onChange(row.copy(quantity = next, portionFactor = 0.0))
                        true
                    }
                }
            }

            WeightField(
                row = row,
                onChange = onChange,
                onTypingChange = {
                    isTyping = it
                    onEditingWeightChange(it)
                },
                onDone = endTyping,
                modifier = Modifier.weight(1f),
            )

            if (!isTyping) {
                StepButton(
                    icon = R.drawable.ic_add,
                    contentDescription = Strings.active.PORTION_INCREASE_A11Y,
                    enabled = row.quantity < MAXIMUM_QUANTITY,
                ) {
                    val next = steppedQuantity(row.quantity, STEP_AMOUNT)
                    if (next == row.quantity) {
                        false
                    } else {
                        onChange(row.copy(quantity = next, portionFactor = 0.0))
                        true
                    }
                }
            } else if (showsDoneWhileTyping) {
                DoneButton(onClick = endTyping)
            }
        }
    }
}

/**
 * One quick-portion button. `active` is `null` for an increment (never shows a selected state — a
 * pure momentary trigger), `true`/`false` for a multiplier, which lights up in the app's primary
 * colour when the current weight already matches this portion.
 *
 * `clickable` is what makes a finger work. This button once carried only a semantics `onClick`, which
 * is the action TalkBack invokes: a screen reader could press "Half" or "Double" and a tap could not.
 */
@Composable
private fun RowScope.LadderButton(label: String, active: Boolean?, onClick: () -> Unit) {
    val isOn = active == true
    val shape = RoundedCornerShape(PnRadius.Small)
    Box(
        modifier = Modifier
            .weight(1f)
            .heightIn(min = 44.dp)
            .background(if (isOn) PnRole.ButtonPrimaryBackground else PnColor.SurfaceCream, shape)
            .then(if (isOn) Modifier else Modifier.border(1.dp, PnColor.InkLine, shape))
            .clip(shape)
            .clickable(role = Role.Button, onClick = onClick)
            // Only a multiplier (`active` non-null) ever exposes a selected state — an increment
            // has no pressed state to announce, same reasoning as `active: null` above.
            .semantics { if (active != null) selected = isOn }
            .padding(horizontal = 6.dp),
        contentAlignment = Alignment.Center,
    ) {
        // Four chips share the width, and "Whole pack"/"1 Serving" outgrow a quarter of a 360 dp sheet: the label
        // shrinks to fit rather than being cut at a word, as iOS's minimumScaleFactor does.
        Text(
            text = label,
            color = if (isOn) PnRole.ButtonPrimaryForeground else PnColor.InkDefault,
            autoSize = TextAutoSize.StepBased(minFontSize = LADDER_LABEL_MIN_SIZE, maxFontSize = LADDER_LABEL_SIZE),
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            softWrap = false,
        )
    }
}

/**
 * A +/- button that fires once on press and, if still held, repeats at [INITIAL_DELAY_MS] /
 * [REPEAT_INTERVAL_MS] cadence — the same as the sandbox's `useHoldRepeat` hook, so holding the
 * button scrolls the value instead of forcing many taps. [onStep] returns `false` at a boundary
 * (the value already hit its floor/ceiling), which stops the repeat early.
 *
 * 48dp square, matching `docs/SPECIFICATION.md` §7.10's stepper size — up from the 28dp circle this
 * button used to be, which is most of why the row was hard to tap precisely.
 *
 * Driven by a raw `pointerInput` gesture rather than `clickable`, because a real down/up pair is
 * what the repeat timer needs — `clickable`'s `onClick` only fires on release, by which point a
 * hold has already come and gone. The semantics `onClick` action below is what TalkBack invokes
 * instead of a touch gesture, so it is registered separately and fires [onStep] exactly once.
 */
@Composable
private fun StepButton(@DrawableRes icon: Int, contentDescription: String, enabled: Boolean, onStep: () -> Boolean) {
    val shape = RoundedCornerShape(PnRadius.Default)
    Box(
        modifier = Modifier
            .size(48.dp)
            .clip(shape)
            .background(PnColor.SurfaceCream)
            .border(1.dp, PnColor.InkLine, shape)
            .semantics {
                this.contentDescription = contentDescription
                role = Role.Button
                if (enabled) onClick { onStep() }
            }
            .then(
                if (enabled) {
                    Modifier.pointerInput(onStep) {
                        awaitEachGesture {
                            awaitFirstDown()
                            if (onStep()) {
                                var released = withTimeoutOrNull(INITIAL_DELAY_MS) { waitForUpOrCancellation() } != null
                                while (!released) {
                                    if (!onStep()) break
                                    released = withTimeoutOrNull(REPEAT_INTERVAL_MS) { waitForUpOrCancellation() } != null
                                }
                            }
                        }
                    }
                } else {
                    Modifier
                },
            ),
        contentAlignment = Alignment.Center,
    ) {
        PnIcon(icon, tint = if (enabled) PnColor.InkDefault else PnColor.InkSoft.copy(alpha = 0.4f), size = 24.dp)
    }
}
