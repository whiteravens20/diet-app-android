// Copyright (C) 2026 White Ravens. AGPL-3.0-only with an additional term; see LICENSE and NOTICE.

package net.whiteravens.dietapp

import android.app.Activity
import android.app.Instrumentation
import android.content.Intent
import android.net.Uri
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.espresso.intent.Intents
import androidx.test.espresso.intent.Intents.intending
import androidx.test.espresso.intent.matcher.IntentMatchers.hasAction
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import net.whiteravens.dietapp.testing.Instance
import net.whiteravens.dietapp.testing.keepScreenshot
import net.whiteravens.dietapp.testing.openTab
import net.whiteravens.dietapp.testing.scrollTo
import net.whiteravens.dietapp.testing.startSignedIn
import net.whiteravens.dietapp.testing.text
import net.whiteravens.dietapp.testing.waitForText
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import java.time.LocalDate
import net.whiteravens.dietapp.testing.waitForScreen

/**
 * The diary's files, as an account holder saves one: the folded card under the week opened, the entries of the last 30
 * days saved where the system's save window says (answered here with a file of the app's own), in the dialect of the
 * phone's language.
 */
@RunWith(AndroidJUnit4::class)
class DiaryFilesSavedTest {
    @get:Rule
    val screen = createAndroidComposeRule<MainActivity>()

    @Test
    fun theEntriesOfTheLastThirtyDaysAreSavedWhereTheSystemsSaveWindowSays() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val account = Instance.newAccount()
        val profileId = Instance.newProfile(account, name = "Ala")
        Instance.writeEntry(account, profileId, JSONObject().put("kind", "meal").put("name", "Soup").put("nutrition", JSONObject().put("calories", 320)), LocalDate.now(), "lunch")
        val saved = File(context.cacheDir, "diary-entries.csv").apply { delete() }

        screen.startSignedIn(account)
        screen.openTab(text(R.string.nav_more))
        screen.onNodeWithText(text(R.string.diary_title)).performClick()
        screen.waitForScreen(text(R.string.diary_title))
        screen.scrollTo(hasText(text(R.string.diary_files_title)) and hasClickAction())
        screen.onNode(hasText(text(R.string.diary_files_title)) and hasClickAction()).performClick()
        screen.scrollTo(hasText(text(R.string.diary_files_entries)) and hasClickAction())
        screen.keepScreenshot("diary-files-open")

        Intents.init()
        try {
            intending(hasAction(Intent.ACTION_CREATE_DOCUMENT))
                .respondWith(Instrumentation.ActivityResult(Activity.RESULT_OK, Intent().setData(Uri.fromFile(saved))))
            screen.onNode(hasText(text(R.string.diary_files_entries)) and hasClickAction()).performClick()
            screen.waitUntil(20_000) { saved.exists() && saved.length() > 0 }
        } finally {
            Intents.release()
        }

        // Polish parts cells by a semicolon, every other language by a comma (the release build renames the app's own classes).
        val separator = if (context.resources.configuration.locales[0].language == "pl") ';' else ','
        val lines = saved.readText().removePrefix("\uFEFF").removeSuffix("\r\n").split("\r\n")
        assertEquals(2, lines.size)
        assertEquals(text(R.string.diary_files_date), lines[0].split(separator).first())
        assertTrue(lines[1].split(separator).contains("Soup"))
    }
}
