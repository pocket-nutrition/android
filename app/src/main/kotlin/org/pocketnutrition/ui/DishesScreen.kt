// SPDX-License-Identifier: MPL-2.0
package org.pocketnutrition.ui

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch
import org.pocketnutrition.api.LanguageSettings
import org.pocketnutrition.core.NutrientSum
import org.pocketnutrition.core.formatWhole
import org.pocketnutrition.R
import org.pocketnutrition.core.Dish
import org.pocketnutrition.core.design.PnColor
import org.pocketnutrition.core.design.PnRadius
import org.pocketnutrition.core.dishNameMatches
import org.pocketnutrition.model.DishNutrition
import org.pocketnutrition.model.MealShortcutsStore

/**
 * The Mes plats tab (meal-logging topic 4, step 6): every dish saved on this phone, starred first, each with
 * its number of foods, its kcal per portion and its star, and nothing else. The extended FAB "Nouveau plat"
 * ([AppTabs]) opens the add screen in dish mode; a dish opens its detail ([DishDetailScreen]). With no dish,
 * one line and "Composer un plat", and no FAB. As iOS `DishesView`.
 *
 * The kcal per portion are the dish's cached API answer ([Dish.kcalPerPortion]), "—" until known; the tab
 * asks the API for any dish whose figure is unknown when it shows.
 */
@Composable
fun DishesScreen(
    shortcuts: MealShortcutsStore,
    onOpenDish: (String) -> Unit,
    onNewDish: () -> Unit,
    incomingFile: Uri? = null,
    onIncomingFileHandled: () -> Unit = {},
) {
    val theme = LocalPnTheme.current
    val strings = Strings.active
    var filter by rememberSaveable { mutableStateOf("") }
    // Older dishes, and dishes whose foods changed, learn their kcal per portion here: imported ones too.
    val unknownKcal = shortcuts.dishes.filter { it.kcalPerPortion == null }.map { it.id }
    LaunchedEffect(unknownKcal) { DishNutrition.refreshUnknown(shortcuts) }

    // The shared dish file (step 7): the ⋮ menu's picker, and a file opened from another app.
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val importer = remember { DishFileImporter() }
    val snackbar = remember { SnackbarHostState() }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) scope.launch { importer.open(context, uri, shortcuts) }
    }
    LaunchedEffect(incomingFile) {
        val uri = incomingFile ?: return@LaunchedEffect
        // In the screen's scope: handing the file back restarts this effect, which must not cancel the read.
        scope.launch { importer.open(context, uri, shortcuts) }
        onIncomingFileHandled()
    }
    DishFileImportHost(importer, shortcuts) { count ->
        if (count > 0) scope.launch { snackbar.showSnackbar(strings.dishFileImported(count)) }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .safeDrawingPadding()
                .background(theme.screenGround),
        ) {
            // With dishes, the filter field comes first under the header: the band continues under it.
            PnHeader(cardFollows = shortcuts.dishes.isNotEmpty() && !importer.busy) {
                TabTitle(strings.dishesTitle, Modifier.fillMaxWidth().padding(start = 20.dp, end = 4.dp, top = 16.dp, bottom = 12.dp)) {
                    DishesMenu(
                        canExport = shortcuts.hasDishFileContent(),
                        onExport = { shareDishFile(context, shortcuts) },
                        // Any type: Drive and mail apps often lose the dish file's own; reading it checks the rest.
                        onImport = { picker.launch(arrayOf("*/*")) },
                    )
                }
            }
            if (importer.busy) {
                LinearProgressIndicator(
                    color = theme.tint,
                    trackColor = theme.surfaceSoft,
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
                )
            }
            if (shortcuts.dishes.isEmpty()) {
                EmptyDishes(onCompose = onNewDish, modifier = Modifier.weight(1f))
                return@Column
            }
            DishFilterField(filter, onValueChange = { filter = it }, modifier = Modifier.padding(horizontal = 16.dp))
            val text = filter.trim()
            val dishes = shortcuts.dishesByRelevance.filter { text.isEmpty() || dishNameMatches(it.name, text) }
            Column(
                modifier = Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState())
                    // The bottom leaves room for the extended FAB, so the last dish scrolls clear of it.
                    .padding(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 96.dp),
            ) {
                if (dishes.isEmpty()) {
                    EmptyLine(strings.searchNoResults)
                } else {
                    val shape = RoundedCornerShape(PnRadius.Default)
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .pnCard(theme, shape)
                            .clip(shape),
                    ) {
                        dishes.forEachIndexed { index, dish ->
                            if (index > 0) HorizontalDivider(color = theme.hairline, modifier = Modifier.padding(start = 70.dp))
                            DishListRow(
                                dish = dish,
                                isStarred = shortcuts.isFavourite(MealShortcutsStore.dishKey(dish.id)),
                                onOpen = { onOpenDish(dish.id) },
                                onStar = { shortcuts.toggleFavourite(dish.id) },
                            )
                        }
                    }
                }
            }
        }
        // Above the extended FAB ("Nouveau plat").
        SnackbarHost(snackbar, modifier = Modifier.align(Alignment.BottomCenter).safeDrawingPadding().padding(bottom = 80.dp))
    }
}

/** ⋮: "Exporter mes plats" (nothing to write: disabled) and "Importer des plats". */
@Composable
private fun DishesMenu(canExport: Boolean, onExport: () -> Unit, onImport: () -> Unit) {
    val strings = Strings.active
    var open by remember { mutableStateOf(false) }
    Box {
        IconButton(onClick = { open = true }) {
            PnIcon(R.drawable.ic_more_vert, tint = pnHeaderColors.foreground, size = 26.dp, contentDescription = strings.dishesMenuA11y)
        }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }, containerColor = pnTheme.cardBackground) {
            DropdownMenuItem(
                text = { Text(strings.dishFileExport, color = if (canExport) pnTheme.foreground else pnTheme.foregroundSoft) },
                trailingIcon = { PnIcon(R.drawable.ic_share, tint = if (canExport) pnTheme.foreground else pnTheme.foregroundSoft) },
                enabled = canExport,
                onClick = {
                    open = false
                    onExport()
                },
            )
            DropdownMenuItem(
                text = { Text(strings.dishFileImport, color = pnTheme.foreground) },
                trailingIcon = { PnIcon(R.drawable.ic_download, tint = pnTheme.foreground) },
                onClick = {
                    open = false
                    onImport()
                },
            )
        }
    }
}

/**
 * "Chercher dans mes plats": a pill on the ground, the dish-name-match rule. It takes the theme's card shadow and
 * the fill of a block of text, so it is a soft pill where cards wear a hairline and a white field where they
 * are lifted.
 */
@Composable
private fun DishFilterField(value: String, onValueChange: (String) -> Unit, modifier: Modifier = Modifier) {
    val theme = LocalPnTheme.current
    val strings = Strings.active
    val shape = RoundedCornerShape(PnRadius.Pill)
    Row(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .pnCardShadow(theme, shape)
            .background(theme.insetBackground, shape)
            .padding(start = 14.dp, end = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        PnIcon(R.drawable.ic_search, tint = theme.foregroundSoft, size = 22.dp)
        BasicTextField(
            value = value,
            onValueChange = onValueChange,
            singleLine = true,
            textStyle = TextStyle(color = theme.foreground, fontSize = 16.sp),
            cursorBrush = SolidColor(theme.tint),
            modifier = Modifier
                .weight(1f)
                .padding(vertical = 12.dp)
                .semantics { contentDescription = strings.dishesFilterPlaceholder },
            decorationBox = { inner ->
                Box {
                    if (value.isEmpty()) Text(strings.dishesFilterPlaceholder, color = theme.foregroundSoft, fontSize = 16.sp, maxLines = 1)
                    inner()
                }
            },
        )
        if (value.isNotEmpty()) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .clickable(role = Role.Button, onClick = { onValueChange("") })
                    .semantics { contentDescription = strings.addScreenClearSearchA11y },
                contentAlignment = Alignment.Center,
            ) {
                PnIcon(R.drawable.ic_cancel_fill, tint = theme.foregroundSoft, size = 20.dp)
            }
        }
    }
}

/**
 * A row of Mes plats: the dish glyph, the name and number of foods, the kcal per portion, the star. The row
 * opens the dish; the star is its own button.
 */
@Composable
private fun DishListRow(dish: Dish, isStarred: Boolean, onOpen: () -> Unit, onStar: () -> Unit) {
    val strings = Strings.active
    Row(
        modifier = Modifier.fillMaxWidth().heightIn(min = 72.dp).padding(end = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(
            modifier = Modifier
                .weight(1f)
                .heightIn(min = 72.dp)
                .clickable(role = Role.Button, onClick = onOpen)
                .semantics(mergeDescendants = true) {}
                .padding(start = 14.dp, end = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            DishGlyph(size = 44.dp, shape = RoundedCornerShape(8.dp), iconSize = 22.dp)
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    dish.name,
                    color = pnTheme.foreground,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Medium,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(strings.dishesIngredients(dish.items.size), color = pnTheme.foregroundSoft, fontSize = 13.sp)
            }
            DishKcalFigure(dish.portionKcal)
        }
        Box(
            modifier = Modifier
                .size(width = 40.dp, height = 48.dp)
                .clip(CircleShape)
                .clickable(role = Role.Button, onClick = onStar)
                .semantics {
                    contentDescription = (if (isStarred) strings.addScreenFavouriteRemove else strings.addScreenFavouriteAdd) + ", " + dish.name
                },
            contentAlignment = Alignment.Center,
        ) {
            PnIcon(
                if (isStarred) R.drawable.ic_star_fill else R.drawable.ic_star,
                tint = if (isStarred) PnColor.BrandCarrot else pnTheme.foregroundSoft,
                size = 24.dp,
            )
        }
    }
}

/**
 * "357 kcal" over "la portion", or "—" while the dish's kcal per portion is unknown. TalkBack reads "357 kcal la
 * portion", and nothing while unknown. Shared by Mes plats and the add screen's dish rows.
 */
@Composable
internal fun DishKcalFigure(portionKcal: NutrientSum) {
    val strings = Strings.active
    val kcal = portionKcal.rounded
    val figure = formatWhole(kcal, LanguageSettings.effective, portionKcal.minimum)
    Column(
        horizontalAlignment = Alignment.End,
        verticalArrangement = Arrangement.spacedBy(1.dp),
        modifier = Modifier.clearAndSetSemantics {
            if (kcal != null) contentDescription = "$figure ${strings.dishesKcalPerPortion}"
        },
    ) {
        Text(
            if (kcal == null) figure else "$figure kcal",
            color = if (kcal == null) pnTheme.foregroundSoft else pnTheme.foreground,
            fontSize = 15.sp,
            fontWeight = FontWeight.Medium,
            maxLines = 1,
        )
        Text(strings.dishesPerPortion, color = pnTheme.foregroundSoft, fontSize = 12.sp, maxLines = 1)
    }
}

/** Fork and knife on soft plum: a dish, in the lists, the empty state and the add screen. */
@Composable
internal fun DishGlyph(size: Dp, shape: Shape, iconSize: Dp) {
    Box(
        modifier = Modifier.size(size).background(pnTheme.plumSoft, shape),
        contentAlignment = Alignment.Center,
    ) {
        PnIcon(R.drawable.ic_restaurant, tint = pnTheme.onPlumSoft, size = iconSize)
    }
}

/** First visit: one line and one action, "Composer un plat". */
@Composable
private fun EmptyDishes(onCompose: () -> Unit, modifier: Modifier = Modifier) {
    val strings = Strings.active
    Column(
        modifier = modifier.fillMaxWidth().padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        DishGlyph(size = 96.dp, shape = CircleShape, iconSize = 36.dp)
        Text(
            text = strings.dishesEmptyTitle,
            color = pnTheme.foreground,
            fontFamily = FontFamily.Serif,
            fontSize = 24.sp,
            textAlign = TextAlign.Center,
        )
        PillButton(strings.dishesEmptyAction, onClick = onCompose, modifier = Modifier.widthIn(min = 220.dp))
    }
}

/** The mockups' filled pill: deep green, its label light; the soft surface with a hairline while disabled. */
@Composable
internal fun PillButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true) {
    val theme = LocalPnTheme.current
    val shape = RoundedCornerShape(PnRadius.Pill)
    Box(
        modifier = modifier
            .heightIn(min = 52.dp)
            .clip(shape)
            .background(if (enabled) theme.actionBackground else theme.surfaceSoft, shape)
            .then(if (enabled) Modifier else Modifier.border(1.dp, theme.hairline, shape))
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .padding(horizontal = 24.dp, vertical = 14.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text,
            color = if (enabled) theme.actionForeground else theme.foregroundSoft,
            fontSize = 16.sp,
            fontWeight = FontWeight.SemiBold,
            textAlign = TextAlign.Center,
        )
    }
}
