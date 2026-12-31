// SPDX-License-Identifier: MPL-2.0
package org.pocketnutrition.ui.targets

import android.text.format.DateFormat
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.text.SimpleDateFormat
import java.time.LocalDate
import java.time.ZoneId
import java.util.Date
import java.util.Locale
import org.pocketnutrition.R
import org.pocketnutrition.api.LanguageSettings
import org.pocketnutrition.core.ProgressTarget
import org.pocketnutrition.core.TargetUnit
import org.pocketnutrition.core.appLocale
import org.pocketnutrition.core.design.PnColor
import org.pocketnutrition.core.design.PnRadius
import org.pocketnutrition.core.formatNumber
import org.pocketnutrition.core.roundForUnit
import org.pocketnutrition.core.roundHalfUp
import org.pocketnutrition.model.saltGramsFromSodiumMg
import org.pocketnutrition.ui.LocalPnTheme
import org.pocketnutrition.ui.PnHeader
import org.pocketnutrition.ui.PnIcon
import org.pocketnutrition.ui.Strings
import org.pocketnutrition.ui.TitleAndCloseRow
import org.pocketnutrition.ui.headerTextButtonColors
import org.pocketnutrition.ui.pnCard
import org.pocketnutrition.ui.pnHeaderColors

// Formatting and small building blocks shared by the daily-targets screens. Every figure shown is rounded
// with the platform's half-up rule before it is formatted.

internal const val SODIUM_KEY = "sodiumMg"

internal fun formatValue(value: Double): String = formatNumber(value, LanguageSettings.effective)

/** One decimal, half-up. */
internal fun oneDecimal(value: Double): Double = roundHalfUp(value * 10) / 10.0

/** An amount of [key] with its unit; sodium shows as salt in grams when [asSalt]. */
internal fun formatAmount(key: String, unit: TargetUnit, value: Double, asSalt: Boolean = true): String =
    if (asSalt && key == SODIUM_KEY) {
        "${formatValue(oneDecimal(saltGramsFromSodiumMg(value)))} g"
    } else {
        "${formatValue(roundForUnit(unit, value))} ${unit.symbol}"
    }

internal fun displayName(key: String, asSalt: Boolean = true): String =
    if (asSalt && key == SODIUM_KEY) Strings.active.nutrientsSalt else Strings.active.nutrientName(key)

/** "goal", "range" or "limit", from the shape of the target; energy (min = max) is a goal, as on iOS. */
internal fun kindOf(target: ProgressTarget): String {
    val s = Strings.active
    val min = target.min
    val max = target.max
    return when {
        min != null && max != null && min == max -> s.targetsKindGoal
        min != null && max != null -> s.targetsKindRange
        min != null -> s.targetsKindGoal
        else -> s.targetsKindLimit
    }
}

internal fun isLimit(target: ProgressTarget?): Boolean = target != null && target.min == null && target.max != null

/** "≥ 62 g", "≤ 50 g", "291–388 g", "2 588 kcal". */
internal fun targetText(target: ProgressTarget, asSalt: Boolean = true): String {
    val key = target.nutrientKey
    val min = target.min
    val max = target.max
    return when {
        min != null && max != null && min == max -> formatAmount(key, target.unit, min, asSalt)
        min != null && max != null -> {
            val low = formatAmount(key, target.unit, min, asSalt).substringBefore(' ')
            "$low–${formatAmount(key, target.unit, max, asSalt)}"
        }
        min != null -> "≥ ${formatAmount(key, target.unit, min, asSalt)}"
        max != null -> "≤ ${formatAmount(key, target.unit, max, asSalt)}"
        else -> ""
    }
}

internal fun formatDay(day: LocalDate): String {
    val locale = appLocale(LanguageSettings.effective)
    val pattern = if (locale.language in setOf("en", "fr")) "EEEE d MMMM" else DateFormat.getBestDateTimePattern(locale, "EEEEdMMMM")
    return SimpleDateFormat(pattern, locale).format(Date.from(day.atStartOfDay(ZoneId.systemDefault()).toInstant()))
}

/** The gap between two blocks of a targets page. */
private val PAGE_SPACING = 14.dp

/** A full-screen page with the app's header style and a scrolling body. */
@Composable
internal fun TargetsPage(
    title: String,
    onBack: () -> Unit,
    /** A card is the first thing on the page, under [lead] if there is one: the header's band continues under it. */
    cardFirst: Boolean = false,
    /**
     * The lines that open the page and belong to its header: a caption, a note, links. They scroll with the page
     * and the header's band follows them. Written with [Note], [LinkAction] and the header's colours.
     */
    lead: (@Composable ColumnScope.() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val theme = LocalPnTheme.current
    Column(
        modifier = Modifier
            .fillMaxSize()
            .safeDrawingPadding()
            .background(theme.screenGround),
    ) {
        PnHeader(cardFollows = cardFirst && lead == null) { TitleAndCloseRow(title = title, onClose = onBack) }
        Column(
            modifier = Modifier
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(PAGE_SPACING),
        ) {
            if (lead != null) {
                PnHeader(
                    cardFollows = cardFirst,
                    bandBelow = PAGE_SPACING / 2,
                    verticalArrangement = Arrangement.spacedBy(PAGE_SPACING),
                    content = lead,
                )
            }
            content()
        }
    }
}

/** A card with a title, the app's Section look. */
@Composable
internal fun TargetsCard(title: String?, content: @Composable ColumnScope.() -> Unit) {
    val theme = LocalPnTheme.current
    val shape = RoundedCornerShape(PnRadius.Default)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .pnCard(theme, shape)
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        if (title != null) {
            Text(title, color = theme.tint, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.semantics { heading() })
        }
        content()
    }
}

/** A selectable pill, the language switcher's look. */
@Composable
internal fun ChoicePill(label: String, selected: Boolean, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val theme = LocalPnTheme.current
    val shape = RoundedCornerShape(PnRadius.Default)
    Text(
        text = label,
        color = if (selected) theme.actionForeground else theme.foreground,
        fontSize = 13.sp,
        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
        modifier = modifier
            .background(if (selected) theme.actionBackground else theme.cardBackground, shape)
            .border(1.dp, theme.hairline, shape)
            .clickable(onClick = onClick)
            .semantics {
                role = Role.RadioButton
                this.selected = selected
            }
            .padding(horizontal = 14.dp, vertical = 9.dp),
    )
}

/** A full-width selectable option with an optional second line (questionnaire answers). */
@Composable
internal fun ChoiceRow(label: String, detail: String? = null, selected: Boolean, onClick: () -> Unit) {
    val theme = LocalPnTheme.current
    val shape = RoundedCornerShape(PnRadius.Default)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .pnCard(
                theme = theme,
                shape = shape,
                fill = if (selected) theme.okSoft else theme.cardBackground,
                border = if (selected) BorderStroke(2.dp, PnColor.BrandLeaf) else BorderStroke(1.dp, theme.cardBorder),
            )
            .clickable(onClick = onClick)
            .semantics {
                role = Role.RadioButton
                this.selected = selected
            }
            .padding(horizontal = 16.dp, vertical = 12.dp),
    ) {
        Text(label, color = theme.foreground, fontSize = 15.sp, fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium)
        if (detail != null) Text(detail, color = theme.foregroundSoft, fontSize = 12.sp)
    }
}

/** A text action in the brand colour. */
@Composable
internal fun LinkAction(text: String, modifier: Modifier = Modifier, leadsOn: Boolean = false, onClick: () -> Unit) {
    // The brand colour in a card; the header's own action colour among the lines that open a page.
    val tint = pnHeaderColors.tint
    TextButton(onClick = onClick, modifier = modifier, colors = headerTextButtonColors()) {
        Text(text, color = tint, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
        // A link that opens another screen ends on a chevron.
        if (leadsOn) PnIcon(R.drawable.ic_chevron_right, tint = tint, size = 16.dp)
    }
}

@Composable
internal fun Note(text: String) {
    // Soft ink in a card; the header's second-line colour among the lines that open a page.
    Text(text, color = pnHeaderColors.foregroundSoft, fontSize = 12.sp, lineHeight = 17.sp)
}
