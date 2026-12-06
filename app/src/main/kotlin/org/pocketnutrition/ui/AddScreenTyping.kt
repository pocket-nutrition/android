// SPDX-License-Identifier: MPL-2.0
package org.pocketnutrition.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.pocketnutrition.R
import org.pocketnutrition.api.LanguageSettings
import org.pocketnutrition.core.IngredientSuggestion
import org.pocketnutrition.core.SearchFilterCounts
import org.pocketnutrition.core.SearchPill
import org.pocketnutrition.core.catalogueResults
import org.pocketnutrition.core.design.PnColor
import org.pocketnutrition.core.design.PnRadius
import org.pocketnutrition.core.design.PnRole
import org.pocketnutrition.core.dishNameMatches
import org.pocketnutrition.core.formatNumber
import org.pocketnutrition.core.parseQuickAddKcal
import org.pocketnutrition.core.searchFilterCounts
import org.pocketnutrition.core.toutSections
import org.pocketnutrition.model.MealShortcutsStore

// What the add screen lists while typing (meal-logging decision 12, website#211): the pills Tout · Aliments ·
// Vendu en magasin · Mes plats, then the catalogue and the matching dishes. As iOS `MealBuilderView+Lists`.

/** The fade over the pill row's right edge, saying it scrolls (website#211). */
private val PILL_FADE_WIDTH = 24.dp

/** A pill at 0 stays in place, dimmed, so the pills never move while typing. */
private const val DIMMED_ALPHA = 0.45f

// ── Typing ──────────────────────────────────────────────────────────────────

/**
 * The pills with their counts, a quick add when the text reads as kcal, then the pill's rows: under Tout,
 * "Sur ce téléphone" (matching dishes, then matching favourites), then "Aliments" and "Vendu en magasin" with two
 * products and "Voir les N produits ›" (T3, website#211); under Aliments and Vendu en magasin, "Catalogue".
 */
@Composable
internal fun TypingContent(state: AddScreenState, shortcuts: MealShortcutsStore) {
    val strings = Strings.active
    val query = state.query
    val shown = state.shownSuggestions
    val dishes = shortcuts.dishesByRelevance.filter { dishNameMatches(it.name, query) }
    val favourites = shortcuts.starredFoods.filter { dishNameMatches(it.label, query) }
    val counts = searchFilterCounts(query, shown.map { it.productType }, shortcuts.dishes.map { it.name })
    val hideKeyboard = rememberHideKeyboard()
    // A filter is chosen to look at the results: the keyboard goes, the query stays (website#210).
    val choosePill = { pill: SearchPill ->
        hideKeyboard()
        state.choosePill(pill)
    }
    Pills(counts, state.pill, onSelect = choosePill)

    // A dish keeps foods, never a typed energy figure.
    val quickAdd = if (state.mode.isDish) null else parseQuickAddKcal(query)
    if (quickAdd != null) {
        AddSection(null, rows = listOf(@Composable {
            AddRow(
                thumbnail = AddThumbnail.QuickAdd,
                title = strings.quickAddRow(quickAdd),
                detail = strings.QUICK_ADD_NOTE,
                isAdded = false,
                onAdd = { state.addQuickAdd(quickAdd, fromQuery = true) },
                // Its title already says "Ajouter 350 kcal": the "+" reads it as it is (website#208).
                addA11yLabel = strings.quickAddRow(quickAdd),
            )
        }))
    }

    val catalogue = catalogueResults(shown, state.pill) { it.productType }
    when (state.pill) {
        SearchPill.ALL -> {
            if (dishes.isNotEmpty() || favourites.isNotEmpty()) {
                AddSection(
                    strings.ADD_SECTION_ON_PHONE,
                    rows = dishes.map { dish -> @Composable { DishRow(dish, state, shortcuts) } } +
                        favourites.map { food -> @Composable { FavouriteRow(food, state, shortcuts) } },
                )
            }
            ToutSections(catalogue, state, shortcuts, onSeeAllProducts = { choosePill(SearchPill.PRODUCTS) })
        }
        SearchPill.DISHES -> if (dishes.isNotEmpty()) {
            AddSection(strings.ADD_PILL_DISHES, rows = dishes.map { dish -> @Composable { DishRow(dish, state, shortcuts) } })
        }
        SearchPill.FOODS, SearchPill.PRODUCTS -> CatalogueSection(catalogue, state, shortcuts)
    }

    val listsNothing = when (state.pill) {
        SearchPill.ALL -> catalogue.isEmpty() && dishes.isEmpty() && favourites.isEmpty()
        SearchPill.DISHES -> dishes.isEmpty()
        SearchPill.FOODS, SearchPill.PRODUCTS -> catalogue.isEmpty()
    }
    val error = state.searchError
    if (error != null) {
        Text(strings.error(error), color = PnColor.OnSoftBad, fontSize = 13.sp, modifier = Modifier.padding(horizontal = 4.dp))
    } else if (listsNothing && quickAdd == null && !state.isSearching && state.searchedQuery == query.trim()) {
        // "Aucun résultat" only once the answer is in: during the wait the field's spinner says it.
        EmptyLine(strings.SEARCH_NO_RESULTS)
    }
}

@Composable
private fun CatalogueSection(
    catalogue: List<IngredientSuggestion>,
    state: AddScreenState,
    shortcuts: MealShortcutsStore,
) {
    if (catalogue.isEmpty()) return
    AddSection(Strings.active.ADD_SECTION_CATALOGUE, rows = catalogue.map { suggestion ->
        @Composable { CatalogueRow(suggestion, state, shortcuts) }
    })
}

/**
 * Tout's results (T3, website#211): "ALIMENTS" with the foods, then "VENDU EN MAGASIN" with the first two products
 * and "Voir les N produits ›", which selects that pill. An empty section is hidden.
 */
@Composable
private fun ToutSections(
    catalogue: List<IngredientSuggestion>,
    state: AddScreenState,
    shortcuts: MealShortcutsStore,
    onSeeAllProducts: () -> Unit,
) {
    val strings = Strings.active
    val sections = toutSections(catalogue) { it.productType }
    if (sections.foods.isNotEmpty()) {
        AddSection(strings.ADD_PILL_FOODS, rows = sections.foods.map { suggestion ->
            @Composable { CatalogueRow(suggestion, state, shortcuts) }
        })
    }
    if (sections.products.isNotEmpty()) {
        val seeAll = sections.seeAllProducts?.let { count -> @Composable { SeeAllProductsRow(count, onSeeAllProducts) } }
        AddSection(strings.ADD_PILL_PRODUCTS, rows = sections.products.map { suggestion ->
            // The header says "Vendu en magasin": no "Produit" badge on each row.
            @Composable { CatalogueRow(suggestion, state, shortcuts, showsProductBadge = false) }
        } + listOfNotNull(seeAll))
    }
}

/** One catalogue result: its "+" adds it, its tick opens the food (website#211); a recipe's tick stays inert. */
@Composable
private fun CatalogueRow(
    suggestion: IngredientSuggestion,
    state: AddScreenState,
    shortcuts: MealShortcutsStore,
    showsProductBadge: Boolean = true,
) {
    val favourite = state.favourite(suggestion)
    SuggestionRow(
        suggestion = suggestion,
        isStarred = favourite?.let { shortcuts.isFavourite(it.key) },
        isAdded = state.isAdded(suggestion),
        onStar = { favourite?.let(shortcuts::toggleFavourite) },
        onAdd = { state.add(suggestion) },
        onOpen = if (suggestion.isRecipe) null else ({ state.openAdded(suggestion.ingredientId) }),
        showsProductBadge = showsProductBadge,
    )
}

/** "Voir les 5 produits ›" in the brand green, the products section's last row: selects that pill. */
@Composable
private fun SeeAllProductsRow(count: Int, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 52.dp)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Text(Strings.active.addSeeAllProducts(count), color = PnColor.BrandLeafDeep, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
        PnIcon(R.drawable.ic_chevron_right, tint = PnColor.BrandLeafDeep, size = 16.dp)
    }
}

/**
 * Tout · Aliments · Vendu en magasin · Mes plats, each with its count, in the design system's filter-pill role.
 * TalkBack reads "Aliments, 8 résultats" and whether the pill is selected. The row's right edge fades into the
 * page, so a pill cut by the screen edge reads as "scroll for more" (website#211); the fade takes no tap.
 */
@Composable
private fun Pills(counts: SearchFilterCounts, selected: SearchPill, onSelect: (SearchPill) -> Unit) {
    val strings = Strings.active
    Box(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(5.dp),
        ) {
            SearchPill.entries.forEach { pill ->
                val name = when (pill) {
                    SearchPill.ALL -> strings.ADD_PILL_ALL
                    SearchPill.FOODS -> strings.ADD_PILL_FOODS
                    SearchPill.PRODUCTS -> strings.ADD_PILL_PRODUCTS
                    SearchPill.DISHES -> strings.ADD_PILL_DISHES
                }
                Pill(name, counts.count(pill), isSelected = pill == selected, onClick = { onSelect(pill) })
            }
        }
        // Drawn over the row with no pointer input of its own, so a tap under it still reaches the pill.
        Box(
            modifier = Modifier
                .align(Alignment.CenterEnd)
                .matchParentSize()
                .wrapContentWidth(Alignment.End)
                .width(PILL_FADE_WIDTH)
                .background(Brush.horizontalGradient(listOf(Color.Transparent, PnColor.SurfacePaper))),
        )
    }
}

@Composable
private fun Pill(name: String, count: Int, isSelected: Boolean, onClick: () -> Unit) {
    val shape = RoundedCornerShape(PnRadius.Pill)
    val foreground = if (isSelected) PnRole.FilterPillActiveForeground else PnRole.FilterPillIdleForeground
    Row(
        modifier = Modifier
            .alpha(if (count == 0 && !isSelected) DIMMED_ALPHA else 1f)
            .heightIn(min = 40.dp)
            .clip(shape)
            .background(if (isSelected) PnRole.FilterPillActiveBackground else PnRole.FilterPillIdleBackground, shape)
            .border(1.dp, if (isSelected) PnRole.FilterPillActiveBorderColor else PnRole.FilterPillIdleBorderColor, shape)
            .selectable(selected = isSelected, role = Role.Tab, onClick = onClick)
            .semantics(mergeDescendants = true) { contentDescription = Strings.active.addPillA11y(name, count) }
            .padding(horizontal = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Text(
            name,
            color = foreground,
            fontSize = 14.sp,
            fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
            modifier = Modifier.clearAndSetSemantics {},
        )
        Text("$count", color = foreground, fontSize = 12.sp, modifier = Modifier.clearAndSetSemantics {})
    }
}

/** A catalogue result's row. A recipe reads "Recette : …" and lists its components; anything else shows its
 * brand and reference weight, then "Produit" for an Open Food Facts product. */
@Composable
internal fun SuggestionRow(
    suggestion: IngredientSuggestion,
    isStarred: Boolean?,
    isAdded: Boolean,
    onStar: () -> Unit,
    onAdd: () -> Unit,
    /** A ticked row's tap: the food's sheet; null for a recipe, whose tick keeps today's behaviour. */
    onOpen: (() -> Unit)? = null,
    /** False under Tout's "Vendu en magasin" header, which already says it (website#211). */
    showsProductBadge: Boolean = true,
) {
    val title = if (suggestion.isRecipe) Strings.active.SEARCH_RECIPE_PREFIX.format(suggestion.label) else suggestion.label
    AddRow(
        thumbnail = AddThumbnail.Suggestion(suggestion),
        title = title,
        detail = suggestionDetail(suggestion),
        badge = when {
            suggestion.isRecipe -> AddBadge.Recipe(suggestion.recipeComponents.orEmpty().size)
            suggestion.isProduct && showsProductBadge -> AddBadge.Product
            else -> null
        },
        isStarred = isStarred,
        isAdded = isAdded,
        onStar = onStar,
        onAdd = onAdd,
        onOpen = onOpen,
        a11yName = suggestion.label,
    )
}

/**
 * Brand first because it is the discriminator, reference weight second. A recipe lists its components
 * instead, which is what tells you whether this is the raclette you meant.
 */
private fun suggestionDetail(suggestion: IngredientSuggestion): String? {
    if (suggestion.isRecipe) {
        val names = suggestion.recipeComponents.orEmpty().map { it.ingredient.label }
        return names.takeIf { it.isNotEmpty() }?.joinToString(", ")
    }
    // The amount "+" adds, "1 Part": the API's servingG as is (website#215), in millilitres for a food shown in them.
    val unit = if (suggestion.displayUnit == "ml") "mL" else "g"
    val grams = suggestion.servingG?.let { "${formatNumber(it, LanguageSettings.effective)} $unit" }
    return listOfNotNull(suggestion.brand, grams).takeIf { it.isNotEmpty() }?.joinToString(" · ")
}
