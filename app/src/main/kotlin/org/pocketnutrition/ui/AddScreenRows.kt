// SPDX-License-Identifier: MPL-2.0
package org.pocketnutrition.ui

import androidx.annotation.DrawableRes
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import org.pocketnutrition.R
import org.pocketnutrition.core.IngredientSuggestion
import org.pocketnutrition.core.design.PnColor
import org.pocketnutrition.core.design.PnRadius
import org.pocketnutrition.core.foodGroupIcon

// The add screen's rows (meal-logging topic 3): one row for recents, favourites, dishes, quick adds and
// catalogue results, with its thumbnails and badges, and the section card the rows sit on. As iOS `AddRow`.

/** What a row shows at its head, in a fixed 44 dp square so the labels stay aligned down the list. */
sealed interface AddThumbnail {
    /** A catalogue result: its Open Food Facts photo, its food-group glyph, or the recipe glyph. */
    data class Suggestion(val suggestion: IngredientSuggestion) : AddThumbnail

    /** A food from the phone (recent, favourite): its first letter, in the serif, on the soft surface. */
    data class Letter(val label: String) : AddThumbnail

    /** A saved dish: fork and knife on plum. */
    data object Dish : AddThumbnail

    /** A quick add: the bolt on the soft surface. */
    data object QuickAdd : AddThumbnail
}

/** A badge after a catalogue result's detail. */
sealed interface AddBadge {
    data object Product : AddBadge
    data class Recipe(val components: Int) : AddBadge
}

/** The row's minimum height: a 44 dp thumbnail and 10 dp above and below. */
private val ADD_ROW_HEIGHT = 64.dp
private val THUMBNAIL_SIZE = 44.dp
private val THUMBNAIL_SHAPE = RoundedCornerShape(8.dp)

/**
 * One row of the add screen's lists: a thumbnail, a name and a detail line, then a ★ favourite toggle and a
 * one-tap "+" that turns into a tick once the food is in the meal. A tap elsewhere on the row adds too, as
 * tapping a result always did; once ticked, a tap on the row or its tick opens the food ([onOpen]).
 * [onLongPress] (a dish's delete) is offered on a long press.
 *
 * TalkBack reads the row as its name and detail, then the ★ ("Ajouter aux favoris") and the "+" ("Ajouter
 * riz", or "riz ajouté" once added, whose action is "Modifier", or disabled with nothing to open).
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun AddRow(
    thumbnail: AddThumbnail,
    title: String,
    detail: String?,
    isAdded: Boolean,
    onAdd: () -> Unit,
    /**
     * What a tap on the ticked row does: the food loaded into the strip (or its row in the dish's tray). Null where
     * an added row has nothing to open (a recipe, a dish): the tick then stays inert.
     */
    onOpen: (() -> Unit)? = null,
    badge: AddBadge? = null,
    /** Null when the row has no star (a quick add, a recipe). */
    isStarred: Boolean? = null,
    onStar: () -> Unit = {},
    onLongPress: (() -> Unit)? = null,
    /**
     * What a tap on the row beside its "+" does, when that is not adding: a food of "À vérifier" opens to be checked.
     */
    onTapRow: (() -> Unit)? = null,
    /** The ★ and the "+" are labelled with this name, the visible title by default. */
    a11yName: String = title,
    /**
     * The "+"'s whole label when the title already says "Ajouter" (the quick add); null reads
     * "Ajouter {name}".
     */
    addA11yLabel: String? = null,
    /** After the name, inside the row's tap area: a dish's kcal per portion ([DishKcalFigure]). */
    trailing: (@Composable () -> Unit)? = null,
) {
    val strings = Strings.active
    // Adding puts the keyboard away: the "Annuler" snackbar and the slot bar show, the query stays.
    val hideKeyboard = rememberHideKeyboard()
    val add = {
        hideKeyboard()
        onAdd()
    }
    val open = onOpen?.let { opening ->
        {
            hideKeyboard()
            opening()
        }
    }
    // Adds, or opens what was added.
    val tap: () -> Unit = { if (!isAdded) add() else open?.invoke() }
    val tapLabel = if ((isAdded && open != null) || onTapRow != null) strings.slotFoodsEditA11y else null
    Row(
        modifier = Modifier.fillMaxWidth().heightIn(min = ADD_ROW_HEIGHT).padding(end = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(
            modifier = Modifier
                .weight(1f)
                .heightIn(min = ADD_ROW_HEIGHT)
                .combinedClickable(
                    onClick = onTapRow ?: tap,
                    onClickLabel = tapLabel,
                    onLongClick = onLongPress,
                    role = Role.Button,
                )
                .semantics(mergeDescendants = true) {}
                .padding(start = 14.dp, end = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            // Decorative, as on iOS: the merged row read the glyph aloud ("fromage" before "yaourt", "S" before "saumon").
            Box(modifier = Modifier.clearAndSetSemantics {}) { Thumbnail(thumbnail) }
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    title,
                    color = pnTheme.foreground,
                    fontSize = 15.sp,
                    lineHeight = 20.sp,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (detail != null || badge != null) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        detail?.let {
                            Text(
                                it,
                                color = pnTheme.foregroundSoft,
                                fontSize = 13.sp,
                                lineHeight = 17.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f, fill = false),
                            )
                        }
                        badge?.let { Badge(it) }
                    }
                }
            }
            trailing?.invoke()
        }
        if (isStarred != null) {
            Box(
                modifier = Modifier
                    .size(width = 40.dp, height = 48.dp)
                    .clip(CircleShape)
                    .clickable(role = Role.Button, onClick = onStar)
                    .semantics {
                        contentDescription = (if (isStarred) strings.addScreenFavouriteRemove else strings.addScreenFavouriteAdd) + ", " + a11yName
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
        AddButton(
            isAdded = isAdded,
            label = if (isAdded) strings.addScreenAddedA11y(a11yName) else addA11yLabel ?: strings.addScreenAddA11y(a11yName),
            enabled = !isAdded || open != null,
            onClickLabel = tapLabel,
            onClick = tap,
        )
    }
}

/**
 * The "+" in a deep green circle, or the tick on soft green once the food is in the meal; a tick with something to
 * open stays enabled, TalkBack naming its action [onClickLabel].
 */
@Composable
private fun AddButton(isAdded: Boolean, label: String, enabled: Boolean, onClickLabel: String?, onClick: () -> Unit) {
    val theme = LocalPnTheme.current
    Box(
        modifier = Modifier
            .size(48.dp)
            .clip(CircleShape)
            .clickable(enabled = enabled, onClickLabel = onClickLabel, role = Role.Button, onClick = onClick)
            .semantics { contentDescription = label },
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier = Modifier
                .size(34.dp)
                .background(if (isAdded) theme.okSoft else theme.actionBackground, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            PnIcon(
                if (isAdded) R.drawable.ic_check else R.drawable.ic_add,
                tint = if (isAdded) theme.onOkSoft else theme.actionForeground,
                size = 20.dp,
            )
        }
    }
}

@Composable
private fun Thumbnail(thumbnail: AddThumbnail) {
    val theme = LocalPnTheme.current
    when (thumbnail) {
        is AddThumbnail.Suggestion -> SuggestionThumbnail(thumbnail.suggestion)
        is AddThumbnail.Letter -> Box(
            modifier = Modifier.size(THUMBNAIL_SIZE).background(theme.surfaceSoft, THUMBNAIL_SHAPE),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                thumbnail.label.firstOrNull()?.uppercase() ?: "·",
                color = theme.tint,
                fontFamily = FontFamily.Serif,
                fontSize = 22.sp,
            )
        }
        AddThumbnail.Dish -> IconThumbnail(R.drawable.ic_restaurant, theme.onPlumSoft, theme.plumSoft)
        AddThumbnail.QuickAdd -> IconThumbnail(R.drawable.ic_bolt_fill, theme.foregroundSoft, theme.surfaceSoft)
    }
}

@Composable
private fun IconThumbnail(@DrawableRes icon: Int, tint: Color, background: Color) {
    Box(
        modifier = Modifier.size(THUMBNAIL_SIZE).background(background, THUMBNAIL_SHAPE),
        contentAlignment = Alignment.Center,
    ) {
        PnIcon(icon, tint = tint, size = 22.dp)
    }
}

/**
 * The always-filled 44 dp slot at the head of a catalogue row.
 *
 * Open Food Facts supplies a photo for roughly four fifths of its products; the knowledge base has no image
 * field at all. Drawing only [IngredientSuggestion.imageUrl] would therefore give every packaged product a
 * photograph and every curated ingredient an empty square, making the industrial result look more
 * authoritative than the reference one, so the fallback is the food-group glyph, and a group with no glyph
 * (`sauce`, `seaweed`, `other`, all deliberate) gets a neutral mark. Every row draws something. A product's
 * square is sea-tinted, as on iOS, so a product without a photo still reads as one.
 *
 * The glyph is drawn first and the photo over it, rather than switched between: Coil's AsyncImage takes
 * Painters for its error and placeholder slots, so a glyph fallback would otherwise mean subcomposition per
 * row. Layering gives the same three outcomes free: while loading nothing covers the glyph, on failure
 * nothing ever does, and on success the photo hides it. Open Food Facts image URLs do 404.
 */
@Composable
internal fun SuggestionThumbnail(suggestion: IngredientSuggestion) {
    val theme = LocalPnTheme.current
    Box(
        // The soft surface, not SurfaceCard: the row sits on a white card, where a white slot would vanish.
        modifier = Modifier
            .size(THUMBNAIL_SIZE)
            .background(if (suggestion.isProduct) theme.seaSoft else theme.surfaceSoft, THUMBNAIL_SHAPE)
            .clip(THUMBNAIL_SHAPE),
        contentAlignment = Alignment.Center,
    ) {
        if (suggestion.isRecipe) {
            Text("🍲", fontSize = 22.sp)
        } else {
            Text(text = foodGroupIcon(suggestion.foodGroup) ?: "🍽️", fontSize = 22.sp)
            suggestion.imageUrl?.let { url ->
                AsyncImage(
                    model = url,
                    // Decorative: the label beside it already names the food.
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
            }
        }
    }
}

@Composable
private fun Badge(badge: AddBadge) {
    val (text, colors) = when (badge) {
        AddBadge.Product -> Strings.active.searchProductBadge to (pnTheme.seaSoft to pnTheme.onSeaSoft)
        is AddBadge.Recipe -> Strings.active.searchRecipeComponentCount(badge.components) to
            (pnTheme.plumSoft to pnTheme.onPlumSoft)
    }
    Text(
        text,
        color = colors.second,
        fontSize = 11.sp,
        fontWeight = FontWeight.Medium,
        maxLines = 1,
        modifier = Modifier
            .background(colors.first, RoundedCornerShape(PnRadius.Pill))
            .padding(horizontal = 8.dp, vertical = 2.dp),
    )
}

/** A section of the add screen: an upper-case caption, then its rows on one white card with hairlines. */
@Composable
internal fun AddSection(title: String?, modifier: Modifier = Modifier, rows: List<@Composable () -> Unit>) {
    val theme = LocalPnTheme.current
    val shape = RoundedCornerShape(PnRadius.Default)
    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        title?.let { SectionCaption(it) }
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .pnCard(theme, shape)
                .clip(shape),
        ) {
            rows.forEachIndexed { index, row ->
                if (index > 0) HorizontalDivider(color = theme.hairline, thickness = 1.dp, modifier = Modifier.padding(start = 70.dp))
                row()
            }
        }
    }
}

/** "HIER AU DÉJEUNER": a section's caption, a heading for TalkBack. */
@Composable
internal fun SectionCaption(text: String, modifier: Modifier = Modifier) {
    Text(
        text.uppercase(),
        color = pnTheme.foregroundSoft,
        fontSize = 12.sp,
        fontWeight = FontWeight.SemiBold,
        letterSpacing = 0.6.sp,
        modifier = modifier.padding(start = 4.dp, top = 6.dp).semantics { heading() },
    )
}

/** One centred line where a list would be: nothing logged yet, nothing starred, no result. */
@Composable
internal fun EmptyLine(text: String) {
    Column(modifier = Modifier.fillMaxWidth().padding(vertical = 24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Text(text, color = pnTheme.foregroundSoft, fontSize = 14.sp, textAlign = TextAlign.Center)
    }
}
