// Copyright (C) 2026 White Ravens. AGPL-3.0-only with an additional term; see LICENSE and NOTICE.

package net.whiteravens.dietapp.ui.components

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * Every screen is laid out once. Compose's layouts that look ahead, the one for shared elements among them, measure all
 * they hold twice, for where it is going and for where it is, and there is no way to keep a part of it out: a component
 * that starts or writes something while it is measured then does so for two sizes in turn, over and over. What grows from
 * one screen into another is drawn by the app itself (`Growing.kt`).
 */
class LaidOutOnceTest {
    private val looksAhead = Regex("""^import androidx\.compose\..*(SharedTransition|Lookahead|animateBounds|approachLayout)""", RegexOption.MULTILINE)

    @Test
    fun `no code of the app uses a layout that looks ahead`() {
        val users = File("src/main/java").walkTopDown()
            .filter { it.extension == "kt" && looksAhead.containsMatchIn(it.readText()) }
            .map { it.name }
            .toList()
        assertEquals(emptyList<String>(), users)
    }

    @Test
    fun `finds the layouts that look ahead by what a file imports`() {
        assertTrue(looksAhead.containsMatchIn("package a\n\nimport androidx.compose.animation.SharedTransitionLayout\n"))
        assertTrue(looksAhead.containsMatchIn("import androidx.compose.ui.layout.LookaheadScope"))
        assertFalse(looksAhead.containsMatchIn("import androidx.compose.animation.AnimatedVisibility\n// SharedTransitionLayout"))
    }
}
