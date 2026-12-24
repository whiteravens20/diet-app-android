// Copyright (C) 2026 White Ravens. AGPL-3.0-only with an additional term; see LICENSE and NOTICE.

package net.whiteravens.dietapp

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * The texts of the application's page in Google Play and F-Droid (fastlane/metadata/android): in every language the
 * application ships, no longer than Google Play takes, and with what it asks of an application that has to do with health.
 */
class StoreListingTest {
    private val listing = File("../fastlane/metadata/android")

    /** The folder of each language the application ships, as Google Play names the language, and the words that it is no medical device. */
    private val languages = mapOf(
        "en" to ("en-US" to "not a medical device and does not diagnose, treat, cure, or prevent any medical condition"),
        "pl" to ("pl-PL" to "nie jest wyrobem medycznym"),
    )

    private fun text(folder: String, name: String): String = File(listing, "$folder/$name.txt").readText()

    @Test
    fun `there is a page in every language the application ships, and in no other`() {
        val shipped = System.getProperty("app.languages")!!.split(",")
        assertEquals(shipped.map { languages.getValue(it).first }.sorted(), listing.list()!!.sorted())
    }

    @Test
    fun `no text is longer than Google Play takes`() {
        for ((folder, _) in languages.values) {
            for ((name, most) in mapOf("title" to 30, "short_description" to 80, "full_description" to 4000)) {
                val text = text(folder, name).trim()
                assertTrue("$folder/$name is empty", text.isNotEmpty())
                assertTrue("$folder/$name has ${text.length} characters, $most are taken", text.length <= most)
            }
        }
    }

    @Test
    fun `the page says that the application is no medical device`() {
        for ((folder, words) in languages.values) assertTrue(folder, words in text(folder, "full_description"))
    }
}
