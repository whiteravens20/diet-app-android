// Copyright (C) 2026 White Ravens. AGPL-3.0-only with an additional term; see LICENSE and NOTICE.

package net.whiteravens.dietapp

import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performTouchInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeoutOrNull
import net.whiteravens.dietapp.testing.text
import net.whiteravens.dietapp.testing.waitForText
import net.whiteravens.dietapp.ui.common.Press
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** The application's own window hears of a finger wherever it goes down, so that what is read waits for its press ([Press]). */
@RunWith(AndroidJUnit4::class)
class AppHearsPressesTest {
    @get:Rule
    val screen = createAndroidComposeRule<MainActivity>()

    /** Whether nothing is pressed, looked at for a quarter of a second. */
    private fun over(): Boolean = runBlocking { withTimeoutOrNull(250) { Press.over() } != null }

    @Test
    fun aFingerOnTheFirstScreenIsAPressUntilItIsLifted() {
        screen.waitForText(text(R.string.auth_sign_in_title))
        assertTrue("a press before any", over())

        screen.onRoot().performTouchInput { down(topCenter) }
        assertFalse("the finger was not heard", over())

        screen.onRoot().performTouchInput { up() }
        assertTrue("the press never ended", over())
    }
}
