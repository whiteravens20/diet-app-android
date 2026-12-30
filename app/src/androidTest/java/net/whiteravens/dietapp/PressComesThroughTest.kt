// Copyright (C) 2026 White Ravens. AGPL-3.0-only with an additional term; see LICENSE and NOTICE.

package net.whiteravens.dietapp

import android.os.SystemClock
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import net.whiteravens.dietapp.ui.common.Press
import net.whiteravens.dietapp.ui.common.hearsPresses
import net.whiteravens.dietapp.ui.components.AlertDialog
import net.whiteravens.dietapp.ui.components.DropdownMenu
import net.whiteravens.dietapp.ui.components.ScreenDialog
import net.whiteravens.dietapp.ui.theme.DietAppTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * A press of a button comes through though something read comes in the middle of it that would move the button away from
 * under the finger, which never holds quite still: what comes waits until the finger is lifted ([Press]), on a screen and
 * in a window over it. It does not wait for a finger that scrolls.
 */
@RunWith(AndroidJUnit4::class)
class PressComesThroughTest {
    @get:Rule
    val compose = createComposeRule()

    private var there by mutableStateOf(false)
    private var presses = 0
    private val button get() = compose.onNodeWithTag("button")

    /** What is read comes now, handed over as the application's client hands it over. */
    private fun comes() {
        CoroutineScope(Dispatchers.Main).launch {
            Press.over()
            there = true
        }
        SystemClock.sleep(300)
        compose.waitForIdle()
    }

    /** A button under what is read, which is taller than the button once it is there. */
    @Composable
    private fun UnderWhatIsRead() {
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
            if (there) Spacer(Modifier.height(100.dp))
            Button(onClick = { presses++ }, modifier = Modifier.testTag("button")) { Text("Press") }
            Spacer(Modifier.height(2_000.dp))
        }
    }

    private fun aPressInTheMiddleOfWhichItComes() {
        button.performTouchInput { down(center) }
        comes()
        assertFalse("it came under the finger", there)
        button.performTouchInput {
            moveBy(Offset(1f, 0f))
            up()
        }
        compose.waitUntil(2_000) { there }
        assertEquals(1, presses)
    }

    @Test
    fun onAScreen() {
        compose.setContent { DietAppTheme { Surface(Modifier.fillMaxSize().hearsPresses()) { UnderWhatIsRead() } } }

        aPressInTheMiddleOfWhichItComes()
    }

    @Test
    fun inAWindowOverIt() {
        compose.setContent { DietAppTheme { ScreenDialog({}) { UnderWhatIsRead() } } }

        aPressInTheMiddleOfWhichItComes()
    }

    @Test
    fun inAWindowWithAQuestion() {
        compose.setContent { DietAppTheme { AlertDialog(onDismissRequest = {}, confirmButton = {}, text = { UnderWhatIsRead() }) } }

        aPressInTheMiddleOfWhichItComes()
    }

    @Test
    fun inAMenu() {
        compose.setContent {
            DietAppTheme {
                Box {
                    DropdownMenu(expanded = true, onDismissRequest = {}) {
                        if (there) Spacer(Modifier.height(100.dp))
                        Button(onClick = { presses++ }, modifier = Modifier.testTag("button")) { Text("Press") }
                    }
                }
            }
        }

        aPressInTheMiddleOfWhichItComes()
    }

    @Test
    fun aFingerThatScrollsHoldsNothingBack() {
        compose.setContent { DietAppTheme { Surface(Modifier.fillMaxSize().hearsPresses()) { UnderWhatIsRead() } } }

        button.performTouchInput {
            down(center)
            moveBy(Offset(0f, 300f))
        }
        comes()
        compose.waitUntil(2_000) { there }
        button.performTouchInput { up() }
    }
}
