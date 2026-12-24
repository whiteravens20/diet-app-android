// Copyright (C) 2026 White Ravens. AGPL-3.0-only with an additional term; see LICENSE and NOTICE.

package net.whiteravens.dietapp

import androidx.compose.foundation.layout.Column
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.test.ext.junit.runners.AndroidJUnit4
import net.whiteravens.dietapp.ui.components.ErrorBanner
import net.whiteravens.dietapp.ui.components.TIMES_TOLD
import net.whiteravens.dietapp.ui.components.TOLD_AFTER_MS
import net.whiteravens.dietapp.ui.components.Text
import net.whiteravens.dietapp.ui.components.saidAsItChanges
import net.whiteravens.dietapp.ui.components.saidByItself
import net.whiteravens.dietapp.ui.theme.DietAppTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * What a screen reader says by itself: a region it was told has changed. Compose tells it so of a region whose own
 * properties are other than when it looked last, a tenth of a second before, and not of one that has just come, nor of
 * one whose text alone changed. So the count each region carries goes up once it was there to be seen, and once more a
 * moment after its words changed.
 */
@RunWith(AndroidJUnit4::class)
class SaidByItselfTest {
    @get:Rule
    val screen = createComposeRule()

    private var said by mutableStateOf<String?>(null)
    private val region = SemanticsMatcher.keyIsDefined(TIMES_TOLD)
    private val told: Int get() = screen.onNode(region).fetchSemanticsNode().config[TIMES_TOLD]

    /** Shows [content] with the clock standing: each test moves it on itself. */
    private fun show(content: @Composable () -> Unit) {
        screen.mainClock.autoAdvance = false
        screen.setContent { DietAppTheme { Surface { Column { content() } } } }
        screen.mainClock.advanceTimeByFrame()
    }

    private fun say(words: String) {
        said = words
        screen.mainClock.advanceTimeByFrame()
    }

    private fun aMomentLater() = screen.mainClock.advanceTimeBy(TOLD_AFTER_MS + 50)

    @Test
    fun whatComesIsToldOfOnceItWasThereToBeSeenAndAgainAsItsWordsChange() {
        show { said?.let { Text(it, Modifier.saidByItself(it)) } }
        say("Removed: Milk.")
        assertEquals("there, and not told of yet", 0, told)
        assertEquals(LiveRegionMode.Polite, screen.onNodeWithText("Removed: Milk.").fetchSemanticsNode().config[SemanticsProperties.LiveRegion])
        aMomentLater()
        assertEquals(1, told)
        say("Removed: Eggs.")
        assertEquals(1, told)
        aMomentLater()
        assertEquals(2, told)
        aMomentLater()
        assertEquals("nothing changed since", 2, told)
    }

    @Test
    fun anErrorIsToldOfAsItComesAndOneThatStandsThereIsNot() {
        show {
            said?.let { ErrorBanner(it) }
            ErrorBanner("One meal holds what the profile rules out.", news = false)
        }
        assertNull(screen.onNodeWithText("One meal holds what the profile rules out.").fetchSemanticsNode().config.getOrNull(TIMES_TOLD))
        say("Wrong email or password.")
        aMomentLater()
        assertEquals(1, told)
    }

    @Test
    fun whatStandsOnTheScreenFromItsStartIsToldOfOnlyAsItChanges() {
        said = "Sum: 90%"
        show { Text(said.orEmpty(), Modifier.saidAsItChanges(said)) }
        aMomentLater()
        assertEquals("not as the screen opens", 0, told)
        assertNull("nor as it is laid out again", screen.onNode(region).fetchSemanticsNode().config.getOrNull(SemanticsProperties.LiveRegion))
        say("Sum: 100%")
        aMomentLater()
        assertEquals(1, told)
        assertEquals(LiveRegionMode.Polite, screen.onNode(region).fetchSemanticsNode().config[SemanticsProperties.LiveRegion])
    }

    @Test
    fun aNumberIsToldOfOnceWhenItsTypingStops() {
        show { Text(said.orEmpty(), Modifier.saidAsItChanges(said)) }
        for (typed in listOf("1", "15", "150", "1500")) {
            say(typed)
            screen.mainClock.advanceTimeBy(TOLD_AFTER_MS / 3)
        }
        assertEquals(0, told)
        aMomentLater()
        assertEquals(1, told)
    }
}
