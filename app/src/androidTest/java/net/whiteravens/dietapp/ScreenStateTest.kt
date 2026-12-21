// Copyright (C) 2026 White Ravens. AGPL-3.0-only with an additional term; see LICENSE and NOTICE.

package net.whiteravens.dietapp

import android.os.Looper
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.assertWidthIsEqualTo
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.test.ext.junit.runners.AndroidJUnit4
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.runBlocking
import net.whiteravens.dietapp.ui.common.asScreenState
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.util.Collections

/**
 * The state of the app's data as a screen reads it ([asScreenState]): a value written on a worker's thread comes to the
 * screen on the main thread, where it is composed and laid out, as Compose requires.
 */
@RunWith(AndroidJUnit4::class)
class ScreenStateTest {
    @get:Rule
    val compose = createComposeRule()

    @Test
    fun aValueWrittenOnAWorkersThreadIsComposedOnTheMainThread() {
        val data = MutableStateFlow(0)
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
        val shown = data.asScreenState(scope)
        val composedOn = Collections.synchronizedSet(mutableSetOf<String>())
        val receivedOn = Collections.synchronizedSet(mutableSetOf<String>())
        try {
            compose.setContent {
                val value by shown.collectAsStateWithLifecycle()
                composedOn += Thread.currentThread().name
                // Read in the composition's own coroutine, as a screen's collecting of its state is: woken on the thread
                // the value comes on, which a value written on a worker's thread would make that thread.
                LaunchedEffect(shown) { shown.collect { receivedOn += Thread.currentThread().name } }
                // A size of its own for each value: a new value changes what is laid out, not a text alone.
                Box(Modifier.size((20 + value).dp).testTag("box"))
            }
            compose.waitForIdle()

            runBlocking(Dispatchers.Default) {
                for (each in 1..20) {
                    data.value = each
                    delay(20)
                }
            }

            compose.onNodeWithTag("box").assertWidthIsEqualTo(40.dp)
            val main = Looper.getMainLooper().thread.name
            assertEquals(setOf(main), receivedOn.toSet())
            assertEquals(setOf(main), composedOn.toSet())
        } finally {
            scope.cancel()
        }
    }
}
