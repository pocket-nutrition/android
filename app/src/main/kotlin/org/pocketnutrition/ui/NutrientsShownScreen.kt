// SPDX-License-Identifier: MPL-2.0
package org.pocketnutrition.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.pocketnutrition.R
import org.pocketnutrition.core.NutrientsShown
import org.pocketnutrition.core.TargetUnit
import org.pocketnutrition.core.design.PnColor
import org.pocketnutrition.core.design.PnRadius
import org.pocketnutrition.core.MAX_CARD_LINES
import org.pocketnutrition.ui.targets.nutrientName

/** The short name of the day card's lines and of Nutriments affichés: salt for sodium, "AG saturés". */
internal fun nutrientShortName(key: String): String = when (key) {
    "sodiumMg" -> Strings.active.nutrientsSalt
    "saturatedFatG" -> Strings.active.nutrientsSaturatedFatShort
    else -> Strings.active.nutrientName(key)
}

/** The unit a line reads in: grams for salt, else the key's own. */
private fun lineUnit(key: String): String = if (key == "sodiumMg") "g" else TargetUnit.ofKey(key).symbol

/**
 * Paramètres → Nutriments affichés (meal-logging topic 1b, decision 11): tick and reorder the nutrients the day
 * card shows. The ticked rows move with arrows, as on the targets screen; a band after the sixth says the rest go
 * to Détail du jour; "Par défaut" goes back to the three macros. The unticked nutrients follow, in the catalogue's
 * order. As iOS `NutrientsShownView`, which uses drag handles.
 *
 * With daily targets on, the list is the targets' watch list (the Objectifs screen edits the same list). TalkBack
 * reorders with the row's "Monter" / "Descendre" actions.
 */
@Composable
internal fun NutrientsShownScreen(state: NutrientsShown, onChange: (NutrientsShown) -> Unit, onBack: () -> Unit) {
    val s = Strings.active
    val chosen = state.chosen
    Column(
        modifier = Modifier
            .fillMaxSize()
            .safeDrawingPadding()
            .background(PnColor.SurfacePaper),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(start = 4.dp, end = 8.dp, top = 8.dp, bottom = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onBack, modifier = Modifier.semantics { contentDescription = Strings.active.questionnaireBack }) {
                PnIcon(R.drawable.ic_chevron_right, tint = PnColor.InkDefault, modifier = Modifier.rotate(180f), size = 24.dp)
            }
            Text(
                s.nutrientsShownTitle,
                color = PnColor.InkDefault,
                fontFamily = FontFamily.Serif,
                fontSize = 24.sp,
                fontWeight = FontWeight.Medium,
                modifier = Modifier.weight(1f).semantics { heading() },
            )
            TextButton(onClick = { onChange(state.resetting()) }, enabled = !state.isDefault) {
                Text(
                    s.nutrientsShownReset,
                    color = if (state.isDefault) PnColor.InkSoft else PnColor.BrandLeaf,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold,
                )
            }
        }
        Column(
            modifier = Modifier
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp),
        ) {
            Text(s.nutrientsShownSubtitle, color = PnColor.InkSoft, fontSize = 15.sp, modifier = Modifier.padding(top = 4.dp))
            Label(s.nutrientsShownSectionChosen(chosen.size))
            ListCard {
                chosen.forEachIndexed { index, key ->
                    if (index == MAX_CARD_LINES) {
                        Text(
                            s.nutrientsShownCapBand,
                            color = PnColor.InkSoft,
                            fontSize = 13.sp,
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(PnColor.SurfaceCream)
                                .padding(start = 52.dp, end = 16.dp, top = 10.dp, bottom = 10.dp),
                        )
                    } else if (index > 0) {
                        HorizontalDivider(color = PnColor.InkLine, modifier = Modifier.padding(start = 52.dp))
                    }
                    ChosenRow(key, index, chosen.size, state, onChange)
                }
            }
            if (state.others.isNotEmpty()) {
                Label(s.nutrientsShownOthers)
                ListCard {
                    state.others.forEachIndexed { index, key ->
                        if (index > 0) HorizontalDivider(color = PnColor.InkLine, modifier = Modifier.padding(start = 52.dp))
                        NutrientRow(key, isTicked = false, onToggle = { onChange(state.toggling(key)) })
                    }
                }
            }
        }
    }
}

@Composable
private fun Label(text: String) {
    Text(
        text.uppercase(),
        color = PnColor.InkSoft,
        fontSize = 12.sp,
        fontWeight = FontWeight.SemiBold,
        letterSpacing = 0.6.sp,
        modifier = Modifier.padding(start = 4.dp, top = 22.dp, bottom = 8.dp).semantics { heading() },
    )
}

@Composable
private fun ListCard(content: @Composable () -> Unit) {
    val shape = RoundedCornerShape(PnRadius.Default)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(PnColor.SurfaceCard, shape)
            .border(1.dp, PnColor.InkLine, shape),
    ) { content() }
}

/** A ticked row: the checkbox row, then its arrows; both offer "Monter" / "Descendre" to TalkBack. */
@Composable
private fun ChosenRow(key: String, index: Int, count: Int, state: NutrientsShown, onChange: (NutrientsShown) -> Unit) {
    val t = Strings.active
    val actions = buildList {
        if (index > 0) add(CustomAccessibilityAction(t.nutrientsShownMoveUp) { onChange(state.moving(key, -1)); true })
        if (index < count - 1) add(CustomAccessibilityAction(t.nutrientsShownMoveDown) { onChange(state.moving(key, 1)); true })
    }
    Row(verticalAlignment = Alignment.CenterVertically) {
        NutrientRow(
            key,
            isTicked = true,
            onToggle = { onChange(state.toggling(key)) },
            modifier = Modifier.weight(1f).semantics { customActions = actions },
        )
        Row(
            modifier = Modifier
                .padding(end = 4.dp)
                .clearAndSetSemantics {
                    contentDescription = Strings.active.nutrientsShownReorderA11y(nutrientShortName(key))
                    customActions = actions
                },
        ) {
            IconButton(onClick = { onChange(state.moving(key, -1)) }, enabled = index > 0) {
                PnIcon(R.drawable.ic_arrow_upward, tint = if (index > 0) PnColor.InkSoft else PnColor.InkLine)
            }
            IconButton(onClick = { onChange(state.moving(key, 1)) }, enabled = index < count - 1) {
                PnIcon(R.drawable.ic_arrow_downward, tint = if (index < count - 1) PnColor.InkSoft else PnColor.InkLine)
            }
        }
    }
}

/** The checkbox, the name and the unit, as the mockup draws them; the whole row ticks. */
@Composable
private fun NutrientRow(key: String, isTicked: Boolean, onToggle: () -> Unit, modifier: Modifier = Modifier) {
    Row(
        modifier = modifier
            .toggleable(value = isTicked, role = Role.Checkbox, onValueChange = { onToggle() })
            .padding(start = 16.dp, end = if (isTicked) 4.dp else 16.dp, top = 14.dp, bottom = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        PnIcon(
            if (isTicked) R.drawable.ic_check_box_fill else R.drawable.ic_check_box_outline_blank,
            tint = if (isTicked) PnColor.BrandLeafDeep else PnColor.InkSoft,
            size = 22.dp,
        )
        Text(nutrientShortName(key), color = PnColor.InkDefault, fontSize = 16.sp, modifier = Modifier.weight(1f))
        Text(lineUnit(key), color = PnColor.InkSoft, fontSize = 14.sp, modifier = Modifier.clearAndSetSemantics {})
    }
}
