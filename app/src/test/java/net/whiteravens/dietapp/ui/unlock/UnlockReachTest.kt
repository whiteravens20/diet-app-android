// Copyright (C) 2026 White Ravens. AGPL-3.0-only with an additional term; see LICENSE and NOTICE.

package net.whiteravens.dietapp.ui.unlock

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import java.io.File
import org.junit.Test

class UnlockReachTest {
    @Test
    fun `what runs in the background never meets the gate, only the setting`() {
        val root = File("src/main/java/net/whiteravens/dietapp")
        // The notifications' worker and the water button, the queue of changes, and the session's own refreshing.
        val background = (
            listOf(File(root, "notify")) + listOf("data/sync", "data/auth").map { File(root, it) }
            ).flatMap { dir -> dir.walkTopDown().filter { it.extension == "kt" }.toList() }

        assertTrue(background.any { it.name == "NotificationsWorker.kt" } && background.any { it.name == "WaterReminderReceiver.kt" })
        assertEquals(emptyList<String>(), background.filter { "ui.unlock" in it.readText() || "UnlockGate" in it.readText() }.map { it.name })
    }

    @Test
    fun `how long the application was away is told by the time since the phone started, not by a clock somebody can set back`() {
        val unlock = File("src/main/java/net/whiteravens/dietapp/ui/unlock").walkTopDown()
            .filter { it.extension == "kt" }.associate { it.name to it.readText() }

        assertTrue("SystemClock.elapsedRealtime()" in unlock.getValue("Unlock.kt"))
        assertEquals(emptySet<String>(), unlock.filterValues { "currentTimeMillis" in it }.keys)
    }
}
