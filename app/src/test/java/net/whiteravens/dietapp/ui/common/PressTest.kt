// Copyright (C) 2026 White Ravens. AGPL-3.0-only with an additional term; see LICENSE and NOTICE.

package net.whiteravens.dietapp.ui.common

import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** When what may move the screen is let through: once the press under way is over. */
@OptIn(ExperimentalCoroutinesApi::class)
class PressTest {
    @After
    fun letGo() = Press.ended()

    @Test
    fun `where nothing is pressed it is over at once`() = runTest {
        val waiting = launch { Press.over() }
        runCurrent()
        assertTrue(waiting.isCompleted)
    }

    @Test
    fun `a press is over as the finger is lifted`() = runTest {
        Press.began()
        val waiting = launch { Press.over() }
        advanceTimeBy(500)
        assertFalse(waiting.isCompleted)

        Press.ended()
        runCurrent()
        assertTrue(waiting.isCompleted)
    }

    @Test
    fun `a finger that stays down is waited for a second and no longer`() = runTest {
        Press.began()
        val waiting = launch { Press.over() }
        // The second is counted from the press, by a clock of its own, which has gone on a little by now.
        advanceTimeBy(Press.LONGEST_MILLIS - 100)
        assertFalse(waiting.isCompleted)

        advanceTimeBy(200)
        assertTrue(waiting.isCompleted)
    }
}
