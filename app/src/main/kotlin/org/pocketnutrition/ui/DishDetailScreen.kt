// SPDX-License-Identifier: MPL-2.0
package org.pocketnutrition.ui

import android.text.format.DateFormat
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import org.pocketnutrition.ui.targets.TargetStrings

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
    /** "Ajouter au dîner": the dish's foods go into that slot of today, one record each (website#201 part C). */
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
            .background(PnColor.SurfacePaper)
            .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal)),
    ) {
        DetailBar(
            dish = dish,
            isStarred = shortcuts.isFavourite(MealShortcutsStore.dishKey(dish.id)),
            onBack = onBack,
            onStar = { shortcuts.toggleFavourite(dish.id) },
            onDuplicate = { shortcuts.duplicate(dish.id, strings.dishesDuplicateName(dish.name)) },
            onDelete = { isConfirmingDelete = true },
        )
        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(start = 16.dp, end = 16.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            TitleRow(dish.name, onRename = { renaming = dish.name })
            ServingsCard(dish.servings, onChange = { shortcuts.setServings(dish.id, it.coerceIn(1, MAX_DISH_SERVINGS)) })
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                SectionCaption(strings.DISHES_INGREDIENTS_HEADER)
                FoodsCard(
                    dish = dish,
                    kcal = { index -> current?.getOrNull(index)?.takeIf { it.available }?.energyKcal },
                    onOpen = { onEdit(it.id) },
                    onRemove = { item -> shortcuts.updateItems(dish.id, dish.items.filter { it.id != item.id }) },
                    onAdd = { onEdit(null) },
                )
                // A food imported by its name only (the shared dish file): says why it is flagged.
                if (dish.items.any { it.toCheck }) {
                    Text(
                        strings.DISH_FILE_LABEL_FALLBACK,
                        color = PnColor.InkSoft,
                        fontSize = 13.sp,
                        modifier = Modifier.padding(horizontal = 4.dp),
                    )
                }
            }
            TotalCard(
                kcalPerPortion = dish.kcalPerPortion,
                portion = current?.let { portionMacros(it, dish.servings) },
                isLoading = profiles == null && loadError == null && dish.items.isNotEmpty(),
            )
            loadError?.let { Text(strings.error(it), color = PnColor.OnSoftBad, fontSize = 13.sp) }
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
            title = { Text(strings.dishesDeleteConfirm(dish.name), color = PnColor.InkDefault) },
            text = { Text(strings.DISHES_DELETE_BODY, color = PnColor.InkSoft) },
            confirmButton = {
                TextButton(onClick = {
                    isConfirmingDelete = false
                    shortcuts.delete(dish.id)
                    onBack()
                }) { Text(strings.DISHES_DELETE, color = PnColor.StatusBad) }
            },
            dismissButton = {
                TextButton(onClick = { isConfirmingDelete = false }) { Text(strings.SEARCH_CANCEL, color = PnColor.InkSoft) }
            },
            containerColor = PnColor.SurfaceCard,
        )
    }
}

/** One portion of the API's answer: the countable foods' macros, divided by the servings. Null when none counts. */
private fun portionMacros(profiles: List<NutritionalProfile>, servings: Int): Macros? {
    if (profiles.none { it.available }) return null
    val total = Macros.sumOf(profiles)
    val share = 1.0 / servings
    return Macros(total.energyKcal * share, total.proteinG * share, total.carbohydratesG * share, total.fatG * share)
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
    var menuOpen by remember { mutableStateOf(false) }
    Row(
        modifier = Modifier.fillMaxWidth().padding(start = 4.dp, end = 4.dp, top = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconButton(onClick = onBack, modifier = Modifier.semantics { contentDescription = TargetStrings.active.back }) {
            PnIcon(R.drawable.ic_chevron_right, tint = PnColor.InkDefault, modifier = Modifier.rotate(180f), size = 28.dp)
        }
        Box(Modifier.weight(1f))
        IconButton(
            onClick = onStar,
            modifier = Modifier.semantics {
                contentDescription = (if (isStarred) strings.FAVOURITE_REMOVE else strings.FAVOURITE_ADD) + ", " + dish.name
            },
        ) {
            PnIcon(
                if (isStarred) R.drawable.ic_star_fill else R.drawable.ic_star,
                tint = if (isStarred) PnColor.BrandCarrot else PnColor.InkDefault,
                size = 24.dp,
            )
        }
        Box {
            IconButton(onClick = { menuOpen = true }) {
                PnIcon(R.drawable.ic_more_vert, tint = PnColor.InkDefault, size = 26.dp, contentDescription = strings.DISH_MENU_A11Y)
            }
            DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }, containerColor = PnColor.SurfaceCard) {
                DropdownMenuItem(
                    text = { Text(strings.DISHES_DUPLICATE, color = PnColor.InkDefault) },
                    leadingIcon = { PnIcon(R.drawable.ic_add, tint = PnColor.InkSoft) },
                    onClick = {
                        menuOpen = false
                        onDuplicate()
                    },
                )
                DropdownMenuItem(
                    text = { Text(strings.DISHES_DELETE, color = PnColor.StatusBad) },
                    leadingIcon = { PnIcon(R.drawable.ic_delete, tint = PnColor.StatusBad) },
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
            color = PnColor.InkDefault,
            fontFamily = FontFamily.Serif,
            fontSize = 32.sp,
            lineHeight = 38.sp,
            fontWeight = FontWeight.Medium,
            modifier = Modifier.weight(1f, fill = false).semantics { heading() },
        )
        IconButton(onClick = onRename) {
            PnIcon(R.drawable.ic_edit, tint = PnColor.BrandLeafDeep, size = 24.dp, contentDescription = Strings.active.DISHES_RENAME_A11Y)
        }
    }
}

/** "Pour   − 1 portion +", 1 to 99. */
@Composable
private fun ServingsCard(servings: Int, onChange: (Int) -> Unit) {
    val strings = Strings.active
    val shape = RoundedCornerShape(PnRadius.Default)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(PnColor.SurfaceCard, shape)
            .border(1.dp, PnColor.InkLine, shape)
            .padding(start = 16.dp, end = 10.dp, top = 10.dp, bottom = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(strings.DISHES_SERVINGS_LABEL, color = PnColor.InkDefault, fontSize = 16.sp, modifier = Modifier.weight(1f))
        Row(
            modifier = Modifier
                .background(PnColor.SurfaceCream, RoundedCornerShape(PnRadius.Pill))
                .padding(horizontal = 4.dp)
                .semantics(mergeDescendants = true) { stateDescription = strings.dishesServings(servings) },
            verticalAlignment = Alignment.CenterVertically,
        ) {
            StepperButton(R.drawable.ic_remove, strings.PORTION_DECREASE_A11Y, enabled = servings > 1) { onChange(servings - 1) }
            Text(
                strings.dishesServings(servings),
                color = PnColor.InkDefault,
                fontSize = 15.sp,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.widthIn(min = 84.dp),
                textAlign = TextAlign.Center,
            )
            StepperButton(R.drawable.ic_add, strings.PORTION_INCREASE_A11Y, enabled = servings < MAX_DISH_SERVINGS) { onChange(servings + 1) }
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
        PnIcon(icon, tint = if (enabled) PnColor.InkDefault else PnColor.InkSoft.copy(alpha = 0.4f), size = 22.dp)
    }
}

/** The dish's foods, each with its portion and kcal, then "+ Ajouter un ingrédient". */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun FoodsCard(
    dish: Dish,
    kcal: (index: Int) -> Double?,
    onOpen: (DishItem) -> Unit,
    onRemove: (DishItem) -> Unit,
    onAdd: () -> Unit,
) {
    val strings = Strings.active
    val shape = RoundedCornerShape(PnRadius.Default)
    var menuFor by remember { mutableStateOf<String?>(null) }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(PnColor.SurfaceCard, shape)
            .border(1.dp, PnColor.InkLine, shape)
            .clip(shape),
    ) {
        dish.items.forEachIndexed { index, item ->
            if (index > 0) HorizontalDivider(color = PnColor.InkLine, modifier = Modifier.padding(start = 16.dp))
            val itemKcal = kcal(index)
            Box {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .combinedClickable(
                            role = Role.Button,
                            onClick = { onOpen(item) },
                            onLongClick = { menuFor = item.id },
                            onLongClickLabel = strings.MEAL_REMOVE,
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
                                color = PnColor.InkDefault,
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Medium,
                                modifier = Modifier.weight(1f, fill = false),
                            )
                            if (item.toCheck) ToCheckBadge()
                        }
                        Text(dishPortionText(item), color = PnColor.InkSoft, fontSize = 13.sp)
                    }
                    Text(
                        itemKcal?.let { "${roundHalfUp(it)} kcal" } ?: "—",
                        color = if (itemKcal == null) PnColor.InkSoft else PnColor.InkDefault,
                        fontSize = 15.sp,
                    )
                }
                DropdownMenu(expanded = menuFor == item.id, onDismissRequest = { menuFor = null }, containerColor = PnColor.SurfaceCard) {
                    DropdownMenuItem(
                        text = { Text(strings.MEAL_REMOVE, color = PnColor.StatusBad) },
                        onClick = {
                            menuFor = null
                            onRemove(item)
                        },
                    )
                }
            }
        }
        if (dish.items.isNotEmpty()) HorizontalDivider(color = PnColor.InkLine, modifier = Modifier.padding(start = 16.dp))
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 52.dp)
                .clickable(role = Role.Button, onClick = onAdd)
                .padding(horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            PnIcon(R.drawable.ic_add, tint = PnColor.BrandLeafDeep, size = 22.dp)
            Text(strings.DISHES_ADD_INGREDIENT, color = PnColor.BrandLeafDeep, fontSize = 16.sp, fontWeight = FontWeight.Medium)
        }
    }
}

/** "À vérifier": a food imported by its name only, or by an id the catalogue no longer knows. */
@Composable
private fun ToCheckBadge() {
    Text(
        Strings.active.DISHES_TO_CHECK,
        color = PnColor.OnSoftWarn,
        fontSize = 12.sp,
        fontWeight = FontWeight.Medium,
        maxLines = 1,
        modifier = Modifier
            .background(PnColor.StatusWarnSoft, RoundedCornerShape(PnRadius.Pill))
            .padding(horizontal = 8.dp, vertical = 2.dp),
    )
}

/** "100 g", "200 mL", "58 g · bouilli": the food's quantity in its own unit, and its cooking unless raw. */
internal fun dishPortionText(item: DishItem, lang: String = LanguageSettings.effective, strings: AppStrings = Strings.active): String {
    val quantity = "${formatNumber(item.quantity, lang)} ${if (item.unit == "ml") "mL" else "g"}"
    if (item.cookingMethod.isEmpty() || item.cookingMethod == "raw") return quantity
    return "$quantity · ${strings.cookingMethod(item.cookingMethod).lowercase()}"
}

/** "357 kcal la portion" and "P 34 g · G 10 g · L 19 g", one portion of the API's answer, on cream. */
@Composable
private fun TotalCard(kcalPerPortion: Double?, portion: Macros?, isLoading: Boolean) {
    val strings = Strings.active
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(PnColor.SurfaceCream, RoundedCornerShape(16.dp))
            .semantics(mergeDescendants = true) {}
            .padding(16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(
            kcalPerPortion?.let { "${roundHalfUp(it)}" } ?: "—",
            color = PnColor.InkDefault,
            fontFamily = FontFamily.Serif,
            fontSize = 30.sp,
        )
        Text(strings.DISHES_KCAL_PER_PORTION, color = PnColor.InkDefault, fontSize = 14.sp, fontWeight = FontWeight.Medium, modifier = Modifier.weight(1f))
        when {
            portion != null -> Text(
                strings.journalDayMacroSummary(
                    protein = "${roundHalfUp(portion.proteinG)}",
                    carbs = "${roundHalfUp(portion.carbohydratesG)}",
                    fat = "${roundHalfUp(portion.fatG)}",
                ),
                color = PnColor.InkSoft,
                fontSize = 13.sp,
            )
            isLoading -> CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = PnColor.InkSoft)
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
            .background(PnColor.SurfaceCard)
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
                Text(strings.DISHES_CHOOSE_OTHER_MEAL, color = PnColor.BrandLeafDeep, fontSize = 14.sp, fontWeight = FontWeight.Medium)
            }
            DropdownMenu(expanded = slotMenuOpen, onDismissRequest = { slotMenuOpen = false }, containerColor = PnColor.SurfaceCard) {
                MealSlot.inDayOrder.forEach { candidate ->
                    DropdownMenuItem(
                        text = { Text(strings.mealSlotName(candidate), color = PnColor.InkDefault) },
                        trailingIcon = if (candidate == slot) ({ PnIcon(R.drawable.ic_check, tint = PnColor.BrandLeafDeep) }) else null,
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
    val locale = if (LanguageSettings.effective == "fr") Locale.FRENCH else Locale.ENGLISH
    val pattern = if (is24Hour) "HH:mm" else "h:mm a"
    return DateTimeFormatter.ofPattern(pattern, locale).format(Instant.ofEpochMilli(epochMs).atZone(ZoneId.systemDefault()))
}

/**
 * One portion of the dish into [slot] of today, one record per food, saved at once and computed after (website#201
 * part C), with "N aliments ajoutés · Annuler"; then the dish counts one more use.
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
        title = { Text(strings.DISHES_RENAME_A11Y, color = PnColor.InkDefault) },
        text = {
            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                label = { Text(strings.DISH_NAME_FIELD) },
                singleLine = true,
            )
        },
        confirmButton = {
            TextButton(onClick = { onSave(name) }, enabled = name.isNotBlank()) {
                Text(strings.DISH_SAVE, color = if (name.isNotBlank()) PnColor.BrandLeafDeep else PnColor.InkSoft)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(strings.SEARCH_CANCEL, color = PnColor.InkSoft) }
        },
        containerColor = PnColor.SurfaceCard,
    )
}
