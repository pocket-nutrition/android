// SPDX-License-Identifier: MPL-2.0
package org.pocketnutrition.ui

import java.io.IOException
import java.time.LocalDate
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.pocketnutrition.api.IngredientDetail
import org.pocketnutrition.core.IngredientSuggestion
import org.pocketnutrition.core.LocalizedText
import org.pocketnutrition.core.MealIngredient
import org.pocketnutrition.core.MealSlot
import org.pocketnutrition.model.JournalPatch
import org.pocketnutrition.model.SavedMeal
import org.pocketnutrition.model.addingFoods
import org.pocketnutrition.model.asSlotItem
import org.pocketnutrition.recognition.Candidate
import org.pocketnutrition.recognition.CaptureMeal
import org.pocketnutrition.recognition.Entry
import org.pocketnutrition.recognition.EntryState
import org.pocketnutrition.recognition.RecognitionResult
import org.pocketnutrition.recognition.RecognizedItem
import org.pocketnutrition.recognition.handlingItem
import org.pocketnutrition.recognition.openItems

/** "Du riz, une ratatouille et du tofu frit", from the add screen's side: what goes in at once, what waits. */
class CaptureReviewTest {

    private val day = LocalDate.of(2026, 11, 2)
    private val breakfast = CaptureMeal(MealSlot.BREAKFAST, day)
    private val captures = mutableMapOf<String, Entry>()
    private val meals = mutableListOf<SavedMeal>()
    private val adds = mutableListOf<Pair<CaptureMeal, List<MealIngredient>>>()
    private var isOffline = false
    private var onLookup: (String) -> Unit = {}

    private val catalogue = mapOf(
        "rice_white" to detail("rice_white", "riz blanc", 225.0, "boiled", "cooked", mapOf("boiled" to 2.7)),
        "tofu" to detail("tofu", "tofu", 85.0, "processed", "raw", mapOf("fried" to 0.73)),
        "off:1" to detail("off:1", "Ratatouille", 140.0, null, "cooked", emptyMap(), type = "off_product"),
        "off:2" to detail("off:2", "Ratatouille niçoise", 200.0, null, "cooked", emptyMap(), type = "off_product"),
    )

    private fun detail(
        id: String, name: String, serving: Double, state: String?, weighed: String, yields: Map<String, Double>, type: String = "ingredient",
    ) = IngredientDetail(
        ingredientId = id, names = listOf(LocalizedText("fr", name)), servingG = serving, typicalState = state,
        portionMeasuredState = weighed, yieldFactors = yields, productType = type,
    )

    private val review = CaptureReview(
        ReviewCaptures(
            find = captures::get,
            markHandled = { id, index -> captures[id]?.let { captures[id] = it.handlingItem(index) } },
            delete = { captures.remove(it) },
        ),
        scope = CoroutineScope(Dispatchers.Unconfined),
        lookup = { id, _ -> onLookup(id); if (isOffline) throw IOException("offline") else catalogue[id] },
    )

    private val state = AddScreenState(
        initialItems = emptyList(), initialSlot = MealSlot.BREAKFAST, review = review,
        live = LiveSlot(
            meals = { slot -> meals.filter { it.slot == slot } },
            day = day,
            add = { rows, meal, at ->
                adds += meal to rows
                val patch: JournalPatch = addingFoods(rows.map { it.asSlotItem() }, meal.slot, at ?: 0, 0) { "record${meals.size}${rows.first().id}" }
                meals += patch.upserts
                patch
            },
        ),
    )

    private fun candidate(id: String, type: String, exact: Boolean) = Candidate(id, id, 0.9, productType = type, exactMatch = exact)

    private fun dictate(meal: CaptureMeal = breakfast) {
        val items = listOf(
            RecognizedItem("du riz", candidates = listOf(candidate("rice_white", "ingredient", true))),
            RecognizedItem("une ratatouille", 1.0, "piece", candidates = listOf(candidate("off:1", "off_product", true), candidate("off:2", "off_product", false))),
            RecognizedItem("du tofu frit", cookingMethod = "fried", candidates = listOf(candidate("tofu", "ingredient", true))),
        )
        captures["c"] = Entry.pendingUpload("c", 0, "c.m4a", meal).copy(state = EntryState.READY, result = RecognitionResult("t", "fr", items))
    }

    private fun take() = runBlocking { state.takeCapture("c", "fr") }

    @Test
    fun `the sure foods go in at once, in one action, and the product waits`() {
        dictate()
        take()
        assertEquals(1, adds.size)
        assertEquals(breakfast, adds[0].first)
        assertEquals(listOf("rice_white" to 225.0, "tofu" to 85.0), adds[0].second.map { it.ingredientId to it.quantity })
        assertEquals(listOf(225.0, 85.0), review.added.map { it.usualQuantity })
        assertEquals(listOf("une ratatouille"), review.waiting(breakfast).map { it.item.rawText })
        assertEquals(listOf(1), captures["c"]?.openItems)
    }

    @Test
    fun `the last food added deletes the capture`() {
        dictate()
        take()
        val ratatouille = review.foods.single()
        assertEquals(140.0, ratatouille.row!!.quantity, 0.0)
        state.put(ratatouille.rows, ratatouille)
        assertTrue(review.foods.isEmpty())
        assertNull(captures["c"])
    }

    @Test
    fun `ignoring counts as handled, and a capture is taken once`() {
        dictate()
        take()
        take()
        assertEquals(1, adds.size)
        review.finish(review.foods.single())
        assertNull(captures["c"])
    }

    @Test
    fun `reopened, only what is left comes back`() {
        dictate()
        captures["c"] = captures.getValue("c").handlingItem(0).handlingItem(2)
        take()
        assertTrue(adds.isEmpty())
        assertEquals(1, review.foods.size)
    }

    @Test
    fun `without the network nothing is added, and a retry finds the food`() = runBlocking {
        dictate()
        isOffline = true
        take()
        assertTrue(adds.isEmpty())
        assertEquals(listOf(ReviewLookup.Failed), review.foods.map { it.lookup }.distinct())
        assertEquals(listOf(0, 1, 2), captures["c"]?.openItems)
        isOffline = false
        review.retry("c#0", "fr")
        assertEquals(225.0, review.food("c#0")!!.row!!.quantity, 0.0)
    }

    @Test
    fun `another choice keeps what was said, and editing drops the mark`() = runBlocking {
        dictate()
        take()
        val id = review.foods.single().id
        review.choose(id, 1, "fr")
        val chosen = review.food(id)!!
        assertEquals("off:2", chosen.row!!.ingredientId)
        assertTrue(chosen.isUsualPortion)
        review.edit(id, chosen.row.copy(quantity = 120.0))
        assertEquals(false, review.food(id)!!.isUsualPortion)
    }

    @Test
    fun `a food searched for instead takes the dictated one's place`() {
        dictate()
        take()
        state.searchOther(review.foods.single())
        assertEquals("une ratatouille", state.query)
        state.add(IngredientSuggestion("ratatouille_home", "ratatouille", servingG = 250.0, typicalState = "boiled", portionMeasuredState = "raw"))
        assertEquals("", state.query)
        assertNull(review.replacing)
        assertNull(captures["c"])
    }

    @Test
    fun `a sure food being replaced while the others are looked up is not added`() {
        dictate()
        onLookup = { id -> if (id == "tofu") state.searchOther(review.food("c#0")!!) }
        take()
        assertEquals(listOf("tofu"), adds.single().second.map { it.ingredientId })
        assertEquals("c#0", review.replacing?.id)
        assertEquals("du riz", state.query)
    }

    @Test
    fun `a food the meal already has can replace a dictated one`() {
        dictate()
        take()
        val rice = IngredientSuggestion("rice_white", "riz blanc", servingG = 225.0, typicalState = "boiled")
        assertTrue(state.isAdded(rice))
        state.searchOther(review.foods.single())
        assertFalse(state.isAdded(rice))
    }

    @Test
    fun `showing another meal ends the search for a replacement`() {
        dictate()
        take()
        state.searchOther(review.foods.single())
        state.chooseSlot(MealSlot.LUNCH)
        assertNull(review.replacing)
        assertEquals("", state.query)
        assertEquals(1, review.foods.size)
    }

    @Test
    fun `a capture of another meal goes into its own`() {
        val dinner = CaptureMeal(MealSlot.DINNER, day)
        dictate(dinner)
        take()
        assertEquals(dinner, adds.single().first)
        assertTrue(review.waiting(breakfast).isEmpty())
        assertTrue(state.lastAdd.strip.foodIds.isEmpty())
    }

    @Test
    fun `a capture with no food says so until it is ignored`() {
        captures["c"] = Entry.pendingUpload("c", 0, "c.m4a", breakfast).copy(state = EntryState.READY, result = RecognitionResult("euh"))
        take()
        assertEquals(listOf("c"), review.emptyCaptures(breakfast).map { it.localId })
        review.dismiss("c")
        assertTrue(review.emptyCaptures(breakfast).isEmpty())
    }
}
