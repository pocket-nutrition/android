// SPDX-License-Identifier: MPL-2.0
package org.pocketnutrition.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.pocketnutrition.core.UNKNOWN_FIGURE
import org.pocketnutrition.core.formatWhole
import org.pocketnutrition.core.kcalFigureTexts
import org.pocketnutrition.core.nutrientTotals
import org.pocketnutrition.model.energySumOver
import org.pocketnutrition.model.nutrientSumOver
import org.pocketnutrition.core.DayTarget
import org.pocketnutrition.core.KcalFigure
import org.pocketnutrition.core.LineTarget
import org.pocketnutrition.core.SummaryBar
import org.pocketnutrition.core.cardLines
import org.pocketnutrition.core.design.PnColor
import org.pocketnutrition.core.design.PnTheme
import org.pocketnutrition.core.design.PnRadius
import org.pocketnutrition.core.foodBar
import org.pocketnutrition.core.formatGroupedNumber
import org.pocketnutrition.core.formatKcal
import org.pocketnutrition.core.kcalFigure
import org.pocketnutrition.core.mealInDayBar
import org.pocketnutrition.core.nutrientLine
import org.pocketnutrition.core.roundHalfUp
import org.pocketnutrition.core.summaryReference
import org.pocketnutrition.core.MealIngredient
import org.pocketnutrition.core.liveFoodNutrients
import org.pocketnutrition.model.MealItem
import org.pocketnutrition.model.SavedMeal
import org.pocketnutrition.model.foodFigures
import org.pocketnutrition.model.isAwaitingFigures
import org.pocketnutrition.model.mealNutrients

/** A food selected on the meal's page: its name and its figures as the summary shows them (null: waiting). */
internal data class FocusedFood(val label: String, val nutrients: Map<String, Double>?)

/**
 * What the summary at the top of a meal's page shows (proposal E, design `products/proposals/sheet-stack.md`), in
 * the day summary's style: the day's chosen nutrients (`cardLines`), worded by `nutrientLine`, never a percentage.
 * The bar arithmetic is core's `MealSummary.kt`, shared with iOS.
 *
 * - At rest, the meal within its day: the ring of the day's kcal left, the day's part pale and the meal's arc at its
 *   end; "583 kcal ce repas"; per nutrient "37 g · 51 / 75 g" (the meal, then the day against its target).
 * - With a [food] selected, that food alone against the day's targets: the ring is its kcal over the target, its
 *   name is the headline, and the lines read "5 / 75 g".
 * - Targets off ([targets] null): no ring and no bar, the meal's (or the food's) own values.
 *
 * @param dayMeals the day's meals, the meal's included.
 * @param slotMeals the meal's records.
 */
internal class MealSummaryModel(
    dayMeals: List<SavedMeal>,
    slotMeals: List<SavedMeal>,
    targets: List<DayTarget>?,
    chosen: List<String>,
    lang: String,
    val food: FocusedFood? = null,
    nameOf: (String) -> String = ::nutrientShortName,
) {
    /** The ring: the big figure and the word under it, and its pale and leaf parts. */
    data class Ring(val figure: String, val caption: String, val bar: SummaryBar, val a11y: String)

    data class Line(val name: String, val text: String, val bar: SummaryBar?, val isLimit: Boolean)

    val ring: Ring?
    /** "583", "≥ 583" or "—" before "kcal ce repas" (meal mode), or the food's kcal ("236 kcal") under its name without a ring. */
    val kcal: String?
    val lines: List<Line>

    init {
        val strings = Strings.active
        val byKey = targets.orEmpty().associateBy { it.nutrientKey }
        val energy = byKey["energyKcal"]?.let { summaryReference(it.min, it.max) }
        val dayKcal = energySumOver(dayMeals)
        val mealKcal = energySumOver(slotMeals)
        val keys = cardLines(chosen, lang).shown
        if (food == null) {
            val figure = kcalFigure(dayKcal.total ?: 0.0, energy)
            ring = figure.targetKcal?.let { target ->
                val bar = mealInDayBar(figure.consumedKcal.toDouble(), (mealKcal.rounded ?: 0).toDouble(), target.toDouble())
                val shown = kcalFigureTexts(figure, dayKcal, lang).kcal
                val beyond = figure.kind == KcalFigure.Kind.BEYOND
                bar?.let {
                    Ring(
                        figure = shown,
                        caption = if (beyond) strings.dayCardRingBeyond else strings.dayCardRingRemaining,
                        bar = it,
                        a11y = if (beyond) {
                            strings.dayCardRingA11yBeyond(shown, formatKcal(target, lang))
                        } else {
                            strings.dayCardRingA11yRemaining(shown, formatKcal(target, lang))
                        },
                    )
                }
            }
            kcal = formatWhole(mealKcal.rounded, lang, mealKcal.minimum)
            lines = keys.map { key ->
                // An empty meal or day is 0, not unknown.
                val meal = nutrientSumOver(slotMeals, key)
                val mealText = nutrientLine(lang, key, meal.total, null, meal.minimum).text
                if (targets == null) return@map Line(nameOf(key), mealText, bar = null, isLimit = false)
                val target = byKey[key]
                val day = nutrientSumOver(dayMeals, key)
                val dayLine = nutrientLine(lang, key, day.total, target?.let { LineTarget(it.min, it.max) }, day.minimum)
                val bar = if (dayLine.bar && day.total != null) {
                    mealInDayBar(day.total, meal.total ?: 0.0, target?.let { summaryReference(it.min, it.max) })
                } else {
                    null
                }
                Line(nameOf(key), "$mealText · ${dayLine.text}", bar, dayLine.limit)
            }
        } else {
            val nutrients = food.nutrients
            val foodKcal = nutrients?.get("energyKcal")
            ring = if (targets == null) null else foodBar(foodKcal ?: 0.0, energy)?.let { bar ->
                val shown = foodKcal?.let { formatGroupedNumber(roundHalfUp(it).toDouble(), lang) } ?: UNKNOWN_FIGURE
                Ring(figure = shown, caption = "kcal", bar = bar, a11y = "${food.label}, $shown kcal")
            }
            // Null while the food waits for its figures; "—" once the server answered without its energy.
            kcal = nutrients?.let { formatKcal(foodKcal?.let(::roundHalfUp), lang) }
            lines = keys.map { key ->
                val value = nutrients?.get(key)
                val target = if (targets == null) null else byKey[key]
                val line = nutrientLine(lang, key, value, target?.let { LineTarget(it.min, it.max) })
                val bar = if (line.bar && value != null) foodBar(value, target?.let { summaryReference(it.min, it.max) }) else null
                Line(nameOf(key), line.text, bar, line.limit)
            }
        }
    }
}

/**
 * The summary card at the top of a meal's page: the ring beside the headline and the lines, each line's bar under
 * it. A selected food outlines the card in leaf and puts its name, in leaf, in the headline.
 */
@Composable
internal fun MealSummaryCard(model: MealSummaryModel, modifier: Modifier = Modifier) {
    val shape = RoundedCornerShape(PnRadius.Default)
    val focused = model.food != null
    val theme = LocalPnTheme.current
    Row(
        modifier = modifier
            .fillMaxWidth()
            .pnCard(theme, shape, border = if (focused) BorderStroke(2.dp, PnColor.BrandLeaf) else BorderStroke(1.dp, theme.cardBorder))
            .padding(16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        model.ring?.let { SummaryRing(it) }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Headline(model)
            model.lines.forEach { SummaryLine(it) }
        }
    }
}

@Composable
private fun Headline(model: MealSummaryModel) {
    val food = model.food
    if (food == null) {
        Text(
            buildAnnotatedString {
                withStyle(SpanStyle(fontFamily = FontFamily.Serif, fontSize = 22.sp, color = pnTheme.foreground)) { append(model.kcal.orEmpty()) }
                withStyle(SpanStyle(fontSize = 13.sp, color = pnTheme.foregroundSoft)) { append(" ${Strings.active.mealPageMealKcal}") }
            },
        )
        return
    }
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(
            food.label,
            color = pnTheme.accent,
            fontSize = 15.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
        // Without a ring the kcal has nowhere else to go; until the server answers, where it stands.
        if (model.ring == null) {
            Text(model.kcal ?: Strings.active.slotFoodsComputing, color = pnTheme.foregroundSoft, fontSize = 13.sp)
        } else if (food.nutrients == null) {
            Text(Strings.active.slotFoodsComputing, color = pnTheme.foregroundSoft, fontSize = 13.sp)
        }
    }
}

@Composable
private fun SummaryRing(ring: MealSummaryModel.Ring) {
    Box(
        modifier = Modifier.size(100.dp).clearAndSetSemantics { contentDescription = ring.a11y },
        contentAlignment = Alignment.Center,
    ) {
        SummaryRingArcs(ring.bar, strokeWidth = 9.dp, modifier = Modifier.fillMaxSize())
        Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.padding(horizontal = 12.dp)) {
            Text(ring.figure, color = pnTheme.foreground, fontFamily = FontFamily.Serif, fontSize = 22.sp, maxLines = 1)
            Text(ring.caption, color = pnTheme.foregroundSoft, fontSize = 11.sp)
        }
    }
}

@Composable
private fun SummaryLine(line: MealSummaryModel.Line) {
    Column(Modifier.semantics(mergeDescendants = true) {}, verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(line.name, color = pnTheme.foreground, fontSize = 13.sp, maxLines = 1, modifier = Modifier.weight(1f))
            Text(line.text, color = pnTheme.foregroundSoft, fontSize = 13.sp, maxLines = 1)
        }
        line.bar?.let { SummaryLineBar(it, line.isLimit, Modifier.fillMaxWidth()) }
    }
}

/** The day's part in pale leaf (ink against a limit), then the meal's or the food's in full colour, at its end. */
private fun partColour(isLimit: Boolean, theme: PnTheme): Color = if (isLimit) theme.foreground else PnColor.BrandLeaf

/** How pale the day's part is drawn beside the meal's (proposal E: pale leaf). */
private const val DAY_PART_ALPHA = 0.3f

@Composable
private fun SummaryLineBar(bar: SummaryBar, isLimit: Boolean, modifier: Modifier = Modifier) {
    val theme = LocalPnTheme.current
    val colour = partColour(isLimit, theme)
    Canvas(modifier.height(4.dp)) {
        val radius = CornerRadius(size.height / 2, size.height / 2)
        drawRoundRect(color = theme.surfaceSoft, cornerRadius = radius)
        segment(0.0, bar.rest, colour.copy(alpha = DAY_PART_ALPHA), radius)
        segment(bar.partStart, bar.partEnd, colour, radius)
    }
}

private fun DrawScope.segment(from: Double, to: Double, colour: Color, radius: CornerRadius) {
    val start = (from.coerceIn(0.0, 1.0) * size.width).toFloat()
    val end = (to.coerceIn(0.0, 1.0) * size.width).toFloat()
    if (end - start <= 0f) return
    drawRoundRect(color = colour, topLeft = Offset(start, 0f), size = Size(end - start, size.height), cornerRadius = radius)
}

/** The summary's ring: a track on the soft surface, the day's part in pale leaf from the top, then the meal's (or food's) arc. */
@Composable
private fun SummaryRingArcs(bar: SummaryBar, strokeWidth: Dp, modifier: Modifier = Modifier) {
    val theme = LocalPnTheme.current
    Canvas(modifier) {
        val stroke = strokeWidth.toPx()
        val inset = stroke / 2
        val arcSize = Size(size.width - stroke, size.height - stroke)
        val topLeft = Offset(inset, inset)
        drawArc(theme.surfaceSoft, 0f, 360f, false, topLeft, arcSize, style = Stroke(stroke))
        val rest = (bar.rest.coerceIn(0.0, 1.0) * 360).toFloat()
        if (rest > 0f) {
            drawArc(PnColor.BrandLeaf.copy(alpha = DAY_PART_ALPHA), -90f, rest, false, topLeft, arcSize, style = Stroke(stroke, cap = StrokeCap.Round))
        }
        val start = (bar.partStart.coerceIn(0.0, 1.0) * 360).toFloat()
        val sweep = (bar.partEnd.coerceIn(0.0, 1.0) * 360).toFloat() - start
        if (sweep > 0f) {
            drawArc(PnColor.BrandLeaf, -90f + start, sweep, false, topLeft, arcSize, style = Stroke(stroke, cap = StrokeCap.Round))
        }
    }
}

/**
 * A selected food's figures for the summary, as the journal holds them: its record's nutrients when that record holds
 * only this food (every food added since per-food records), else its four macros (an older meal of several foods);
 * a quick add's energy alone; nothing for a food the server could not compute. Null while it waits for its figures.
 */
internal fun foodSummaryNutrients(meal: SavedMeal, item: MealItem): Map<String, Double>? {
    if (!item.available) return emptyMap()
    if (isAwaitingFigures(item, meal)) return null
    if (meal.items.size == 1) return mealNutrients(meal)
    if (item.isQuickAdd) return item.energyKcal?.let { mapOf("energyKcal" to it) }
    val macros = foodFigures(item) ?: return null
    return nutrientTotals(mapOf(
        "energyKcal" to macros.energyKcal,
        "proteinG" to macros.proteinG,
        "carbohydratesG" to macros.carbohydratesG,
        "fatG" to macros.fatG,
    ))
}

/** A food's last known figures and the portion they were computed for: what the live summary scales. */
internal data class KnownFigures(val nutrients: Map<String, Double>, val quantity: Double, val cookingMethod: String, val measuredState: String)

/**
 * The selected food's figures at the portion on screen ([row], the editor's): its [known] figures scaled by the
 * weight while the cooking and the weighed state are those they were computed for (`liveFoodNutrients`, the add
 * strip's rule), else null until the server answers.
 */
internal fun liveFocusNutrients(known: KnownFigures?, row: MealIngredient?): Map<String, Double>? {
    if (known == null) return null
    if (row == null) return known.nutrients
    val same = row.cookingMethod == known.cookingMethod && row.measuredState == known.measuredState
    return liveFoodNutrients(known.nutrients, known.quantity, row.quantity, same)
}
