// SPDX-License-Identifier: MPL-2.0
package org.pocketnutrition.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.pocketnutrition.core.KcalFigureTexts
import org.pocketnutrition.core.kcalFigureTexts
import org.pocketnutrition.model.energySumOver
import org.pocketnutrition.model.journalNutrients
import org.pocketnutrition.model.nutrientSumOver
import org.pocketnutrition.R
import org.pocketnutrition.api.LanguageSettings
import org.pocketnutrition.core.CardLines
import org.pocketnutrition.core.DayTarget
import org.pocketnutrition.core.KcalFigure
import org.pocketnutrition.core.LineTarget
import org.pocketnutrition.core.NutrientLine
import org.pocketnutrition.core.cardLines
import org.pocketnutrition.core.dayProgress
import org.pocketnutrition.core.design.PnColor
import org.pocketnutrition.core.design.PnRadius
import org.pocketnutrition.core.formatKcal
import org.pocketnutrition.core.kcalFigure
import org.pocketnutrition.core.nutrientLine
import org.pocketnutrition.model.SavedMeal

/**
 * What "Bilan du jour" shows (meal-logging topics 1 and 1b): the key figure, then the chosen nutrients' lines
 * as `card-lines` picks them and `nutrient-line` words them. As iOS `DayCardModel`.
 *
 * The chosen nutrients are Nutriments affichés ([org.pocketnutrition.model.NutrientsShownStore]): the targets'
 * watch list when daily targets are on, the person's own list (the three macros until changed) when they are off.
 *
 * @param targets the day's targets when daily targets are on, null when they are off.
 * @param chosen the nutrients to show, in order.
 */
internal class DayCardModel(meals: List<SavedMeal>, targets: List<DayTarget>?, chosen: List<String>, lang: String) {

    data class Line(
        val key: String,
        val name: String,
        val value: NutrientLine,
        /** How far the bar fills, 0…1 (day-progress's percent, capped); null without a bar. */
        val fill: Double?,
    )

    val figure: KcalFigure

    /** The figure's numbers as they print: "≥" on a minimum, "—" when unknown. */
    val texts: KcalFigureTexts
    val lines: List<Line>
    val layout: CardLines.Layout

    /** "Voir les 4 autres", null when every chosen nutrient fits. */
    val more: String?

    /** Targets are on: the card opens Détail du jour. */
    val opensDetail: Boolean = targets != null

    init {
        val byKey = targets.orEmpty().associateBy { it.nutrientKey }
        val energyTarget = byKey["energyKcal"]?.let { it.min ?: it.max }
        val eaten = energySumOver(meals)
        figure = kcalFigure(eaten.total ?: 0.0, energyTarget)
        texts = kcalFigureTexts(figure, eaten, lang)
        val picked = cardLines(chosen, lang)
        val progress = dayProgress(targets.orEmpty(), journalNutrients(meals), picked.shown).associateBy { it.nutrientKey }
        lines = picked.shown.map { key ->
            val target = byKey[key]?.let { LineTarget(it.min, it.max) }
            // A day with no meal yet is 0, not unknown; a day whose meals all lack the nutrient is unknown.
            val sum = nutrientSumOver(meals, key)
            val value = nutrientLine(lang, key, sum.total, target, sum.minimum)
            val fill = if (value.bar) minOf((progress[key]?.percent ?: 0) / 100.0, 1.0) else null
            Line(key, nutrientShortName(key), value, fill)
        }
        layout = picked.layout
        more = picked.more
    }
}

/**
 * "Bilan du jour": the ring and the macro bars with targets on, the eaten kcal and grams without, then the
 * compact lines past three nutrients, capped at six, and "Voir les N autres". As iOS `DayCardView`.
 */
@Composable
internal fun DayCard(model: DayCardModel, onOpenDetail: () -> Unit) {
    val theme = LocalPnTheme.current
    val shape = RoundedCornerShape(PnRadius.Default)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .pnCard(theme, shape, clipsContent = true),
    ) {
        val summaryModifier = if (model.opensDetail) {
            Modifier
                .clickable(role = Role.Button, onClickLabel = Strings.active.dayCardOpenDetailA11y, onClick = onOpenDetail)
        } else {
            Modifier
        }
        Box(summaryModifier) { Summary(model) }
        model.more?.let { more ->
            HorizontalDivider(color = theme.hairline)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(role = Role.Button, onClick = onOpenDetail)
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(more, color = theme.accent, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                PnIcon(R.drawable.ic_chevron_right, tint = theme.tint)
            }
        }
    }
}

@Composable
private fun Summary(model: DayCardModel) {
    val hasRing = model.figure.ringFraction != null
    when {
        hasRing && model.layout == CardLines.Layout.COMPACT -> RingCompact(model)
        hasRing -> Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(18.dp)) {
                KcalRingFigure(model.figure, model.texts)
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(Strings.active.dayCardConsumed, color = pnTheme.foregroundSoft, fontSize = 13.sp)
                    ConsumedOverTarget(model.figure, model.texts)
                }
                Chevron()
            }
            if (model.lines.isNotEmpty()) {
                HorizontalDivider(color = pnTheme.hairline)
                InlineLines(model.lines)
            }
        }
        else -> ConsumedSummary(model)
    }
}

/** Topic 1's compact card: the ring, then consumed / target and up to three bars beside it. */
@Composable
private fun RingCompact(model: DayCardModel) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(18.dp),
    ) {
        KcalRingFigure(model.figure, model.texts)
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.weight(1f)) { ConsumedOverTarget(model.figure, model.texts) }
                if (model.opensDetail) Chevron()
            }
            model.lines.forEach { line ->
                Column(Modifier.semantics(mergeDescendants = true) {}, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(line.name, color = pnTheme.foreground, fontSize = 13.sp, modifier = Modifier.weight(1f))
                        Text(line.value.text, color = pnTheme.foregroundSoft, fontSize = 13.sp)
                    }
                    line.fill?.let { LineBar(it, line.value.limit, Modifier.fillMaxWidth()) }
                }
            }
        }
    }
}

/** The ring with the kcal left (or past the target) inside it. */
@Composable
private fun KcalRingFigure(figure: KcalFigure, texts: KcalFigureTexts) {
    val s = Strings.active
    val lang = LanguageSettings.effective
    val kcal = texts.kcal
    val target = formatKcal(figure.targetKcal ?: 0, lang)
    val label = if (figure.kind == KcalFigure.Kind.BEYOND) s.dayCardRingA11yBeyond(kcal, target) else s.dayCardRingA11yRemaining(kcal, target)
    Box(
        modifier = Modifier.size(100.dp).clearAndSetSemantics { contentDescription = label },
        contentAlignment = Alignment.Center,
    ) {
        KcalRing(figure.ringFraction ?: 0.0, strokeWidth = 9.dp, modifier = Modifier.fillMaxSize())
        Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.padding(horizontal = 12.dp)) {
            Text(kcal, color = pnTheme.foreground, fontFamily = FontFamily.Serif, fontSize = 22.sp, maxLines = 1)
            Text(
                if (figure.kind == KcalFigure.Kind.BEYOND) s.dayCardRingBeyond else s.dayCardRingRemaining,
                color = pnTheme.foregroundSoft,
                fontSize = 11.sp,
            )
        }
    }
}

/** "1 215 / 2 100 kcal", the eaten figure in serif. */
@Composable
private fun ConsumedOverTarget(figure: KcalFigure, texts: KcalFigureTexts) {
    val lang = LanguageSettings.effective
    Text(
        buildAnnotatedString {
            withStyle(SpanStyle(fontFamily = FontFamily.Serif, fontSize = 20.sp, color = pnTheme.foreground)) {
                append(texts.consumed)
            }
            withStyle(SpanStyle(fontSize = 13.sp, color = pnTheme.foregroundSoft)) {
                append(" / ${formatKcal(figure.targetKcal ?: 0, lang)}")
            }
        },
    )
}

@Composable
private fun Chevron() {
    PnIcon(R.drawable.ic_chevron_right, tint = pnTheme.foregroundSoft)
}

/**
 * "Consommé aujourd'hui", the kcal large, then grams in three columns, or the lines past three nutrients (or
 * once a line has a target to draw against).
 */
@Composable
private fun ConsumedSummary(model: DayCardModel) {
    Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(verticalAlignment = Alignment.Top) {
            Column(Modifier.weight(1f).semantics(mergeDescendants = true) {}, verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(Strings.active.dayCardConsumedToday, color = pnTheme.foregroundSoft, fontSize = 13.sp)
                Text(
                    buildAnnotatedString {
                        withStyle(SpanStyle(fontFamily = FontFamily.Serif, fontSize = 46.sp, color = pnTheme.foreground)) {
                            append(model.texts.consumed)
                        }
                        withStyle(SpanStyle(fontSize = 20.sp, color = pnTheme.foregroundSoft)) { append("  kcal") }
                    },
                )
            }
            if (model.opensDetail) Chevron()
        }
        if (model.layout == CardLines.Layout.COMPACT && model.lines.all { it.fill == null }) {
            Columns(model.lines)
        } else if (model.lines.isNotEmpty()) {
            HorizontalDivider(color = pnTheme.hairline)
            InlineLines(model.lines)
        }
    }
}

/** Up to three nutrients side by side: "62 g" over "Protéines". */
@Composable
private fun Columns(lines: List<DayCardModel.Line>) {
    Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min)) {
        lines.forEachIndexed { index, line ->
            Row(Modifier.weight(1f)) {
                if (index > 0) {
                    Box(Modifier.width(1.dp).fillMaxHeight().background(pnTheme.hairline))
                    Spacer(Modifier.width(14.dp))
                }
                Column(Modifier.semantics(mergeDescendants = true) {}, verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(line.value.text, color = pnTheme.foreground, fontSize = 20.sp, fontWeight = FontWeight.Medium)
                    Text(line.name, color = pnTheme.foregroundSoft, fontSize = 12.sp)
                }
            }
        }
    }
}

/** One line per nutrient: name, a thin bar only when a target exists, value. */
@Composable
private fun InlineLines(lines: List<DayCardModel.Line>) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        lines.forEach { line ->
            Row(
                modifier = Modifier.fillMaxWidth().semantics(mergeDescendants = true) {},
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text(line.name, color = pnTheme.foreground, fontSize = 15.sp, maxLines = 1, modifier = Modifier.width(92.dp))
                val fill = line.fill
                if (fill != null) LineBar(fill, line.value.limit, Modifier.weight(1f)) else Spacer(Modifier.weight(1f))
                // One value column, so the bars start and end together; a limit's longer text
                // ("0,5 g · limite 5 g") takes from its own bar only.
                Text(
                    line.value.text,
                    color = pnTheme.foregroundSoft,
                    fontSize = 13.sp,
                    maxLines = 1,
                    softWrap = false,
                    textAlign = TextAlign.End,
                    modifier = Modifier.widthIn(min = 96.dp),
                )
            }
        }
    }
}

/** A line's thin bar: leaf green against a goal, ink against a limit, never red. */
@Composable
private fun LineBar(fill: Double, isLimit: Boolean, modifier: Modifier = Modifier) {
    val theme = LocalPnTheme.current
    Canvas(modifier.height(4.dp)) {
        val radius = size.height / 2
        drawRoundRect(color = theme.surfaceSoft, cornerRadius = androidx.compose.ui.geometry.CornerRadius(radius, radius))
        val width = (fill.coerceIn(0.0, 1.0) * size.width).toFloat()
        if (width > 0f) {
            drawRoundRect(
                color = if (isLimit) theme.foreground else PnColor.BrandLeaf,
                size = Size(width, size.height),
                cornerRadius = androidx.compose.ui.geometry.CornerRadius(radius, radius),
            )
        }
    }
}

/**
 * The kcal ring: a track on the soft surface and the eaten arc in leaf green, full past the target. Also the small glyph of
 * the key-figure line.
 */
@Composable
internal fun KcalRing(fraction: Double, strokeWidth: Dp, modifier: Modifier = Modifier) {
    val theme = LocalPnTheme.current
    Canvas(modifier) {
        val stroke = strokeWidth.toPx()
        val inset = stroke / 2
        val arcSize = Size(size.width - stroke, size.height - stroke)
        drawArc(theme.surfaceSoft, 0f, 360f, false, Offset(inset, inset), arcSize, style = Stroke(stroke))
        val sweep = (fraction.coerceIn(0.0, 1.0) * 360).toFloat()
        if (sweep > 0f) {
            drawArc(PnColor.BrandLeaf, -90f, sweep, false, Offset(inset, inset), arcSize, style = Stroke(stroke, cap = StrokeCap.Round))
        }
    }
}
