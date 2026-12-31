// SPDX-License-Identifier: MPL-2.0
package org.pocketnutrition.ui

import org.pocketnutrition.core.KcalFigureTexts
import org.pocketnutrition.model.energySumOver
import org.pocketnutrition.R
import org.pocketnutrition.core.design.PnRadius
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.time.LocalDate
import java.time.ZoneId
import org.pocketnutrition.api.LanguageSettings
import org.pocketnutrition.core.KcalFigure
import org.pocketnutrition.core.MealSlot
import org.pocketnutrition.core.design.PnColor
import org.pocketnutrition.core.formatGroupedNumber
import org.pocketnutrition.core.formatKcal
import org.pocketnutrition.model.DailyTargetsController
import org.pocketnutrition.model.DayTargetsState
import org.pocketnutrition.model.SavedMeal
import org.pocketnutrition.model.YesterdayOffer
import org.pocketnutrition.model.targets
import org.pocketnutrition.recognition.Entry

/**
 * The Aujourd'hui tab (meal-logging topic 1d, decision 14): the title and date, one line with the day's key
 * figure, the four slots, then "Bilan du jour". As iOS `TodayView`.
 *
 * Each slot is the Journal's ([SlotSection]): header, P/G/L, one row per food, the same gestures.
 * Here only, an empty slot offers yesterday's foods: Petit-déjeuner and En-cas "J'ai mangé la même chose
 * qu'hier", Déjeuner and Dîner "Comme hier midi" and "Comme hier soir".
 * Older days and the vault card are the Journal's. "Définir mes objectifs" and "Noter mon poids" live in
 * Paramètres → Objectifs. No meal time is shown (decision 13).
 */
@Composable
internal fun TodayScreen(
    /** The day shown, from the caller: it moves on when the calendar does, even with the app kept open. */
    today: LocalDate,
    meals: List<SavedMeal>,
    captures: List<Entry>,
    /** The daily-targets controller while the feature is on, null when its preview switch is off. */
    targets: DailyTargetsController?,
    /** Nutriments affichés, in the person's order: the watch list with targets on, the own list off. */
    chosenNutrients: List<String>,
    /** A slot's "+": its page, with the add screen over it. */
    onAdd: (MealSlot) -> Unit,
    /** A slot's page, a food's delete, the slot menu: the same as in the Journal. */
    callbacks: SlotCallbacks,
    /** What an empty slot offers from yesterday (`sameAsYesterday`), one line per source slot; empty when not offered. */
    yesterdayOffers: (MealSlot) -> List<YesterdayOffer>,
    /** One of those lines tapped: yesterday's source slot (second) copied into today's slot (first), with "Annuler". */
    onSameAsYesterday: (MealSlot, MealSlot) -> Unit,
    captureActions: CaptureActions,
    onOpenDayDetail: (LocalDate) -> Unit,
    modifier: Modifier = Modifier,
) {
    val zone = ZoneId.systemDefault()
    val lang = LanguageSettings.effective
    val strings = Strings.active
    val day = DayMeals(today, meals, captures, zone)
    val state = targets?.stateFor(today)
    // The day's targets, for the ring and the bars, only once they are in force.
    val dayTargets = state?.takeIf { it != DayTargetsState.None && it != DayTargetsState.NeedsConnection }?.targets
    val card = DayCardModel(meals = day.meals, targets = dayTargets, chosen = chosenNutrients, lang = lang)

    Column(modifier = modifier.fillMaxWidth()) {
        // Pinned, as on the other tabs: the title never scrolls away with the date and the slots.
        PnHeader { TabTitle(strings.todayTitle, Modifier.padding(start = 20.dp, end = 20.dp, top = 16.dp)) }
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                // The bottom leaves room for the extended FAB, so the card's last line scrolls clear of it.
                .padding(start = 20.dp, end = 20.dp, bottom = 96.dp),
        ) {
            // The date and the day's figure belong to the header: its band follows them as they scroll under the title.
            PnHeader {
                Text(journalLongDate(today, lang), color = pnHeaderColors.foregroundSoft, fontSize = 15.sp)
                KeyFigure(card.figure, card.texts, lang, Modifier.padding(top = 6.dp, bottom = 4.dp))
            }
            SectionLabel(strings.todayMealsHeader)
            day.sums.slots.forEachIndexed { index, slotSums ->
                val slot = slotSums.slot
                SlotSection(
                    // The first header sits right under "Repas du jour", whose own padding is the gap.
                    topPadding = if (index == 0) 0.dp else 14.dp,
                    slot = slot,
                    sums = slotSums.sums,
                    meals = day.mealsIn(slot),
                    foods = day.foodsIn(slot),
                    captures = day.capturesIn(slot),
                    lang = lang,
                    onAdd = { onAdd(slot) },
                    callbacks = callbacks,
                    captureActions = captureActions,
                    // Only while nothing is logged or being analysed in that slot today.
                    emptyExtra = yesterdayOffers(slot).takeIf { it.isNotEmpty() && day.capturesIn(slot).isEmpty() }?.let { offers ->
                        { YesterdayOffers(offers, lang) { onSameAsYesterday(slot, it) } }
                    },
                )
            }
            if (meals.isEmpty() && captures.isEmpty()) {
                // A first launch: the privacy line takes the card's place. The slots' "+" and the FAB open the add
                // screen, whose tiles show the ways to log (meal-logging step 5), so neither the four-ways card nor
                // a separate "Ajouter un repas" button is needed here.
                Text(
                    strings.journalPrivacy,
                    color = pnTheme.foregroundSoft,
                    fontSize = 12.sp,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth().padding(top = 20.dp).padding(horizontal = 8.dp),
                )
            } else {
                SectionLabel(strings.todaySummaryHeader, Modifier.padding(top = 10.dp))
                DayCard(card, onOpenDetail = { onOpenDayDetail(today) })
                if (state == DayTargetsState.NeedsConnection) {
                    Text(Strings.active.targetsNeedConnection, color = pnTheme.foregroundSoft, fontSize = 12.sp, modifier = Modifier.padding(top = 8.dp))
                }
            }
        }
    }
}

/**
 * "885 kcal restantes · 1 215 / 2 100" with a small ring (targets on), "1 215 kcal aujourd'hui" without: the
 * figure in serif, the words in sans, what follows the "·" softer.
 */
@Composable
private fun KeyFigure(figure: KcalFigure, texts: KcalFigureTexts, lang: String, modifier: Modifier = Modifier) {
    val s = Strings.active
    val kcal = texts.kcal
    val consumed = texts.consumed
    val target = formatGroupedNumber((figure.targetKcal ?: 0).toDouble(), lang)
    val full = when (figure.kind) {
        KcalFigure.Kind.REMAINING -> s.todayHeaderRemaining(kcal, consumed, target)
        KcalFigure.Kind.BEYOND -> s.todayHeaderBeyond(kcal, consumed, target)
        KcalFigure.Kind.CONSUMED -> s.todayHeaderConsumed(kcal)
    }
    // The figure stands wherever the language puts it; the part after " · " is the consumed / target reminder.
    val at = full.indexOf(kcal)
    val lead = if (at >= 0) full.substring(0, at) else ""
    val rest = if (at >= 0) full.substring(at + kcal.length) else " $full"
    val split = rest.indexOf(" · ")
    val words = if (split >= 0) rest.substring(0, split) else rest
    val tail = if (split >= 0) rest.substring(split) else ""
    val colors = pnHeaderColors
    Row(
        modifier = modifier.clearAndSetSemantics { contentDescription = full },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        figure.ringFraction?.let { KcalRing(it, strokeWidth = 2.5.dp, modifier = Modifier.size(18.dp)) }
        Text(
            buildAnnotatedString {
                withStyle(SpanStyle(fontSize = 16.sp, fontWeight = FontWeight.Medium, color = colors.foreground)) { append(lead) }
                withStyle(SpanStyle(fontFamily = FontFamily.Serif, fontSize = 21.sp, color = colors.foreground)) { append(kcal) }
                withStyle(SpanStyle(fontSize = 16.sp, fontWeight = FontWeight.Medium, color = colors.foreground)) { append(words) }
                withStyle(SpanStyle(fontSize = 14.sp, color = colors.foregroundSoft)) { append(tail) }
            },
        )
    }
}

@Composable
private fun SectionLabel(text: String, modifier: Modifier = Modifier) {
    Text(
        text.uppercase(),
        color = pnTheme.foregroundSoft,
        fontSize = 11.sp,
        fontWeight = FontWeight.SemiBold,
        letterSpacing = 0.6.sp,
        modifier = modifier.padding(start = 4.dp, top = 14.dp, bottom = 8.dp).semantics { heading() },
    )
}

/** The lines of an empty slot's offer, one under the other; a tap on one copies its [YesterdayOffer.source]. */
@Composable
internal fun YesterdayOffers(offers: List<YesterdayOffer>, lang: String, onCopy: (MealSlot) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        offers.forEach { offer -> YesterdayOfferLine(offer, lang) { onCopy(offer.source) } }
    }
}

/**
 * One line of the offer: "J'ai mangé la même chose qu'hier", or "Comme hier midi"
 * / "Comme hier soir" when the slot offers both of yesterday's main meals. One tap copies yesterday's foods of that
 * slot into today's, then "N aliments ajoutés · Annuler". Under it, softer, what that is: yesterday's foods and
 * their kcal. As iOS `SameAsYesterdayButton`.
 */
@Composable
private fun YesterdayOfferLine(offer: YesterdayOffer, lang: String, onClick: () -> Unit) {
    val strings = Strings.active
    val label = when {
        !offer.namesSource -> strings.slotFoodsSameAsYesterday
        offer.source == MealSlot.LUNCH -> strings.slotFoodsSameAsYesterdayLunch
        else -> strings.slotFoodsSameAsLastNight
    }
    val foods = offer.meals.flatMap { it.items }.joinToString(" · ") { it.journalLabel() }
    val kcal = energySumOver(offer.meals)
    val summary = "$foods · ${formatKcal(kcal.rounded, lang, kcal.minimum)}"
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .clip(RoundedCornerShape(PnRadius.Small))
            .clickable(role = Role.Button, onClick = onClick)
            .padding(vertical = 6.dp)
            .semantics(mergeDescendants = true) {},
        verticalArrangement = Arrangement.spacedBy(3.dp),
    ) {
        IconLabel(R.drawable.ic_replay, label, color = pnTheme.accent, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
        Text(summary, color = pnTheme.foregroundSoft, fontSize = 13.sp, maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(start = 26.dp))
    }
}
