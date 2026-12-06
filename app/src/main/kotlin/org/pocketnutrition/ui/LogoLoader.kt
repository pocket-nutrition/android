// SPDX-License-Identifier: MPL-2.0
package org.pocketnutrition.ui

import android.content.Context
import android.provider.Settings
import androidx.compose.animation.core.withInfiniteAnimationFrameNanos
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.progressSemantics
import androidx.compose.foundation.shape.CornerSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableFloatState
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Density
import kotlin.math.PI
import kotlin.math.cos
import org.pocketnutrition.ui.LaunchIconArt.Group

/**
 * The app icon as the wait indicator, in place of the system spinner: shown while a dictation or a meal
 * photo is being recognised.
 *
 * One 1.8 s loop, with the timing of the loader composition in pocket-nutrition-design
 * (foundations/logo/loader, rendered as renders/loader.mp4): the notebook's five lines are written one
 * after another in reading order, three on the left page then two on the right, stay a moment, then fade
 * out together, while the carrot sways by 3° either way. The drawing is [LaunchIconArt], generated from
 * the logo masters; this file only plays it.
 *
 * Time is measured from the first frame rather than counted in frames, so a dropped frame skips ahead
 * instead of slowing the loop down. With animations removed (an animator duration scale of 0) it is the
 * still icon, every line written.
 *
 * [contentDescription] says what the wait is for, so a screen reader announces that rather than an image.
 * Size it square, with `Modifier.size`.
 */
@Composable
fun LogoLoader(contentDescription: String, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val animated = remember(context) { animationsEnabled(context) }
    val described = modifier
        .progressSemantics()
        .semantics { this.contentDescription = contentDescription }
    if (animated) {
        val time = loaderClock()
        val trims = remember { LineTrims() }
        IconCanvas(described) { drawIcon(time.floatValue, trims) }
    } else {
        IconCanvas(described) { drawIcon(time = null, trims = null) }
    }
}

/** The app icon, still: every line written, the carrot at rest. Decorative: it has no description. */
@Composable
fun AppIcon(modifier: Modifier = Modifier) {
    IconCanvas(modifier) { drawIcon(time = null, trims = null) }
}

// ---------- The loop, in seconds into it ----------

/** foundations/logo/loader/index.html in pocket-nutrition-design: change both together. */
internal const val LOADER_CYCLE = 1.8f
private const val LOADER_CYCLE_NANOS = 1_800_000_000L
private const val NANOS_PER_SECOND = 1_000_000_000f
private const val LINE_START = 0.1f
private const val LINE_STEP = 0.17f
private const val LINE_DURATION = 0.16f
internal const val LINES_FADE_START = 1.45f
private const val LINES_FADE_DURATION = 0.25f
private const val CARROT_SWAY_DEGREES = 3f

/** Where the loop stands, [elapsedNanos] after it started. */
internal fun loaderTime(elapsedNanos: Long): Float = elapsedNanos.mod(LOADER_CYCLE_NANOS) / NANOS_PER_SECOND

/** How much of line [index] (reading order) is written at [t]: 0 until its turn, then 1, cubic out. */
internal fun lineWritten(index: Int, t: Float): Float =
    cubicOut(progress(t, LINE_START + index * LINE_STEP, LINE_DURATION))

/** The written lines' opacity at [t]: whole until they fade out together, quad in. */
internal fun linesOpacity(t: Float): Float = 1f - quadIn(progress(t, LINES_FADE_START, LINES_FADE_DURATION))

/** The carrot's turn at [t], in degrees: -3 at the start, +3 halfway, back to -3 at the end, sine in-out. */
internal fun carrotAngle(t: Float): Float {
    val half = LOADER_CYCLE / 2
    val swing = if (t < half) sineInOut(t / half) else 1f - sineInOut((t - half) / half)
    return CARROT_SWAY_DEGREES * (2 * swing - 1)
}

/** Linear progress through one step of the loop: 0 until it starts, 1 once it is over. */
private fun progress(t: Float, start: Float, duration: Float): Float = ((t - start) / duration).coerceIn(0f, 1f)

/** GSAP's power2.out. */
private fun cubicOut(x: Float): Float {
    val rest = 1f - x
    return 1f - rest * rest * rest
}

/** GSAP's power1.in. */
private fun quadIn(x: Float): Float = x * x

/** GSAP's sine.inOut. */
private fun sineInOut(x: Float): Float = (1f - cos(PI.toFloat() * x)) / 2f

/** "Remove animations", or an animator duration scale of 0 from the developer options. */
internal fun animationsEnabled(context: Context): Boolean =
    Settings.Global.getFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) != 0f

/** Seconds into the loop, updated every frame for as long as the loader is shown. */
@Composable
private fun loaderClock(): MutableFloatState {
    val time = remember { mutableFloatStateOf(0f) }
    LaunchedEffect(time) {
        var start = -1L
        while (true) {
            withInfiniteAnimationFrameNanos { now ->
                if (start < 0) start = now
                time.floatValue = loaderTime(now - start)
            }
        }
    }
    return time
}

// ---------- Drawing ----------

/** A piece ready to paint: its path parsed once, its colours and stroke made once. */
private class Painted(piece: LaunchIconArt.Piece) {
    val group = piece.group
    val path = PathParser().parsePathString(piece.path).toPath()
    val fill = piece.fill?.let { Color(it) }
    val stroke = piece.stroke?.let { Color(it) }
    val strokeStyle = Stroke(width = piece.width, cap = StrokeCap.Round, join = StrokeJoin.Round)
}

/** The generated art never changes, so every icon on screen shares one parse of it. */
private val paintedIcon: List<Painted> by lazy { LaunchIconArt.pieces.map(::Painted) }

/** The tile, a rounded square whatever size the icon is drawn at. */
private val tileShape = RoundedCornerShape(
    object : CornerSize {
        override fun toPx(shapeSize: Size, density: Density): Float =
            shapeSize.minDimension * LaunchIconArt.TILE_CORNER / LaunchIconArt.CANVAS
    },
)

@Composable
private fun IconCanvas(modifier: Modifier = Modifier, onDraw: DrawScope.() -> Unit) {
    Canvas(modifier.aspectRatio(1f).clip(tileShape), onDraw = onDraw)
}

/**
 * One loader's lines of writing, trimmed to what is written. A left-page line runs from the binding
 * outwards, so it shows from its end; a right-page line from its start: both are written left to right.
 */
private class LineTrims {
    private class Trim(path: Path, private val fromEnd: Boolean) {
        private val measure = PathMeasure().apply { setPath(path, forceClosed = false) }
        private val length = measure.length
        private val written = Path()

        fun upTo(fraction: Float): Path {
            written.reset()
            if (fromEnd) {
                measure.getSegment(length * (1f - fraction), length, written)
            } else {
                measure.getSegment(0f, length * fraction, written)
            }
            return written
        }
    }

    private val trims = paintedIcon.map {
        when (it.group) {
            Group.LINE_LEFT -> Trim(it.path, fromEnd = true)
            Group.LINE_RIGHT -> Trim(it.path, fromEnd = false)
            Group.LEFT, Group.RIGHT, Group.CARROT -> null
        }
    }

    fun path(index: Int, fraction: Float): Path =
        trims[index]?.takeIf { fraction < 1f }?.upTo(fraction) ?: paintedIcon[index].path
}

/**
 * The icon [time] seconds into the loop, or still when [time] is null, its 1024-unit canvas fitted to
 * the canvas. The tile and the pages never move; the carrot is drawn last, turning about its centre.
 */
private fun DrawScope.drawIcon(time: Float?, trims: LineTrims?) {
    val fit = size.minDimension / LaunchIconArt.CANVAS
    scale(fit, fit, pivot = Offset.Zero) {
        drawRect(Color(LaunchIconArt.GROUND), size = Size(LaunchIconArt.CANVAS, LaunchIconArt.CANVAS))
        var line = 0
        paintedIcon.forEachIndexed { index, painted ->
            when (painted.group) {
                Group.LEFT, Group.RIGHT -> paint(painted, painted.path)
                Group.LINE_LEFT, Group.LINE_RIGHT -> {
                    val written = time?.let { lineWritten(line, it) } ?: 1f
                    val opacity = time?.let { written * linesOpacity(it) } ?: 1f
                    line += 1
                    if (opacity > 0f) paint(painted, trims?.path(index, written) ?: painted.path, opacity)
                }
                Group.CARROT -> Unit
            }
        }
        rotate(time?.let(::carrotAngle) ?: 0f, pivot = LaunchIconArt.carrotPivot) {
            paintedIcon.forEach { if (it.group == Group.CARROT) paint(it, it.path) }
        }
    }
}

/** Fills, then strokes, as the SVG each piece comes from does. */
private fun DrawScope.paint(painted: Painted, path: Path, alpha: Float = 1f) {
    painted.fill?.let { drawPath(path, it, alpha) }
    painted.stroke?.let { drawPath(path, it, alpha, style = painted.strokeStyle) }
}
