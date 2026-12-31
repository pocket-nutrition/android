// SPDX-License-Identifier: MPL-2.0
package org.pocketnutrition

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.net.Uri
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.core.content.ContextCompat
import androidx.core.graphics.drawable.toDrawable
import androidx.core.view.WindowCompat
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsTopHeight
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toArgb
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.snapshotFlow
import androidx.compose.material3.SnackbarHostState
import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.first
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
import org.pocketnutrition.api.ThemeSettings
import org.pocketnutrition.core.design.PnTheme
import org.pocketnutrition.core.AddScreenMode
import org.pocketnutrition.core.MealSlot
import org.pocketnutrition.core.mealSlotAt
import org.pocketnutrition.core.ServerLinkOutcome
import org.pocketnutrition.core.ServerLinkVault
import org.pocketnutrition.core.applyServerLink
import org.pocketnutrition.model.followingToday
import org.pocketnutrition.model.returnsToToday
import org.pocketnutrition.model.JournalStore
import org.pocketnutrition.model.journalMealCount
import org.pocketnutrition.model.MealShortcutsStore
import org.pocketnutrition.model.latestFoodUses
import org.pocketnutrition.model.AppTab
import org.pocketnutrition.ui.AboutScreen
import org.pocketnutrition.ui.AppTabs
import org.pocketnutrition.ui.DishDetailScreen
import org.pocketnutrition.ui.DishesScreen
import org.pocketnutrition.ui.dishFileUri
import org.pocketnutrition.ui.JournalScreen
import org.pocketnutrition.ui.LocalPnTheme
import org.pocketnutrition.ui.SlotFoodActions
import org.pocketnutrition.ui.MealBuilderScreen
import org.pocketnutrition.ui.NutrientsShownScreen
import org.pocketnutrition.ui.PocketNutritionTheme
import org.pocketnutrition.recognition.Entry
import org.pocketnutrition.recognition.EntryStore
import org.pocketnutrition.recognition.captureRecordIdsAwaitingImport
import org.pocketnutrition.recognition.RecognitionApi
import org.pocketnutrition.recognition.RecognitionSettings
import org.pocketnutrition.recognition.ServerNotices
import org.pocketnutrition.recognition.refreshOnce
import org.pocketnutrition.recognition.settleReadyTicket
import org.pocketnutrition.recognition.CaptureCoordinator
import org.pocketnutrition.recognition.deleteCapture
import org.pocketnutrition.recognition.driveStoredCapture
import org.pocketnutrition.recognition.filedDay
import org.pocketnutrition.recognition.filedSlot
import org.pocketnutrition.recognition.resendCapture
import org.pocketnutrition.api.PocketNutritionApi
import org.pocketnutrition.ui.findActivity
import org.pocketnutrition.ui.holdSplashUntilIconAnimationEnds
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.LifecycleOwner
import org.pocketnutrition.ui.SettingsScreen
import org.pocketnutrition.ui.MealPageScreen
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
import org.pocketnutrition.ui.servers.ServerLinkHost
import org.pocketnutrition.ui.servers.serverLinkText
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

    /** A `pocketnutrition://` link opened with the app: [ServerLinkHost] asks, then forgets it. */
    private val incomingServerLink = mutableStateOf<String?>(null)

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        serverLinkText(intent)?.let { incomingServerLink.value = it }
        dishFileUri(intent)?.let { incomingDishFile.value = it }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Only on a fresh start: an activity recreated for a language change has already offered the file or link.
        if (savedInstanceState == null) {
            incomingDishFile.value = dishFileUri(intent)
            incomingServerLink.value = serverLinkText(intent)
        }
        // Lets the Android 12+ launch animation finish instead of ending at the first frame. It holds
        // only the splash back: everything below, setContent included, still runs at once beneath it.
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) holdSplashUntilIconAnimationEnds()
        // Must run before anything calls PocketNutritionApi — see ApiSettings' own doc comment for
        // why this is an explicit call here rather than an Application subclass.
        ApiSettings.init(applicationContext)
        LanguageSettings.init(applicationContext)
        ThemeSettings.init(applicationContext)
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
        // Before the first frame, so the launch hands over to a window that already wears the theme.
        applyThemeToWindow(ThemeSettings.current)
        setContent {
            val theme = ThemeSettings.current
            // Again whenever the choice changes in Settings: the window follows without a restart.
            SideEffect { applyThemeToWindow(theme) }
            PocketNutritionTheme(theme) {
                PageGround {
                    PocketNutritionApp(store, voiceStore, shortcuts, targets, targetsStore, nutrientsShown, syncFiles, incomingDishFile, incomingServerLink)
                }
            }
        }
    }

    /**
     * What of the theme belongs to the window, not to a screen: its ground, behind the first frame and behind
     * anything a screen leaves unpainted, and the colour of the status bar icons, light on a dark header.
     *
     * From Android 15 the app draws edge to edge and the header band of each page shows through a transparent
     * status bar. Before that the system paints the status bar itself, so it is given the band's colour.
     */
    private fun applyThemeToWindow(theme: PnTheme) {
        window.setBackgroundDrawable(theme.screenGround.toArgb().toDrawable())
        WindowCompat.getInsetsController(window, window.decorView).isAppearanceLightStatusBars = !theme.isHeaderDark
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.VANILLA_ICE_CREAM) {
            @Suppress("DEPRECATION")
            window.statusBarColor = theme.headerBackground.toArgb()
        }
    }
}

/**
 * The ground every screen sits on, with the header band already behind the status bar: a page whose own header
 * has not been drawn yet, or that has none, still shows status bar icons that can be read.
 */
@Composable
private fun PageGround(content: @Composable () -> Unit) {
    val theme = LocalPnTheme.current
    Box(modifier = Modifier.fillMaxSize().background(theme.screenGround)) {
        Box(modifier = Modifier.fillMaxWidth().windowInsetsTopHeight(WindowInsets.statusBars).background(theme.headerBackground))
        content()
    }
}

// Internal rather than private so the saved-state round trip can be unit-tested; nothing outside this file
// navigates.
@Serializable
internal sealed interface Screen {
    /** The four tabs; which one shows is remembered apart, as an [AppTab]. */
    @Serializable data object Tabs : Screen

    /**
     * The add screen full screen, a live view of one slot of one day: where a ready capture opens (the day,
     * as an epoch day, and the slot it was made for). What is added goes into that day's slot at once. The "+" buttons open it as a
     * sheet over the meal's page instead ([MealPage]).
     */
    @Serializable data class Building(val epochDay: Long, val slot: MealSlot, val captureId: String) : Screen {
        val day: LocalDate get() = LocalDate.ofEpochDay(epochDay)

        companion object {
            fun of(capture: Entry) = Building(capture.filedDay().toEpochDay(), capture.filedSlot(), capture.localId)
        }
    }
    /**
     * A meal's page (proposal E): one slot of one day, pushed from Aujourd'hui and the Journal. [itemId] opens it
     * with that food selected; [opensAdd] with the add screen over it at once (a slot's "+", the bar's "+").
     */
    @Serializable data class MealPage(val epochDay: Long, val slot: MealSlot, val itemId: String? = null, val opensAdd: Boolean = false) : Screen {
        val day: LocalDate get() = LocalDate.ofEpochDay(epochDay)

        companion object {
            fun on(day: LocalDate, slot: MealSlot, itemId: String? = null, opensAdd: Boolean = false) =
                MealPage(day.toEpochDay(), slot, itemId, opensAdd)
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
    incomingServerLink: MutableState<String?>,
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
    // The calendar day the app is in. The process outlives the evening and both days survive
    // process death, so Aujourd'hui reads this, and on a day change the Journal follows to the new today
    // when it showed today; a day picked by hand stays.
    var currentEpochDay by rememberSaveable { mutableLongStateOf(LocalDate.now(ZoneId.systemDefault()).toEpochDay()) }
    val refreshCurrentDay = {
        val now = LocalDate.now(ZoneId.systemDefault())
        val previous = LocalDate.ofEpochDay(currentEpochDay)
        if (now != previous) {
            journalEpochDay = followingToday(LocalDate.ofEpochDay(journalEpochDay), previous, now).toEpochDay()
            currentEpochDay = now.toEpochDay()
        }
    }
    // When the app last went to the background (0 while in front), saved so it survives process death: the
    // system then restores the screen the app was left on. Left on Aujourd'hui or the Journal long enough, the
    // app comes back on Aujourd'hui's top instead ([returnsToToday]); [dayTabsGeneration] then rebuilds both day
    // tabs, closing whatever sheet they had open.
    var leftAtEpochMs by rememberSaveable { mutableLongStateOf(0L) }
    var dayTabsGeneration by rememberSaveable { mutableIntStateOf(0) }
    val returnToTodayAfterLongAbsence = {
        if (returnsToToday(leftAtEpochMs, System.currentTimeMillis(), tab)) {
            screen = Screen.Tabs
            tab = AppTab.HOME
            journalEpochDay = currentEpochDay
            dayTabsGeneration += 1
        }
        leftAtEpochMs = 0L
    }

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
                    // Back the next day: the screens on today move to the new today.
                    refreshCurrentDay()
                    returnToTodayAfterLongAbsence()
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
                        leftAtEpochMs = System.currentTimeMillis()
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
    // At midnight while the app is open, and when the clock or the time zone changes.
    DisposableEffect(context) {
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(context: Context?, intent: Intent?) = refreshCurrentDay()
        }
        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_DATE_CHANGED)
            addAction(Intent.ACTION_TIME_CHANGED)
            addAction(Intent.ACTION_TIMEZONE_CHANGED)
        }
        ContextCompat.registerReceiver(context, receiver, filter, ContextCompat.RECEIVER_NOT_EXPORTED)
        onDispose { context.unregisterReceiver(receiver) }
    }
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
                if (!voiceStore.follow(refreshed)) return@forEach
                current = refreshed
            }
            // A ready result whose server ticket was never deleted (loop cancelled, DELETE failed).
            val secret = current.ticketSecret
            settleReadyTicket(current) { id ->
                withContext(NonCancellable) { RecognitionApi.delete(config, id, secret) }
            }?.let { voiceStore.follow(it) }
        }
    }

    // One vault screen, reached from Settings and, with no account linked, from the meal builder's
    // microphone and camera (shown there over the meal in progress).
    // [serversRevision]: bumped when a server link changed the servers, so the screens that show or edit an address
    // are built again from the settings rather than keep (and later save) the old one.
    var serversRevision by remember { mutableIntStateOf(0) }
    val vaultScreen: @Composable (onClose: () -> Unit) -> Unit = { onClose -> key(serversRevision) {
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
    } }
    ServerLinkHost(
        raw = incomingServerLink.value,
        scope = scope,
        apply = { link ->
            // A sign-in under way ends first: it decides which vault this phone is linked to.
            snapshotFlow { vault.isWorking }.first { !it }
            val linkedVault = (vault.phase as? VaultAccountModel.Phase.SignedIn)?.summary?.serverUrl
            // Off the main thread: the key is stored through the Keystore.
            val outcome = withContext(Dispatchers.IO) {
                applyServerLink(
                    link,
                    linkedVault,
                    saveRecognition = { url, key -> RecognitionSettings.save(url, key.orEmpty()) == RecognitionSettings.SaveResult.SAVED },
                    saveNutrition = { ApiSettings.setCustomBaseUrl(it) },
                    saveVault = { VaultSettings.rememberServerUrl(it) },
                )
            }
            if (outcome is ServerLinkOutcome.Applied) {
                if (outcome.vault == ServerLinkVault.Open) {
                    vault.forgetServer()
                    screen = Screen.Vault
                }
                serversRevision += 1
                // As a save on the recognition screen does: its card and messages are read at once.
                if (link.recognition != null) {
                    scope.launch {
                        val config = withContext(Dispatchers.IO) { RecognitionSettings.config }
                        ServerNotices.store?.refresh(config, force = true)
                    }
                }
            }
            outcome
        },
        onHandled = { incomingServerLink.value = null },
    )

    // A slot of today (Aujourd'hui's "+", the FAB), or of the Journal's day (its "+"): the slot's page with the add
    // screen over it (proposal E), which shows that day's slot and adds to it, whatever day it is now.
    val addMealIn = { slot: MealSlot -> screen = Screen.MealPage.on(LocalDate.now(ZoneId.systemDefault()), slot, opensAdd = true) }
    val addMealOn = { slot: MealSlot, day: LocalDate -> screen = Screen.MealPage.on(day, slot, opensAdd = true) }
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
            today = LocalDate.ofEpochDay(currentEpochDay),
            onSelectJournalDay = { journalEpochDay = it.toEpochDay() },
            slotFoods = slotFoods,
            onOpenMeal = { day, slot, itemId -> screen = Screen.MealPage.on(day, slot, itemId) },
            captures = voiceStore.entries,
            // The add screen of its meal, which adds what it is sure of and lists the rest under "À vérifier".
            onOpenCapture = { entry -> screen = Screen.Building.of(entry) },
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
                AppTab.TODAY -> key(dayTabsGeneration) { journalScreen(true) }
                AppTab.JOURNAL -> key(dayTabsGeneration) { journalScreen(false) }
                AppTab.DISHES -> DishesScreen(
                    shortcuts = shortcuts,
                    onOpenDish = { screen = Screen.DishDetail(it) },
                    onNewDish = { screen = Screen.DishBuilding() },
                    incomingFile = incomingDishFile.value,
                    onIncomingFileHandled = { incomingDishFile.value = null },
                )
                AppTab.SETTINGS -> key(serversRevision) { SettingsScreen(
                    onOpenAbout = { screen = Screen.About },
                    onOpenDailyTargets = { screen = Screen.TargetsHub },
                    onOpenNutrientsShown = { screen = Screen.NutrientsShown },
                    onOpenVault = { screen = Screen.Vault },
                    onOpenServers = { screen = Screen.Servers },
                ) }
            }
        }

        is Screen.Building -> MealBuilderScreen(
            onClose = { screen = Screen.Tabs },
            slotActions = slotFoods,
            day = current.day,
            initialSlot = current.slot,
            captureStore = voiceStore,
            captureCoordinator = captures,
            sourceCaptureId = current.captureId,
            vaultSetup = vaultScreen,
            shortcuts = shortcuts,
            pastMeals = { store.meals },
        )

        is Screen.MealPage -> MealPageScreen(
            day = current.day,
            slot = current.slot,
            initialItemId = current.itemId,
            opensAdd = current.opensAdd,
            store = store,
            today = LocalDate.ofEpochDay(currentEpochDay),
            targets = if (DailyTargetsFlag.enabled) targets else null,
            chosenNutrients = chosenNutrients(),
            slotFoods = slotFoods,
            shortcuts = shortcuts,
            addScreen = { onClose ->
                MealBuilderScreen(
                    onClose = onClose,
                    slotActions = slotFoods,
                    day = current.day,
                    initialSlot = current.slot,
                    captureStore = voiceStore,
                    captureCoordinator = captures,
                    vaultSetup = vaultScreen,
                    shortcuts = shortcuts,
                    pastMeals = { store.meals },
                )
            },
            vaultSetup = vaultScreen,
            onBack = { screen = current.parent() },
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

        Screen.Servers -> key(serversRevision) {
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

        Screen.ServersNutrition -> key(serversRevision) { NutritionServerScreen(onBack = { screen = current.parent() }) }

        Screen.ServersRecognition -> key(serversRevision) {
            RecognitionServerScreen(
                vaultLinkKey = vault.phase,
                onBack = { screen = current.parent() },
                onActivateVault = { screen = Screen.ServersVault(fromRecognition = true) },
            )
        }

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
    }
}
