// SPDX-License-Identifier: MPL-2.0
package org.pocketnutrition.ui

import android.text.format.DateFormat
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import java.util.UUID
import kotlin.coroutines.cancellation.CancellationException
import org.pocketnutrition.core.NutrientSum
import org.pocketnutrition.core.UNKNOWN_FIGURE
import org.pocketnutrition.core.appLocale
import org.pocketnutrition.core.formatWhole
import org.pocketnutrition.core.strings.AppTexts
import org.pocketnutrition.model.MacroSums
import org.pocketnutrition.R
import org.pocketnutrition.api.LanguageSettings
import org.pocketnutrition.api.NutritionalProfile
import org.pocketnutrition.core.Dish
import org.pocketnutrition.core.DishItem
import org.pocketnutrition.core.MealSlot
import org.pocketnutrition.core.design.PnColor
import org.pocketnutrition.core.design.PnRadius
import org.pocketnutrition.core.dishMealDate
import org.pocketnutrition.core.formatNumber
import org.pocketnutrition.core.mealSlotAt
import org.pocketnutrition.core.resized
import org.pocketnutrition.core.roundHalfUp
import org.pocketnutrition.model.DishNutrition
import org.pocketnutrition.model.Macros
import org.pocketnutrition.model.MealShortcutsStore
import org.pocketnutrition.model.asSlotItem

/** The servings stepper's bounds. */
private const val MAX_DISH_SERVINGS = 99

/**
 * A dish, edited in place (meal-logging topic 4, step 6): its name (pencil), its servings (stepper), its foods
 * with their portion and kcal, "Ajouter un ingrédient", then its kcal per portion with P/G/L. Foods are added,
 * re-weighed and removed in the add screen's dish mode (a tap on a food opens it there, on that food); a long
 * press removes one here too. The star and "⋮" (Dupliquer, Supprimer) sit in the bar. As iOS `DishDetailView`.
 *
 * "Ajouter au dîner · 19:30" adds one portion to a meal, in the slot of the current time; "Choisir un autre
 * repas" picks another slot, today at its usual time.
 *
 * Every kcal on this screen is the API's answer for the dish's foods, asked when the screen shows and whenever
 * the foods change; the dish keeps its kcal per portion from it ([Dish.kcalPerPortion]).
 */
@Composable
internal fun DishDetailScreen(
    dishId: String,
    shortcuts: MealShortcutsStore,
    /** "Ajouter au dîner": the dish's foods go into that slot of today, one record each. */
    slotFoods: SlotFoodActions,
    onBack: () -> Unit,
    /** Dish mode on one of the foods ([DishItem.id]), or on the search (null). */
    onEdit: (itemId: String?) -> Unit,
    /** The dish was added to a meal of today. */
    onAddedToMeal: () -> Unit,
) {
    val dish = shortcuts.dish(dishId)
    if (dish == null) {
        // Deleted: nothing left to show.
        LaunchedEffect(Unit) { onBack() }
        return
    }
    DishDetailContent(dish, shortcuts, slotFoods, onBack, onEdit, onAddedToMeal)
}

@Composable
private fun DishDetailContent(
    dish: Dish,
    shortcuts: MealShortcutsStore,
    slotFoods: SlotFoodActions,
    onBack: () -> Unit,
    onEdit: (itemId: String?) -> Unit,
    onAddedToMeal: () -> Unit,
) {
    val theme = LocalPnTheme.current
    val strings = Strings.active
    // The API's answer, food for food, for `answeredItems`.
    var profiles by remember { mutableStateOf<List<NutritionalProfile>?>(null) }
    var answeredItems by remember { mutableStateOf<List<DishItem>>(emptyList()) }
    var loadError by remember { mutableStateOf<String?>(null) }
    var renaming by rememberSaveable { mutableStateOf<String?>(null) }
    var isConfirmingDelete by rememberSaveable { mutableStateOf(false) }

    LaunchedEffect(dish.items) {
        val items = dish.items
        if (items.isEmpty()) {
            profiles = emptyList()
            answeredItems = items
            return@LaunchedEffect
        }
        try {
            val answer = DishNutrition.analyse(items)
            profiles = answer
            answeredItems = items
            loadError = null
            val servings = shortcuts.dish(dish.id)?.servings ?: dish.servings
            shortcuts.cacheKcal(dish.id, DishNutrition.kcalTotal(answer), items, servings)
        } catch (cancellation: CancellationException) {
            throw cancellation
        } catch (failure: Exception) {
            loadError = strings.failureText(failure)
        }
    }
    val current = profiles?.takeIf { answeredItems == dish.items }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(theme.screenGround)
            .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal)),
    ) {
        PnHeader {
            DetailBar(
                dish = dish,
                isStarred = shortcuts.isFavourite(MealShortcutsStore.dishKey(dish.id)),
                onBack = onBack,
                onStar = { shortcuts.toggleFavourite(dish.id) },
                onDuplicate = { shortcuts.duplicate(dish.id, strings.dishesDuplicateName(dish.name)) },
                onDelete = { isConfirmingDelete = true },
            )
        }
        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(start = 16.dp, end = 16.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            // The dish's name belongs to the header: its band follows it, and continues under the servings card.
            PnHeader(cardFollows = true) { TitleRow(dish.name, onRename = { renaming = dish.name }) }
            ServingsCard(dish.servings, onChange = { shortcuts.setServings(dish.id, it.coerceIn(1, MAX_DISH_SERVINGS)) })
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                SectionCaption(strings.dishesIngredientsHeader)
                FoodsCard(
                    dish = dish,
                    profile = { index -> current?.getOrNull(index) },
                    onOpen = { onEdit(it.id) },
                    onRemove = { item -> shortcuts.updateItems(dish.id, dish.items.filter { it.id != item.id }) },
                    onAdd = { onEdit(null) },
                )
                // A food imported by its name only (the shared dish file): says why it is flagged.
                if (dish.items.any { it.toCheck }) {
                    Text(
                        strings.dishFileLabelFallback,
                        color = theme.foregroundSoft,
                        fontSize = 13.sp,
                        modifier = Modifier.padding(horizontal = 4.dp),
                    )
                }
            }
            TotalCard(
                portionKcal = dish.portionKcal,
                share = 1.0 / dish.servings,
                dishMacros = current?.takeIf { answer -> answer.any { it.available } }?.let(MacroSums::of),
                isLoading = profiles == null && loadError == null && dish.items.isNotEmpty(),
            )
            loadError?.let { Text(strings.errorsPrefix(it), color = theme.onBadSoft, fontSize = 13.sp) }
        }
        AddToMealBar(dish, shortcuts, slotFoods, onAddedToMeal)
    }

    renaming?.let { name ->
        RenameDialog(
            initial = name,
            onSave = {
                shortcuts.rename(dish.id, it)
                renaming = null
            },
            onDismiss = { renaming = null },
        )
    }
    if (isConfirmingDelete) {
        AlertDialog(
            onDismissRequest = { isConfirmingDelete = false },
            title = { Text(strings.dishesDeleteConfirm(dish.name), color = theme.foreground) },
            text = { Text(strings.dishesDeleteBody, color = theme.foregroundSoft) },
            confirmButton = {
                TextButton(onClick = {
                    isConfirmingDelete = false
                    shortcuts.delete(dish.id)
                    onBack()
                }) { Text(strings.dishesDelete, color = theme.danger) }
            },
            dismissButton = {
                TextButton(onClick = { isConfirmingDelete = false }) { Text(strings.searchCancel, color = theme.foregroundSoft) }
            },
            containerColor = theme.cardBackground,
        )
    }
}

/** "‹" on the left; the star and "⋮" (Dupliquer, Supprimer) on the right. */
@Composable
private fun DetailBar(
    dish: Dish,
    isStarred: Boolean,
    onBack: () -> Unit,
    onStar: () -> Unit,
    onDuplicate: () -> Unit,
    onDelete: () -> Unit,
) {
    val strings = Strings.active
    val colors = pnHeaderColors
    var menuOpen by remember { mutableStateOf(false) }
    Row(
        modifier = Modifier.fillMaxWidth().padding(start = 4.dp, end = 4.dp, top = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconButton(onClick = onBack, modifier = Modifier.semantics { contentDescription = Strings.active.questionnaireBack }) {
            PnIcon(R.drawable.ic_chevron_right, tint = colors.foreground, modifier = Modifier.rotate(180f), size = 28.dp)
        }
        Box(Modifier.weight(1f))
        IconButton(
            onClick = onStar,
            modifier = Modifier.semantics {
                contentDescription = (if (isStarred) strings.addScreenFavouriteRemove else strings.addScreenFavouriteAdd) + ", " + dish.name
            },
        ) {
            PnIcon(
                if (isStarred) R.drawable.ic_star_fill else R.drawable.ic_star,
                tint = if (isStarred) PnColor.BrandCarrot else colors.foreground,
                size = 24.dp,
            )
        }
        Box {
            IconButton(onClick = { menuOpen = true }) {
                PnIcon(R.drawable.ic_more_vert, tint = colors.foreground, size = 26.dp, contentDescription = strings.dishMenuA11y)
            }
            DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }, containerColor = pnTheme.cardBackground) {
                DropdownMenuItem(
                    text = { Text(strings.dishesDuplicate, color = pnTheme.foreground) },
                    leadingIcon = { PnIcon(R.drawable.ic_add, tint = pnTheme.foregroundSoft) },
                    onClick = {
                        menuOpen = false
                        onDuplicate()
                    },
                )
                DropdownMenuItem(
                    text = { Text(strings.dishesDelete, color = pnTheme.danger) },
                    leadingIcon = { PnIcon(R.drawable.ic_delete, tint = pnTheme.danger) },
                    onClick = {
                        menuOpen = false
                        onDelete()
                    },
                )
            }
        }
    }
}

/** The dish's name in the serif, and the pencil that renames it. */
@Composable
private fun TitleRow(name: String, onRename: () -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(
            name,
            color = pnHeaderColors.foreground,
            fontFamily = FontFamily.Serif,
            fontSize = 32.sp,
            lineHeight = 38.sp,
            fontWeight = FontWeight.Medium,
            modifier = Modifier.weight(1f, fill = false).semantics { heading() },
        )
        IconButton(onClick = onRename) {
            PnIcon(R.drawable.ic_edit, tint = pnHeaderColors.tint, size = 24.dp, contentDescription = Strings.active.dishesRenameA11y)
        }
    }
}

/** "Pour   − 1 portion +", 1 to 99. */
@Composable
private fun ServingsCard(servings: Int, onChange: (Int) -> Unit) {
    val theme = LocalPnTheme.current
    val strings = Strings.active
    val shape = RoundedCornerShape(PnRadius.Default)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .pnCard(theme, shape)
            .padding(start = 16.dp, end = 10.dp, top = 10.dp, bottom = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(strings.dishesServingsLabel, color = theme.foreground, fontSize = 16.sp, modifier = Modifier.weight(1f))
        Row(
            modifier = Modifier
                .background(theme.surfaceSoft, RoundedCornerShape(PnRadius.Pill))
                .padding(horizontal = 4.dp)
                .semantics(mergeDescendants = true) { stateDescription = strings.dishesServings(servings) },
            verticalAlignment = Alignment.CenterVertically,
        ) {
            StepperButton(R.drawable.ic_remove, strings.portionDecrease, enabled = servings > 1) { onChange(servings - 1) }
            Text(
                strings.dishesServings(servings),
                color = theme.foreground,
                fontSize = 15.sp,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.widthIn(min = 84.dp),
                textAlign = TextAlign.Center,
            )
            StepperButton(R.drawable.ic_add, strings.portionIncrease, enabled = servings < MAX_DISH_SERVINGS) { onChange(servings + 1) }
        }
    }
}

@Composable
private fun StepperButton(icon: Int, description: String, enabled: Boolean, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .size(44.dp)
            .clip(CircleShape)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .semantics { contentDescription = description },
        contentAlignment = Alignment.Center,
    ) {
        PnIcon(icon, tint = if (enabled) pnTheme.foreground else pnTheme.foregroundSoft.copy(alpha = 0.4f), size = 22.dp)
    }
}

/** The dish's foods, each with its portion and kcal, then "+ Ajouter un ingrédient". */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun FoodsCard(
    dish: Dish,
    /** The answer for the dish as it is now; null while that answer is pending. */
    profile: (index: Int) -> NutritionalProfile?,
    onOpen: (DishItem) -> Unit,
    onRemove: (DishItem) -> Unit,
    onAdd: () -> Unit,
) {
    val theme = LocalPnTheme.current
    val strings = Strings.active
    val shape = RoundedCornerShape(PnRadius.Default)
    var menuFor by remember { mutableStateOf<String?>(null) }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .pnCard(theme, shape)
            .clip(shape),
    ) {
        dish.items.forEachIndexed { index, item ->
            if (index > 0) HorizontalDivider(color = theme.hairline, modifier = Modifier.padding(start = 16.dp))
            val macros = profile(index)?.let(Macros::of)
            val itemKcal = macros?.energyKcal
            Box {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .combinedClickable(
                            role = Role.Button,
                            onClick = { onOpen(item) },
                            onLongClick = { menuFor = item.id },
                            onLongClickLabel = strings.mealBuilderRemove,
                        )
                        .semantics(mergeDescendants = true) {}
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        // The badge sits beside the name, as on iOS; a long name wraps in the room it leaves.
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(
                                item.label,
                                color = theme.foreground,
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Medium,
                                modifier = Modifier.weight(1f, fill = false),
                            )
                            if (item.toCheck) ToCheckBadge()
                        }
                        Text(dishPortionText(item), color = theme.foregroundSoft, fontSize = 13.sp)
                        if (profile(index)?.available == true && macros?.isIncomplete == true) IncompleteNote()
                    }
                    Text(
                        itemKcal?.let { "${roundHalfUp(it)} kcal" } ?: UNKNOWN_FIGURE,
                        color = if (itemKcal == null) theme.foregroundSoft else theme.foreground,
                        fontSize = 15.sp,
                    )
                }
                DropdownMenu(expanded = menuFor == item.id, onDismissRequest = { menuFor = null }, containerColor = theme.cardBackground) {
                    DropdownMenuItem(
                        text = { Text(strings.mealBuilderRemove, color = theme.danger) },
                        onClick = {
                            menuFor = null
                            onRemove(item)
                        },
                    )
                }
            }
        }
        if (dish.items.isNotEmpty()) HorizontalDivider(color = theme.hairline, modifier = Modifier.padding(start = 16.dp))
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 52.dp)
                .clickable(role = Role.Button, onClick = onAdd)
                .padding(horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            PnIcon(R.drawable.ic_add, tint = theme.tint, size = 22.dp)
            Text(strings.dishesAddIngredient, color = theme.tint, fontSize = 16.sp, fontWeight = FontWeight.Medium)
        }
    }
}

/** "À vérifier": a food imported by its name only, or by an id the catalogue no longer knows. */
@Composable
private fun ToCheckBadge() {
    Text(
        Strings.active.dishesToCheck,
        color = pnTheme.onWarnSoft,
        fontSize = 12.sp,
        fontWeight = FontWeight.Medium,
        maxLines = 1,
        modifier = Modifier
            .background(pnTheme.warnSoft, RoundedCornerShape(PnRadius.Pill))
            .padding(horizontal = 8.dp, vertical = 2.dp),
    )
}

/** "100 g", "200 mL", "58 g · bouilli": the food's quantity in its own unit, and its cooking unless raw. */
internal fun dishPortionText(item: DishItem, lang: String = LanguageSettings.effective, strings: AppTexts = Strings.active): String {
    val quantity = "${formatNumber(item.quantity, lang)} ${if (item.unit == "ml") "mL" else "g"}"
    if (item.cookingMethod.isEmpty() || item.cookingMethod == "raw") return quantity
    return "$quantity · ${strings.cookingMethod(item.cookingMethod).lowercase()}"
}

/** "357 kcal la portion" and "P 34 g · G 10 g · L 19 g", one portion ([share]) of the API's answer, in the theme's total block. */
@Composable
private fun TotalCard(portionKcal: NutrientSum, share: Double, dishMacros: MacroSums?, isLoading: Boolean) {
    val theme = LocalPnTheme.current
    val strings = Strings.active
    val lang = LanguageSettings.effective
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(theme.totalBackground, RoundedCornerShape(16.dp))
            .semantics(mergeDescendants = true) {}
            .padding(16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(
            formatWhole(portionKcal.rounded, lang, portionKcal.minimum),
            color = theme.totalForeground,
            fontFamily = FontFamily.Serif,
            fontSize = 30.sp,
        )
        Text(strings.dishesKcalPerPortion, color = theme.totalForeground, fontSize = 14.sp, fontWeight = FontWeight.Medium, modifier = Modifier.weight(1f))
        when {
            dishMacros != null -> Text(
                macroSummaryText(
                    dishMacros.proteinG.scaled(share), dishMacros.carbohydratesG.scaled(share), dishMacros.fatG.scaled(share), lang,
                ),
                color = theme.totalForegroundSoft,
                fontSize = 13.sp,
            )
            isLoading -> CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = theme.totalForegroundSoft)
        }
    }
}

/** "Ajouter au dîner · 19:30", then "Choisir un autre repas" (the four slots). */
@Composable
private fun AddToMealBar(dish: Dish, shortcuts: MealShortcutsStore, slotFoods: SlotFoodActions, onAddedToMeal: () -> Unit) {
    val strings = Strings.active
    val context = LocalContext.current
    var slot by rememberSaveable { mutableStateOf(mealSlotAt(System.currentTimeMillis())) }
    var slotMenuOpen by remember { mutableStateOf(false) }
    val at = dishMealDate(slot, System.currentTimeMillis())
    val time = timeText(at, is24Hour = DateFormat.is24HourFormat(context))
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(pnTheme.cardBackground)
            .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Bottom))
            .padding(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        PillButton(
            text = "${strings.mealSlotAddTo(slot)} · $time",
            enabled = dish.items.isNotEmpty(),
            modifier = Modifier.fillMaxWidth(),
            onClick = {
                addToMeal(dish, slot, at, shortcuts, slotFoods)
                onAddedToMeal()
            },
        )
        Box {
            TextButton(onClick = { slotMenuOpen = true }) {
                Text(strings.dishesChooseOtherMeal, color = pnTheme.tint, fontSize = 14.sp, fontWeight = FontWeight.Medium)
            }
            DropdownMenu(expanded = slotMenuOpen, onDismissRequest = { slotMenuOpen = false }, containerColor = pnTheme.cardBackground) {
                MealSlot.inDayOrder.forEach { candidate ->
                    DropdownMenuItem(
                        text = { Text(strings.mealSlotName(candidate), color = pnTheme.foreground) },
                        trailingIcon = if (candidate == slot) ({ PnIcon(R.drawable.ic_check, tint = pnTheme.tint) }) else null,
                        onClick = {
                            slotMenuOpen = false
                            slot = candidate
                        },
                    )
                }
            }
        }
    }
}

/** "19:30", or "7:30 PM" on a phone set to the 12-hour clock. */
private fun timeText(epochMs: Long, is24Hour: Boolean): String {
    val locale = appLocale(LanguageSettings.effective)
    val pattern = if (is24Hour) "HH:mm" else "h:mm a"
    return DateTimeFormatter.ofPattern(pattern, locale).format(Instant.ofEpochMilli(epochMs).atZone(ZoneId.systemDefault()))
}

/**
 * One portion of the dish into [slot] of today, one record per food, saved at once and computed after,
 * with "N aliments ajoutés · Annuler"; then the dish counts one more use.
 */
private fun addToMeal(dish: Dish, slot: MealSlot, atEpochMs: Long, shortcuts: MealShortcutsStore, slotFoods: SlotFoodActions) {
    val rows = dish.portion().map { item -> item.row(UUID.randomUUID().toString()).resized(to = item.quantity) }
    slotFoods.add(rows.map { it.asSlotItem() }, slot, atEpochMs)
    shortcuts.markUsed(dish.id)
}

/** "Renommer le plat": the name, trimmed; a blank one is refused. */
@Composable
private fun RenameDialog(initial: String, onSave: (String) -> Unit, onDismiss: () -> Unit) {
    val strings = Strings.active
    var name by rememberSaveable { mutableStateOf(initial) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(strings.dishesRenameA11y, color = pnTheme.foreground) },
        text = {
            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                label = { Text(strings.dishNameField) },
                singleLine = true,
            )
        },
        confirmButton = {
            TextButton(onClick = { onSave(name) }, enabled = name.isNotBlank()) {
                Text(strings.dishSave, color = if (name.isNotBlank()) pnTheme.tint else pnTheme.foregroundSoft)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(strings.searchCancel, color = pnTheme.foregroundSoft) }
        },
        containerColor = pnTheme.cardBackground,
    )
}
