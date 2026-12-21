// Copyright (C) 2026 White Ravens. AGPL-3.0-only with an additional term; see LICENSE and NOTICE.

package net.whiteravens.dietapp

import androidx.compose.foundation.layout.Box
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performScrollTo
import androidx.test.ext.junit.runners.AndroidJUnit4
import net.whiteravens.dietapp.ui.components.menuScroll
import net.whiteravens.dietapp.ui.theme.DietAppTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** A menu longer than the window, as a large font makes one, opens at its first item each time it opens. */
@RunWith(AndroidJUnit4::class)
class MenuScrollTest {
    @get:Rule
    val compose = createComposeRule()

    private var open by mutableStateOf(false)

    @Test
    fun aLongMenuOpenedAgainStandsAtItsFirstItemNotWhereItWasLastScrolledTo() {
        compose.setContent {
            DietAppTheme {
                Surface {
                    Box {
                        DropdownMenu(expanded = open, onDismissRequest = { open = false }, scrollState = menuScroll(open)) {
                            (1..40).forEach { item -> DropdownMenuItem(text = { Text("Item $item") }, onClick = { open = false }) }
                        }
                    }
                }
            }
        }
        open = true
        compose.waitForIdle()
        compose.onNodeWithText("Item 40").performScrollTo().assertIsDisplayed()
        open = false
        compose.waitForIdle()

        open = true
        compose.waitForIdle()
        compose.onNodeWithText("Item 1").assertIsDisplayed()
    }
}
