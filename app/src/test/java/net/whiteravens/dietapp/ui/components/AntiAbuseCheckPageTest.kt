// Copyright (C) 2026 White Ravens. AGPL-3.0-only with an additional term; see LICENSE and NOTICE.

package net.whiteravens.dietapp.ui.components

import androidx.compose.ui.unit.dp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** The page of the anti-abuse check asks Cloudflare for a widget that fits the dialog. */
class AntiAbuseCheckPageTest {
    @Test
    fun `the widget as wide as its place where that is 300 dp or more, the compact one where it is narrower`() {
        assertEquals(CheckSize.FLEXIBLE, checkSizeFor(300.dp))
        assertEquals(CheckSize.FLEXIBLE, checkSizeFor(331.dp))
        assertEquals(CheckSize.COMPACT, checkSizeFor(299.dp))
        // The place a dialog of the platform's width left on a phone 411 dp wide.
        assertEquals(CheckSize.COMPACT, checkSizeFor(272.dp))
    }

    @Test
    fun `the page asks for the widget of the size chosen, with the site key as a string`() {
        val compact = checkPage("1x00000000000000000000AA", CheckSize.COMPACT)
        assertTrue(compact, compact.contains("""sitekey: "1x00000000000000000000AA","""))
        assertTrue(compact, compact.contains("""size: "compact","""))
        // A key is written into the script as a string, a quote in it escaped.
        val quoted = checkPage("""a"b""", CheckSize.FLEXIBLE)
        assertTrue(quoted, quoted.contains("""sitekey: "a\"b","""))
        assertTrue(quoted, quoted.contains("""size: "flexible","""))
    }

    @Test
    fun `the check's view is as high as the widget is drawn, its room below kept, within its bounds`() {
        // Drawn 65 high at the usual font, as Cloudflare draws it: the view's height as before.
        assertEquals(72.dp, checkHeight(CheckSize.FLEXIBLE, 65.dp))
        // A larger font makes the widget's words, and the widget, higher: 73 at font 2.0 on a phone.
        assertEquals(80.dp, checkHeight(CheckSize.FLEXIBLE, 73.dp))
        assertEquals(148.dp, checkHeight(CheckSize.COMPACT, 140.dp))
        // Never lower than the size keeps, and never higher than the highest, whatever the page says.
        assertEquals(72.dp, checkHeight(CheckSize.FLEXIBLE, 10.dp))
        assertEquals(CHECK_HIGHEST, checkHeight(CheckSize.FLEXIBLE, 5_000.dp))
    }

    @Test
    fun `the page says so where Cloudflare's script cannot be fetched or comes empty, which draws nothing at all`() {
        val page = checkPage("1x00000000000000000000AA", CheckSize.FLEXIBLE)
        assertTrue(page, page.contains("function unread() { location.href = 'dietapp-check://unread'; }"))
        // A blocker may answer with an empty file, which loads and brings nothing with it.
        assertTrue(page, Regex("""<script src="https://challenges\.cloudflare\.com/[^>]*\sonerror="unread\(\)" onload="window\.turnstile \|\| unread\(\)"></script>""").containsMatchIn(page))
    }

    @Test
    fun `the page says how high the widget is drawn whenever that changes`() {
        val page = checkPage("1x00000000000000000000AA", CheckSize.FLEXIBLE)
        assertTrue(page, page.contains("new ResizeObserver("))
        assertTrue(page, page.contains("://height#"))
    }
}
