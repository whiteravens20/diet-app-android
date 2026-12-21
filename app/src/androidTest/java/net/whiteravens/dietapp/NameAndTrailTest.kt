// Copyright (C) 2026 White Ravens. AGPL-3.0-only with an additional term; see LICENSE and NOTICE.

package net.whiteravens.dietapp

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.material3.LocalTextStyle
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import net.whiteravens.dietapp.ui.components.NameAndTrail
import net.whiteravens.dietapp.ui.components.Text as AppText
import net.whiteravens.dietapp.ui.theme.DietAppTheme
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * A row of a name and what follows it, such as a row of the pantry or of a shopping list: on one line while the name
 * keeps its longest word whole, the rest under the name where it would not, as with a large font on a phone.
 */
@RunWith(AndroidJUnit4::class)
class NameAndTrailTest {
    @get:Rule
    val compose = createComposeRule()

    private fun shown(width: Dp, fontScale: Float) {
        compose.setContent {
            CompositionLocalProvider(LocalDensity provides Density(LocalDensity.current.density, fontScale)) {
                DietAppTheme {
                    Box(Modifier.width(width)) {
                        NameAndTrail(name = { Text("Natka pietruszki", Modifier.testTag("name")) }) {
                            Text("1 sztuka (110 g)", Modifier.testTag("trail"))
                        }
                    }
                }
            }
        }
    }

    @Test
    fun aNameAndWhatFollowsItShareALineWhereTheNameKeepsItsWordsWhole() {
        shown(360.dp, 1f)

        val name = compose.onNodeWithTag("name").getUnclippedBoundsInRoot()
        val trail = compose.onNodeWithTag("trail").getUnclippedBoundsInRoot()
        assertTrue("beside the name: $name, $trail", trail.left >= name.right && trail.top < name.bottom)
    }

    @Test
    fun whatFollowsGoesUnderTheNameWhereTheNameWouldBreakAWord() {
        shown(240.dp, 2f)

        val name = compose.onNodeWithTag("name").getUnclippedBoundsInRoot()
        val trail = compose.onNodeWithTag("trail").getUnclippedBoundsInRoot()
        assertTrue("under the name: $name, $trail", trail.top >= name.bottom)
        // The name has the line to itself, and holds a whole word on a line: not a letter or two, as it did squeezed.
        assertTrue("words whole: $name", name.right - name.left > 100.dp)
    }

    @Test
    fun aNameLetGoBesideWhatFollowsItStandsStill() {
        // Held together, "kupione na wagę 1000 g" is a little wider than the whole line, and is let go between its words;
        // its longest word then fits the room beside the amount, and the narrower room keeps it let go. Held again there,
        // it would take the whole line once more and be let go again without end, as in a shopping list at a large font.
        val held = "kupione\u00A0na\u00A0wagę\u00A01000\u00A0g"
        compose.setContent {
            DietAppTheme {
                val whole = rememberTextMeasurer().measure(held, LocalTextStyle.current).size.width
                Box(Modifier.width(with(LocalDensity.current) { whole.toDp() } - 10.dp)) {
                    NameAndTrail(name = { AppText(held, Modifier.testTag("name")) }) {
                        Text("240 g", Modifier.testTag("trail"))
                    }
                }
            }
        }
        compose.waitForIdle()

        val name = compose.onNodeWithTag("name").getUnclippedBoundsInRoot()
        val trail = compose.onNodeWithTag("trail").getUnclippedBoundsInRoot()
        assertTrue("beside the name: $name, $trail", trail.left >= name.right && trail.top < name.bottom)
    }
}
