// SPDX-License-Identifier: MPL-2.0
package org.pocketnutrition.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.pocketnutrition.R
import org.pocketnutrition.api.LanguageSettings
import org.pocketnutrition.core.design.PnColor
import org.pocketnutrition.core.design.PnRadius
import org.pocketnutrition.model.dishItemOf
import org.pocketnutrition.model.loggedKcalTotal
import org.pocketnutrition.model.DailyTargetsController
import org.pocketnutrition.model.JournalStore
import org.pocketnutrition.model.MealShortcutsStore
import org.pocketnutrition.core.MealSlot
import org.pocketnutrition.core.NutrientsShown
import java.time.LocalDate
import org.pocketnutrition.recognition.Entry
import org.pocketnutrition.recognition.EntryState
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.IconButton
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDefaults
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.SelectableDates
import androidx.compose.material3.DatePickerState
import org.pocketnutrition.model.mondayFirstPickerLocale
import java.time.Instant
import java.time.ZoneOffset
import java.time.ZoneId
import org.pocketnutrition.model.MealItem

/**
 * The meals kept on this device. Two tabs show it ([AppTabs]): Aujourd'hui ([todayOnly]), today's slots then
 * "Bilan du jour" ([TodayScreen]), and Journal, one day at a time ([JournalDayList]).
 * Both share this screen's dialogs. The add action is the tab bar's FAB.
 *
 * No counterpart in the sandbox — the prototype persists nothing. It exists because a food diary that
 * forgets is not a diary, and it is why the app needs its own privacy copy rather than the sandbox's
 * "aucune donnée personnelle n'est conservée".
 */
@Composable
internal fun JournalScreen(
    store: JournalStore,
    /** Aujourd'hui ([TodayScreen]) rather than the Journal (meal-logging topic 1d). */
    todayOnly: Boolean,
    /** Saved dishes: a slot's foods can be saved as one from its menu. */
    shortcuts: MealShortcutsStore,
    onAddMeal: () -> Unit,
    /** A slot's "+" on Aujourd'hui: a new meal today, already filed under that slot. */
    onAddMealInSlot: (MealSlot) -> Unit,
    /** A slot's "+" in the Journal, on its selected day. */
    onAddMealOnDay: (MealSlot, LocalDate) -> Unit = { slot, _ -> onAddMealInSlot(slot) },
    /** The Journal's day, held by the caller so it survives the builder opening over the tabs. */
    journalDay: LocalDate = LocalDate.now(ZoneId.systemDefault()),
    onSelectJournalDay: (LocalDate) -> Unit = {},
    /** Aujourd'hui's day, held by the caller so it moves on when the calendar does. */
    today: LocalDate = LocalDate.now(ZoneId.systemDefault()),
    /** A slot's foods: swipe delete with "Annuler", "J'ai mangé la même chose qu'hier". */
    slotFoods: SlotFoodActions,
    /**
     * A slot's page (proposal E), on Aujourd'hui's day or the Journal's: its header tapped (no food), or one of its
     * foods (that food selected).
     */
    onOpenMeal: (day: LocalDate, slot: MealSlot, itemId: String?) -> Unit = { _, _, _ -> },
    /** Dictations and meal photos not made into meals yet; shown in their day as meals in progress. */
    captures: List<Entry>,
    onOpenCapture: (Entry) -> Unit,
    onSendCapture: (Entry) -> Unit,
    onResendCapture: (Entry) -> Unit,
    onDeleteCapture: (Entry) -> Unit,
    /** Shown under the Journal's day line (daily-targets rings); null when the feature is off. */
    dayExtras: (@Composable (LocalDate) -> Unit)? = null,
    /** Aujourd'hui's "Bilan du jour" reads the targets from it; null when the feature is off. */
    targets: DailyTargetsController? = null,
    /** Aujourd'hui's card: Nutriments affichés, in the person's order. */
    chosenNutrients: List<String> = NutrientsShown.DEFAULT_KEYS,
    /** Aujourd'hui's card and its "Voir les N autres": Détail du jour. */
    onOpenDayDetail: (LocalDate) -> Unit = {},
    /** With a linked vault the "only on this device" sentence would be false, so its vault variant shows. */
    isVaultLinked: Boolean = false,
    /** "Activer" on the card offering the vault, shown while none is linked (see [JournalVaultCard]). */
    onOpenVault: () -> Unit = {},
) {
    val theme = LocalPnTheme.current
    val context = LocalContext.current
    // A recording or photo cannot be brought back: deleting one is confirmed, as the voice screen did.
    var captureToDelete by remember { mutableStateOf<Entry?>(null) }
    // A Journal slot's foods being saved as a dish, from its slot menu.
    var dishItems by remember { mutableStateOf<List<MealItem>?>(null) }
    var isPickingDay by remember { mutableStateOf(false) }
    var vaultCardDismissed by remember { mutableStateOf(isVaultCardDismissed(context)) }

    val captureActions = CaptureActions(onOpenCapture, onSendCapture, onResendCapture) { captureToDelete = it }
    val slotCallbacks = SlotCallbacks(
        openMeal = { slot, itemId -> onOpenMeal(if (todayOnly) today else journalDay, slot, itemId) },
        deleteFood = slotFoods::delete,
        saveDish = { dishItems = it },
        deleteMeals = { meals -> meals.forEach(store::delete) },
        figuresOf = slotFoods::figuresOf,
        pending = slotFoods.pending,
    )

    if (todayOnly) {
        TodayScreen(
            today = today,
            meals = store.meals,
            captures = captures,
            targets = targets,
            chosenNutrients = chosenNutrients,
            onAdd = onAddMealInSlot,
            callbacks = slotCallbacks,
            yesterdayOffers = slotFoods::yesterdayOffers,
            onSameAsYesterday = slotFoods::copyYesterday,
            captureActions = captureActions,
            onOpenDayDetail = onOpenDayDetail,
            modifier = Modifier.fillMaxSize().safeDrawingPadding().background(theme.screenGround),
        )
    } else Column(
        modifier = Modifier
            .fillMaxSize()
            .safeDrawingPadding()
            .background(theme.screenGround)
            .padding(horizontal = 20.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        // About and Settings left this header for the Paramètres tab.
        PnHeader {
            TabTitle(Strings.active.tabsJournal) {
                // "Choisir une date": any day up to today.
                IconButton(onClick = { isPickingDay = true }) {
                    PnIcon(R.drawable.ic_calendar_month, tint = pnHeaderColors.foreground, size = 24.dp, contentDescription = Strings.active.journalDayCalendarA11y)
                }
            }
        }

        if (store.meals.isEmpty() && captures.isEmpty()) {
            dayExtras?.invoke(LocalDate.now(ZoneId.systemDefault()))
            EmptyJournal(onAddMeal = onAddMeal, modifier = Modifier.weight(1f))
        } else {
            val showsCard = showsVaultCard(hasEntries = true, isVaultLinked = isVaultLinked, isDismissed = vaultCardDismissed)
            JournalDayList(
                store = store,
                captures = captures,
                selectedDay = journalDay,
                onSelectDay = onSelectJournalDay,
                onAdd = onAddMealOnDay,
                callbacks = slotCallbacks,
                onOpenCapture = onOpenCapture,
                onSendCapture = onSendCapture,
                onResendCapture = onResendCapture,
                onDeleteCapture = { captureToDelete = it },
                header = if (!showsCard) null else {
                    {
                        Box(Modifier.padding(top = 8.dp)) {
                            JournalVaultCard(
                                onActivate = onOpenVault,
                                onLater = {
                                    dismissVaultCard(context)
                                    vaultCardDismissed = true
                                },
                            )
                        }
                    }
                },
                dayExtras = dayExtras,
                modifier = Modifier.weight(1f),
            )
        }
    }

    if (isPickingDay) {
        JournalDayPicker(
            from = journalDay,
            onPicked = onSelectJournalDay,
            onDismiss = { isPickingDay = false },
        )
    }

    dishItems?.let { items ->
        SaveDishDialog(
            items = items,
            onSave = { name, servings ->
                // Each food's kcal from the API's answer kept with the meal, when every food has it.
                shortcuts.saveDish(name, servings, items.mapNotNull(::dishItemOf), items.loggedKcalTotal())
            },
            onDismiss = { dishItems = null },
        )
    }

    captureToDelete?.let { target ->
        DeleteConfirmation(
            title = Strings.active.voiceDeleteTitle,
            body = Strings.active.voiceDeleteBody(hasAudio = target.audioFile != null, ready = target.state == EntryState.READY),
            onConfirm = {
                captureToDelete = null
                onDeleteCapture(target)
            },
            onDismiss = { captureToDelete = null },
        )
    }
}

/** Asks before removing something that cannot be brought back: a capture. */
@Composable
private fun DeleteConfirmation(title: String, body: String, onConfirm: () -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title, color = pnTheme.foreground) },
        text = { Text(body, color = pnTheme.foregroundSoft) },
        confirmButton = {
            TextButton(onClick = onConfirm) { Text(Strings.active.voiceDeleteConfirm, color = pnTheme.danger) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(Strings.active.dishFileCancel, color = pnTheme.foregroundSoft) }
        },
        containerColor = pnTheme.cardBackground,
    )
}

/** Centred when it fits, scrolled on a small screen or with large text. */
@Composable
private fun EmptyJournal(onAddMeal: () -> Unit, modifier: Modifier = Modifier) {
    BoxWithConstraints(modifier = modifier.fillMaxWidth()) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .heightIn(min = maxHeight)
            // The bottom leaves room for the extended FAB, so the privacy sentence scrolls clear of it.
            .padding(top = 16.dp, bottom = 88.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text("🥗", fontSize = 40.sp)
        Text(
            text = Strings.active.journalEmpty,
            color = pnTheme.foregroundSoft,
            fontSize = 15.sp,
            textAlign = TextAlign.Center,
        )
        JournalWaysCard()
        PrimaryButton(text = Strings.active.journalAdd, onClick = onAddMeal)
        // Shown on the empty state rather than buried in a settings screen: the one moment the user is
        // deciding whether to trust the app with a diary is before they start one. One sentence whether or
        // not a vault is linked, as on iOS: it is true either way.
        Text(
            text = Strings.active.journalPrivacy,
            color = pnTheme.foregroundSoft,
            fontSize = 12.sp,
            textAlign = TextAlign.Center,
        )
    }
    }
}

/** The one filled button in the app, from the design tokens rather than Material defaults. */
@Composable
/**
 * The filled primary action, including its disabled appearance.
 *
 * The disabled pairing was a real legibility bug: an [PnColor.InkOnInverse] label (#FAF7F0, near-white)
 * on an [PnColor.InkLine] fill, which is a 14%-opacity dark over paper and composites to #DBDAD3. That
 * is **1.31:1** — barely distinguishable from the background, and it sat on the screen's main call to
 * action, whose label is "Analyser le repas (0 aliment)". The count is the very thing telling you why
 * the button cannot be pressed, so it is the last text that should be unreadable.
 *
 * Disabled is now a muted fill with dark text — the soft surface + inkSoft, **6.12:1** on cream. It still reads
 * as inert, because the fill drops from deep green to the pale soft surface and the label stops being light, but it stays
 * readable. iOS carries the identical pairing in PrimaryButtonStyle.
 *
 * The design deck defines no disabled state for `.btn-primary`, so this is a local decision that should
 * go back into pocket-nutrition-design before a third client needs it.
 */
fun PrimaryButton(text: String, onClick: () -> Unit, enabled: Boolean = true) {
    val theme = LocalPnTheme.current
    val shape = RoundedCornerShape(PnRadius.Default)
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .background(if (enabled) theme.actionBackground else theme.surfaceSoft, shape)
            // A border on the disabled state only. Enabled, the deep-green fill stands out from the ground
            // and the shape is unmistakable. Disabled, the soft fill is nearly the colour of the ground
            // behind it — so while the label stays readable, the button had no perceivable edge
            // and read as a stray line of text rather than a control you cannot press yet. iOS carries
            // the same treatment in PrimaryButtonStyle.
            .then(if (enabled) Modifier else Modifier.border(1.dp, theme.hairline, shape))
            // The whole fill is the touch target. It used to wrap a TextButton, so only the label
            // reacted and a tap on the green area around it did nothing.
            .clip(shape)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .padding(vertical = 24.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = text,
            color = if (enabled) theme.actionForeground else theme.foregroundSoft,
            fontSize = 15.sp,
            fontWeight = FontWeight.SemiBold,
        )
    }
}

/**
 * "Choisir une date": Material 3's date picker in the design system's colours, any day up to today, in the
 * app language with weeks from Monday like the strip. As iOS's graphical picker sheet.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun JournalDayPicker(from: LocalDate, onPicked: (LocalDate) -> Unit, onDismiss: () -> Unit) {
    val theme = LocalPnTheme.current
    val strings = Strings.active
    val zone = ZoneOffset.UTC
    val todayUtcMs = LocalDate.now(ZoneId.systemDefault()).atStartOfDay(zone).toInstant().toEpochMilli()
    val locale = mondayFirstPickerLocale(LanguageSettings.effective)
    val state = remember(locale) {
        DatePickerState(
            locale = locale,
            initialSelectedDateMillis = from.atStartOfDay(zone).toInstant().toEpochMilli(),
            selectableDates = object : SelectableDates {
                override fun isSelectableDate(utcTimeMillis: Long) = utcTimeMillis <= todayUtcMs
            },
        )
    }
    val colors = DatePickerDefaults.colors(
        containerColor = theme.cardBackground,
        selectedDayContainerColor = theme.actionBackground,
        selectedDayContentColor = theme.actionForeground,
        todayDateBorderColor = theme.tint,
        todayContentColor = theme.tint,
        selectedYearContainerColor = theme.actionBackground,
        selectedYearContentColor = theme.actionForeground,
    )
    DatePickerDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            TextButton(onClick = {
                state.selectedDateMillis?.let { onPicked(Instant.ofEpochMilli(it).atZone(zone).toLocalDate()) }
                onDismiss()
            }) { Text(strings.rowConfirm, color = theme.tint) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(strings.slotMenuCancel, color = theme.foregroundSoft) } },
        colors = colors,
    ) {
        DatePicker(
            state = state,
            colors = colors,
            title = { Text(strings.journalDayCalendarA11y, modifier = Modifier.padding(start = 24.dp, top = 16.dp), color = theme.foregroundSoft) },
            showModeToggle = false,
        )
    }
}
