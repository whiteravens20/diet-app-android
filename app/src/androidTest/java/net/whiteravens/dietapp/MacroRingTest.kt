// Copyright (C) 2026 White Ravens. AGPL-3.0-only with an additional term; see LICENSE and NOTICE.

package net.whiteravens.dietapp

import androidx.compose.foundation.layout.Box
import androidx.compose.material3.Surface
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import net.whiteravens.dietapp.domain.Nutrition
import net.whiteravens.dietapp.testing.keepScreenshot
import net.whiteravens.dietapp.testing.text
import net.whiteravens.dietapp.ui.components.MacroRing
import net.whiteravens.dietapp.ui.theme.DietAppTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import kotlin.math.hypot

/**
 * The ring of a profile's split, with the day's calories and their unit inside it, at the phone's usual size of text
 * and larger: the words stand whole within the hole, clear of the band, and at the usual size the ring is as it was.
 */
@RunWith(AndroidJUnit4::class)
class MacroRingTest {
    @get:Rule
    val compose = createComposeRule()

    private val day = Nutrition(calories = 2298.0, protein = 144.0, fat = 77.0, carbs = 259.0)

    private var fontScale by mutableFloatStateOf(1f)

    private fun showTheRing() {
        compose.setContent {
            DietAppTheme {
                Surface {
                    CompositionLocalProvider(LocalDensity provides Density(LocalDensity.current.density, fontScale)) {
                        Box(Modifier.testTag("ring")) { MacroRing(day, centerLabel = text(R.string.dashboard_kcal_per_day)) }
                    }
                }
            }
        }
        compose.waitForIdle()
    }

    private val ring: Rect get() = compose.onNodeWithTag("ring").fetchSemanticsNode().boundsInRoot

    /** Each corner of each line of words is within the hole, the band's width inside the ring's edge. */
    private fun wordsStandInTheHole() {
        val hole = ring.width / 2 - with(compose.density) { 16.dp.toPx() }
        val words = listOf("2298", text(R.string.dashboard_kcal_per_day)).map { compose.onNodeWithText(it).fetchSemanticsNode().boundsInRoot }
        words.forEach { line ->
            listOf(line.topLeft, line.topRight, line.bottomLeft, line.bottomRight).forEach { corner ->
                val off = hypot(corner.x - ring.center.x, corner.y - ring.center.y)
                assertTrue("at $fontScale a corner of $line is ${off - hole} px into the band of $ring", off <= hole)
            }
        }
        compose.keepScreenshot("macro-ring-${(fontScale * 10).toInt()}")
    }

    @Test
    fun atTheUsualSizeOfTextTheRingIsAsItWasAndItsWordsWithinIt() {
        showTheRing()
        assertEquals(with(compose.density) { 150.dp.toPx() }, ring.width, 1f)
        wordsStandInTheHole()
    }

    @Test
    fun atALargerSizeOfTextTheRingGrowsAndItsWordsStayWithinIt() {
        showTheRing()
        val usual = ring.width
        for (scale in listOf(1.5f, 2f)) {
            fontScale = scale
            compose.waitForIdle()
            wordsStandInTheHole()
        }
        assertTrue("at 2.0 the ring is ${ring.width} px across, as at the usual size", ring.width > usual)
    }
}
