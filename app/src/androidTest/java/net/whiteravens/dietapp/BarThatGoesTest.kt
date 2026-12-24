// Copyright (C) 2026 White Ravens. AGPL-3.0-only with an additional term; see LICENSE and NOTICE.

package net.whiteravens.dietapp

import androidx.compose.foundation.layout.height
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.ui.Modifier
import androidx.compose.ui.MotionDurationScale
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasScrollToNodeAction
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import net.whiteravens.dietapp.ui.components.AppScreen
import net.whiteravens.dietapp.ui.components.Text
import net.whiteravens.dietapp.ui.theme.DietAppTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** A screen whose bar goes as it is read on, on a phone with its animations off, where a scroll comes in one step. */
@RunWith(AndroidJUnit4::class)
class BarThatGoesTest {
    private val still = object : MotionDurationScale {
        override val scaleFactor = 0f
    }

    @get:Rule
    val screen = createComposeRule(still)

    @Test
    fun aScrollToTheNextPageTakesTheBarAwayAndTheListOn() {
        screen.setContent {
            DietAppTheme {
                AppScreen(title = "Tomato soup", pinned = false) {
                    LazyColumn { items(LINES) { Text("Line $it", Modifier.height(48.dp)) } }
                }
            }
        }
        val list = screen.onNode(hasScrollToNodeAction())
        screen.onNodeWithText("Line 0").assertIsDisplayed()

        // As a screen reader asks for the next page: by what is in sight of the list.
        val page = list.fetchSemanticsNode().size.height.toFloat()
        list.performSemanticsAction(SemanticsActions.ScrollBy) { scroll -> scroll(0f, page) }

        // The list that stayed where it was would be taken for read to its end.
        screen.onNodeWithText("Line 0").assertDoesNotExist()
    }

    private companion object {
        const val LINES = 100
    }
}
