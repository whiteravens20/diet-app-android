// Copyright (C) 2026 White Ravens. AGPL-3.0-only with an additional term; see LICENSE and NOTICE.

package net.whiteravens.dietapp

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import net.whiteravens.dietapp.testing.keepScreenshot
import net.whiteravens.dietapp.ui.screens.plans.WeekHead
import net.whiteravens.dietapp.ui.theme.DietAppTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalDate
import java.util.Locale

/**
 * The weekdays over the plans' calendar, in Polish: each one's short name where its column holds it, each one's letter
 * where it does not (a large font, a narrow phone), never a name cut short, as the web's calendar under 360 px. The full
 * name is read either way.
 */
@RunWith(AndroidJUnit4::class)
class CalendarHeadTest {
    @get:Rule
    val compose = createComposeRule()

    private val polish = Locale.forLanguageTag("pl")

    /** Monday the 7th of December 2026 and the six days after it. */
    private val week = (0L..6L).map { LocalDate.of(2026, 12, 7).plusDays(it) }
    private val names = listOf("pon.", "wt.", "śr.", "czw.", "pt.", "sob.", "niedz.")
    private val spoken = listOf("poniedziałek", "wtorek", "środa", "czwartek", "piątek", "sobota", "niedziela")

    private fun shown(width: Dp, fontScale: Float) {
        compose.setContent {
            CompositionLocalProvider(LocalDensity provides Density(LocalDensity.current.density, fontScale)) {
                DietAppTheme {
                    Box(Modifier.width(width)) { WeekHead(week, polish) }
                }
            }
        }
    }

    @Test
    fun aColumnThatHoldsTheShortNameShowsIt() {
        shown(360.dp, 1f)

        names.forEach { compose.onAllNodesWithText(it, useUnmergedTree = true).assertCountEquals(1) }
        spoken.forEach { compose.onNodeWithContentDescription(it).assertExists() }
        compose.keepScreenshot("calendar-head-names")
    }

    @Test
    fun aColumnTooNarrowForTheLongestShortNameShowsEachLetterAndReadsTheFullName() {
        shown(300.dp, 1.6f)

        names.forEach { compose.onAllNodesWithText(it, useUnmergedTree = true).assertCountEquals(0) }
        mapOf("P" to 2, "W" to 1, "Ś" to 1, "C" to 1, "S" to 1, "N" to 1).forEach { (letter, days) ->
            compose.onAllNodesWithText(letter, useUnmergedTree = true).assertCountEquals(days)
        }
        spoken.forEach { compose.onNodeWithContentDescription(it).assertExists() }
        compose.keepScreenshot("calendar-head-letters")
    }
}
