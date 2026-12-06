// SPDX-License-Identifier: MPL-2.0
package org.pocketnutrition.ui

import android.Manifest
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.SnackbarHost
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.unit.dp
import java.time.LocalDate
import java.util.UUID
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.launch
import org.pocketnutrition.api.LanguageSettings
import org.pocketnutrition.api.PocketNutritionApi
import org.pocketnutrition.core.AddScreenMode
import org.pocketnutrition.core.CameraAccess
import org.pocketnutrition.core.IngredientSuggestion
import org.pocketnutrition.core.MealIngredient
import org.pocketnutrition.core.MealSlot
import org.pocketnutrition.core.SearchPill
import org.pocketnutrition.core.buildMealIngredient
import org.pocketnutrition.core.deduplicateByLabel
import org.pocketnutrition.core.design.PnColor
import org.pocketnutrition.core.mealSlotAt
import org.pocketnutrition.core.searchLimit
import org.pocketnutrition.core.unpackRecipe
import org.pocketnutrition.model.MealShortcutsStore
import org.pocketnutrition.model.SavedMeal
import org.pocketnutrition.model.dishItemOf
import org.pocketnutrition.model.loggedKcalTotal
import org.pocketnutrition.model.asMealItem
import org.pocketnutrition.model.asMealRow
import org.pocketnutrition.model.asRequest
import org.pocketnutrition.model.isQuickAddRow
import org.pocketnutrition.model.lockedToRawIfIndustrial
import org.pocketnutrition.recognition.CaptureCoordinator
import org.pocketnutrition.recognition.EntryState
import org.pocketnutrition.recognition.EntryStore
import org.pocketnutrition.recognition.defaultSelection
import org.pocketnutrition.recognition.deleteCapture
import org.pocketnutrition.recognition.resendCapture
import org.pocketnutrition.recognition.resolveImport

/** The search's debounce, the sandbox's interval: a keystroke that costs a request there costs one here. */
private const val SEARCH_DEBOUNCE_MS = 300L

/** A burst of changes to the meal (a typed weight, a held stepper) costs one request this long after the last. */
private const val TOTALS_DEBOUNCE_MS = 400L

/**
 * The add screen (meal-logging topic 3, step 5), a live view of one slot of one day (website#201 part C): every
 * add is written into the journal at once, one record per food, and shows in the slot bar's strip with its portion
 * and "Annuler" (website#211). There is no draft and no "Enregistrer": the back arrow closes, and nothing is lost
 * by leaving. iOS `MealBuilderView` is the
 * specification.
 *
 * DISH MODE (meal-logging step 6): the same screen composes a dish for Mes plats ([AddScreenMode]): its title
 * is the dish's name or "Nouveau plat", only the barcode tile stays, and the tray's "Enregistrer le plat"
 * names a new dish (the save-dish dialog) or gives an existing one its new foods. A dish is a draft until then,
 * so its "Annuler" asks before dropping foods (website#197).
 *
 * Top to bottom: the back arrow, the title "Déjeuner ⌄" (which slot of the day) and "⋮", the search field (no
 * microphone: the "Dicter" tile is the one way to dictate, website#202), then
 * - with the field empty, the three capture tiles (Code-barres · Photo · Dicter) and the tabs Récents ·
 *   Favoris · Mes plats, all data on the phone;
 * - while typing, the pills Tout · Aliments · Vendu en magasin · Mes plats with their counts, "Sur ce téléphone"
 *   on top under Tout, then the foods and two products (website#211).
 * Every row has a ★ and a "+" that adds the food at once with its usual portion; its tick says the food is in
 * the slot now, and a tap on it opens the food's sheet. The slot shows in a bar at the bottom: the strip of the
 * last add (its name, live kcal, "Annuler" and portion ladder), then its kcal and "Terminé", hidden while the
 * search has the keyboard; pulled up, it lists the slot's foods with the rows of Aujourd'hui and the Journal.
 *
 * The state is one [AddScreenState]; the pieces live beside this file: `AddScreenSearch` (header, field),
 * `AddScreenLists` (tiles, tabs, pills, sections), `AddScreenRows` (the shared row), `SlotTray` (the slot),
 * `AddStripBar` (the last add),
 * `MealTray` and `MealItemRow` (dish mode's tray and rows), `IngredientFeedbackSheet` ("Signaler"), and
 * [CaptureHost] (dictation and photo) with its [DictationPanel].
 *
 * THE COOKING METHOD. Each row carries its own method picker, collapsed behind a pill that states the
 * current answer; selecting a method runs `applyMethodChange` from the corpus, so the weight follows,
 * exactly as a sandbox card dragged between lanes. The sandbox's drag-between-lanes is a mouse interaction
 * that competes with scrolling on a phone; only the trigger diverges, never the behaviour.
 */
@Composable
internal fun MealBuilderScreen(
    /** The back arrow, system back, or dish mode's "Annuler" once confirmed. */
    onClose: () -> Unit,
    /** Meal mode: where every add is written, and the food sheet the tray's rows open. Null in dish mode. */
    slotActions: SlotFoodActions? = null,
    /** Meal mode: the day whose slot the screen shows (the "+"'s day; today from the tab bar). */
    day: LocalDate = LocalDate.now(),
    initialSlot: MealSlot = mealSlotAt(System.currentTimeMillis()),
    /** Dish mode: the dish's foods at the quantities it is saved with. */
    initialItems: List<MealIngredient> = emptyList(),
    /** Saved dishes and ★ favourites. */
    shortcuts: MealShortcutsStore,
    /** The journal's meals, for the Récents tab and the live slot. */
    pastMeals: () -> List<SavedMeal> = { emptyList() },
    /** Dictations and meal photos: the Photo and Dicter tiles. */
    captureStore: EntryStore? = null,
    captureCoordinator: CaptureCoordinator? = null,
    /**
     * The vault screen, which a capture opens when no account is linked. It is shown in place of this
     * screen's content, not as a screen of its own, so the meal in progress is still here when it closes.
     */
    vaultSetup: (@Composable (onClose: () -> Unit) -> Unit)? = null,
    /**
     * A meal, or a dish (meal-logging step 6, "dish mode"): "Nouveau plat", or the foods of a dish at the
     * quantities it is saved with ([initialItems]). Dish mode has no slot, no "⋮", no photo or dictation, and
     * its tray saves the dish.
     */
    mode: AddScreenMode = AddScreenMode.Meal,
    /** The dish's name in dish mode, its title; null for "Nouveau plat". */
    dishName: String? = null,
    /** A row to open in the pulled-up tray: the food tapped in a dish's detail. */
    openRowId: String? = null,
    /** Dish mode saved the dish: a new one once named, an existing one with its new foods. */
    onDishSaved: (dishId: String) -> Unit = {},
) {
    val scope = rememberCoroutineScope()
    val focusManager = LocalFocusManager.current
    val keyboardController = LocalSoftwareKeyboardController.current
    val state = remember {
        AddScreenState(
            initialItems, initialSlot, mode = mode, dishName = dishName, openRowId = openRowId,
            live = slotActions?.let { liveSlot(it, pastMeals, day) },
        )
    }
    var isSavingDish by remember { mutableStateOf(false) }
    var isQuickAdding by remember { mutableStateOf(false) }
    var confirmingDiscard by remember { mutableStateOf(false) }
    // The tray's rows are the slot's, with the same callbacks as on Aujourd'hui and in the Journal.
    val slotCallbacks = slotActions?.let { actions ->
        SlotCallbacks(
            openFood = actions::open,
            deleteFood = actions::delete,
            saveDish = {},
            deleteMeals = {},
            figuresOf = actions::figuresOf,
            pending = actions.pending,
        )
    }
    // Dish mode leaving with foods not saved asks first; meal mode has nothing to lose.
    val close = { if (state.hasUnsavedDish) confirmingDiscard = true else onClose() }
    BackHandler(enabled = state.hasUnsavedDish) { confirmingDiscard = true }

    // Captures made from this screen. Each result goes into the slot as soon as it is in, with its best
    // matches, editable like any other food. One that cannot be added in full stays in the journal.
    val capturedHere = remember { mutableStateListOf<String>() }
    val handledCaptures = remember { mutableStateListOf<String>() }
    var captureNotice by remember { mutableStateOf<CaptureNotice?>(null) }
    // The capture whose review screen ("Vérifier") is open over the builder, as iOS's sheet.
    var reviewingCapture by remember { mutableStateOf<String?>(null) }
    var captureError by remember { mutableStateOf<String?>(null) }

    // The vault setup, opened by a capture when no vault account is linked. Like the scanner it takes this
    // composable's place, so everything remembered above (the rows, the query) is kept.
    var showVault by remember { mutableStateOf(false) }
    BackHandler(enabled = showVault) { showVault = false }

    // Made before any early return below, so a recording, the launchers and the vault's state survive the
    // scanner and the vault setup taking the screen.
    // Dish mode has no capture: photo and dictation file a meal capture in the journal.
    val capture = if (captureStore != null && captureCoordinator != null && state.mode.showsCaptureTiles) {
        rememberCaptureHost(
            store = captureStore,
            coordinator = captureCoordinator,
            onCaptured = { capturedHere += it },
            onNeedsVault = { if (vaultSetup != null) showVault = true },
            onError = { captureError = it },
            snackbars = slotActions,
        )
    } else {
        null
    }
    // Back from the vault setup: the Photo and Dicter tiles lose their lock if an account was linked.
    LaunchedEffect(showVault) { if (!showVault) capture?.refreshVaultLink() }

    CaptureImports(state, captureStore, captureCoordinator, capturedHere, handledCaptures) { captureNotice = it }
    SearchEffect(state)
    TotalsEffect(state)

    // The tray follows what it holds (the slot's foods, or the dish's rows): a removed open row closes, and an
    // empty slot or dish folds the tray away. A row folding takes its weight field away without always
    // reporting the focus it had.
    LaunchedEffect(Unit) {
        snapshotFlow { if (state.live != null) state.slotFoods.map { it.item.id } else state.items.map { it.id } }
            .distinctUntilChanged()
            .collect { ids ->
                state.tray = state.tray.rowsChanged(ids)
                // One of the last add's foods left the slot (deleted, moved): its strip folds (website#211).
                if (state.live != null) state.lastAdd.slotChanged(ids)
            }
    }
    LaunchedEffect(state.tray.openRow) { state.isEditingWeight = false }
    BackHandler(enabled = state.tray.isExpanded) { state.tray = state.tray.collapse() }

    // Barcode scanning: the scanner replaces this composable's own content rather than swapping to a sibling
    // MainActivity Screen, so the meal survives opening and closing the camera.
    var showScanner by remember { mutableStateOf(false) }
    var permissionDialog by remember { mutableStateOf<CameraPermissionDialog?>(null) }
    val context = LocalContext.current
    val activity = remember(context) { context.findActivity() }
    val cameraPermissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) showScanner = true
    }
    // Closes just the scanner on system back: Compose resolves the innermost enabled BackHandler first.
    BackHandler(enabled = showScanner) { showScanner = false }

    if (showScanner) {
        // The lookup and its outcomes (searching, not found, failed) are the flow's own screens; only a
        // product comes back here.
        BarcodeScanFlow(
            onFound = found@{ product ->
                // A product arriving once the flow is closed is a leftover: ignored.
                if (!showScanner) return@found
                showScanner = false
                val rows = state.add(product.suggestion)
                if (!product.hasValues) state.unavailableRowIds += rows.map { it.id }
            },
            onReportMissing = { ean13 -> scope.launch { reportMissingBarcode(ean13) } },
            onClose = { showScanner = false },
        )
        return
    }

    if (showVault && vaultSetup != null) {
        vaultSetup { showVault = false }
        return
    }

    // "Vérifier": the review screen of a capture nothing could be added from, over the builder so the meal in
    // progress stays. What it hands back is added like any other row.
    val reviewEntry = reviewingCapture?.let { id -> captureStore?.find(id) }
    if (reviewEntry != null && captureStore != null && captureCoordinator != null) {
        BackHandler { reviewingCapture = null }
        VoiceReviewScreen(
            entry = reviewEntry,
            onBack = { reviewingCapture = null },
            onHandOff = { rows ->
                state.put(rows)
                deleteCapture(captureStore, captureCoordinator, reviewEntry.localId, scope)
                captureNotice = null
                reviewingCapture = null
            },
        )
        return
    }

    fun scanBarcode() {
        focusManager.clearFocus()
        // No Activity to read a permission status from: nothing safer to do than skip.
        val act = activity ?: return
        when (currentCameraAccess(act)) {
            CameraAccess.GRANTED -> showScanner = true
            CameraAccess.NOT_DETERMINED, CameraAccess.DENIED_RETRIABLE -> permissionDialog = CameraPermissionDialog.Explain
            CameraAccess.PERMANENTLY_DENIED -> permissionDialog = CameraPermissionDialog.Settings
        }
    }

    // The tray's button in dish mode: a new dish asks for its name and servings, an existing one takes the
    // foods as they are now.
    fun saveDish() {
        if (state.hasSaved || state.results == null) return
        val id = (state.mode as? AddScreenMode.Dish)?.id
        if (id == null) {
            isSavingDish = true
            return
        }
        state.hasSaved = true
        shortcuts.updateItems(id, state.dishItems, state.answeredKcalTotal)
        onDishSaved(id)
    }

    // Typing, the keyboard up: the collapsed tray steps aside for the results, and comes back with the keyboard
    // down (website#206). Read through derivedStateOf, so the keyboard's animation recomposes nothing frame by frame.
    val ime = WindowInsets.ime
    val density = LocalDensity.current
    val isKeyboardUp by remember(ime, density) { derivedStateOf { ime.getBottom(density) > 0 } }
    // The strip's weight keeps the bar (only the strip, on the keyboard) until the keyboard is down (website#211).
    LaunchedEffect(isKeyboardUp) { if (!isKeyboardUp) state.lastAdd.ownsKeyboard = false }
    val keepsBar = !isKeyboardUp || state.lastAdd.ownsKeyboard
    val showsTrayBar = state.showsAnyTray && !state.tray.isExpanded && keepsBar
    // The bar's height, strip included, so a snackbar sits right above it.
    var barHeightPx by remember { mutableIntStateOf(0) }
    // Scrolling or flinging the results puts the keyboard away (website#210), as iOS `scrollDismissesKeyboard`.
    val resultsScroll = rememberScrollState()
    val hideKeyboard = rememberHideKeyboard()
    LaunchedEffect(resultsScroll) {
        snapshotFlow { resultsScroll.isScrollInProgress }.filter { it }.collect { hideKeyboard() }
    }
    // Another pill lists other rows: they start from the top, "Voir les N produits ›" included (website#211).
    LaunchedEffect(state.pill) { resultsScroll.scrollTo(0) }
    val animate = remember(context) { animationsEnabled(context) }

    Box(modifier = Modifier.fillMaxSize().background(PnColor.SurfacePaper)) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                // The bottom inset is the tray's (its card reaches the screen's edge), or the list's without one. The
                // keyboard's is the screen's: the list and the tray sharing it would count it twice while the tray
                // slides away.
                .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal))
                .windowInsetsPadding(WindowInsets.ime.only(WindowInsetsSides.Bottom))
                // A tap anywhere but the field itself blurs it and hides the keyboard. The field's own
                // BasicTextField handles its presses first, so this never steals a tap meant to edit it.
                .pointerInput(Unit) {
                    detectTapGestures(onPress = {
                        focusManager.clearFocus()
                        keyboardController?.hide()
                    })
                },
        ) {
            AddHeader(
                state = state,
                onClose = close,
                canSaveDish = state.slotFoods.any { !it.item.isQuickAdd },
                onQuickAdd = { isQuickAdding = true },
                onSaveDish = { isSavingDish = true },
            )
            Column(
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                SearchField(
                    value = state.query,
                    onValueChange = state::type,
                    isSearching = state.isSearching,
                    // Looking for another food answers "done with the open row?": the tray goes down.
                    onFocused = {
                        state.tray = state.tray.searchFocused()
                        state.lastAdd.ownsKeyboard = false
                    },
                )
                CaptureStatusRows(
                    captureStore = captureStore,
                    captureCoordinator = captureCoordinator,
                    capturedHere = capturedHere,
                    handledCaptures = handledCaptures,
                    notice = captureNotice,
                    error = captureError,
                    onReview = { reviewingCapture = it },
                    onDismissNotice = { captureNotice = null },
                    onDismissError = { captureError = null },
                )
            }
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .then(if (showsTrayBar) Modifier else Modifier.windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Bottom)))
                    .verticalScroll(resultsScroll)
                    .padding(start = 16.dp, end = 16.dp, bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                if (state.isTyping) {
                    TypingContent(state, shortcuts)
                } else {
                    EmptyFieldContent(state, shortcuts, pastMeals, capture, onBarcode = ::scanBarcode)
                }
            }
            AnimatedVisibility(
                visible = keepsBar,
                enter = if (animate) fadeIn() + expandVertically() else EnterTransition.None,
                exit = if (animate) fadeOut() + shrinkVertically() else ExitTransition.None,
            ) {
                if (!state.tray.isExpanded) {
                    if (slotActions != null && slotCallbacks != null && state.showsSlotTray) {
                        SlotTrayBar(
                            state,
                            slotCallbacks,
                            slotActions,
                            onDone = {
                                state.lastAdd.dismiss()
                                close()
                            },
                            modifier = Modifier.onSizeChanged { barHeightPx = it.height },
                        )
                    }
                    if (state.mode.isDish && state.showsTray) CollapsedTray(state, onSave = ::saveDish)
                }
            }
        }
        AnimatedVisibility(
            visible = state.tray.isExpanded && state.showsAnyTray,
            enter = fadeIn() + slideInVertically { it / 3 },
            exit = fadeOut() + slideOutVertically { it / 3 },
        ) {
            if (slotCallbacks != null) SlotTraySheet(state, slotCallbacks) else ExpandedTray(state, onSave = ::saveDish)
        }
        // The slot rows' "supprimé · Annuler" and failures, above the slot bar (whose height counts the bottom inset),
        // or the keyboard. An add shows no snackbar here: the bar's strip has its own "Annuler" (website#211).
        slotActions?.let { actions ->
            SnackbarHost(
                actions.snackbar,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .then(
                        if (showsTrayBar) Modifier.padding(bottom = with(density) { barHeightPx.toDp() })
                        else Modifier.windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Bottom)),
                    ),
            )
        }
    }

    slotActions?.let { SlotFoodSheet(it) }
    if (isSavingDish) SaveDishDialogFor(state, shortcuts, onDishSaved) { isSavingDish = false }
    if (confirmingDiscard) {
        DishDiscardDialog(
            onDiscard = {
                confirmingDiscard = false
                onClose()
            },
            onKeep = { confirmingDiscard = false },
        )
    }
    if (isQuickAdding) {
        QuickAddDialog(
            onAdd = { kcal ->
                state.addQuickAdd(kcal, fromQuery = false)
                isQuickAdding = false
            },
            onDismiss = { isQuickAdding = false },
        )
    }
    capture?.let {
        DictationPanel(it, slotName = Strings.active.mealSlotName(state.slot))
        CaptureDialogs(it)
    }

    when (permissionDialog) {
        CameraPermissionDialog.Explain -> CameraPrePermissionDialog(
            onContinue = {
                activity?.let(::markCameraPermissionRequested)
                permissionDialog = null
                cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
            },
            onDismiss = { permissionDialog = null },
        )
        CameraPermissionDialog.Settings -> CameraSettingsDialog(
            onOpenSettings = {
                context.startActivity(
                    Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", context.packageName, null)),
                )
                permissionDialog = null
            },
            onDismiss = { permissionDialog = null },
        )
        null -> Unit
    }
}

/**
 * The catalogue search, debounced by 300 ms and cancelling the request in flight: an unaborted request can
 * resolve after a newer one and overwrite it. Keyed on the text and on [AddScreenState.searchRequest], which
 * Vendu en magasin bumps to ask again with the API's largest window.
 *
 * The previous text's results are dropped at once, not when the new ones land: leaving them up once showed
 * "Poule" (an Open Food Facts hen) while the field read "poulet", confidently the wrong food. The gap is a
 * spinner, not a flash of "Aucun résultat", which waits for the answer. Only a Vendu en magasin refetch keeps the
 * rows, since they answer the same text.
 */
@Composable
private fun SearchEffect(state: AddScreenState) {
    LaunchedEffect(state.query, state.searchRequest) {
        val keep = state.keepsResultsOnNextSearch
        state.keepsResultsOnNextSearch = false
        val trimmed = state.query.trim()
        if (trimmed.isEmpty()) {
            state.suggestions.clear()
            state.searchedQuery = ""
            state.searchedLimit = 0
            state.searchError = null
            state.isSearching = false
            // The next search starts on Tout, as a new search does.
            state.pill = SearchPill.ALL
            return@LaunchedEffect
        }
        state.isSearching = true
        if (!keep) {
            state.suggestions.clear()
            delay(SEARCH_DEBOUNCE_MS)
        }
        val limit = searchLimit(state.pill)
        // NOT runCatching: it catches the CancellationException thrown each time this effect is superseded
        // by the next keystroke, and the person would then read an error on perfectly normal typing.
        try {
            val lang = LanguageSettings.effective
            val found = PocketNutritionApi.search(trimmed, lang = lang, limit = limit)
            // The corpus rule: collapses the duplicate labels the API returns, pins recipes on top, and
            // prefers the active language once there are enough same-language results. The pills count
            // these rows, so a count always matches the rows listed.
            state.suggestions.clear()
            state.suggestions.addAll(deduplicateByLabel(found.rows, preferLang = lang))
            state.searchedQuery = trimmed
            state.searchedLimit = limit
            state.searchError = null
        } catch (cancellation: CancellationException) {
            throw cancellation
        } catch (failure: Exception) {
            state.suggestions.clear()
            state.searchError = Strings.active.failureText(failure)
        }
        state.isSearching = false
    }
}

/**
 * Totals follow the meal: reacting to the rows rather than calling a recompute from every place that
 * changes them (add, the ladder, the method sheet, removal, a capture) means none can forget it. A pure
 * quantity change is rescaled from each row's last answer without a request; otherwise a burst of changes
 * costs one request 400 ms after the last, and collectLatest drops the one in flight when the rows change.
 */
@Composable
private fun TotalsEffect(state: AddScreenState) {
    LaunchedEffect(Unit) {
        snapshotFlow { state.items.toList() to state.totalsAttempt }.distinctUntilChanged().collectLatest { (rows, _) ->
            if (rows.isEmpty()) {
                state.results = null
                state.errorMessage = null
                state.isComputingTotals = false
                state.profileCache.clear()
                return@collectLatest
            }
            val rescaled = rescaledResults(rows, state.profileCache)
            if (rescaled != null) {
                state.results = rescaled
                state.errorMessage = null
                state.isComputingTotals = false
                return@collectLatest
            }
            delay(TOTALS_DEBOUNCE_MS)
            state.isComputingTotals = true
            val requested = rows.filterNot { it.isQuickAddRow }
            try {
                val answers = PocketNutritionApi.analyse(requested.map { it.asRequest() })
                state.results = mergeQuickAdd(rows, answers)
                state.errorMessage = null
                requested.zip(answers).forEach { (row, profile) -> state.profileCache[row.id] = baselineOf(row, profile) }
            } catch (cancellation: CancellationException) {
                throw cancellation
            } catch (failure: Exception) {
                state.errorMessage = Strings.active.failureText(failure)
            }
            state.isComputingTotals = false
        }
    }
}

/**
 * Adds each capture made here once it is ready, with its best matches. One collector, processing ready
 * captures one after another: keyed on Unit so handling one (which changes the ready list) never cancels a
 * lookup still in flight. A capture that cannot be added in full stays, for "Vérifier" here or in the journal.
 */
@Composable
private fun CaptureImports(
    state: AddScreenState,
    captureStore: EntryStore?,
    captureCoordinator: CaptureCoordinator?,
    capturedHere: List<String>,
    handledCaptures: MutableList<String>,
    onNotice: (CaptureNotice) -> Unit,
) {
    val scope = rememberCoroutineScope()
    LaunchedEffect(Unit) {
        val store = captureStore ?: return@LaunchedEffect
        val coordinator = captureCoordinator ?: return@LaunchedEffect
        snapshotFlow {
            capturedHere.filter { id -> id !in handledCaptures && store.find(id)?.state == EntryState.READY }
        }.collect { ready ->
            for (id in ready) {
                handledCaptures += id
                val recognized = store.find(id)?.result?.items.orEmpty()
                val plan = try {
                    resolveImport(
                        items = recognized,
                        selections = recognized.map(::defaultSelection),
                        lang = LanguageSettings.effective,
                        lookup = { PocketNutritionApi.ingredientDetail(it) },
                    )
                } catch (cancellation: CancellationException) {
                    throw cancellation
                } catch (_: Exception) {
                    null // A lookup failed: the capture stays, for "Vérifier" here or in the journal.
                }
                captureNoticeFor(id, plan?.rows?.size ?: 0, plan?.skipped.orEmpty().map { it.rawText })?.let(onNotice)
                if (plan == null || plan.rows.isEmpty()) continue
                // One action, one strip ("N aliments ajoutés · Annuler"), which also says a capture was added in full.
                state.put(plan.rows)
                // As on iOS: once rows are in, the capture goes. A transient failure aborts the whole lookup
                // here, so every skip is final.
                deleteCapture(store, coordinator, id, scope)
            }
        }
    }
}

/** What the captures made here are doing (ready ones are added and leave), the last outcome, and an error. */
@Composable
private fun CaptureStatusRows(
    captureStore: EntryStore?,
    captureCoordinator: CaptureCoordinator?,
    capturedHere: List<String>,
    handledCaptures: MutableList<String>,
    notice: CaptureNotice?,
    error: String?,
    onReview: (String) -> Unit,
    onDismissNotice: () -> Unit,
    onDismissError: () -> Unit,
) {
    val scope = rememberCoroutineScope()
    if (captureStore != null && captureCoordinator != null) {
        capturedHere.filter { it !in handledCaptures }.forEach { id ->
            captureStore.find(id)?.let { entry ->
                CaptureBannerRow(
                    entry = entry,
                    onSendNow = { captureCoordinator.sendNow(id) },
                    onResend = { resendCapture(captureStore, captureCoordinator, entry) },
                    onDismiss = {
                        handledCaptures += id
                        deleteCapture(captureStore, captureCoordinator, id, scope)
                    },
                )
            }
        }
    }
    notice?.let { CaptureNoticeRow(it, onReview = onReview, onDismiss = onDismissNotice) }
    error?.let { CaptureErrorRow(it, onDismiss = onDismissError) }
}

/**
 * The rows one tap on a suggestion produces: several for a recipe, one for anything else.
 *
 * Components go through [buildMealIngredient] rather than [asMealRow] because the recipe supplies each one's
 * method and weight, so there is nothing to fall back to; a component it refuses is dropped, matching iOS.
 */
internal fun rowsFor(suggestion: IngredientSuggestion): List<MealIngredient> {
    if (!suggestion.isRecipe) return listOf(suggestion.asMealRow())
    return unpackRecipe(suggestion).mapNotNull { component ->
        buildMealIngredient(component, UUID.randomUUID().toString())
            ?.lockedToRawIfIndustrial(component.suggestion.isProduct)
    }
}

/**
 * "Enregistrer comme plat" (meal mode's "⋮": the slot's foods as they are now, each with its logged kcal) or a new
 * dish's name and servings (dish mode's "Enregistrer le plat", with the API's last answer for its foods).
 */
@Composable
private fun SaveDishDialogFor(
    state: AddScreenState,
    shortcuts: MealShortcutsStore,
    onDishSaved: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    if (!state.mode.isDish) {
        val items = state.slotFoods.map { it.item }
        SaveDishDialog(
            items = items,
            onSave = { name, servings -> shortcuts.saveDish(name, servings, items.mapNotNull(::dishItemOf), items.loggedKcalTotal()) },
            onDismiss = onDismiss,
        )
        return
    }
    SaveDishDialog(
        items = state.items.map { it.asMealItem() },
        onSave = { name, servings ->
            val dish = shortcuts.saveDish(name, servings, state.dishItems, state.answeredKcalTotal)
            state.hasSaved = true
            onDishSaved(dish.id)
        },
        onDismiss = onDismiss,
    )
}
