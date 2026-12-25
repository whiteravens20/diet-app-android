// Copyright (C) 2026 White Ravens. AGPL-3.0-only with an additional term; see LICENSE and NOTICE.

package net.whiteravens.dietapp.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import net.whiteravens.dietapp.domain.Nutrition
import net.whiteravens.dietapp.domain.energyOf
import net.whiteravens.dietapp.domain.energyPercents
import net.whiteravens.dietapp.ui.theme.ChartAmber
import androidx.compose.foundation.Canvas
import kotlin.math.hypot
import kotlin.math.roundToInt

/** Web macro-chart colours: protein → primary, fat → accent, carbs → amber. */
@Composable
fun macroColors(): List<Color> = listOf(
    MaterialTheme.colorScheme.primary,
    MaterialTheme.colorScheme.secondary,
    ChartAmber,
)

/** How wide the ring is at the usual size of text, and its band. */
private val RING = 140.dp
private val BAND = 16.dp

/** The room left between the ring's band and the words inside it. */
private val WORDS_CLEAR = 6.dp

/**
 * Donut of the protein / fat / carb split of the energy, as a profile's split is set, with the
 * calorie total in the middle: the Compose take on the web dashboard's ring. It is [size] across, or more where the
 * words inside it need more at the phone's size of text: they stand whole within the hole, clear of the band.
 */
@Composable
fun MacroRing(
    nutrition: Nutrition,
    centerLabel: String,
    modifier: Modifier = Modifier,
    size: Dp = RING,
    strokeWidth: Dp = BAND,
) {
    val colors = macroColors()
    val values = energyOf(listOf(nutrition.protein, nutrition.fat, nutrition.carbs))
    val total = values.sum().takeIf { it > 0 } ?: 1.0
    val track = fillApart()
    Layout(
        modifier = modifier,
        content = {
            Canvas(Modifier) {
                val stroke = Stroke(width = strokeWidth.toPx(), cap = StrokeCap.Butt)
                val inset = strokeWidth.toPx() / 2
                val arcSize = Size(this.size.width - stroke.width, this.size.height - stroke.width)
                val topLeft = Offset(inset, inset)
                drawArc(track, 0f, 360f, false, topLeft, arcSize, style = stroke)
                var start = -90f
                values.forEachIndexed { i, v ->
                    val sweep = (v / total * 360f).toFloat()
                    if (sweep > 0f) {
                        drawArc(colors[i], start, sweep, false, topLeft, arcSize, style = stroke)
                        start += sweep
                    }
                }
            }
            Column(Modifier.saidTogether(), horizontalAlignment = Alignment.CenterHorizontally) {
                Text("${nutrition.calories.roundToInt()}", style = MaterialTheme.typography.titleLarge)
                Text(
                    centerLabel,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                )
            }
        },
    ) { (ring, words), constraints ->
        val inside = words.measure(Constraints())
        // The words' corners on a circle within the band: the hole is as wide as their block's diagonal, and more.
        val needed = hypot(inside.width.toFloat(), inside.height.toFloat()) + 2 * (strokeWidth + WORDS_CLEAR).toPx()
        val across = maxOf(size.roundToPx(), needed.roundToInt()).coerceAtMost(constraints.maxWidth)
        val drawn = ring.measure(Constraints.fixed(across, across))
        layout(across, across) {
            drawn.place(0, 0)
            inside.place((across - inside.width) / 2, (across - inside.height) / 2)
        }
    }
}

/** The room between a ring and the legend beside it, and between a ring and the legend under it. */
private val BESIDE = 20.dp
private val UNDER = 16.dp

/**
 * [MacroRing] with its legend beside it, the dots of the three parts one under another. Where the longest run of the
 * legend's words has no room there, on a narrow screen or with a large font, the legend stands under the ring, in its
 * middle.
 */
@Composable
fun MacroRingWithLegend(
    nutrition: Nutrition,
    centerLabel: String,
    labels: List<String>,
    modifier: Modifier = Modifier,
    /** What to say of each part's grams in place of its grams alone, as a band or a range says them; the shares stay the grams'. */
    amounts: List<String>? = null,
    size: Dp = RING,
    strokeWidth: Dp = BAND,
) {
    Layout(
        modifier = modifier.fillMaxWidth(),
        content = {
            MacroRing(nutrition, centerLabel, size = size, strokeWidth = strokeWidth)
            MacroLegend(labels, listOf(nutrition.protein, nutrition.fat, nutrition.carbs), amounts = amounts)
        },
    ) { (ring, legend), constraints ->
        val width = constraints.maxWidth
        val drawn = ring.measure(Constraints(maxWidth = width))
        val beside = drawn.width + BESIDE.roundToPx()
        if (legend.minIntrinsicWidth(Constraints.Infinity) <= width - beside) {
            val said = legend.measure(Constraints(maxWidth = width - beside))
            val height = maxOf(drawn.height, said.height)
            layout(width, height) {
                drawn.placeRelative(0, (height - drawn.height) / 2)
                said.placeRelative(beside, (height - said.height) / 2)
            }
        } else {
            val said = legend.measure(Constraints(maxWidth = width))
            val under = drawn.height + UNDER.roundToPx()
            layout(width, under + said.height) {
                drawn.placeRelative((width - drawn.width) / 2, 0)
                said.placeRelative((width - said.width) / 2, under)
            }
        }
    }
}

/** Legend of [MacroRing], a part under a part: its coloured dot, its name, and under the name its grams and its share of the energy. */
@Composable
fun MacroLegend(
    labels: List<String>,
    grams: List<Double>,
    modifier: Modifier = Modifier,
    amounts: List<String>? = null,
) {
    val colors = macroColors()
    val percents = energyPercents(grams)
    val name = MaterialTheme.typography.bodySmall
    val amount = MaterialTheme.typography.labelLarge
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    Column(modifier, verticalArrangement = Arrangement.spacedBy(12.dp)) {
        labels.forEachIndexed { i, label ->
            Row(Modifier.saidTogether()) {
                // In the middle of the name's first line, at any size of text.
                Box(Modifier.height(with(LocalDensity.current) { name.lineHeight.toDp() }), contentAlignment = Alignment.Center) {
                    Box(Modifier.size(8.dp).clip(CircleShape).background(colors[i]))
                }
                Column(Modifier.padding(start = 10.dp)) {
                    Text(label, style = name, color = muted)
                    Text(
                        buildAnnotatedString {
                            withStyle(amount.toSpanStyle()) { append(amounts?.getOrNull(i) ?: "${grams[i].roundToInt()}\u00A0g") }
                            percents?.let { withStyle(SpanStyle(color = muted)) { append("\u00A0·\u00A0${it[i]}%") } }
                        },
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }
            }
        }
    }
}
