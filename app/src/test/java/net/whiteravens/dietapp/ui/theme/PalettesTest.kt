// Copyright (C) 2026 White Ravens. AGPL-3.0-only with an additional term; see LICENSE and NOTICE.

package net.whiteravens.dietapp.ui.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.luminance
import net.whiteravens.dietapp.domain.Palette
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * The colour schemes held to WCAG 2.2 level AA in every palette, light and dark, as the web holds its
 * tokens: text 4.5:1 against what it is written on, the edge of a control 3:1 against what surrounds it.
 */
class PalettesTest {
    /** The ground and every level of the ladder the cards and containers stand on, and the muted and bright fills. */
    private val surfaces = { s: ColorScheme ->
        listOf(
            "background" to s.background,
            "lowest" to s.surfaceContainerLowest,
            "card" to s.surfaceContainerLow,
            "container" to s.surfaceContainer,
            "high" to s.surfaceContainerHigh,
            "highest" to s.surfaceContainerHighest,
            "muted" to s.surfaceVariant,
            "bright" to s.surfaceBright,
        )
    }

    private fun contrast(a: Color, b: Color): Double {
        val (light, dark) = listOf(a.luminance().toDouble(), b.luminance().toDouble()).sortedDescending()
        return (light + 0.05) / (dark + 0.05)
    }

    /** Every pair under [least], as `<palette> <mode>: <pair> <ratio>`. */
    private fun short(least: Double, pairs: (ColorScheme) -> List<Triple<String, Color, Color>>): List<String> =
        Palette.entries.flatMap { palette ->
            listOf(false, true).flatMap { dark ->
                pairs(colorSchemeOf(palette, dark))
                    .filter { (_, text, behind) -> contrast(text, behind) < least }
                    .map { (name, text, behind) -> "${palette.wire} ${if (dark) "dark" else "light"}: $name ${"%.2f".format(contrast(text, behind))}" }
            }
        }

    @Test
    fun `the web's tokens come out as the colours the web shows`() {
        // The default scheme's green, dark and light, and the dark page behind it.
        assertEquals(Color(0xFF3BB974), Oklch(0.7, 0.15, 155.0).color)
        assertEquals(Color(0xFF007F3E), Oklch(0.515, 0.15, 155.0).color)
        assertEquals(Color(0xFF0C140F), Oklch(0.18, 0.015, 160.0).color)
    }

    @Test
    fun `text is readable on every surface it is written on`() {
        assertEquals(
            emptyList<String>(),
            short(4.5) { s ->
                surfaces(s).flatMap { (surface, behind) ->
                    listOf(
                        Triple("text on $surface", s.onSurface, behind),
                        Triple("muted text on $surface", s.onSurfaceVariant, behind),
                        Triple("primary on $surface", s.primary, behind),
                        Triple("a note on $surface", s.tertiary, behind),
                        Triple("an error on $surface", s.error, behind),
                    )
                }
            },
        )
    }

    @Test
    fun `the text of a button, a chip and a container is readable on it`() {
        assertEquals(
            emptyList<String>(),
            short(4.5) { s ->
                listOf(
                    Triple("on primary", s.onPrimary, s.primary),
                    Triple("on the primary's container", s.onPrimaryContainer, s.primaryContainer),
                    Triple("on the secondary container", s.onSecondaryContainer, s.secondaryContainer),
                    Triple("on an error", s.onError, s.error),
                    Triple("on an error's container", s.onErrorContainer, s.errorContainer),
                    Triple("a notice on its tint", s.onTertiaryContainer, s.tertiaryContainer),
                )
            },
        )
    }

    @Test
    fun `the day's eaten colour reads where its figures are written and its bar and marks stand apart`() {
        val eaten = { palette: Palette, dark: Boolean -> eatenColorsOf(palette, dark) }
        val shortOf = { least: Double, pairs: (ColorScheme, EatenColors) -> List<Triple<String, Color, Color>> ->
            Palette.entries.flatMap { palette ->
                listOf(false, true).flatMap { dark ->
                    pairs(colorSchemeOf(palette, dark), eaten(palette, dark))
                        .filter { (_, text, behind) -> contrast(text, behind) < least }
                        .map { (name, text, behind) -> "${palette.wire} ${if (dark) "dark" else "light"}: $name ${"%.2f".format(contrast(text, behind))}" }
                }
            }
        }
        assertEquals(
            emptyList<String>(),
            // The figure of what is eaten, in its colour, on the plan card's tiles (the ground's tone) and on a card.
            shortOf(4.5) { s, e -> listOf(Triple("an eaten figure on a tile", e.color, s.surface), Triple("an eaten figure on a card", e.color, s.surfaceContainerLow)) },
        )
        assertEquals(
            emptyList<String>(),
            shortOf(3.0) { s, e ->
                listOf(
                    Triple("the bar on its track", e.color, e.line.copy(alpha = 0.5f).compositeOver(e.soft)),
                    Triple("a mark on the tint", e.color, e.soft),
                )
            },
        )
    }

    @Test
    fun `a card stands off the ground by its tone alone`() {
        // No edge parts a card from the ground (AppCard): its tone does, in every palette and mode.
        assertEquals(emptyList<String>(), short(1.07) { s -> listOf(Triple("card on the ground", s.surfaceContainerLow, s.background)) })
    }

    @Test
    fun `a small fill stands apart from what it lies on`() {
        // A label's chip, a placeholder, a bar's track (fillApart): the bright tone off a card, the muted one on a card.
        assertEquals(
            emptyList<String>(),
            short(1.07) { s ->
                listOf(
                    Triple("bright on the ground", s.surfaceBright, s.background),
                    Triple("muted on a card", s.surfaceVariant, s.surfaceContainerLow),
                )
            },
        )
    }

    @Test
    fun `the edge of a control stands out from what surrounds it`() {
        assertEquals(
            emptyList<String>(),
            short(3.0) { s -> surfaces(s).map { (surface, behind) -> Triple("edge on $surface", s.outline, behind) } },
        )
    }
}
