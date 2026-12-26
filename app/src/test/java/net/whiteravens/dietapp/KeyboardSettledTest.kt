// Copyright (C) 2026 White Ravens. AGPL-3.0-only with an additional term; see LICENSE and NOTICE.

package net.whiteravens.dietapp

import org.junit.Assert.assertEquals
import org.junit.Test
import java.io.File

/**
 * Typing calls the keyboard, which comes up to a second and a half later and moves what stands in the window. What a journey presses before then was
 * worked out where it no longer is, and nothing is pressed: on Android 17 such a journey fails once in many runs. So between typing and pressing a
 * journey waits for the keyboard (`awaitTheKeyboard`), or puts it away (`putKeyboardAway`).
 */
class KeyboardSettledTest {
    private val typing = """\.performText(?:Input|Replacement)\("""
    private val settling = """\b(?:awaitTheKeyboard|putKeyboardAway|closeSoftKeyboard|pressBack|performImeAction|performKeyInput)\("""
    private val pressing = """\.(?:performClick|pressInSight|performTouchInput|pressTheBackArrow|openTab)\(|\bclickFirst\("""

    /** A journey's own `press`, which puts the keyboard away before it presses, and its own `type`, which waits for nothing. */
    private val pressThatSettles = Regex("""fun press\([^)]*\) \{\s*\w+\.putKeyboardAway\(\)""")
    private val typeThatWaitsForNothing = Regex("""fun type\([^)]*\)[^\n]*performText""")

    /** The presses in [code] that follow typing in the same function with nothing between the two that settles the keyboard. */
    private fun hasty(code: String): List<String> {
        val own = "(?<![.\\w])(?<!fun )"
        val settlesByPress = pressThatSettles.containsMatchIn(code)
        val types = Regex(if (typeThatWaitsForNothing.containsMatchIn(code)) "$typing|${own}type\\(" else typing)
        val settles = Regex(if (settlesByPress) "$settling|${own}press\\(" else settling)
        val presses = Regex(if (settlesByPress) pressing else "$pressing|${own}press\\(")
        val found = mutableListOf<String>()
        var typed = false
        code.lines().forEach { line ->
            if (Regex("""\bfun """).containsMatchIn(line)) typed = false
            if (typed && presses.containsMatchIn(line) && !settles.containsMatchIn(line) && !types.containsMatchIn(line)) {
                found += line.trim()
                typed = false
            }
            if (types.containsMatchIn(line) && "fun " !in line) typed = true
            if (settles.containsMatchIn(line)) typed = false
        }
        return found
    }

    @Test
    fun `a journey that types settles the keyboard before it presses`() {
        val journeys = File("src/androidTest/java").walkTopDown().filter { it.extension == "kt" }.toList()
        assertEquals(true, journeys.size > 50)
        assertEquals(emptyList<String>(), journeys.flatMap { file -> hasty(file.readText()).map { "${file.name}: $it" } })
    }

    @Test
    fun `finds a press that comes right after typing, by a journey's own helpers too`() {
        val press = """screen.onNode(save).performClick()"""
        assertEquals(listOf(press), hasty("""
            fun a() {
                screen.onNode(field).performTextInput("250")
                $press
            }
        """))
        assertEquals(listOf(press), hasty("""
            private fun type(label: String, value: String) = screen.onNodeWithText(label).performTextInput(value)
            fun a() {
                type("Age", "31")
                $press
            }
        """))
        assertEquals(listOf("press(save)"), hasty("""
            private fun press(button: SemanticsMatcher) {
                screen.onNode(button).performClick()
            }
            fun a() {
                screen.onNode(field).performTextInput("250")
                press(save)
            }
        """))
        assertEquals(emptyList<String>(), hasty("""
            private fun press(label: String) {
                screen.putKeyboardAway()
                screen.onNodeWithText(label).performClick()
            }
            fun a() {
                screen.onNode(field).performTextInput("250")
                screen.awaitTheKeyboard()
                $press
                screen.onNode(field).performTextReplacement("13")
                press("Save")
            }
            fun b() {
                $press
            }
        """))
    }
}
