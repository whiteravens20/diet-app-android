// Copyright (C) 2026 White Ravens. AGPL-3.0-only with an additional term; see LICENSE and NOTICE.

package net.whiteravens.dietapp

import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.test.ext.junit.runners.AndroidJUnit4
import net.whiteravens.dietapp.testing.pressBack
import net.whiteravens.dietapp.ui.components.ScreenDialog
import net.whiteravens.dietapp.ui.theme.DietAppTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** A window over the whole screen, and the way back out of it. */
@RunWith(AndroidJUnit4::class)
class ScreenDialogTest {
    @get:Rule
    val compose = createComposeRule()

    @Test
    fun aWindowIsNotPutAwayWhileAChangeItAskedForIsOnItsWay() {
        var holds by mutableStateOf(true)
        var closed = 0
        compose.setContent {
            DietAppTheme { ScreenDialog({ closed += 1 }, holds = holds) { Text("The window") } }
        }
        compose.onNodeWithText("The window").assertExists()

        compose.pressBack()
        compose.waitForIdle()
        assertEquals(0, closed)

        holds = false
        compose.waitForIdle()
        compose.pressBack()
        compose.waitForIdle()
        assertEquals(1, closed)
    }
}
