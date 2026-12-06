// SPDX-License-Identifier: MPL-2.0
package org.pocketnutrition.ui

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.ModalBottomSheetProperties
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.pocketnutrition.core.design.PnColor
import org.pocketnutrition.model.DictationClock
import org.pocketnutrition.model.DictationPhase

/**
 * The dictation panel (website#202, variant B): a modal bottom sheet over the add screen while recording, with a
 * red dot and "Dictée · Dîner", one hint line, a ring with the seconds out of 60, a level meter, "Arrêter et
 * envoyer" and "Effacer". From 50 s the ring and "encore N s" turn amber and the hint says what happens at 60 s.
 *
 * No drag handle, and neither a drag nor a tap outside dismisses it: it stays until a button, or system back,
 * which stops the recording and keeps it, like "Arrêter et envoyer".
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun DictationPanel(host: CaptureHost, slotName: String) {
    if (!host.isRecording) return
    val strings = Strings.active
    var showsNotice by remember { mutableStateOf(false) }
    ModalBottomSheet(
        onDismissRequest = host::sendRecording,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        sheetGesturesEnabled = false,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        containerColor = PnColor.SurfacePaper,
        dragHandle = null,
        properties = ModalBottomSheetProperties(shouldDismissOnBackPress = true, shouldDismissOnClickOutside = false),
    ) {
        val elapsed = host.elapsedMs / MS_PER_SECOND
        val phase = DictationClock.phase(elapsed)
        val nearLimit = phase !is DictationPhase.Recording
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(start = 24.dp, end = 24.dp, top = 28.dp, bottom = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            val title = strings.dictationPanelTitle(slotName)
            PanelTitle(title)
            PanelHint(nearLimit)
            // website#229. The dialog opens over the panel; the recording goes on underneath, as with "Effacer".
            RecognitionShortLine(
                onOpen = { showsNotice = true },
                fontSize = 13.sp,
                lineHeight = 19.sp,
                textAlign = TextAlign.Center,
            )
            TimeRing(elapsed, phase, label = title, modifier = Modifier.padding(top = 22.dp))
            LevelMeter(host.levels, Modifier.padding(top = 18.dp))
            Button(
                onClick = host::sendRecording,
                modifier = Modifier.padding(top = 22.dp).fillMaxWidth().heightIn(min = 56.dp),
                shape = CircleShape,
                colors = ButtonDefaults.buttonColors(containerColor = PnColor.BrandLeafDeep, contentColor = PnColor.InkOnInverse),
            ) {
                Text(strings.DICTATION_SEND, fontSize = 17.sp, fontWeight = FontWeight.Medium)
            }
            TextButton(
                onClick = host::tapErase,
                modifier = Modifier
                    .padding(top = 6.dp)
                    .heightIn(min = 48.dp)
                    .semantics { contentDescription = strings.DICTATION_ERASE_A11Y },
            ) {
                Text(strings.DICTATION_ERASE, color = PnColor.StatusBad, fontSize = 17.sp)
            }
        }
    }
    if (host.confirmingErase) EraseConfirmDialog(host)
    if (showsNotice) RecognitionNoticeDialog(onDismiss = { showsNotice = false })
}

/** The red dot and "Dictée · Dîner", read as the panel's heading. */
@Composable
private fun PanelTitle(title: String) {
    Row(
        modifier = Modifier.semantics(mergeDescendants = true) { heading() },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Box(Modifier.size(10.dp).background(PnColor.StatusBad, CircleShape))
        Text(title, color = PnColor.InkDefault, fontSize = 19.sp, fontWeight = FontWeight.Medium)
    }
}

/**
 * What to say, then, from 50 s, what happens at 60 s, in amber. A polite live region whose spoken text changes
 * once, at 50 s, to "Encore 10 secondes" and the new hint: TalkBack announces it once, never every second.
 */
@Composable
private fun PanelHint(nearLimit: Boolean) {
    val strings = Strings.active
    val text = if (nearLimit) strings.DICTATION_HINT_LIMIT else strings.DICTATION_HINT
    val spoken = if (nearLimit) "${strings.dictationRemainingA11y(WARNING_REMAINING)} $text" else text
    Text(
        text,
        color = if (nearLimit) PnColor.OnSoftWarn else PnColor.InkSoft,
        fontSize = 14.sp,
        lineHeight = 19.sp,
        textAlign = TextAlign.Center,
        modifier = Modifier
            .padding(top = 6.dp)
            .semantics {
                liveRegion = LiveRegionMode.Polite
                contentDescription = spoken
            },
    )
}

/**
 * The seconds recorded out of 60, as a ring filling clockwise from the top, "12 s" and "sur 60 s" inside; from
 * 50 s amber with "encore 8 s". TalkBack reads it as one element, labelled with the panel's title and its time
 * as a state ("12 secondes sur 60"), read when focused rather than announced every second.
 * With animations removed in the system settings the ring moves by whole seconds, without a transition.
 */
@Composable
private fun TimeRing(elapsed: Double, phase: DictationPhase, label: String, modifier: Modifier = Modifier) {
    val strings = Strings.active
    val context = LocalContext.current
    val animate = remember(context) { animationsEnabled(context) }
    val shown = DictationClock.shownSeconds(elapsed)
    val limit = DictationClock.LIMIT_SECONDS
    val target = ((if (animate) elapsed else shown.toDouble()) / limit).toFloat().coerceIn(0f, 1f)
    val progress by animateFloatAsState(
        targetValue = target,
        animationSpec = if (animate) tween(RING_STEP_MS, easing = LinearEasing) else snap(),
        label = "dictation ring",
    )
    val remaining = (phase as? DictationPhase.NearLimit)?.remaining ?: if (phase is DictationPhase.LimitReached) 0 else null
    val ringColor = if (remaining != null) PnColor.StatusWarn else PnColor.BrandLeaf
    val track = PnColor.InkLine
    Box(
        modifier = modifier
            .size(RING_SIZE)
            .clearAndSetSemantics {
                contentDescription = label
                stateDescription = strings.dictationTimeA11y(shown, limit)
            },
        contentAlignment = Alignment.Center,
    ) {
        Canvas(Modifier.size(RING_SIZE)) {
            val stroke = RING_STROKE.toPx()
            val inset = stroke / 2
            val arcSize = Size(size.width - stroke, size.height - stroke)
            drawArc(track, 0f, FULL_TURN, useCenter = false, topLeft = Offset(inset, inset), size = arcSize, style = Stroke(stroke))
            drawArc(
                ringColor, -QUARTER_TURN, FULL_TURN * progress, useCenter = false, topLeft = Offset(inset, inset), size = arcSize,
                style = Stroke(stroke, cap = StrokeCap.Round),
            )
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                strings.dictationSeconds(shown),
                color = PnColor.InkDefault,
                style = TextStyle(fontSize = 34.sp, fontWeight = FontWeight.Medium, fontFeatureSettings = "tnum"),
            )
            Text(
                if (remaining != null) strings.dictationRemaining(remaining) else strings.dictationOfLimit(limit),
                color = if (remaining != null) PnColor.OnSoftWarn else PnColor.InkSoft,
                fontSize = 14.sp,
                fontWeight = if (remaining != null) FontWeight.Medium else FontWeight.Normal,
            )
        }
    }
}

/** The input level, newest bar on the right: proof the phone hears. Decorative, so hidden from TalkBack. */
@Composable
private fun LevelMeter(levels: List<Float>, modifier: Modifier = Modifier) {
    val color = PnColor.BrandLeaf
    Canvas(
        modifier
            .fillMaxWidth()
            .height(METER_HEIGHT)
            .clearAndSetSemantics {},
    ) {
        val bar = METER_BAR.toPx()
        val gap = METER_GAP.toPx()
        val minHeight = METER_MIN.toPx()
        val total = METER_BARS * bar + (METER_BARS - 1) * gap
        val startX = (size.width - total) / 2
        // Oldest first, padded with silence until the history fills.
        val padded = List(METER_BARS - levels.size) { 0f } + levels
        padded.forEachIndexed { index, level ->
            val height = minHeight + (size.height - minHeight) * level
            drawRoundRect(
                color = color,
                topLeft = Offset(startX + index * (bar + gap), (size.height - height) / 2),
                size = Size(bar, height),
                cornerRadius = CornerRadius(bar / 2),
            )
        }
    }
}

/** Asked once when "Effacer" is tapped past 10 s; the recording goes on meanwhile. */
@Composable
private fun EraseConfirmDialog(host: CaptureHost) {
    val strings = Strings.active
    AlertDialog(
        onDismissRequest = host::keepRecording,
        title = { Text(strings.DICTATION_ERASE_CONFIRM_TITLE, color = PnColor.InkDefault) },
        text = { Text(strings.DICTATION_ERASE_CONFIRM_BODY, color = PnColor.InkSoft) },
        confirmButton = {
            TextButton(onClick = host::confirmErase) { Text(strings.DICTATION_ERASE, color = PnColor.StatusBad) }
        },
        dismissButton = {
            TextButton(onClick = host::keepRecording) { Text(strings.DICTATION_ERASE_KEEP, color = PnColor.InkSoft) }
        },
        containerColor = PnColor.SurfaceCard,
    )
}

private const val MS_PER_SECOND = 1_000.0
private const val RING_STEP_MS = 100
private const val FULL_TURN = 360f
private const val QUARTER_TURN = 90f

/** What "encore" says when the warning starts: the one announcement. */
private const val WARNING_REMAINING = DictationClock.LIMIT_SECONDS - DictationClock.WARNING_FROM_SECONDS

private val RING_SIZE = 136.dp
private val RING_STROKE = 6.dp
private val METER_HEIGHT = 26.dp
private val METER_BAR = 3.dp
private val METER_GAP = 3.dp
private val METER_MIN = 4.dp
