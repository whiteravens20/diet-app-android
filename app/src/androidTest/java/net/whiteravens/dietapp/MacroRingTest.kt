// Copyright (C) 2026 White Ravens. AGPL-3.0-only with an additional term; see LICENSE and NOTICE.

package net.whiteravens.dietapp

import android.content.res.Configuration
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import net.whiteravens.dietapp.domain.Nutrition
import net.whiteravens.dietapp.testing.hasShownText
import net.whiteravens.dietapp.testing.keepScreenshot
import net.whiteravens.dietapp.testing.text
import net.whiteravens.dietapp.ui.components.MacroRing
import net.whiteravens.dietapp.ui.components.MacroRingWithLegend
import net.whiteravens.dietapp.ui.theme.DietAppTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.util.Locale
import kotlin.math.hypot

/**
 * The ring of a profile's split, with the day's calories and their unit inside it, at the phone's usual size of text
 * and larger: the words stand whole within the hole, clear of the band. Its legend stands beside it while its words have
 * the room there, and under it where they do not, its dots in one line either way.
 */
@RunWith(AndroidJUnit4::class)
class MacroRingTest {
    @get:Rule
    val compose = createComposeRule()

    private val day = Nutrition(calories = 2298.0, protein = 144.0, fat = 77.0, carbs = 259.0)

    private var fontScale by mutableFloatStateOf(1f)

    private fun show(content: @Composable () -> Unit) {
        compose.setContent {
            DietAppTheme {
                Surface { CompositionLocalProvider(LocalDensity provides Density(LocalDensity.current.density, fontScale), content) }
            }
        }
        compose.waitForIdle()
    }

    private fun showTheRing() = show { Box(Modifier.testTag("ring")) { MacroRing(day, centerLabel = text(R.string.dashboard_kcal_per_day)) } }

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
    fun atTheUsualSizeOfTextTheRingHasItsUsualSizeAndItsWordsWithinIt() {
        showTheRing()
        assertEquals(px(140), ring.width, 1f)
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

    @Test
    fun theLegendStandsBesideTheRingAndUnderItOnceItsWordsHaveNoRoomThere() {
        // The longest names and amounts there are, those of keto in Polish, on a card of a phone 360 dp wide.
        val names = listOf(R.string.macro_protein, R.string.macro_fat, R.string.carbs_less_fibre).map(::inPolish)
        val amounts = listOf("102\u00A0g", "127–\u2060136\u00A0g", "do\u00A021\u00A0g")
        show {
            Box(Modifier.testTag("card").width(296.dp)) {
                MacroRingWithLegend(Nutrition(1642.0, 102.0, 127.0, 21.0), text(R.string.dashboard_kcal_per_day), names, amounts = amounts)
            }
        }
        for ((scale, beside) in listOf(1f to true, 1.3f to false, 2f to false)) {
            fontScale = scale
            compose.waitForIdle()
            compose.keepScreenshot("macro-ring-legend-${(scale * 10).toInt()}")
            val card = compose.onNodeWithTag("card").fetchSemanticsNode().boundsInRoot
            val hole = compose.onNodeWithText("1642").fetchSemanticsNode().boundsInRoot
            val parts = names.map { compose.onNode(hasShownText(it)).fetchSemanticsNode().boundsInRoot }

            // Each part begins where the others do, its dot in one line with theirs, and all of it is on the card.
            parts.forEach { assertEquals("at $scale: $parts", parts.first().left, it.left, 1f) }
            parts.forEach { assertTrue("at $scale $it stands out of $card", it.right <= card.right + 1f && it.bottom <= card.bottom + 1f) }
            if (beside) {
                assertTrue("at $scale: $parts beside $hole", parts.first().left > hole.right)
                assertEquals("in the middle of the ring's height", card.center.y, (parts.first().top + parts.last().bottom) / 2, 2f)
            } else {
                assertTrue("at $scale: $parts under $hole", parts.first().top > hole.bottom)
                assertEquals("in the middle of the card", card.center.x, (parts.minOf { it.left } + parts.maxOf { it.right }) / 2, 2f)
            }
            // No word is broken: a line ends where the text does, or after a space.
            compose.onAllNodes(SemanticsMatcher.keyIsDefined(SemanticsActions.GetTextLayoutResult), useUnmergedTree = true).fetchSemanticsNodes().forEach {
                val layouts = mutableListOf<TextLayoutResult>()
                it.config[SemanticsActions.GetTextLayoutResult].action!!.invoke(layouts)
                val laid = layouts.single()
                val said = laid.layoutInput.text.text
                // The longest name goes on two lines beside the ring, "bez błonnika" whole on the second.
                if (beside && said == names.last()) assertEquals("Węglowodany", said.take(laid.getLineEnd(0)).trim())
                for (line in 0 until laid.lineCount - 1) {
                    assertEquals("at $scale \"$said\" is broken at its line $line", ' ', said[laid.getLineEnd(line) - 1])
                }
            }
        }
    }

    /** A text of the app as it is in Polish. */
    private fun inPolish(text: Int): String {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val polish = Configuration(context.resources.configuration).apply { setLocale(Locale.forLanguageTag("pl")) }
        return context.createConfigurationContext(polish).getString(text)
    }

    private fun px(dp: Int): Float = with(compose.density) { dp.dp.toPx() }
}
