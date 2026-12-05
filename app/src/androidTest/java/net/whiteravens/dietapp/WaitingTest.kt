// Copyright (C) 2026 White Ravens. AGPL-3.0-only with an additional term; see LICENSE and NOTICE.

package net.whiteravens.dietapp

import android.os.SystemClock
import androidx.compose.ui.test.isRoot
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.lifecycle.Lifecycle
import androidx.test.ext.junit.runners.AndroidJUnit4
import net.whiteravens.dietapp.testing.Instance
import net.whiteravens.dietapp.testing.startSignedIn
import net.whiteravens.dietapp.testing.text
import net.whiteravens.dietapp.testing.waitForText
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import kotlin.concurrent.thread

/**
 * The tests' own waiting, through a moment when another activity stands in front of the application, as the one a tap
 * on a notification goes through does: the application's screen is paused, Compose reads no hierarchy of it, and a
 * wait takes that as not yet.
 */
@RunWith(AndroidJUnit4::class)
class WaitingTest {
    @get:Rule
    val screen = createAndroidComposeRule<MainActivity>()

    @Test
    fun aWaitGoesOnWhileAnotherActivityStandsInFrontAndEndsOnceTheApplicationIsBack() {
        screen.startSignedIn(Instance.newAccount())
        screen.activityRule.scenario.moveToState(Lifecycle.State.STARTED)
        assertTrue(
            "the paused screen can still be read",
            screen.onAllNodes(isRoot()).fetchSemanticsNodes(atLeastOneRootRequired = false).isEmpty(),
        )
        // It comes back later than the two seconds Compose waits for a screen before its reading says there is none,
        // while the test waits for what it shows.
        val back = thread {
            SystemClock.sleep(3_000)
            screen.activityRule.scenario.moveToState(Lifecycle.State.RESUMED)
        }
        screen.waitForText(text(R.string.tab_dashboard))
        back.join()
    }
}
