// Copyright (C) 2026 White Ravens. AGPL-3.0-only with an additional term; see LICENSE and NOTICE.

package net.whiteravens.dietapp

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Surface
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import java.time.LocalDate
import net.whiteravens.dietapp.ui.common.formatDayDate
import net.whiteravens.dietapp.ui.screens.diary.DayPicker
import net.whiteravens.dietapp.ui.theme.DietAppTheme
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** The diary's line of the day: its name beside its buttons at the usual size of text, the buttons under it at twice it. */
@RunWith(AndroidJUnit4::class)
class DayPickerTest {
    @get:Rule
    val compose = createComposeRule()

    private val texts = InstrumentationRegistry.getInstrumentation().targetContext.resources

    /** The tops and bottoms of the day's name and of its button to today, laid out 328 dp wide at [fontScale]. */
    private fun laidOut(fontScale: Float): Pair<IntRange, IntRange> {
        val day = LocalDate.now().minusDays(1)
        compose.setContent {
            val density = LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(density.density, fontScale)) {
                DietAppTheme {
                    Surface {
                        Box(Modifier.width(328.dp)) { DayPicker(day, onPick = {}, onCopy = {}) }
                    }
                }
            }
        }
        compose.waitForIdle()
        val name = compose.onNodeWithText(formatDayDate(day.toString()), useUnmergedTree = true).getUnclippedBoundsInRoot()
        val today = compose.onNodeWithText(texts.getString(R.string.diary_today), useUnmergedTree = true).getUnclippedBoundsInRoot()
        return (name.top.value.toInt()..name.bottom.value.toInt()) to (today.top.value.toInt()..today.bottom.value.toInt())
    }

    @Test
    fun theDaysButtonsStandBesideItsNameAtTheUsualSize() {
        val (name, today) = laidOut(1f)
        assertTrue("the button to today on the name's line: $name, $today", today.first < name.last && name.first < today.last)
    }

    @Test
    fun theDaysButtonsStandUnderItsNameAtTwiceTheSize() {
        val (name, today) = laidOut(2f)
        assertTrue("the button to today under the name: $name, $today", today.first >= name.last)
    }
}
