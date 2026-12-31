// SPDX-License-Identifier: MPL-2.0
package org.pocketnutrition.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.pocketnutrition.R
import org.pocketnutrition.api.LanguageSettings
import org.pocketnutrition.core.IngredientSuggestion
import org.pocketnutrition.core.design.PnColor
import org.pocketnutrition.core.roundHalfUp
import org.pocketnutrition.model.MealItem
import org.pocketnutrition.recognition.Candidate
import org.pocketnutrition.recognition.Entry

// What a dictation or a photo recognised, on the add screen of its meal: "À vérifier" at the top, one row per food
// the app is not sure of, then the foods it added by itself. The same for a capture made here and for one opened
// from Aujourd'hui or the Journal. As iOS `MealBuilderView+Review` and `ReviewFoodRow`.

private val LINE_SHAPE = RoundedCornerShape(10.dp)

/** Whole while the search field is empty. While typing it shrinks to one line, so the results stay in view. */
@Composable
internal fun ReviewContent(state: AddScreenState) {
    val review = state.review ?: return
    val meal = state.captureMeal ?: return
    val waiting = review.waiting(meal)
    val replacing = review.replacing
    when {
        replacing != null -> ReplacingLine(replacing, onCancel = state::stopReplacing)
        state.isTyping -> if (waiting.isNotEmpty()) WaitingLine(waiting.size, onClick = { state.type("") })
        else -> {
            val empty = review.emptyCaptures(meal)
            if (waiting.isNotEmpty() || empty.isNotEmpty()) {
                AddSection(
                    Strings.active.reviewTitle,
                    rows = waiting.map { food -> @Composable { key(food.id) { ReviewFoodRow(food, state, review) } } } +
                        empty.map { entry -> @Composable { EmptyCaptureRow(entry, onIgnore = { review.dismiss(entry.localId) }) } },
                )
            }
            AddedSection(state, review)
        }
    }
}

// ── One food ────────────────────────────────────────────────────────────────

/**
 * One food of "À vérifier": what was said, then the proposed food on the add screen's own row, whose "+" adds it as
 * shown. Open, it has the cooking pill and the portion ladder of a food, the other foods proposed, the search for
 * another one, and "Ignorer". A food with nothing to add yet shows why, with the ways out.
 */
@Composable
private fun ReviewFoodRow(food: ReviewFood, state: AddScreenState, review: CaptureReview) {
    val strings = Strings.active
    Column(modifier = Modifier.fillMaxWidth()) {
        Text(
            strings.reviewHeard(food.item.rawText),
            color = pnTheme.foregroundSoft,
            fontSize = 12.sp,
            modifier = Modifier.padding(start = 14.dp, end = 14.dp, top = 10.dp),
        )
        when (val lookup = food.lookup) {
            ReviewLookup.Looking -> Row(
                modifier = Modifier.heightIn(min = 64.dp).padding(horizontal = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                CircularProgressIndicator(color = PnColor.BrandLeaf, strokeWidth = 2.dp, modifier = Modifier.size(18.dp))
                Text(strings.voiceImporting, color = pnTheme.foregroundSoft, fontSize = 15.sp)
            }
            is ReviewLookup.Found -> FoundFood(food, lookup.suggestion, state, review)
            ReviewLookup.NoCandidate -> Problem(strings.voiceNoCandidates, food, state, review)
            ReviewLookup.NotInCatalogue -> Problem(strings.voiceReasonUnknown, food, state, review)
            ReviewLookup.Failed -> Problem(strings.voiceReasonLookupFailed, food, state, review, canRetry = true)
        }
    }
}

@Composable
private fun FoundFood(food: ReviewFood, suggestion: IngredientSuggestion, state: AddScreenState, review: CaptureReview) {
    val strings = Strings.active
    val isOpen = review.openId == food.id
    AddRow(
        thumbnail = AddThumbnail.Suggestion(suggestion),
        title = if (suggestion.isRecipe) strings.searchRecipePrefix(suggestion.label) else suggestion.label,
        detail = foodDetail(food, suggestion),
        isAdded = false,
        badge = if (suggestion.isProduct) AddBadge.Product else null,
        onTapRow = { review.openId = if (isOpen) null else food.id },
        onAdd = { state.put(food.rows, food) },
    )
    if (!isOpen) return
    Column(
        modifier = Modifier.fillMaxWidth().padding(start = 14.dp, end = 14.dp, bottom = 8.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        food.row?.let { row ->
            if (!row.isIndustrialProduct) CookingMethodControl(row, onChange = { review.edit(food.id, it) })
            PortionLadder(
                row = row,
                onChange = { review.edit(food.id, it) },
                // The keyboard is this field's, not the strip's: the slot bar steps aside.
                onEditingWeightChange = { if (it) state.lastAdd.ownsKeyboard = false },
                showsDoneWhileTyping = true,
            )
        }
        OtherChoices(food, review)
        PrimaryButton(strings.voiceAddToMeal, onClick = { state.put(food.rows, food) })
        WaysOut(food, state, review)
    }
}

/** "140 g · portion habituelle · Bonduelle", or a recipe's components. */
private fun foodDetail(food: ReviewFood, suggestion: IngredientSuggestion): String {
    val row = food.row ?: return suggestion.recipeComponents.orEmpty().joinToString(", ") { it.ingredient.label }
    val strings = Strings.active
    return listOfNotNull(
        strings.journalFoodDetail(roundHalfUp(row.quantity), row.unit, row.cookingMethod),
        strings.reviewUsualPortion.takeIf { food.isUsualPortion },
        suggestion.brand,
    ).joinToString(" · ")
}

/** The other foods proposed for the same words, told apart by their brand. */
@Composable
private fun OtherChoices(food: ReviewFood, review: CaptureReview) {
    val others = food.item.candidates.withIndex().filter { it.index != food.choice }
    if (others.isEmpty()) return
    Column {
        Text(Strings.active.reviewOtherChoices, color = pnTheme.foregroundSoft, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
        others.forEach { (position, candidate) ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .clickable(role = Role.Button) { review.choose(food.id, position, LanguageSettings.effective) },
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    candidate.name.ifBlank { candidate.ingredientId },
                    color = pnTheme.foreground,
                    fontSize = 15.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false),
                )
                originOf(candidate)?.let { Text(it, color = pnTheme.foregroundSoft, fontSize = 12.sp, maxLines = 1) }
            }
        }
    }
}

/** The brand of a packaged product, or that it is one. */
private fun originOf(candidate: Candidate): String? =
    if (candidate.isProduct) candidate.brand ?: Strings.active.searchProductBadge else null

@Composable
private fun Problem(text: String, food: ReviewFood, state: AddScreenState, review: CaptureReview, canRetry: Boolean = false) {
    Column(modifier = Modifier.fillMaxWidth().padding(start = 14.dp, end = 14.dp, top = 6.dp, bottom = 8.dp)) {
        Text(text, color = pnTheme.foreground, fontSize = 15.sp)
        if (canRetry) {
            ReviewButton(Strings.active.voiceRetryLookup) { review.retry(food.id, LanguageSettings.effective) }
        }
        OtherChoices(food, review)
        WaysOut(food, state, review)
    }
}

@Composable
private fun WaysOut(food: ReviewFood, state: AddScreenState, review: CaptureReview) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        ReviewButton(Strings.active.reviewSearchOther) { state.searchOther(food) }
        ReviewButton(Strings.active.reviewIgnore, pnTheme.foregroundSoft) { review.finish(food) }
    }
}

@Composable
private fun ReviewButton(text: String, color: Color = pnTheme.tint, onClick: () -> Unit) {
    TextButton(onClick = onClick) { Text(text, color = color, fontSize = 14.sp, fontWeight = FontWeight.SemiBold) }
}

// ── Lines ───────────────────────────────────────────────────────────────────

/** Nothing was recognised: what was heard, and the way to be done with it. */
@Composable
private fun EmptyCaptureRow(entry: Entry, onIgnore: () -> Unit) {
    val strings = Strings.active
    Row(
        modifier = Modifier.fillMaxWidth().padding(start = 14.dp, top = 8.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(strings.voiceNoItems, color = pnTheme.foreground, fontSize = 15.sp, fontWeight = FontWeight.Medium)
            entry.result?.transcript?.takeIf { it.isNotBlank() }?.let {
                Text(strings.reviewHeard(it), color = pnTheme.foregroundSoft, fontSize = 12.sp)
            }
        }
        ReviewButton(strings.reviewIgnore, onClick = onIgnore)
    }
}

/** "À vérifier · 2" while typing: back to the section. */
@Composable
private fun WaitingLine(count: Int, onClick: () -> Unit) {
    val theme = LocalPnTheme.current
    val hideKeyboard = rememberHideKeyboard()
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(theme.surfaceSoft, LINE_SHAPE)
            .clickable(role = Role.Button) {
                hideKeyboard()
                onClick()
            }
            .heightIn(min = 48.dp)
            .padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            "${Strings.active.reviewTitle} · $count",
            color = theme.foreground,
            fontSize = 13.sp,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.weight(1f),
        )
        PnIcon(R.drawable.ic_expand_less, tint = theme.foregroundSoft, size = 20.dp)
    }
}

/** Another food is being searched for: what the next add replaces, and "Annuler". */
@Composable
private fun ReplacingLine(food: ReviewFood, onCancel: () -> Unit) {
    val theme = LocalPnTheme.current
    val hideKeyboard = rememberHideKeyboard()
    Row(
        modifier = Modifier.fillMaxWidth().background(theme.surfaceSoft, LINE_SHAPE).padding(start = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            Strings.active.reviewSearchingFor(food.item.rawText),
            color = theme.foreground,
            fontSize = 13.sp,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        ReviewButton(Strings.active.searchCancel) {
            hideKeyboard()
            onCancel()
        }
    }
}

// ── Added by itself ─────────────────────────────────────────────────────────

/**
 * The foods added without asking that are still in this meal, as they are now: "225 g · bouilli · portion
 * habituelle". A tap puts one in the slot bar's strip, for its quantity.
 */
@Composable
private fun AddedSection(state: AddScreenState, review: CaptureReview) {
    val byId = state.slotFoods.associateBy { it.item.id }
    val shown = review.added.filter { it.meal == state.captureMeal }.mapNotNull { added -> byId[added.itemId]?.let { added to it.item } }
    val first = shown.firstOrNull() ?: return
    AddSection(
        if (first.first.isPhoto) Strings.active.reviewAddedPhoto else Strings.active.reviewAddedDictation,
        rows = shown.map { (added, item) ->
            @Composable {
                AddRow(
                    thumbnail = AddThumbnail.Letter(item.label),
                    title = item.label,
                    detail = addedDetail(item, added),
                    isAdded = true,
                    onOpen = { state.lastAdd.loaded(item.id) },
                    onAdd = {},
                )
            }
        },
    )
}

private fun addedDetail(item: MealItem, added: AddedFood): String {
    val strings = Strings.active
    val text = strings.journalFoodDetail(roundHalfUp(item.quantityG), item.portion?.unit ?: "g", item.cookingMethod)
    return if (added.usualQuantity == item.quantityG) "$text · ${strings.reviewUsualPortion}" else text
}
