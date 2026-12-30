// Copyright (C) 2026 White Ravens. AGPL-3.0-only with an additional term; see LICENSE and NOTICE.

package net.whiteravens.dietapp.ui.common

import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeoutOrNull
import org.junit.After
import org.junit.Assert.assertNotNull
import org.junit.Test

/** A finger that rests on the screen, such as the thumb of the hand that holds the phone. */
class RestingFingerTest {
    @After
    fun letGo() = Press.ended()

    @Test
    fun `presses nothing after a second, and holds back nothing that comes later`() {
        Press.began()
        Thread.sleep(Press.LONGEST_MILLIS + 100)

        assertNotNull("what was read waited for a finger that presses nothing", runBlocking { withTimeoutOrNull(250) { Press.over() } })
    }
}
