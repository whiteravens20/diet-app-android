// Copyright (C) 2026 White Ravens. AGPL-3.0-only with an additional term; see LICENSE and NOTICE.

package net.whiteravens.dietapp

import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.assertLeftPositionInRootIsEqualTo
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import net.whiteravens.dietapp.ui.navigation.BesideWhatIsSeen
import net.whiteravens.dietapp.ui.navigation.Shell
import net.whiteravens.dietapp.ui.navigation.Taken
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** The window's parts: the tabs, the notice at its bottom and the screens. */
@RunWith(AndroidJUnit4::class)
class ShellTest {
    @get:Rule
    val compose = createComposeRule()

    /** What a keyboard has gone through so far. */
    private val through = mutableListOf<String>()

    @Composable
    private fun Stop(name: String, modifier: Modifier = Modifier) {
        Box(modifier.size(40.dp).onFocusChanged { if (it.isFocused) through += name }.focusable())
    }

    /** What had the keyboard goes away with its screen, as a recipe gone back from does: the next key begins anew. */
    @Test
    fun aKeyboardGoesThroughTheScreenTheNoticeAndTheBarAndThroughARailBeforeThem() {
        var wide by mutableStateOf(false)
        var there by mutableStateOf(false)
        val before = FocusRequester()
        compose.setContent {
            Shell(wide, tabs = { Stop("tabs") }, notice = { Stop("notice") }) {
                Column {
                    Stop("screen")
                    if (there) Stop("before", Modifier.focusRequester(before))
                }
            }
        }
        listOf(false to listOf("screen", "notice", "tabs"), true to listOf("tabs", "screen", "notice")).forEach { (rail, read) ->
            wide = rail
            there = true
            compose.runOnIdle { before.requestFocus() }
            compose.runOnIdle {
                assertEquals("What has the keyboard first", "before", through.last())
                there = false
            }
            compose.runOnIdle { through.clear() }
            repeat(read.size) { compose.onRoot().performKeyInput { pressKey(Key.Tab) } }
            compose.runOnIdle { assertEquals(if (rail) "With a rail" else "With a bar", read, through) }
        }
    }

    @Test
    fun aNoticeStandsBesideAsMuchOfTheRailAsIsSeenAndTheScreenIsLaidOutOnce() {
        val rail = Taken()
        var seen by mutableFloatStateOf(1f)
        var laidOut = 0
        compose.setContent {
            Shell(
                wide = true,
                tabs = { Box(Modifier.size(80.dp).onSizeChanged { rail.atStart = it.width }) },
                notice = {
                    Box(Modifier.windowInsetsPadding(BesideWhatIsSeen(WindowInsets(), rail) { seen }).testTag("notice").fillMaxWidth().height(40.dp))
                },
            ) {
                Box(Modifier.windowInsetsPadding(rail)) {
                    Box(
                        Modifier.testTag("screen").fillMaxSize().layout { inside, room ->
                            laidOut++
                            inside.measure(room).run { layout(width, height) { place(0, 0) } }
                        },
                    )
                }
            }
        }
        listOf(1f to 80.dp, 0.5f to 40.dp, 0f to 0.dp, 1f to 80.dp).forEach { (share, start) ->
            seen = share
            compose.waitForIdle()
            compose.onNodeWithTag("notice").assertLeftPositionInRootIsEqualTo(start)
            compose.onNodeWithTag("screen").assertLeftPositionInRootIsEqualTo(80.dp)
        }
        assertEquals("How many times the screen was laid out", 1, laidOut)
    }
}
