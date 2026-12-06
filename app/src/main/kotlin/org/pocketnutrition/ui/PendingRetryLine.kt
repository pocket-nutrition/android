// SPDX-License-Identifier: MPL-2.0
package org.pocketnutrition.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import org.pocketnutrition.R
import org.pocketnutrition.core.design.PnColor
import org.pocketnutrition.core.design.PnRadius
import org.pocketnutrition.model.PendingReason
import org.pocketnutrition.model.PendingRetry
import org.pocketnutrition.model.SlotFood
import org.pocketnutrition.model.secondsLeft

// The one line for foods saved without their figures (website#212), under a slot, in a food's sheet and in the
// add screen's strip:
//
//     ☁ Hors ligne · nouvel essai dans 24 s            Réessayer
//
// "Serveur injoignable · …" when the phone is online but the API does not answer, "calcul…" during an attempt.
// As iOS `PendingRetryLine`.

/**
 * Why [foods] still wait for their figures and when the next attempt comes, with "Réessayer" (tries now and
 * restarts the countdown). Nothing unless one of them awaits its figures and a retry is under way. The countdown
 * redraws every second; TalkBack reads a static label instead, so it is not interrupted each second.
 */
@Composable
internal fun PendingRetryLine(foods: List<SlotFood>, pending: PendingFigures, modifier: Modifier = Modifier) {
    val phase = pending.phase
    if (phase == PendingRetry.Phase.Idle || foods.none { it.isAwaitingFigures }) return
    val strings = Strings.active
    val nowMs by produceState(pending.now(), phase) {
        while (phase is PendingRetry.Phase.Waiting) {
            value = pending.now()
            delay(untilNextSecond(phase.nextAttemptAtMs - value))
        }
    }
    val (text, label) = when (phase) {
        is PendingRetry.Phase.Waiting -> {
            val seconds = phase.secondsLeft(nowMs) ?: 0
            when (phase.reason) {
                PendingReason.OFFLINE -> strings.slotFoodRetryOffline(seconds) to strings.SLOT_FOOD_RETRY_OFFLINE_A11Y
                PendingReason.UNREACHABLE -> strings.slotFoodRetryUnreachable(seconds) to strings.SLOT_FOOD_RETRY_UNREACHABLE_A11Y
            }
        }
        PendingRetry.Phase.Attempting, PendingRetry.Phase.Idle -> strings.SLOT_FOOD_COMPUTING to strings.SLOT_FOOD_COMPUTING
    }
    val canRetry = phase is PendingRetry.Phase.Waiting
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        PnIcon(R.drawable.ic_cloud, tint = PnColor.InkSoft, size = 16.dp)
        Text(
            text,
            color = PnColor.InkSoft,
            fontSize = 12.sp,
            modifier = Modifier.weight(1f).clearAndSetSemantics { contentDescription = label },
        )
        // Kept in place while an attempt runs, disabled, so the line does not jump.
        Box(
            modifier = Modifier
                .sizeIn(minWidth = MIN_TOUCH, minHeight = MIN_TOUCH)
                .clip(RoundedCornerShape(PnRadius.Small))
                .clickable(enabled = canRetry, role = Role.Button, onClick = pending::retryNow)
                .padding(horizontal = 6.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                strings.RETRY,
                color = if (canRetry) PnColor.BrandLeafDeep else PnColor.InkSoft,
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
            )
        }
    }
}

/** The wait until the countdown's next whole second: the shown number changes right on time. */
private fun untilNextSecond(remainingMs: Long): Long {
    val withinSecond = Math.floorMod(remainingMs, MS_PER_SECOND)
    return if (withinSecond == 0L) MS_PER_SECOND else withinSecond
}

private const val MS_PER_SECOND = 1_000L

/** Material's minimum touch target. */
private val MIN_TOUCH = 48.dp
