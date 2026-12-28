// SPDX-License-Identifier: MPL-2.0
package org.pocketnutrition.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.pocketnutrition.core.UNKNOWN_FIGURE
import org.pocketnutrition.model.isEnergyUnknown
import org.pocketnutrition.api.LanguageSettings
import org.pocketnutrition.core.AddStrip
import org.pocketnutrition.core.MealIngredient
import org.pocketnutrition.core.design.PnColor
import org.pocketnutrition.core.design.PnRadius
import org.pocketnutrition.core.formatKcal
import org.pocketnutrition.model.JournalPatch
import org.pocketnutrition.model.MealItem
import org.pocketnutrition.model.SlotFood
import org.pocketnutrition.model.asMealIngredient
import org.pocketnutrition.model.foodFigures

// The last add, at the top of the add screen's slot bar (variant D+1):
//
//     Pizza margherita · 480 kcal          Annuler
//     [ Demi ][ 1 Part ][ Double ]
//     [ − ][        200 g ✏️        ][ + ]
//     [              OK              ]
//
// While it is open it replaces the bar's summary and "Terminé"; its "OK" folds it and they come back.
// The ladder and the weight row are the meal page editor's `PortionLadder`, and every change goes to the same writer
// (`SlotFoodActions.edit`), so the two places cannot drift apart. As iOS `AddStripView`.

/**
 * The add screen's last add (meal mode): which foods it put into the slot ([AddStrip], the shared rules), the patch
 * "Annuler" takes back, and the strip's food as its ladder edits it. Nothing here in dish mode, whose adds are a
 * draft.
 */
@Stable
internal class LastAdd(private val live: LiveSlot?) {
    var strip by mutableStateOf(AddStrip())
        private set

    /** What the last add wrote; null when the strip shows a food loaded from its tick. */
    private var patch by mutableStateOf<JournalPatch?>(null)

    /** The strip's one food as the ladder edits it, ahead of the journal until the debounce ends. */
    private var row by mutableStateOf<MealIngredient?>(null)

    /** The strip's weight has the keyboard: the bar keeps only the strip, on the keyboard. */
    var isTypingWeight by mutableStateOf(false)

    /**
     * The keyboard up is the strip's, not the search field's: the bar stays until the keyboard is down, so "OK"
     * does not make it blink out while the keyboard slides away.
     */
    var ownsKeyboard by mutableStateOf(false)

    /** Whether the strip offers "Annuler": only after an add, not for a food loaded from its tick. */
    val canUndo: Boolean get() = patch != null

    /** An add on the add screen replaces the strip, whatever it showed. */
    fun added(written: JournalPatch) {
        strip = strip.added(written.upserts.flatMap { meal -> meal.items.map { it.id } })
        patch = written
        row = null
        isTypingWeight = false
    }

    /**
     * A tap on a ticked result (proposal E): the food already in the slot is loaded into the strip, as after "+", so
     * its quantity can be changed there. Nothing was just added, so there is no "Annuler".
     */
    fun loaded(itemId: String) {
        strip = strip.added(listOf(itemId))
        patch = null
        row = null
        isTypingWeight = false
    }

    /** The strip's food as the ladder shows it: the last edit while it is this food's, else the journal's. */
    fun rowFor(item: MealItem): MealIngredient = row?.takeIf { it.id == item.id } ?: item.asMealIngredient(id = item.id)

    fun edited(next: MealIngredient) {
        row = next
    }

    fun figuresArrived(kcal: Double, quantity: Double) {
        strip = strip.figuresArrived(kcal, quantity)
    }

    /** "Annuler": exactly that add is taken back, and the strip folds. */
    fun undo() {
        patch?.let { live?.undo?.invoke(it) }
        dismiss()
    }

    /** "OK", "Annuler", "Terminé", or a fold below. */
    fun dismiss() {
        strip = strip.dismiss()
        patch = null
        row = null
        isTypingWeight = false
    }

    /** The search text changed: a new search folds the strip, a cleared field does not. */
    fun searched(from: String, to: String) {
        if (strip.searched(from, to) != strip) dismiss()
    }

    /** The slot's foods changed: the strip folds once one of its foods has left the slot. */
    fun slotChanged(ids: List<String>) {
        if (strip.slotChanged(ids) != strip) dismiss()
    }
}

/**
 * The strip: "Pizza margherita · 480 kcal" ("calcul…" until the first figures) and "Annuler", then for one food its
 * portion ladder and weight row. Several foods added at once (a recipe, a dish, a dictation) show "3 aliments
 * ajoutés" and their summed kcal only: a ladder means nothing for several foods, each editable on the meal's page.
 * So does a quick add, which has no portion. A food still waiting for its figures shows the retry line
 * under the first line. Last comes "OK", which only folds the strip: every change is already saved.
 * While the weight is typed, the ladder and that line fold to the field, "Annuler" and that "OK"
 * hide, and the field's own "OK" sits right of it: never two on screen.
 */
@Composable
internal fun AddStripView(state: AddScreenState, actions: SlotFoodActions) {
    val lastAdd = state.lastAdd
    val strip = lastAdd.strip
    val foods = state.stripFoods
    if (foods.isEmpty()) return
    val editable = foods.singleOrNull()?.takeIf { strip.food != null && !it.item.isQuickAdd }
    val row = editable?.let { lastAdd.rowFor(it.item) }

    // The food's own figures, each time the server answers, are what the live kcal scales from.
    val figures = editable?.item?.let { item -> ownKcal(editable)?.let { it to item.quantityG } }
    LaunchedEffect(figures) { figures?.let { (kcal, quantity) -> lastAdd.figuresArrived(kcal, quantity) } }

    Column(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        FirstLine(
            text = listOfNotNull(stripTitle(foods), kcalText(foods, row, strip, actions)).joinToString(" · "),
            showsUndo = !lastAdd.isTypingWeight && lastAdd.canUndo,
            onUndo = lastAdd::undo,
        )
        // Under the first line, as on iOS; folded away with the ladder while the weight is typed.
        if (!lastAdd.isTypingWeight) PendingRetryLine(foods, actions.pending)
        if (editable != null && row != null) {
            PortionLadder(
                row = row,
                onChange = { next ->
                    lastAdd.edited(next)
                    actions.edit(editable.item.id, next)
                },
                onEditingWeightChange = { typing ->
                    lastAdd.isTypingWeight = typing
                    if (typing) lastAdd.ownsKeyboard = true
                },
                showsDoneWhileTyping = true,
            )
        }
        if (!lastAdd.isTypingWeight) OkButton(onClick = lastAdd::dismiss)
    }
}

/**
 * The last add's foods still in the slot, in their add order: empty when there is no strip. Read by the bar too, so
 * the summary never hides behind a strip with nothing left to show.
 */
internal val AddScreenState.stripFoods: List<SlotFood>
    get() {
        val byId = slotFoods.associateBy { it.item.id }
        return lastAdd.strip.foodIds.mapNotNull(byId::get)
    }

/** "Pizza margherita · 480 kcal" and "Annuler", in the brand green. TalkBack hears "Dernier ajout" first. */
@Composable
private fun FirstLine(text: String, showsUndo: Boolean, onUndo: () -> Unit) {
    val strings = Strings.active
    Row(modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(
            text,
            color = PnColor.InkDefault,
            fontSize = 15.sp,
            fontWeight = FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier
                .weight(1f)
                .semantics { contentDescription = "${strings.addScreenLastAdded}, $text" },
        )
        if (showsUndo) {
            Box(
                modifier = Modifier
                    .padding(start = 12.dp)
                    .heightIn(min = 48.dp)
                    .clip(RoundedCornerShape(PnRadius.Small))
                    .clickable(role = Role.Button, onClick = onUndo)
                    .padding(horizontal = 6.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(strings.slotFoodsUndo, color = PnColor.BrandLeafDeep, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
            }
        }
    }
}

/**
 * The food's name, or "3 aliments ajoutés" for several. A quick add reads "Saisi manuellement", as its journal row
 * says: its label is its kcal, which the line prints next.
 */
private fun stripTitle(foods: List<SlotFood>): String {
    val strings = Strings.active
    val one = foods.singleOrNull()?.item ?: return strings.slotFoodsAdded(foods.size)
    return if (one.isQuickAdd) strings.quickAddNote else one.label
}

/**
 * The live kcal: the one food's at the weight on screen, from its last figures ([AddStrip.kcal]), or the sum of
 * several ("≥" when one has no known energy) once every one has its figures. Until then, where they stand ("calcul…", "à calculer"); nothing for a
 * food the server could not compute.
 */
private fun kcalText(foods: List<SlotFood>, row: MealIngredient?, strip: AddStrip, actions: SlotFoodActions): String? {
    val strings = Strings.active
    val lang = LanguageSettings.effective
    val states = foods.map(actions::figuresOf)
    if (row != null) {
        strip.kcal(at = row.quantity)?.let { return formatKcal(it, lang) }
    } else if (foods.any { it.item.available }) {
        val isAwaiting = foods.zip(states).any { (food, state) -> food.item.available && ownKcal(food) == null && state != FoodFigures.COMPUTED }
        AddStrip.totalKcal(foods.map(::ownKcal), isAwaiting)?.let { return formatKcal(it.rounded, lang, it.minimum) }
    }
    return when {
        FoodFigures.COMPUTING in states -> strings.slotFoodsComputing
        FoodFigures.TO_COMPUTE in states -> strings.slotFoodsToCompute
        foods.any { it.item.isEnergyUnknown } -> UNKNOWN_FIGURE
        else -> null
    }
}

/** A food's own kcal once its record has its figures; null while it waits for them, or when unavailable. */
private fun ownKcal(food: SlotFood): Double? =
    if (food.isAwaitingFigures || !food.item.available) null else foodFigures(food.item)?.energyKcal
