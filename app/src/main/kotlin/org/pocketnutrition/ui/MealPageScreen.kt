// SPDX-License-Identifier: MPL-2.0
package org.pocketnutrition.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.IconButton
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.time.LocalDate
import java.time.ZoneId
import kotlinx.coroutines.launch
import org.pocketnutrition.R
import org.pocketnutrition.api.LanguageSettings
import org.pocketnutrition.core.MealSlot
import org.pocketnutrition.core.design.PnRadius
import org.pocketnutrition.core.freshFoodIds
import org.pocketnutrition.core.roundHalfUp
import org.pocketnutrition.model.DailyTargetsController
import org.pocketnutrition.model.DayTargetsState
import org.pocketnutrition.model.JournalStore
import org.pocketnutrition.model.MealItem
import org.pocketnutrition.model.MealShortcutsStore
import org.pocketnutrition.model.SlotFood
import org.pocketnutrition.model.YesterdayOffer
import org.pocketnutrition.model.asMealIngredient
import org.pocketnutrition.model.dishItemOf
import org.pocketnutrition.model.isAwaitingFigures
import org.pocketnutrition.model.loggedKcalTotal
import org.pocketnutrition.model.targets

/**
 * A meal's own page (proposal E, design `products/proposals/sheet-stack.md`): one slot of one day, the same for today
 * and a past day, pushed from Aujourd'hui and the Journal. As iOS `MealPageView`.
 *
 * Top to bottom: the back arrow and "⋮" (the slot menu: Enregistrer comme plat, Supprimer le repas), the slot's name
 * and the date, the summary ([MealSummaryCard]), the foods (the rows of Aujourd'hui), then the bottom, which is only
 * for actions: "Ajouter un aliment" at rest, the food editor ([MealFoodEditor]) once a food is selected. A selected
 * row is outlined and the others fade; title, summary and list never move between the two.
 *
 * The add screen opens over the page as a full-height sheet ([addScreen]); closing it comes back here, where the
 * foods added meanwhile light up, then fade. Never more than two layers: this page and one sheet.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun MealPageScreen(
    day: LocalDate,
    slot: MealSlot,
    /** A food tapped on Aujourd'hui or in the Journal: the page opens with it selected. */
    initialItemId: String?,
    /** A slot's "+" or the bar's: the page opens with the add screen over it at once. */
    opensAdd: Boolean,
    store: JournalStore,
    /** Today, from the caller: only today's empty meal offers yesterday's foods. */
    today: LocalDate,
    /** The daily-targets controller while the feature is on, null when its preview switch is off. */
    targets: DailyTargetsController?,
    /** Nutriments affichés, as the day summary shows them. */
    chosenNutrients: List<String>,
    slotFoods: SlotFoodActions,
    shortcuts: MealShortcutsStore,
    /** The add screen on this day's slot, shown in the sheet; it calls back when closed. */
    addScreen: @Composable (onClose: () -> Unit) -> Unit,
    /** The vault screen, for a report started without an account. */
    vaultSetup: @Composable (onClose: () -> Unit) -> Unit,
    onBack: () -> Unit,
) {
    val theme = LocalPnTheme.current
    val zone = ZoneId.systemDefault()
    val lang = LanguageSettings.effective
    val strings = Strings.active
    val scope = rememberCoroutineScope()
    val dayMeals = DayMeals(day, store.meals, emptyList(), zone)
    val foods = dayMeals.foodsIn(slot)
    val slotMeals = dayMeals.mealsIn(slot)
    fun currentIds(): List<String> = DayMeals(day, store.meals, emptyList(), zone).foodsIn(slot).map { it.item.id }

    // The add sheet, and the slot's foods when it opened: those added meanwhile light up once it closes.
    var adding by rememberSaveable { mutableStateOf(opensAdd) }
    var baseline by rememberSaveable { mutableStateOf(if (opensAdd) currentIds() else null) }
    var fresh by remember { mutableStateOf(FreshRows()) }
    var dishItems by remember { mutableStateOf<List<MealItem>?>(null) }
    var confirmingDelete by remember { mutableStateOf(false) }

    // The food tapped elsewhere is selected once; leaving the page closes the editor.
    var selectedInitially by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        if (selectedInitially) return@LaunchedEffect
        selectedInitially = true
        if (initialItemId != null && !opensAdd) slotFoods.open(initialItemId) else slotFoods.close()
    }
    DisposableEffect(Unit) { onDispose { slotFoods.close() } }

    val selection = slotFoods.selectedFood()?.takeIf { (meal, _) -> slotMeals.any { it.id == meal.id } }
    // The selected food went meanwhile (deleted, its slot deleted): nothing left to edit.
    LaunchedEffect(slotFoods.openItemId, selection == null) {
        if (slotFoods.openItemId != null && selection == null) slotFoods.close()
    }
    val selectedFood = selection?.let { (meal, item) -> SlotFood(meal.id, item, isAwaitingFigures(item, meal)) }

    // The selected food's last figures, kept while the server computes its new portion, so the summary follows the
    // weight on screen live.
    val savedFigures = selection?.let { (meal, item) ->
        foodSummaryNutrients(meal, item)?.let { nutrients ->
            val portion = item.asMealIngredient(id = item.id)
            KnownFigures(nutrients, portion.quantity, portion.cookingMethod, portion.measuredState)
        }
    }
    var known by remember(slotFoods.openItemId) { mutableStateOf<KnownFigures?>(null) }
    SideEffect { if (savedFigures != null) known = savedFigures }
    val focusNutrients = if (selection == null) null else liveFocusNutrients(savedFigures ?: known, slotFoods.editingRow)
    val focusKcal = focusNutrients?.get("energyKcal")?.let(::roundHalfUp)

    val state = targets?.stateFor(day)
    val dayTargets = state?.takeIf { it != DayTargetsState.None && it != DayTargetsState.NeedsConnection }?.targets
    val summary = MealSummaryModel(
        dayMeals = dayMeals.meals,
        slotMeals = slotMeals,
        targets = dayTargets,
        chosen = chosenNutrients,
        lang = lang,
        food = selection?.let { (_, item) -> FocusedFood(if (item.isQuickAdd) strings.quickAddNote else item.label, focusNutrients) },
    )

    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val openAdd = {
        slotFoods.close()
        baseline = currentIds()
        adding = true
    }
    val addClosed = {
        fresh = FreshRows(freshFoodIds(baseline.orEmpty().toSet(), currentIds()).toSet(), fresh.generation + 1)
        baseline = null
        adding = false
    }
    val closeAdd: () -> Unit = { scope.launch { sheetState.hide() }.invokeOnCompletion { addClosed() } }

    val callbacks = SlotCallbacks(
        openMeal = { _, itemId -> itemId?.let(slotFoods::open) },
        deleteFood = slotFoods::delete,
        saveDish = { dishItems = it },
        deleteMeals = { meals -> meals.forEach(store::delete) },
        figuresOf = slotFoods::figuresOf,
        pending = slotFoods.pending,
    )
    val density = LocalDensity.current
    var bottomHeightPx by remember { mutableIntStateOf(0) }

    Box(modifier = Modifier.fillMaxSize().background(theme.screenGround)) {
        Column(modifier = Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal))) {
            PnHeader {
                PageBar(
                    slot = slot,
                    canSaveDish = foods.any { !it.item.isQuickAdd },
                    canDelete = foods.isNotEmpty(),
                    onBack = onBack,
                    onSaveDish = { dishItems = foods.map { it.item } },
                    onDelete = { confirmingDelete = true },
                )
            }
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(start = 20.dp, end = 20.dp, bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                // The meal's name and its day belong to the header: its band follows them as they scroll under the bar,
                // and continues under the summary card.
                PnHeader(cardFollows = true) {
                    Text(
                        strings.mealSlotName(slot),
                        color = pnHeaderColors.foreground,
                        fontFamily = FontFamily.Serif,
                        fontSize = 34.sp,
                        modifier = Modifier.semantics { heading() },
                    )
                    Text(journalLongDate(day, lang), color = pnHeaderColors.foregroundSoft, fontSize = 15.sp)
                }
                MealSummaryCard(summary)
                if (state == DayTargetsState.NeedsConnection) {
                    Text(Strings.active.targetsNeedConnection, color = theme.foregroundSoft, fontSize = 12.sp)
                }
                if (foods.isEmpty()) {
                    EmptyMeal(offers = if (day == today) slotFoods.yesterdayOffers(slot) else emptyList(), lang = lang) { source ->
                        slotFoods.copyYesterday(slot, source)
                    }
                } else {
                    SlotFoodCard(
                        foods = foods,
                        lang = lang,
                        callbacks = callbacks,
                        onTapFood = slotFoods::open,
                        selectedId = selectedFood?.item?.id,
                        freshIds = fresh,
                        liveKcal = { id -> if (id == selectedFood?.item?.id) focusKcal else null },
                    )
                }
            }
            Box(Modifier.onSizeChanged { bottomHeightPx = it.height }) {
                if (selectedFood != null) {
                    MealFoodEditor(selectedFood, slotFoods, kcal = focusKcal, lang = lang, vaultSetup = vaultSetup)
                } else {
                    LeafPillButton(
                        strings.mealPageAddFood,
                        icon = R.drawable.ic_add,
                        modifier = Modifier
                            .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Bottom))
                            .padding(start = 20.dp, end = 20.dp, top = 8.dp, bottom = 12.dp),
                        onClick = openAdd,
                    )
                }
            }
        }
        // "« Riz » supprimé · Annuler" above the bottom; the add sheet shows its own.
        if (!adding) {
            SnackbarHost(
                slotFoods.snackbar,
                modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = with(density) { bottomHeightPx.toDp() }),
            )
        }
    }

    if (adding) {
        PnBottomSheet(
            onDismissRequest = addClosed,
            sheetState = sheetState,
            // The add screen places itself under the status bar and over the keyboard, as it does full screen.
            contentWindowInsets = { WindowInsets(0) },
            dragHandle = null,
        ) {
            addScreen(closeAdd)
        }
    }

    dishItems?.let { items ->
        SaveDishDialog(
            items = items,
            onSave = { name, servings -> shortcuts.saveDish(name, servings, items.mapNotNull(::dishItemOf), items.loggedKcalTotal()) },
            onDismiss = { dishItems = null },
        )
    }
    if (confirmingDelete) {
        SlotDeleteConfirmation(
            slot = slot,
            onConfirm = {
                confirmingDelete = false
                slotFoods.close()
                callbacks.deleteMeals(slotMeals)
                // As iOS: the meal is gone, so is its page.
                onBack()
            },
            onDismiss = { confirmingDelete = false },
        )
    }
}

/** The back arrow, then "⋮": the slot menu. */
@Composable
private fun PageBar(
    slot: MealSlot,
    canSaveDish: Boolean,
    canDelete: Boolean,
    onBack: () -> Unit,
    onSaveDish: () -> Unit,
    onDelete: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(start = 4.dp, end = 4.dp, top = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconButton(onClick = onBack, modifier = Modifier.semantics { contentDescription = Strings.active.questionnaireBack }) {
            PnIcon(R.drawable.ic_chevron_right, tint = pnHeaderColors.foreground, modifier = Modifier.rotate(180f), size = 28.dp)
        }
        Box(Modifier.weight(1f))
        SlotMenu(slot = slot, canSaveDish = canSaveDish, onSaveDish = onSaveDish, onDelete = onDelete, canDelete = canDelete, tint = pnHeaderColors.foreground)
    }
}

/** An empty meal: "Pas encore noté", and on today yesterday's foods of that slot ("Comme hier"). */
@Composable
private fun EmptyMeal(offers: List<YesterdayOffer>, lang: String, onCopy: (MealSlot) -> Unit) {
    val theme = LocalPnTheme.current
    val shape = RoundedCornerShape(PnRadius.Default)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .pnCard(theme, shape)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Text(Strings.active.todayNotLoggedYet, color = theme.foregroundSoft, fontSize = 15.sp)
        if (offers.isNotEmpty()) YesterdayOffers(offers, lang, onCopy)
    }
}
