// SPDX-License-Identifier: MPL-2.0
package org.pocketnutrition

import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.material3.SnackbarHostState
import kotlinx.coroutines.launch
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.rememberSaveable
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import androidx.compose.runtime.LaunchedEffect
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import org.pocketnutrition.api.ApiSettings
import org.pocketnutrition.api.LanguageSettings
import org.pocketnutrition.core.AddScreenMode
import org.pocketnutrition.core.MealIngredient
import org.pocketnutrition.core.MealSlot
import org.pocketnutrition.core.mealSlotAt
import org.pocketnutrition.model.JournalStore
import org.pocketnutrition.model.journalMealCount
import org.pocketnutrition.model.MealShortcutsStore
import org.pocketnutrition.model.latestFoodUses
import org.pocketnutrition.model.asSlotItem
import org.pocketnutrition.model.AppTab
import org.pocketnutrition.ui.AboutScreen
import org.pocketnutrition.ui.AppTabs
import org.pocketnutrition.ui.DishDetailScreen
import org.pocketnutrition.ui.DishesScreen
import org.pocketnutrition.ui.dishFileUri
import org.pocketnutrition.ui.JournalScreen
import org.pocketnutrition.ui.SlotFoodActions
import org.pocketnutrition.ui.MealBuilderScreen
import org.pocketnutrition.ui.NutrientsShownScreen
import org.pocketnutrition.ui.PocketNutritionTheme
import org.pocketnutrition.recognition.Entry
import org.pocketnutrition.recognition.EntryState
import org.pocketnutrition.recognition.EntryStore
import org.pocketnutrition.recognition.captureRecordIdsAwaitingImport
import org.pocketnutrition.recognition.RecognitionApi
import org.pocketnutrition.recognition.RecognitionSettings
import org.pocketnutrition.recognition.ServerNotices
import org.pocketnutrition.recognition.refreshOnce
import org.pocketnutrition.recognition.settleReadyTicket
import org.pocketnutrition.recognition.CaptureCoordinator
import org.pocketnutrition.recognition.defaultSelection
import org.pocketnutrition.recognition.deleteCapture
import org.pocketnutrition.recognition.driveStoredCapture
import org.pocketnutrition.recognition.resendCapture
import org.pocketnutrition.recognition.resolveImport
import org.pocketnutrition.api.PocketNutritionApi
import org.pocketnutrition.ui.findActivity
import org.pocketnutrition.ui.holdSplashUntilIconAnimationEnds
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.LifecycleOwner
import kotlinx.coroutines.CancellationException
import org.pocketnutrition.ui.SettingsScreen
import org.pocketnutrition.ui.VoiceReviewScreen
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import org.pocketnutrition.api.ReferenceIntakesCache
import org.pocketnutrition.model.DailyTargetsController
import org.pocketnutrition.model.DailyTargetsFlag
import org.pocketnutrition.model.NutrientsShownStore
import org.pocketnutrition.model.TargetsStore
import org.pocketnutrition.model.nutrientsShownTargetsOn
import org.pocketnutrition.ui.targets.DayDetailScreen
import org.pocketnutrition.ui.targets.DayTargetsHeader
import org.pocketnutrition.ui.targets.ExplanationScreen
import org.pocketnutrition.ui.targets.QuestionnaireScreen
import org.pocketnutrition.ui.targets.TargetsEditorScreen
import org.pocketnutrition.ui.targets.TargetsHubScreen
import org.pocketnutrition.ui.targets.TrendsScreen
import org.pocketnutrition.ui.targets.WeekScreen
import org.pocketnutrition.ui.targets.WeightScreen
import org.pocketnutrition.ui.servers.NutritionServerScreen
import org.pocketnutrition.ui.servers.RecognitionServerScreen
import org.pocketnutrition.ui.servers.ServersScreen
import org.pocketnutrition.ui.vault.VaultScreen
import org.pocketnutrition.vault.CaptureCleanupStateFile
import org.pocketnutrition.vault.CaptureRecordCleaner
import org.pocketnutrition.vault.JournalSyncLocal
import org.pocketnutrition.vault.MealRecordCodec
import org.pocketnutrition.vault.TargetsRecordCodec
import org.pocketnutrition.vault.TargetsSyncLocal
import org.pocketnutrition.vault.VaultAccountModel
import org.pocketnutrition.vault.VaultClient
import org.pocketnutrition.vault.VaultCrypto
import org.pocketnutrition.vault.VaultSettings
import org.pocketnutrition.vault.VaultSyncCoordinator
import org.pocketnutrition.vault.VaultSyncStateFile

/**
 * Hosts the whole app.
 *
 * Navigation is a sealed interface and a remembered value rather than a navigation library: adding one
 * would mean a dependency, a route DSL and a back-stack model for destinations that never take an argument
 * beyond what is already held here. [Screen.Tabs] is the tab shell ([AppTabs]); the selected [AppTab] is
 * remembered beside it, so a screen opened from a tab returns to that tab.
 */
class MainActivity : ComponentActivity() {

    /**
     * A `.pndishes` file opened from another app (VIEW) or sent to this one (SEND): Mes plats shows its import
     * sheet, then hands it back ([dishFileUri]).
     */
    private val incomingDishFile = mutableStateOf<Uri?>(null)

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        dishFileUri(intent)?.let { incomingDishFile.value = it }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Only on a fresh start: an activity recreated for a language change has already offered the file.
        if (savedInstanceState == null) incomingDishFile.value = dishFileUri(intent)
        // Lets the Android 12+ launch animation finish instead of ending at the first frame. It holds
        // only the splash back: everything below, setContent included, still runs at once beneath it.
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) holdSplashUntilIconAnimationEnds()
        // Must run before anything calls PocketNutritionApi — see ApiSettings' own doc comment for
        // why this is an explicit call here rather than an Application subclass.
        ApiSettings.init(applicationContext)
        LanguageSettings.init(applicationContext)
        RecognitionSettings.init(applicationContext)
        // Nothing is asked here: the server's messages are read only when a server is turned on or the add
        // screen opens, never at launch.
        ServerNotices.init(filesDir)
        DailyTargetsFlag.init(applicationContext)
        VaultSettings.init(applicationContext)
        // Constructed once here rather than per-composable: the store reads its file in init, so this
        // keeps that to a single read at launch.
        val store = JournalStore(File(filesDir, "journal.json"))
        // Entries and recordings of voice captures; both are excluded from backup. Retention (7 days)
        // and the orphan-audio sweep run here, once, at launch.
        val voiceStore = EntryStore(File(filesDir, "recognition_entries.json"), File(filesDir, "recognition_audio"))
        // Saved dishes and pins: local only, excluded from backup like the journal.
        val shortcuts = MealShortcutsStore(File(filesDir, "meal_shortcuts.json"))
        // Pins made before favourites carried a portion get the portion of the food's latest use (once:
        // the migration writes only when something changed).
        shortcuts.migrateFavourites(latestFoodUses(store.meals))
        // Daily targets: the profile, overrides and weights (health data, excluded from backup) and the
        // cached EFSA table from GET /reference-intakes (never bundled).
        val targetsStore = TargetsStore(File(filesDir, "daily_targets.json"))
        // Nutriments affichés with targets off (with targets on, the list is the watch list in targetsStore).
        val nutrientsShown = NutrientsShownStore(File(filesDir, "nutrients_shown.json"))
        val targets = DailyTargetsController(
            journal = store,
            store = targetsStore,
            reference = ReferenceIntakesCache(File(filesDir, "reference_intakes.json")),
        )
        // Vault sync bookkeeping (record ids and revisions, no content), one file per kind of record.
        val syncFiles = VaultSyncFiles(
            journal = VaultSyncStateFile(File(filesDir, "journal_vault_sync.json")),
            targets = VaultSyncStateFile(File(filesDir, "targets_vault_sync.json")),
            captures = CaptureCleanupStateFile(File(filesDir, "captures_vault_sync.json")),
        )
        setContent {
            PocketNutritionTheme {
                PocketNutritionApp(store, voiceStore, shortcuts, targets, targetsStore, nutrientsShown, syncFiles, incomingDishFile)
            }
        }
    }
}

// Internal rather than private so the saved-state round trip can be unit-tested; nothing outside this file
// navigates.
@Serializable
internal sealed interface Screen {
    /** The four tabs; which one shows is remembered apart, as an [AppTab]. */
    @Serializable data object Tabs : Screen

    /**
     * The add screen, a live view of one slot of one day: the "+"'s day (today from the tab
     * bar), as an epoch day, and its slot. What is added goes into that day's slot at once.
     */
    @Serializable data class Building(val epochDay: Long, val slot: MealSlot) : Screen {
        val day: LocalDate get() = LocalDate.ofEpochDay(epochDay)

        companion object {
            fun on(day: LocalDate, slot: MealSlot) = Building(day.toEpochDay(), slot)
        }
    }
    /** A dish of Mes plats, edited in place (meal-logging step 6). */
    @Serializable data class DishDetail(val dishId: String) : Screen

    /**
     * The add screen in dish mode: "Nouveau plat" ([dishId] null, from Mes plats), or a dish's foods (from its
     * detail), open on the search or on the food [openItemId] in the tray.
     */
    @Serializable data class DishBuilding(val dishId: String? = null, val openItemId: String? = null) : Screen

    /** Reached from the Paramètres tab's last row. */
    @Serializable data object About : Screen
    /** Reached from the Paramètres tab, or from the Journal tab's card offering the vault. */
    @Serializable data object Vault : Screen
    @Serializable data class VoiceReview(val localId: String) : Screen

    // Daily targets. `day` is an ISO local date.
    @Serializable data object TargetsHub : Screen
    @Serializable data object Questionnaire : Screen
    @Serializable data object TargetsEditor : Screen
    @Serializable data class Explanation(val day: String) : Screen
    @Serializable data object Weight : Screen
    @Serializable data class DayDetail(val day: String) : Screen
    @Serializable data class Week(val day: String) : Screen
    @Serializable data class Trends(val key: String, val day: String) : Screen

    /** Paramètres → Nutriments affichés. */
    @Serializable data object NutrientsShown : Screen

    // Paramètres → Serveurs (contract 2.26.0) and its screens.
    @Serializable data object Servers : Screen
    @Serializable data object ServersNutrition : Screen
    @Serializable data object ServersRecognition : Screen
    /**
     * The vault screen opened from the Servers list, or from the recognition screen's "Activer le coffre-fort"
     * ([fromRecognition]): back returns there rather than to the tabs.
     */
    @Serializable data class ServersVault(val fromRecognition: Boolean = false) : Screen
}

/**
 * Where system back goes: the tabs, on the tab the screen was opened from, except inside the daily-targets
 * screens, which nest. On the tabs themselves, back goes to Aujourd'hui, then leaves ([AppTab.backDestination]).
 */
private fun Screen.parent(): Screen = when (this) {
    Screen.Questionnaire -> Screen.TargetsHub
    Screen.TargetsEditor -> Screen.TargetsHub
    is Screen.Explanation -> Screen.DayDetail(day)
    Screen.Weight -> Screen.TargetsHub
    is Screen.Week -> Screen.DayDetail(day)
    is Screen.Trends -> Screen.DayDetail(day)
    // Dish mode returns to where it came from: the dish's detail, or Mes plats for a new dish.
    is Screen.DishBuilding -> dishId?.let { Screen.DishDetail(it) } ?: Screen.Tabs
    Screen.ServersNutrition -> Screen.Servers
    Screen.ServersRecognition -> Screen.Servers
    is Screen.ServersVault -> if (fromRecognition) Screen.ServersRecognition else Screen.Servers
    else -> Screen.Tabs
}

private val screenJson = Json { ignoreUnknownKeys = true }

/**
 * Work that must finish once the app has gone to the background, the activity possibly with it: the vault
 * sync's last flush, and a dictation released as the app leaves. Main-thread, like the coordinators' own scope.
 */
private val processScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

/**
 * How long a dictation sent as the app leaves may keep trying in the background (offline, it backs off). The
 * upload itself is bounded by its own deadline; whatever is left is sent at the next foreground.
 */
private const val BACKGROUND_SEND_MS = 120_000L

private val ScreenSaver = Saver<Screen, String>(
    save = { screenJson.encodeToString(Screen.serializer(), it) },
    restore = { runCatching { screenJson.decodeFromString(Screen.serializer(), it) }.getOrNull() },
)

private class VaultSyncFiles(val journal: VaultSyncStateFile, val targets: VaultSyncStateFile, val captures: CaptureCleanupStateFile)

@Composable
private fun PocketNutritionApp(
    store: JournalStore,
    voiceStore: EntryStore,
    shortcuts: MealShortcutsStore,
    targets: DailyTargetsController,
    targetsStore: TargetsStore,
    nutrientsShown: NutrientsShownStore,
    syncFiles: VaultSyncFiles,
    incomingDishFile: MutableState<Uri?>,
) {
    // Saved across recreation (a system language change recreates the activity, and `Locale` is not
    // observable state, so recreating is what makes the new language apply). The meal rows handed over
    // by a voice capture are part of this state, so they survive too.
    val scope = rememberCoroutineScope()
    var screen by rememberSaveable(stateSaver = ScreenSaver) { mutableStateOf<Screen>(Screen.Tabs) }
    var tab by rememberSaveable { mutableStateOf(AppTab.HOME) }
    // The Journal's day, held here so it survives the builder opening over the tabs (as iOS's cover does)
    // and rotation; not a relaunch, which opens on today.
    // A dish file opened from another app goes to Mes plats, over whatever screen was showing.
    LaunchedEffect(incomingDishFile.value) {
        if (incomingDishFile.value == null) return@LaunchedEffect
        screen = Screen.Tabs
        tab = AppTab.DISHES
    }
    var journalEpochDay by rememberSaveable { mutableLongStateOf(LocalDate.now(ZoneId.systemDefault()).toEpochDay()) }

    // A slot's foods on Aujourd'hui, in the Journal and in the add screen. One instance, with the
    // app's scope, so a food's answer is written even once its screen is gone, and its snackbars show wherever.
    val snackbar = remember { SnackbarHostState() }
    val slotFoods = remember { SlotFoodActions(store, scope, snackbar) }

    // The cloud vault: the account, and one sync per kind of record. With no linked account the syncs do
    // nothing. Daily-targets records sync only while that feature's preview switch is on, as on iOS.
    val vault = remember { VaultAccountModel(VaultSettings.deviceLabel, ::VaultClient, { VaultCrypto() }, VaultSettings.sessions, VaultSettings::rememberServerUrl) }
    // The capture records whose result has been imported (or whose capture is gone) are deleted from the vault
    // after each journal sync. Not while the captures file is not fully read: an entry missing
    // from the list would make its record look unawaited.
    val captureCleaner = remember {
        CaptureRecordCleaner(
            stateFile = syncFiles.captures,
            loadSession = VaultSettings.sessions::load,
            awaitingImport = { if (voiceStore.isIntact) captureRecordIdsAwaitingImport(voiceStore.entries) else null },
        )
    }
    val journalSync = remember {
        VaultSyncCoordinator(
            MealRecordCodec, JournalSyncLocal(store), syncFiles.journal, VaultSettings.sessions::load, ::VaultClient, { VaultCrypto() }, scope,
            follower = captureCleaner,
        ).also { sync ->
            store.onChange = sync::noteChange
            // A capture imported, deleted or dismissed here: its record goes at the next (debounced) sync.
            voiceStore.onRemove = { entry ->
                entry.vaultRecordId?.let { recordId ->
                    captureCleaner.discard(recordId)
                    sync.syncSoon()
                }
            }
        }
    }
    val targetsSync = remember {
        VaultSyncCoordinator(TargetsRecordCodec, TargetsSyncLocal(targetsStore), syncFiles.targets, VaultSettings.sessions::load, ::VaultClient, { VaultCrypto() }, scope)
            .also { sync -> targetsStore.onChange = { if (DailyTargetsFlag.enabled) sync.noteChange(it) } }
    }
    val syncAll = {
        journalSync.syncSoon(0)
        if (DailyTargetsFlag.enabled) targetsSync.syncSoon(0)
    }

    // System back returns to the tabs from anywhere else, rather than closing the app mid-compose; on the
    // tabs, from any other tab to Aujourd'hui, and only from Aujourd'hui out of the app.
    BackHandler(enabled = screen != Screen.Tabs || tab.backDestination != null) {
        if (screen != Screen.Tabs) screen = screen.parent() else tab.backDestination?.let { tab = it }
    }

    // The reference table, refreshed when older than 24 h and only while the feature is on: with the flag
    // off nothing of it is fetched. The request carries no parameter.
    LaunchedEffect(DailyTargetsFlag.enabled, screen == Screen.Tabs) {
        if (DailyTargetsFlag.enabled) targets.reference.refreshIfStale()
    }

    // Captures (dictations, meal photos) move on whichever screen is showing, while the app is in the
    // foreground: sent, then their tickets followed. Background and the loops end; foreground resumes them.
    val captures = remember {
        CaptureCoordinator(
            scope = scope,
            entries = { voiceStore.entries },
            drive = { id, onOffline -> driveStoredCapture(voiceStore, id, onOffline) },
            sendDetached = { id ->
                processScope.launch {
                    withTimeoutOrNull(BACKGROUND_SEND_MS) { driveStoredCapture(voiceStore, id, onOffline = {}, untilUploaded = true) }
                }
            },
        )
    }
    val context = LocalContext.current
    val lifecycleOwner = remember(context) { context.findActivity() as? LifecycleOwner }
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_START -> {
                    captures.start()
                    // Expire the vault session first, so a timeout logout never races a sync.
                    scope.launch {
                        VaultSettings.sessionGuard.appDidBecomeActive(
                            nowMs = System.currentTimeMillis(),
                            isLinked = vault.phase is VaultAccountModel.Phase.SignedIn,
                            logOut = {
                                vault.logout()
                                journalSync.unlinked()
                                targetsSync.unlinked()
                            },
                        )
                        syncAll()
                    }
                    // Foods saved while the server was out of reach: asked again at start, on every return, and
                    // every 30 s while one still fails.
                    slotFoods.pending.start()
                }
                Lifecycle.Event.ON_STOP -> {
                    captures.stop()
                    slotFoods.pending.stop()
                    // A configuration change (rotation, language) stops the activity without leaving the app.
                    if (context.findActivity()?.isChangingConfigurations != true) {
                        VaultSettings.sessionGuard.appDidEnterBackground(System.currentTimeMillis())
                        // What waits for the sync's 10 s pause goes now, in a scope that outlives the screen.
                        journalSync.flush(processScope)
                        if (DailyTargetsFlag.enabled) targetsSync.flush(processScope)
                    }
                }
                else -> Unit
            }
        }
        // A late observer is replayed the events up to the current state, so ON_START arrives here too.
        lifecycleOwner?.lifecycle?.addObserver(observer)
        onDispose {
            lifecycleOwner?.lifecycle?.removeObserver(observer)
            captures.stop()
            slotFoods.pending.stop()
        }
    }
    // A ready capture tapped in the journal is being looked up: a second tap does nothing meanwhile.
    var openingCapture by remember { mutableStateOf<String?>(null) }

    // Once each time the tabs appear: one plain read of every processing voice capture, so the
    // menu badge is current without any background work. Local state decides the badge; this only
    // refreshes it. Skipped when the recognition server is not configured.
    LaunchedEffect(screen == Screen.Tabs) {
        if (screen != Screen.Tabs) return@LaunchedEffect
        // Off the main thread: reading the config may decrypt the key through the Keystore.
        val config = withContext(Dispatchers.IO) { RecognitionSettings.config }
        voiceStore.entries.forEach { entry ->
            var current = entry
            val refreshed = refreshOnce(
                entry = entry,
                fetch = { id, wait, known -> RecognitionApi.fetch(config, id, wait, known, entry.ticketSecret) },
            )
            if (refreshed != null) {
                // Persist first; only then touch the server ticket.
                if (!voiceStore.upsert(refreshed)) return@forEach
                current = refreshed
            }
            // A ready result whose server ticket was never deleted (loop cancelled, DELETE failed).
            val secret = current.ticketSecret
            settleReadyTicket(current) { id ->
                withContext(NonCancellable) { RecognitionApi.delete(config, id, secret) }
            }?.let { voiceStore.upsert(it) }
        }
    }

    // One vault screen, reached from Settings and, with no account linked, from the meal builder's
    // microphone and camera (shown there over the meal in progress).
    val vaultScreen: @Composable (onClose: () -> Unit) -> Unit = { onClose ->
        VaultScreen(
            model = vault,
            syncStatus = journalSync.status,
            unsupportedCount = journalSync.unsupportedCount + targetsSync.unsupportedCount,
            mealCount = journalMealCount(store.meals),
            onSyncNow = syncAll,
            onLinked = {
                syncAll()
                // Linking the vault turns photo and voice recognition on: ask its server for its card and messages.
                scope.launch {
                    val config = withContext(Dispatchers.IO) { RecognitionSettings.config }
                    ServerNotices.store?.refresh(config, force = true)
                }
            },
            onUnlinked = {
                journalSync.unlinked()
                targetsSync.unlinked()
            },
            onClose = onClose,
        )
    }

    // A slot of today in the add screen (Aujourd'hui's "+", the FAB), or of the Journal's day (its "+"): the
    // screen shows that day's slot and adds to it, whatever day it is now.
    val addMealIn = { slot: MealSlot -> screen = Screen.Building.on(LocalDate.now(ZoneId.systemDefault()), slot) }
    val addMealOn = { slot: MealSlot, day: LocalDate -> screen = Screen.Building.on(day, slot) }
    // A ready capture's foods go into the slot and day it was made in at once (one undo), the add screen opens
    // there, and the capture, now consumed, goes.
    val addCapture = { entry: Entry, rows: List<MealIngredient> ->
        val zone = ZoneId.systemDefault()
        val slot = mealSlotAt(entry.createdAtEpochMs, zone)
        slotFoods.add(rows.map { it.asSlotItem() }, slot, entry.createdAtEpochMs)
        deleteCapture(voiceStore, captures, entry.localId, scope)
        screen = Screen.Building.on(Instant.ofEpochMilli(entry.createdAtEpochMs).atZone(zone).toLocalDate(), slot)
    }
    // The FAB, and the empty journal's button: the slot of the current time, changeable in the builder.
    val addMeal = { addMealIn(tab.addMealSlot(System.currentTimeMillis()) ?: mealSlotAt(System.currentTimeMillis())) }
    // Nutriments affichés: the watch list with targets on, the own list with targets off.
    val nutrientsShownState = { nutrientsShown.state(nutrientsShownTargetsOn(DailyTargetsFlag.enabled, targets), targetsStore) }
    val chosenNutrients = { nutrientsShownState().chosen }
    val journalScreen: @Composable (Boolean) -> Unit = { todayOnly -> JournalScreen(
            store = store,
            todayOnly = todayOnly,
            shortcuts = shortcuts,
            onAddMeal = addMeal,
            // "+ Breakfast" at 13:00: today, at breakfast time; the current slot: now.
            onAddMealInSlot = addMealIn,
            onAddMealOnDay = addMealOn,
            journalDay = LocalDate.ofEpochDay(journalEpochDay),
            onSelectJournalDay = { journalEpochDay = it.toEpochDay() },
            slotFoods = slotFoods,
            captures = voiceStore.entries,
            // Straight to the meal builder with the best matches, editable; the review only when the
            // result needs a look (nothing usable, an item that could not be resolved, a failed lookup).
            onOpenCapture = { entry ->
                if (openingCapture == null && entry.state == EntryState.READY) {
                    openingCapture = entry.localId
                    scope.launch {
                        val recognized = entry.result?.items.orEmpty()
                        val plan = try {
                            resolveImport(
                                items = recognized,
                                selections = recognized.map(::defaultSelection),
                                lang = LanguageSettings.effective,
                                lookup = { PocketNutritionApi.ingredientDetail(it) },
                            )
                        } catch (cancellation: CancellationException) {
                            throw cancellation
                        } catch (failure: Exception) {
                            null
                        } finally {
                            openingCapture = null
                        }
                        if (plan != null && plan.skipped.isEmpty() && plan.rows.isNotEmpty()) {
                            addCapture(entry, plan.rows)
                        } else {
                            screen = Screen.VoiceReview(entry.localId)
                        }
                    }
                }
            },
            onSendCapture = { captures.sendNow(it.localId) },
            onResendCapture = { resendCapture(voiceStore, captures, it) },
            onDeleteCapture = { deleteCapture(voiceStore, captures, it.localId, scope) },
            isVaultLinked = vault.phase is VaultAccountModel.Phase.SignedIn,
            onOpenVault = { screen = Screen.Vault },
            // The Journal's rings; Aujourd'hui reads the targets itself, for "Bilan du jour".
            dayExtras = if (!DailyTargetsFlag.enabled || todayOnly) null else { day ->
                DayTargetsHeader(controller = targets, day = day, onOpenDetail = { screen = Screen.DayDetail(it.toString()) })
            },
            targets = if (DailyTargetsFlag.enabled) targets else null,
            chosenNutrients = chosenNutrients(),
            onOpenDayDetail = { screen = Screen.DayDetail(it.toString()) },
        ) }

    when (val current = screen) {
        Screen.Tabs -> AppTabs(
            tab = tab,
            onSelectTab = { tab = it },
            onAddMeal = addMeal,
            onNewDish = if (shortcuts.dishes.isEmpty()) null else ({ screen = Screen.DishBuilding() }),
            snackbar = snackbar,
        ) { shown ->
            when (shown) {
                AppTab.TODAY -> journalScreen(true)
                AppTab.JOURNAL -> journalScreen(false)
                AppTab.DISHES -> DishesScreen(
                    shortcuts = shortcuts,
                    onOpenDish = { screen = Screen.DishDetail(it) },
                    onNewDish = { screen = Screen.DishBuilding() },
                    incomingFile = incomingDishFile.value,
                    onIncomingFileHandled = { incomingDishFile.value = null },
                )
                AppTab.SETTINGS -> SettingsScreen(
                    onOpenAbout = { screen = Screen.About },
                    onOpenDailyTargets = { screen = Screen.TargetsHub },
                    onOpenNutrientsShown = { screen = Screen.NutrientsShown },
                    onOpenVault = { screen = Screen.Vault },
                    onOpenServers = { screen = Screen.Servers },
                )
            }
        }

        is Screen.Building -> MealBuilderScreen(
            onClose = { screen = Screen.Tabs },
            slotActions = slotFoods,
            day = current.day,
            initialSlot = current.slot,
            captureStore = voiceStore,
            captureCoordinator = captures,
            vaultSetup = vaultScreen,
            shortcuts = shortcuts,
            pastMeals = { store.meals },
        )

        is Screen.DishDetail -> DishDetailScreen(
            dishId = current.dishId,
            shortcuts = shortcuts,
            onBack = { screen = current.parent() },
            onEdit = { itemId -> screen = Screen.DishBuilding(current.dishId, itemId) },
            slotFoods = slotFoods,
            // A dish added to a meal lands on Aujourd'hui, where it now shows; Mes plats is back on its list.
            onAddedToMeal = {
                tab = AppTab.TODAY
                screen = Screen.Tabs
            },
        )

        is Screen.DishBuilding -> {
            // Rebuilt from the store: the dish's foods at the quantities it is saved with, each row keeping its
            // food's id so the tray can open the one tapped in the detail.
            val dish = current.dishId?.let(shortcuts::dish)
            // A dish deleted meanwhile: nothing left to edit.
            if (current.dishId != null && dish == null) {
                LaunchedEffect(Unit) { screen = Screen.Tabs }
            } else MealBuilderScreen(
                mode = AddScreenMode.Dish(dish?.id),
                dishName = dish?.name,
                initialItems = dish?.items?.map { it.row(it.id) }.orEmpty(),
                openRowId = current.openItemId,
                shortcuts = shortcuts,
                pastMeals = { store.meals },
                vaultSetup = vaultScreen,
                onClose = { screen = current.parent() },
                onDishSaved = { id -> screen = Screen.DishDetail(id) },
            )
        }

        Screen.About -> AboutScreen(onClose = { screen = Screen.Tabs })

        Screen.NutrientsShown -> NutrientsShownScreen(
            state = nutrientsShownState(),
            onChange = { nutrientsShown.apply(it, targetsStore) },
            onBack = { screen = current.parent() },
        )

        Screen.Vault -> vaultScreen { screen = current.parent() }

        Screen.Servers -> {
            val linked = vault.phase as? VaultAccountModel.Phase.SignedIn
            ServersScreen(
                vaultLinked = linked != null,
                vaultScreensLocked = VaultSettings.sessionGuard.isLocked,
                vaultServerUrl = linked?.summary?.serverUrl,
                onBack = { screen = current.parent() },
                onOpenNutrition = { screen = Screen.ServersNutrition },
                onOpenVault = { screen = Screen.ServersVault() },
                onOpenRecognition = { screen = Screen.ServersRecognition },
            )
        }

        Screen.ServersNutrition -> NutritionServerScreen(onBack = { screen = current.parent() })

        Screen.ServersRecognition -> RecognitionServerScreen(
            vaultLinkKey = vault.phase,
            onBack = { screen = current.parent() },
            onActivateVault = { screen = Screen.ServersVault(fromRecognition = true) },
        )

        is Screen.ServersVault -> vaultScreen { screen = current.parent() }

        Screen.TargetsHub -> TargetsHubScreen(
            controller = targets,
            onBack = { screen = current.parent() },
            onQuestionnaire = { screen = Screen.Questionnaire },
            onTargets = { screen = Screen.TargetsEditor },
            onExplanation = { screen = Screen.Explanation(targets.today().toString()) },
            onWeight = { screen = Screen.Weight },
        )

        Screen.Questionnaire -> QuestionnaireScreen(
            controller = targets,
            onDone = { screen = current.parent() },
            onSkip = { screen = Screen.TargetsEditor },
        )

        Screen.TargetsEditor -> TargetsEditorScreen(targets, onBack = { screen = current.parent() })

        is Screen.Explanation -> ExplanationScreen(targets, LocalDate.parse(current.day), onBack = { screen = current.parent() })

        Screen.Weight -> WeightScreen(targets, onBack = { screen = current.parent() })

        is Screen.DayDetail -> DayDetailScreen(
            controller = targets,
            day = LocalDate.parse(current.day),
            chosen = chosenNutrients(),
            onBack = { screen = Screen.Tabs },
            onOpenWeek = { screen = Screen.Week(current.day) },
            onOpenTrends = { key -> screen = Screen.Trends(key, current.day) },
            onOpenExplanation = { screen = Screen.Explanation(current.day) },
        )

        is Screen.Week -> WeekScreen(
            controller = targets,
            endDay = LocalDate.parse(current.day),
            onBack = { screen = current.parent() },
            onOpenTrends = { key -> screen = Screen.Trends(key, current.day) },
        )

        is Screen.Trends -> TrendsScreen(targets, current.key, LocalDate.parse(current.day), onBack = { screen = current.parent() })

        is Screen.VoiceReview -> {
            val entry = voiceStore.find(current.localId)
            if (entry == null) {
                // Removed under us (purged or handed off): go back rather than render nothing.
                LaunchedEffect(Unit) { screen = Screen.Tabs }
            } else {
                VoiceReviewScreen(
                    entry = entry,
                    onBack = { screen = Screen.Tabs },
                    // The checked foods go into the capture's slot at once, and the capture, consumed, goes.
                    onHandOff = { rows -> addCapture(entry, rows) },
                )
            }
        }
    }
}
