// Copyright (C) 2026 White Ravens. AGPL-3.0-only with an additional term; see LICENSE and NOTICE.

package net.whiteravens.dietapp

import android.os.Build
import android.os.SystemClock
import android.view.InputDevice
import android.view.MotionEvent
import android.view.View
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import net.whiteravens.dietapp.testing.hasShownText
import net.whiteravens.dietapp.testing.keepScreenshot
import net.whiteravens.dietapp.testing.text
import net.whiteravens.dietapp.ui.components.GuardedCard
import net.whiteravens.dietapp.ui.theme.DietAppTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * The card of a form that signs somebody in or removes an account takes no press while another application's window lies
 * over the place pressed, which the system says of the press and, before Android 12, lets through; and says why.
 */
@RunWith(AndroidJUnit4::class)
class GuardedCardTest {
    @get:Rule
    val screen = createComposeRule()

    @Test
    fun aPressThroughAnotherAppsWindowReachesNothingAndTheCardSaysWhy() {
        var signedIn = 0
        lateinit var window: View
        screen.setContent {
            val view = LocalView.current
            SideEffect { window = view.rootView }
            DietAppTheme {
                Surface {
                    Column(Modifier.padding(16.dp)) {
                        GuardedCard(sdk = Build.VERSION_CODES.Q) { Button(onClick = { signedIn++ }) { Text("Sign in") } }
                    }
                }
            }
        }
        val button = screen.onNodeWithText("Sign in")
        fun press(covered: Boolean) {
            val at = button.fetchSemanticsNode().boundsInWindow.center
            val began = SystemClock.uptimeMillis()
            // As a finger does it, never quite still, with the screen drawn between its coming down and its going up.
            for (action in listOf(MotionEvent.ACTION_DOWN, MotionEvent.ACTION_MOVE, MotionEvent.ACTION_UP)) {
                screen.runOnUiThread { window.touch(action, at, covered, began) }
                screen.waitForIdle()
            }
        }

        press(covered = false)
        assertEquals(1, signedIn)
        screen.onNode(hasShownText(text(R.string.covered_by_another))).assertDoesNotExist()

        press(covered = true)
        assertEquals("the press under another window", 1, signedIn)
        screen.onNode(hasShownText(text(R.string.covered_by_another))).assertIsDisplayed()
        screen.keepScreenshot("guarded-card-under-another-window")

        // What a screen reader does is no touch: it goes through whatever lies over the screen.
        button.performSemanticsAction(SemanticsActions.OnClick)
        screen.waitForIdle()
        assertEquals(2, signedIn)

        // The other window gone, the next press works, and the word on it goes.
        press(covered = false)
        assertEquals(3, signedIn)
        screen.onNode(hasShownText(text(R.string.covered_by_another))).assertDoesNotExist()
    }
}

/** A finger down and up at [at]; [covered], where another application's window lies over the place. */
internal fun View.press(at: Offset, covered: Boolean) {
    val began = SystemClock.uptimeMillis()
    touch(MotionEvent.ACTION_DOWN, at, covered, began)
    touch(MotionEvent.ACTION_UP, at, covered, began)
}

/** One [action] of a finger at [at], as the system hands it to a window, of a press that [began] then. */
internal fun View.touch(action: Int, at: Offset, covered: Boolean, began: Long) {
    val finger = arrayOf(MotionEvent.PointerProperties().apply { id = 0; toolType = MotionEvent.TOOL_TYPE_FINGER })
    val place = arrayOf(MotionEvent.PointerCoords().apply { x = at.x; y = at.y; pressure = 1f; size = 1f })
    val flags = if (covered) MotionEvent.FLAG_WINDOW_IS_OBSCURED else 0
    val event = MotionEvent.obtain(began, SystemClock.uptimeMillis(), action, 1, finger, place, 0, 0, 1f, 1f, 0, 0, InputDevice.SOURCE_TOUCHSCREEN, flags)
    dispatchTouchEvent(event)
    event.recycle()
}
