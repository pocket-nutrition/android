// SPDX-License-Identifier: MPL-2.0
package org.pocketnutrition.ui

import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import org.pocketnutrition.api.IngredientDetail
import org.pocketnutrition.api.PocketNutritionApi
import org.pocketnutrition.core.IngredientSuggestion
import org.pocketnutrition.core.MealIngredient
import org.pocketnutrition.recognition.Candidate
import org.pocketnutrition.recognition.CaptureMeal
import org.pocketnutrition.recognition.Entry
import org.pocketnutrition.recognition.RecognizedItem
import org.pocketnutrition.recognition.asSuggestion
import org.pocketnutrition.recognition.filedMeal
import org.pocketnutrition.recognition.isValidIngredientId
import org.pocketnutrition.recognition.openItems
import org.pocketnutrition.recognition.spokenMealRow
import org.pocketnutrition.recognition.spokenRow
import org.pocketnutrition.recognition.sureCandidateIndex

/** Where the lookup of a food of "À vérifier" stands. */
internal sealed interface ReviewLookup {
    data object Looking : ReviewLookup
    data class Found(val suggestion: IngredientSuggestion) : ReviewLookup

    /** Nothing was proposed for these words. */
    data object NoCandidate : ReviewLookup

    /** The proposed food is not in the catalogue. */
    data object NotInCatalogue : ReviewLookup

    /** No answer from the server: may work next time. */
    data object Failed : ReviewLookup
}

/** One food waiting in "À vérifier". */
internal data class ReviewFood(
    val captureId: String,
    val index: Int,
    val item: RecognizedItem,
    /** The candidate picked, by position: the best one until the person takes another. */
    val choice: Int,
    val lookup: ReviewLookup = ReviewLookup.Looking,
    /**
     * The row "+" adds, as the person has edited it. Null until found, and for a recipe, which goes in as its
     * components.
     */
    val row: MealIngredient? = null,
    val isUsualPortion: Boolean = false,
) {
    val id: String get() = "$captureId#$index"
    val candidate: Candidate? get() = item.candidates.getOrNull(choice)
    val suggestion: IngredientSuggestion? get() = (lookup as? ReviewLookup.Found)?.suggestion

    /** The rows "+" puts in the meal: one, or a recipe's components. */
    val rows: List<MealIngredient>
        get() = row?.let(::listOf) ?: suggestion?.takeIf { it.isRecipe }?.let(::rowsFor).orEmpty()
}

/** A food added without asking, listed while the screen is open. */
internal data class AddedFood(
    val itemId: String,
    val meal: CaptureMeal,
    val isPhoto: Boolean,
    /** The portion it was added with when no quantity was said. The mark goes once the quantity is another. */
    val usualQuantity: Double?,
)

/** The stored captures as the review needs them: reading one, and saying which of its foods are done with. */
internal class ReviewCaptures(
    val find: (captureId: String) -> Entry?,
    val markHandled: (captureId: String, index: Int) -> Unit,
    val delete: (captureId: String) -> Unit,
)

/**
 * The foods of the dictations and photos the add screen is showing: each is looked up by its id and becomes the row
 * the search's "+" would add, with what was said for it. The ones the app is sure of ([sureCandidateIndex]) are
 * handed back to be added; the others wait here, under "À vérifier", until the person adds or ignores them. As iOS
 * `CaptureReview`.
 *
 * State of one opening of the screen. What must outlive it, the foods already handled, is on the capture itself
 * ([Entry.handledItems]).
 */
@Stable
internal class CaptureReview(
    private val captures: ReviewCaptures,
    /** The screen's: a lookup asked from a row outlives that row, which shows a spinner in its place. */
    private val scope: CoroutineScope,
    private val lookup: suspend (id: String, lang: String) -> IngredientDetail? = { id, lang ->
        PocketNutritionApi.ingredientDetail(id, lang)
    },
) {
    var foods by mutableStateOf<List<ReviewFood>>(emptyList())
        private set
    var added by mutableStateOf<List<AddedFood>>(emptyList())
        private set

    /** Captures whose result this screen has taken, so one is never taken twice. */
    var taken by mutableStateOf<Set<String>>(emptySet())
        private set

    /** The food of "À vérifier" that is open. */
    var openId by mutableStateOf<String?>(null)

    /** The food the next add replaces, while another is searched for it. */
    var replacing by mutableStateOf<ReviewFood?>(null)

    fun food(id: String): ReviewFood? = foods.firstOrNull { it.id == id }

    fun entry(captureId: String): Entry? = captures.find(captureId)

    /** The foods to check of the captures made for [meal]. */
    fun waiting(meal: CaptureMeal): List<ReviewFood> = foods.filter { entry(it.captureId)?.filedMeal() == meal }

    /** The captures of [meal] in which no food was recognised. */
    fun emptyCaptures(meal: CaptureMeal): List<Entry> =
        taken.mapNotNull(::entry).filter { it.result?.items?.isEmpty() == true && it.filedMeal() == meal }

    /**
     * Lists a ready capture's open foods, once, and looks them all up. Returns the ones to add at once: sure, with a
     * row built from the server's own data, and not handled meanwhile. They stay listed until [finish].
     */
    suspend fun take(captureId: String, lang: String): List<ReviewFood> {
        val entry = entry(captureId)
        val items = entry?.result?.items
        if (captureId in taken || entry == null || items == null) return emptyList()
        taken = taken + captureId
        if (entry.openItems.isEmpty() && items.isNotEmpty()) {
            captures.delete(captureId)
            return emptyList()
        }
        val listed = entry.openItems.map { index ->
            ReviewFood(captureId, index, items[index], choice = items[index].sureCandidateIndex ?: 0)
        }
        foods = foods + listed
        coroutineScope { listed.forEach { launch { resolve(it.id, lang) } } }
        val open = entry(captureId)?.openItems.orEmpty()
        return listed.mapNotNull { food(it.id) }.filter { it.index in open && it.isSure }
    }

    private val ReviewFood.isSure: Boolean
        get() = choice == item.sureCandidateIndex && suggestion?.let { spokenRow(item, it, id) } != null

    /** Another of the proposed foods, with the same spoken quantity and cooking. */
    fun choose(id: String, choice: Int, lang: String) {
        if (food(id)?.choice == choice) return
        change(id) { it.copy(choice = choice) }
        retry(id, lang)
    }

    /** "Réessayer". */
    fun retry(id: String, lang: String) {
        scope.launch { resolve(id, lang) }
    }

    /** Looks the picked candidate up. */
    private suspend fun resolve(id: String, lang: String) {
        val food = food(id) ?: return
        change(id) { it.copy(lookup = ReviewLookup.Looking, row = null) }
        val answer = answerFor(food, lang)
        val spoken = (answer as? ReviewLookup.Found)?.suggestion?.takeIf { !it.isRecipe }?.spokenMealRow(food.item, id)
        // Another choice may have been made meanwhile: its own lookup answers for it.
        change(id) {
            if (it.choice != food.choice) it
            else it.copy(lookup = answer, row = spoken?.row, isUsualPortion = spoken?.isUsualPortion == true)
        }
    }

    private suspend fun answerFor(food: ReviewFood, lang: String): ReviewLookup {
        val candidate = food.candidate ?: return ReviewLookup.NoCandidate
        // The id comes from the server and becomes a URL path segment: anything else is never looked up.
        if (!isValidIngredientId(candidate.ingredientId)) return ReviewLookup.NotInCatalogue
        return try {
            lookup(candidate.ingredientId, lang)?.asSuggestion(lang, candidate.name)
                // A recipe with no component has nothing to add.
                ?.takeUnless { it.isRecipe && rowsFor(it).isEmpty() }
                ?.let(ReviewLookup::Found)
                ?: ReviewLookup.NotInCatalogue
        } catch (cancellation: CancellationException) {
            throw cancellation
        } catch (_: Exception) {
            ReviewLookup.Failed // Shown on the food, with "Réessayer".
        }
    }

    fun edit(id: String, row: MealIngredient) = change(id) {
        it.copy(row = row, isUsualPortion = it.isUsualPortion && row.quantity == it.row?.quantity)
    }

    fun remember(foods: List<AddedFood>) {
        added = added + foods
    }

    /** The food was added or ignored: it leaves the list, and its capture goes with its last food. */
    fun finish(food: ReviewFood) {
        foods = foods.filterNot { it.id == food.id }
        if (openId == food.id) openId = null
        if (replacing?.id == food.id) replacing = null
        captures.markHandled(food.captureId, food.index)
        if (entry(food.captureId)?.openItems?.isEmpty() == true) captures.delete(food.captureId)
    }

    /** A capture with no food in it is done with. */
    fun dismiss(captureId: String) = captures.delete(captureId)

    private fun change(id: String, update: (ReviewFood) -> ReviewFood) {
        foods = foods.map { if (it.id == id) update(it) else it }
    }
}
