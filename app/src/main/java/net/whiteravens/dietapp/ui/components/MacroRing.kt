// Copyright (C) 2026 White Ravens. AGPL-3.0-only with an additional term; see LICENSE and NOTICE.

package net.whiteravens.dietapp.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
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
import androidx.compose.ui.text.style.TextAlign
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
    size: Dp = 150.dp,
    strokeWidth: Dp = 16.dp,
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

/** Legend row for [MacroRing]: coloured dot, grams, and the macro's name with its share of the energy. */
@Composable
fun MacroLegend(
    labels: List<String>,
    grams: List<Double>,
    modifier: Modifier = Modifier,
    /** What to say of each part's grams in place of its grams alone, as a band or a range says them; the shares stay the grams'. */
    amounts: List<String>? = null,
) {
    val colors = macroColors()
    val percents = energyPercents(grams)
    // A macro that does not fit beside the others goes to the next line, as with a large font: no name breaks.
    FlowRow(
        modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceEvenly,
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        labels.forEachIndexed { i, label ->
            Row(Modifier.saidTogether(), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(8.dp).clip(CircleShape).background(colors[i]))
                Column(Modifier.padding(start = 6.dp)) {
                    Text(amounts?.getOrNull(i) ?: "${grams[i].roundToInt()}\u00A0g", style = MaterialTheme.typography.labelLarge)
                    Text(
                        percents?.let { "$label$DOT${it[i]}%" } ?: label,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}
