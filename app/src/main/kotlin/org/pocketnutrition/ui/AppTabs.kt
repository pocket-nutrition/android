// SPDX-License-Identifier: MPL-2.0
package org.pocketnutrition.ui

import androidx.annotation.DrawableRes
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.pocketnutrition.R
import org.pocketnutrition.core.design.PnColor
import org.pocketnutrition.model.AppTab

/**
 * The app's four tabs (meal-logging topic 5): Aujourd'hui, Journal, Mes plats, Paramètres, in a Material 3
 * [NavigationBar], with the extended FAB "Ajouter" on the two meal tabs and "Nouveau plat" on Mes plats. Screens opened from a tab (the meal
 * builder, About, the vault, the daily-targets screens) replace the whole shell, bar included, as before.
 *
 * The FAB steps aside while the page scrolls down and comes back as soon as it scrolls up, so it never sits on
 * the "Bilan du jour" card or a food's kcal while the person is reading them.
 *
 * The selected tab is not restored across launches: the app always opens on Aujourd'hui.
 */
@Composable
fun AppTabs(
    tab: AppTab,
    onSelectTab: (AppTab) -> Unit,
    /** The FAB: today's meal builder on the slot of the current time. */
    onAddMeal: () -> Unit,
    /** Mes plats' FAB, "Nouveau plat": dish mode. Null hides it (no dish yet: the empty state's button is the action). */
    onNewDish: (() -> Unit)? = null,
    /** The meal tabs' "« Pomme » supprimé · Annuler", above the FAB. */
    snackbar: SnackbarHostState? = null,
    content: @Composable (AppTab) -> Unit,
) {
    var isFabShown by rememberSaveable { mutableStateOf(true) }
    LaunchedEffect(tab) { isFabShown = true }
    val fabOnScroll = remember {
        object : NestedScrollConnection {
            override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset {
                if (consumed.y < -FAB_SCROLL_SLOP) isFabShown = false
                if (consumed.y > FAB_SCROLL_SLOP) isFabShown = true
                return Offset.Zero
            }
        }
    }
    val theme = LocalPnTheme.current
    Scaffold(
        containerColor = theme.screenGround,
        bottomBar = {
            NavigationBar(containerColor = theme.tabBarBackground, tonalElevation = 0.dp) {
                AppTab.entries.forEach { item ->
                    NavigationBarItem(
                        selected = item == tab,
                        onClick = { onSelectTab(item) },
                        icon = { PnIcon(item.icon, tint = if (item == tab) theme.tint else theme.foregroundSoft, size = 24.dp) },
                        label = { Text(item.label, fontSize = 12.sp, maxLines = 1) },
                        colors = NavigationBarItemDefaults.colors(
                            selectedTextColor = theme.tint,
                            unselectedTextColor = theme.foregroundSoft,
                            indicatorColor = theme.tabBarIndicator,
                        ),
                    )
                }
            }
        },
        snackbarHost = { if (snackbar != null) SnackbarHost(snackbar) },
        floatingActionButton = {
            AnimatedVisibility(visible = isFabShown, enter = scaleIn(), exit = scaleOut()) { TabFab(tab, onAddMeal, onNewDish) }
        },
    ) { padding ->
        // The tab's own safe-drawing padding then applies only what the bars have not already taken.
        Box(modifier = Modifier.fillMaxSize().padding(padding).consumeWindowInsets(padding).nestedScroll(fabOnScroll)) {
            content(tab)
        }
    }
}

/** Below this many pixels of scroll in one step, the FAB stays as it is: a resting finger does not flicker it. */
private const val FAB_SCROLL_SLOP = 4f

@Composable
private fun TabFab(tab: AppTab, onAddMeal: () -> Unit, onNewDish: (() -> Unit)?) {
    val theme = LocalPnTheme.current
    if (tab.hasAddMealAction) {
        ExtendedFloatingActionButton(
            text = { Text(Strings.active.todayAdd, fontSize = 15.sp) },
            icon = { PnIcon(R.drawable.ic_add, tint = theme.actionForeground, size = 22.dp) },
            onClick = onAddMeal,
            containerColor = theme.actionBackground,
            contentColor = theme.actionForeground,
            // TalkBack says what is added, as VoiceOver does for iOS's "+".
            modifier = Modifier.semantics { contentDescription = Strings.active.journalAdd },
        )
    } else if (tab == AppTab.DISHES && onNewDish != null) {
        ExtendedFloatingActionButton(
            text = { Text(Strings.active.dishesNew, fontSize = 15.sp) },
            icon = { PnIcon(R.drawable.ic_add, tint = theme.actionForeground, size = 22.dp) },
            onClick = onNewDish,
            containerColor = theme.actionBackground,
            contentColor = theme.actionForeground,
        )
    }
}

private val AppTab.label: String
    get() = when (this) {
        AppTab.TODAY -> Strings.active.tabsToday
        AppTab.JOURNAL -> Strings.active.tabsJournal
        AppTab.DISHES -> Strings.active.tabsDishes
        AppTab.SETTINGS -> Strings.active.tabsSettings
    }

/** Material Symbols, standing for the SF Symbols iOS shows: sun.max, book, fork.knife, slider.horizontal.3. */
@get:DrawableRes
private val AppTab.icon: Int
    get() = when (this) {
        AppTab.TODAY -> R.drawable.ic_light_mode
        AppTab.JOURNAL -> R.drawable.ic_menu_book
        AppTab.DISHES -> R.drawable.ic_restaurant
        AppTab.SETTINGS -> R.drawable.ic_tune
    }
