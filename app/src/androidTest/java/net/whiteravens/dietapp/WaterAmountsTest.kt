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
import androidx.compose.ui.unit.DpRect
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import net.whiteravens.dietapp.ui.components.WaterAmounts
import net.whiteravens.dietapp.ui.theme.DietAppTheme
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** The water's quick amounts: one row of three at the usual size of text, rows of their own at twice it, none cut. */
@RunWith(AndroidJUnit4::class)
class WaterAmountsTest {
    @get:Rule
    val compose = createComposeRule()

    private val texts = InstrumentationRegistry.getInstrumentation().targetContext.resources

    /** Where the first and the last amount's words stand, laid out 296 dp wide (a phone's card) at [fontScale]. */
    private fun laidOut(fontScale: Float): Pair<DpRect, DpRect> {
        compose.setContent {
            val density = LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(density.density, fontScale)) {
                DietAppTheme {
                    Surface {
                        Box(Modifier.width(296.dp)) { WaterAmounts(enabled = true, onAdd = {}) }
                    }
                }
            }
        }
        compose.waitForIdle()
        val first = compose.onNodeWithText(texts.getString(R.string.water_add_ml, 200), useUnmergedTree = true).getUnclippedBoundsInRoot()
        val last = compose.onNodeWithText(texts.getString(R.string.water_add_ml, 330), useUnmergedTree = true).getUnclippedBoundsInRoot()
        return first to last
    }

    @Test
    fun theThreeAmountsStandInOneRowAtTheUsualSize() {
        val (first, last) = laidOut(1f)
        assertTrue("the last amount on the first's line: $first, $last", last.top < first.bottom && first.top < last.bottom)
        assertTrue("the last amount within the card: $last", last.right <= 296.dp)
    }

    @Test
    fun theAmountsGoToRowsOfTheirOwnAtTwiceTheSize() {
        val (first, last) = laidOut(2f)
        assertTrue("the last amount under the first: $first, $last", last.top >= first.bottom)
        assertTrue("the last amount within the card: $last", last.right <= 296.dp)
    }
}
