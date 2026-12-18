// Copyright (C) 2026 White Ravens. AGPL-3.0-only with an additional term; see LICENSE and NOTICE.

package net.whiteravens.dietapp.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import net.whiteravens.dietapp.ui.theme.Motion
import kotlin.math.abs

/**
 * How far a bar of the day reaches, as a share of what it is held against: a fifth past it, so that the mark of the
 * target stands at five sixths of the bar and a day past its bounds shows as one. A full bar says the day went past
 * that; the mark says where the target is.
 */
internal const val SCALE_END = 1.2

/**
 * The bounds of the day's target, as a share of it: the week's summary counts a day within them "on target", as the
 * API's `WITHIN_TARGET_SHARE` (packages/shared) does. The API sends the count, not the share.
 */
internal const val WITHIN_TARGET_SHARE = 0.1

/** What a bar of the day draws, each as a share of its width: how far it is filled, what counts as within, the mark. */
internal data class Scale(val fill: Float, val within: ClosedFloatingPointRange<Float>?, val mark: Float?)

/** Where [value] stands on a bar held against [reference]: its share of the bar, nothing against a reference of nothing. */
internal fun onScale(value: Double, reference: Double): Float =
    if (reference <= 0.0) 0f else (value / (reference * SCALE_END)).toFloat().coerceIn(0f, 1f)

/** The day's energy, [value] against its [target]: the mark at the target and its bounds within; a bare bar without one. */
internal fun dayScale(value: Double, target: Double): Scale =
    if (target <= 0.0) {
        Scale(0f, null, null)
    } else {
        Scale(
            fill = onScale(value, target),
            within = onScale(target * (1 - WITHIN_TARGET_SHARE), target)..onScale(target * (1 + WITHIN_TARGET_SHARE), target),
            mark = onScale(target, target),
        )
    }

/**
 * A macro's [grams] against the figure its words name: a mark at [target], which is an aim, a least, a most or keto's
 * ceiling, or a diet's band from [floor] up to [target], its ceiling, drawn as what counts as within.
 */
internal fun macroScale(grams: Double, target: Double, floor: Double?): Scale = when {
    target <= 0.0 -> Scale(0f, null, null)
    floor != null && floor > 0.0 -> Scale(onScale(grams, target), onScale(floor, target)..onScale(target, target), null)
    else -> Scale(onScale(grams, target), null, onScale(target, target))
}

/** The track of a bar under what counts as within it, [line], on [under]: the same colour, fainter. */
internal fun scaleTrack(line: Color, under: Color): Color = line.copy(alpha = 0.35f).compositeOver(under)

/** The day's bar is this thick, a macro's [THIN]; the mark stands out of each above and below. */
private val THICK = 12.dp
private val THIN = 4.dp

/**
 * A bar of the day drawn as [scale] has it: the track, what counts as within in [line], the fill in [fill] moving to
 * its share in the motion of a screen, and the mark in the text's colour, standing out of the bar with a gap of what
 * the bar lies on beside it. [thick] for the day's energy, thin for a macro. A bar that is read ([progress], the day's
 * share of its target) says that share as a progress bar does; one beside its words says nothing of its own.
 */
@Composable
internal fun ScaleBar(
    scale: Scale,
    fill: Color,
    line: Color,
    modifier: Modifier = Modifier,
    thick: Boolean = false,
    progress: Float? = null,
) {
    val bar: Dp = if (thick) THICK else THIN
    val out: Dp = if (thick) 4.dp else 3.dp
    val under = if (LocalOnCard.current) MaterialTheme.colorScheme.surfaceContainerLow else MaterialTheme.colorScheme.surface
    val track = scaleTrack(line, under)
    val mark = MaterialTheme.colorScheme.onSurface
    val shown by animateFloatAsState(scale.fill, Motion.screen(), label = "scale")
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val said = if (progress != null) Modifier.semantics { progressBarRangeInfo = ProgressBarRangeInfo(progress.coerceIn(0f, 1f), 0f..1f) } else Modifier
    Canvas(modifier.fillMaxWidth().height(bar + out * 2).then(said)) {
        val top = out.toPx()
        val height = bar.toPx()
        val radius = CornerRadius(height / 2)
        // Shares of the width from the start of the line, mirrored where the line runs from the right.
        fun x(share: Float) = if (rtl) size.width * (1 - share) else size.width * share
        val outline = Path().apply { addRoundRect(RoundRect(0f, top, size.width, top + height, radius)) }
        clipPath(outline) {
            drawRect(track, Offset(0f, top), Size(size.width, height))
            scale.within?.let { within ->
                val from = minOf(x(within.start), x(within.endInclusive))
                drawRect(line, Offset(from, top), Size(abs(x(within.endInclusive) - x(within.start)), height))
            }
            if (shown > 0f) {
                val from = minOf(x(0f), x(shown))
                drawRoundRect(fill, Offset(from, top), Size(size.width * shown, height), radius)
            }
        }
        scale.mark?.let { share ->
            // A gap of what the bar lies on beside the mark, which parts it from a fill of any colour under it.
            val width = 2.dp.toPx()
            val gap = 1.dp.toPx()
            val at = (x(share) - width / 2).coerceIn(gap, size.width - width - gap)
            drawRect(under, Offset(at - gap, top), Size(width + gap * 2, height))
            drawRoundRect(mark, Offset(at, 0f), Size(width, size.height), CornerRadius(width / 2))
        }
    }
}

/**
 * A line of words with the day's figure in it, as a scale reads: the [figure] large, in [figureColor], where [line]
 * marks its place with [FIGURE_PLACE], and the words around it a step down in [wordsColor], on the figure's baseline.
 * The words are the language's own, so the figure stands wherever it puts it, and the line reads as one text.
 */
@Composable
internal fun Reading(line: String, figure: String, figureColor: Color, wordsColor: Color, modifier: Modifier = Modifier) {
    val (before, after) = line.split(FIGURE_PLACE, limit = 2).let { it[0] to it.getOrElse(1) { "" } }
    val words = MaterialTheme.typography.titleMedium
    val small = SpanStyle(fontSize = words.fontSize, fontWeight = FontWeight.Medium, letterSpacing = words.letterSpacing, color = wordsColor)
    Text(
        buildAnnotatedString {
            withStyle(small) { append(before) }
            withStyle(SpanStyle(color = figureColor)) { append(figure) }
            withStyle(small) { append(after) }
        },
        // Each line as tall as what is on it: a line of the words alone, where they wrap under the figure, keeps their height.
        style = MaterialTheme.typography.displaySmall.copy(fontWeight = FontWeight.SemiBold, lineHeight = TextUnit.Unspecified),
        modifier = modifier,
    )
}

/** The private-use character a figure's place is marked by in its line: no language's words hold it. */
internal const val FIGURE_PLACE = "\uE000"
