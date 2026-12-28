// SPDX-License-Identifier: MPL-2.0
package org.pocketnutrition.ui

import androidx.annotation.DrawableRes
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.SecondaryTabRow
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRowDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.pocketnutrition.R
import org.pocketnutrition.api.LanguageSettings
import org.pocketnutrition.core.Dish
import org.pocketnutrition.core.FavouriteFood
import org.pocketnutrition.core.design.PnColor
import org.pocketnutrition.core.formatNumber
import org.pocketnutrition.model.MealShortcutsStore
import org.pocketnutrition.model.RecentFood
import org.pocketnutrition.model.SavedMeal
import org.pocketnutrition.model.asMealItem
import org.pocketnutrition.recognition.NOTICES_REFRESH_INTERVAL_MS
import org.pocketnutrition.recognition.RecognitionSettings
import org.pocketnutrition.recognition.ServerNotices
import org.pocketnutrition.model.favouriteOf
import org.pocketnutrition.model.recentSections

// What the add screen lists while the field is empty (meal-logging decision 12): the capture tiles and the
// phone's data (tabs Récents · Favoris · Mes plats), and the rows the typing lists share (`AddScreenTyping`).
// As iOS `MealBuilderView+Lists` and `+Capture`.

/** How many usual foods the Récents tab lists after yesterday's. */
private const val RECENTS_LIMIT = 8

// ── Field empty ─────────────────────────────────────────────────────────────

/**
 * The recognition server's message card, under the tiles. Opening the add screen is also when its messages are
 * asked for again, at most once per [NOTICES_REFRESH_INTERVAL_MS]; the cached answer shows meanwhile.
 */
@Composable
private fun RecognitionServerNotice() {
    val baseUrl = remember { RecognitionSettings.baseUrl }
    LaunchedEffect(baseUrl) {
        val store = ServerNotices.store ?: return@LaunchedEffect
        store.ensureLoaded()
        // Off the main thread: reading the config may decrypt the key through the Keystore.
        val config = withContext(Dispatchers.IO) { RecognitionSettings.config }
        store.refresh(config, force = false)
    }
    ServerNoticeCard(baseUrl, modifier = Modifier.padding(top = 6.dp))
}

/** The tiles, then the tabs and the selected tab's list. */
@Composable
internal fun EmptyFieldContent(
    state: AddScreenState,
    shortcuts: MealShortcutsStore,
    pastMeals: () -> List<SavedMeal>,
    capture: CaptureHost?,
    onBarcode: () -> Unit,
) {
    // Dish mode keeps the barcode only ([AddScreenMode.showsCaptureTiles]): photo and dictation file a meal
    // capture in the journal.
    CaptureTiles(capture = capture, compact = state.mode.isDish, onBarcode = onBarcode)
    AddTabs(state.emptyTab, onSelect = { state.emptyTab = it })
    when (state.emptyTab) {
        EmptyTab.RECENTS -> RecentsTab(state, shortcuts, pastMeals)
        EmptyTab.FAVOURITES -> {
            val favourites = shortcuts.starredFoods
            if (favourites.isEmpty()) EmptyLine(Strings.active.addScreenFavouritesEmpty)
            else AddSection(null, rows = favourites.map { food -> @Composable { FavouriteRow(food, state, shortcuts) } })
        }
        EmptyTab.DISHES -> {
            val dishes = shortcuts.dishesByRelevance
            if (dishes.isEmpty()) EmptyLine(Strings.active.dishesEmptyTitle)
            else AddSection(null, rows = dishes.map { dish -> @Composable { DishRow(dish, state, shortcuts) } })
        }
    }
}

/**
 * Code-barres · Photo · Dicter. Barcode works without a vault; Photo and Dicter wear a lock until one is
 * linked, and a line under the tiles says why, with "Activer" (meal-logging topic 3). [compact]: the barcode
 * alone (dish mode, no [capture]), as one short row rather than a tall tile.
 */
@Composable
private fun CaptureTiles(capture: CaptureHost?, compact: Boolean, onBarcode: () -> Unit) {
    val strings = Strings.active
    val locked = capture?.isLocked == true
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            CaptureTile(strings.addScreenTileBarcode, R.drawable.ic_barcode_scanner, locked = false, onClick = onBarcode, modifier = Modifier.weight(1f), compact = compact)
            if (capture != null) {
                Box(modifier = Modifier.weight(1f)) {
                    CaptureTile(strings.addScreenTilePhoto, R.drawable.ic_photo_camera, locked = locked, onClick = capture::tapPhoto)
                    PhotoSourceMenu(capture)
                }
                CaptureTile(strings.addScreenTileDictate, R.drawable.ic_mic, locked = locked, onClick = capture::tapMic, modifier = Modifier.weight(1f))
            }
        }
        if (locked) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(start = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(strings.addScreenVaultLine, color = PnColor.InkSoft, fontSize = 13.sp, modifier = Modifier.weight(1f))
                TextButton(onClick = capture::openVault, modifier = Modifier.heightIn(min = 40.dp)) {
                    Text(strings.addScreenVaultActivate, color = PnColor.BrandLeafDeep, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                }
            }
        } else if (capture?.vaultLinked == true && !compact) {
            // Photo and Dicter work, so a recognition server is in use: its newest unseen message, if it has one.
            RecognitionServerNotice()
        }
    }
}

@Composable
private fun CaptureTile(
    title: String,
    @DrawableRes icon: Int,
    locked: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    compact: Boolean = false,
) {
    val shape = RoundedCornerShape(14.dp)
    val description = if (locked) "$title, ${Strings.active.addScreenLockedA11y}" else title
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(if (compact) 52.dp else 84.dp)
            .clip(shape)
            .background(PnColor.SurfaceCard, shape)
            .border(1.dp, PnColor.InkLine, shape)
            .clickable(role = Role.Button, onClick = onClick)
            .clearAndSetSemantics {
                contentDescription = description
                role = Role.Button
            },
    ) {
        if (compact) {
            Row(
                modifier = Modifier.align(Alignment.Center),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                PnIcon(icon, tint = PnColor.BrandLeafDeep, size = 24.dp)
                Text(title, color = PnColor.InkDefault, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
            }
        } else {
            Column(
                modifier = Modifier.align(Alignment.Center),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                PnIcon(icon, tint = PnColor.BrandLeafDeep, size = 26.dp)
                Text(title, color = PnColor.InkDefault, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
            }
        }
        if (locked) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(7.dp)
                    .size(22.dp)
                    .background(PnColor.SurfaceCream, CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                PnIcon(R.drawable.ic_lock, tint = PnColor.InkDefault, size = 13.dp)
            }
        }
    }
}

/** Récents · Favoris · Mes plats, Material 3's secondary tabs in the brand green. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AddTabs(selected: EmptyTab, onSelect: (EmptyTab) -> Unit) {
    val strings = Strings.active
    val index = EmptyTab.entries.indexOf(selected)
    SecondaryTabRow(
        selectedTabIndex = index,
        containerColor = Color.Transparent,
        contentColor = PnColor.BrandLeafDeep,
        indicator = {
            TabRowDefaults.SecondaryIndicator(
                modifier = Modifier.tabIndicatorOffset(index, matchContentSize = true),
                height = 3.dp,
                color = PnColor.BrandLeafDeep,
            )
        },
        divider = { HorizontalDivider(color = PnColor.InkLine) },
    ) {
        EmptyTab.entries.forEach { tab ->
            val label = when (tab) {
                EmptyTab.RECENTS -> strings.addScreenTabRecents
                EmptyTab.FAVOURITES -> strings.addScreenTabFavourites
                EmptyTab.DISHES -> strings.addScreenTabDishes
            }
            Tab(
                selected = tab == selected,
                onClick = { onSelect(tab) },
                selectedContentColor = PnColor.BrandLeafDeep,
                unselectedContentColor = PnColor.InkSoft,
                text = {
                    Text(label, fontSize = 15.sp, fontWeight = if (tab == selected) FontWeight.SemiBold else FontWeight.Normal)
                },
            )
        }
    }
}

/** "Hier au déjeuner" (yesterday's foods for this slot), then "Souvent au déjeuner". */
@Composable
private fun RecentsTab(state: AddScreenState, shortcuts: MealShortcutsStore, pastMeals: () -> List<SavedMeal>) {
    val strings = Strings.active
    val sections = recentSections(pastMeals(), state.slot, RECENTS_LIMIT)
    if (sections.yesterday.isEmpty() && sections.usually.isEmpty()) EmptyLine(strings.mealBuilderEmpty)
    if (sections.yesterday.isNotEmpty()) {
        AddSection(strings.recentsYesterday(state.slot), rows = sections.yesterday.map { food -> @Composable { RecentRow(food, state, shortcuts) } })
    }
    if (sections.usually.isNotEmpty()) {
        AddSection(strings.recentsTitle(state.slot), rows = sections.usually.map { food -> @Composable { RecentRow(food, state, shortcuts) } })
    }
}

// ── Rows ────────────────────────────────────────────────────────────────────

/** A past food, "130 g · rôti": added as it was last logged. */
@Composable
internal fun RecentRow(food: RecentFood, state: AddScreenState, shortcuts: MealShortcutsStore) {
    val favourite = favouriteOf(food.item)
    AddRow(
        thumbnail = AddThumbnail.Letter(food.item.label),
        title = food.item.label,
        detail = Strings.active.recentDetail(food.item.quantityG, food.item.portion?.unit, food.item.cookingMethod),
        isStarred = shortcuts.isFavourite(food.key),
        isAdded = state.isAdded(food.item),
        onStar = { favourite?.let(shortcuts::toggleFavourite) },
        onAdd = { state.addRecent(food) },
        onOpen = food.item.ingredientId?.let { id -> { state.openAdded(id) } },
    )
}

/** "125 g · votre portion": the portion it was starred with. */
@Composable
internal fun FavouriteRow(food: FavouriteFood, state: AddScreenState, shortcuts: MealShortcutsStore) {
    val weight = "${formatNumber(food.quantity, LanguageSettings.effective)} ${if (food.unit == "ml") "mL" else "g"}"
    AddRow(
        thumbnail = AddThumbnail.Letter(food.label),
        title = food.label,
        detail = "$weight · ${Strings.active.addScreenYourPortion}",
        isStarred = true,
        isAdded = state.isAdded(food.asMealItem()),
        onStar = { shortcuts.toggleFavourite(food) },
        onAdd = { state.addFavourite(food) },
        onOpen = { state.openAdded(food.ingredientId) },
    )
}

/**
 * A dish: "5 ingrédients" and its kcal per portion; "+" puts one portion in: into the slot, one record per food
 * (meal mode), or folded into a group the tray rescales (dish mode). Long press to delete it; the dish's own
 * screen in Mes plats is the main place for that.
 */
@Composable
internal fun DishRow(dish: Dish, state: AddScreenState, shortcuts: MealShortcutsStore) {
    val strings = Strings.active
    var menuOpen by remember { mutableStateOf(false) }
    Box {
        AddRow(
            thumbnail = AddThumbnail.Dish,
            title = dish.name,
            detail = strings.dishesIngredients(dish.items.size),
            isStarred = shortcuts.isFavourite(MealShortcutsStore.dishKey(dish.id)),
            isAdded = state.isDishAdded(dish.id),
            onStar = { shortcuts.toggleFavourite(dish.id) },
            onAdd = { state.apply(dish, shortcuts) },
            onLongPress = { menuOpen = true },
            trailing = { DishKcalFigure(dish.portionKcal) },
        )
        DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }, containerColor = PnColor.SurfaceCard) {
            DropdownMenuItem(
                text = { Text(strings.dishDelete, color = PnColor.StatusBad) },
                onClick = {
                    menuOpen = false
                    shortcuts.delete(dish.id)
                },
            )
        }
    }
}
