// Copyright (C) 2026 White Ravens. AGPL-3.0-only with an additional term; see LICENSE and NOTICE.

package net.whiteravens.dietapp

import org.junit.Assert.assertEquals
import org.junit.Test
import java.io.File

/**
 * A window hears of its own touches alone, so each window over the application's own has to say itself when it is
 * pressed (`hearsPresses`): what is read while it is open would else move its buttons away under the finger. The app's
 * own `AlertDialog` and `DropdownMenu` (`ui/components/Windows.kt`) say it for whoever opens them; a window or a menu of
 * the library's own says it where it is opened.
 */
class WindowsHearPressesTest {
    /** The library's windows and menus by the name each is imported under. */
    private val imported = Regex("""^import androidx\.compose\.\S*\.(\w*(?:Dialog|BottomSheet|DropdownMenu|Popup|PopupMenu))(?: as (\w+))?$""", RegexOption.MULTILINE)

    /** The windows of [code] that say nothing of a press, as `name:line`. */
    private fun silent(name: String, code: String): List<String> =
        imported.findAll(code)
            .map { it.groupValues[2].ifEmpty { it.groupValues[1] } }
            .flatMap { Regex("""(?<![\w.])$it\s*\(""").findAll(code) }
            .filterNot { "hearsPresses(" in callFrom(code, it.range.last) }
            .map { "$name:${code.take(it.range.first).count { sign -> sign == '\n' } + 1}" }
            .toList()

    /** A call from its opening parenthesis at [from] to its end, with the block that follows it. */
    private fun callFrom(code: String, from: Int): String {
        val after = endOf(code, from, '(', ')')
        val block = code.indexOfFirst(after) { !it.isWhitespace() }
        return code.substring(from, if (block < code.length && code[block] == '{') endOf(code, block, '{', '}') else after)
    }

    private inline fun String.indexOfFirst(from: Int, isOne: (Char) -> Boolean): Int {
        var at = from
        while (at < length && !isOne(this[at])) at++
        return at
    }

    /** Where what opens at [from] is closed. */
    private fun endOf(code: String, from: Int, opens: Char, closes: Char): Int {
        var at = from
        var depth = 0
        do {
            when (code[at]) {
                opens -> depth++
                closes -> depth--
            }
            at++
        } while (at < code.length && depth > 0)
        return at
    }

    @Test
    fun `every window over the application's own says when it is pressed`() {
        val silent = File("src/main/java").walkTopDown()
            .filter { it.extension == "kt" }
            .sortedBy { it.path }
            .flatMap { silent(it.name, it.readText()) }
            .toList()
        assertEquals(emptyList<String>(), silent)
    }

    @Test
    fun `finds a window that says nothing, and none that says it of itself or of what it holds`() {
        val material = "import androidx.compose.material3.AlertDialog\n"
        assertEquals(listOf("A.kt:2"), silent("A.kt", material + "AlertDialog(\n onDismissRequest = a,\n text = { Text(\"A\") },\n)\nColumn(Modifier.hearsPresses()) {}"))
        assertEquals(emptyList<String>(), silent("A.kt", material + "AlertDialog(onDismissRequest = a, modifier = Modifier.hearsPresses())"))
        assertEquals(listOf("A.kt:2"), silent("A.kt", "import androidx.compose.material3.DropdownMenu as Menu\nMenu(expanded = a, onDismissRequest = b) {}"))
        assertEquals(emptyList<String>(), silent("A.kt", "import androidx.compose.ui.window.Dialog\nDialog(onDismissRequest = a) {\n Surface(Modifier.hearsPresses()) { b() }\n}"))
        // The app's own say it themselves.
        assertEquals(emptyList<String>(), silent("A.kt", "import net.whiteravens.dietapp.ui.components.AlertDialog\nAlertDialog(onDismissRequest = a)"))
    }
}
