// Copyright (C) 2026 White Ravens. AGPL-3.0-only with an additional term; see LICENSE and NOTICE.

package net.whiteravens.dietapp

import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performFirstLinkClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.ext.junit.runners.AndroidJUnit4
import net.whiteravens.dietapp.testing.Instance
import net.whiteravens.dietapp.testing.keepScreenshot
import net.whiteravens.dietapp.testing.openTab
import net.whiteravens.dietapp.testing.opensTheBrowserAt
import net.whiteravens.dietapp.testing.plural
import net.whiteravens.dietapp.testing.webApp
import net.whiteravens.dietapp.testing.startSignedIn
import net.whiteravens.dietapp.testing.text
import net.whiteravens.dietapp.testing.waitForText
import net.whiteravens.dietapp.ui.common.ATTRIBUTION
import net.whiteravens.dietapp.ui.common.ATTRIBUTION_URL
import net.whiteravens.dietapp.ui.common.COPYRIGHT
import net.whiteravens.dietapp.ui.common.HOME_URL
import net.whiteravens.dietapp.ui.common.LICENCE_URL
import net.whiteravens.dietapp.ui.common.PHOTO_CREDITS_URL
import net.whiteravens.dietapp.ui.common.PRIVACY_POLICY_URL
import net.whiteravens.dietapp.ui.common.SOURCE_URL
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * What the application says of the instance and of itself under "More": the server's version and
 * what it allows, the terms of its own AI, the instance's terms in the web application, the application's version, the
 * legal notices with the attribution the licence's additional term asks for (the address of the
 * original source on a line of its own, and White Ravens leading to its home page), and the
 * libraries it ships with their licences.
 */
@RunWith(AndroidJUnit4::class)
class AboutTest {
    @get:Rule
    val screen = createAndroidComposeRule<MainActivity>()

    @Test
    fun theInstanceAndTheApplicationSayWhatTheyAreAndTheLegalNoticesKeepTheAttribution() {
        val account = Instance.newAccount()
        screen.startSignedIn(account)

        screen.openTab(text(R.string.nav_more))
        screen.onNodeWithText(text(R.string.about_title)).performClick()
        screen.waitForText(text(R.string.about_server_version))
        screen.waitForText(text(R.string.about_max_profiles))
        // The terms of the instance's own AI, as the instance the journeys run against has it:
        // Ollama, for every account, 40 requests an account and 1000 for all of them a month.
        screen.onNodeWithText(text(R.string.about_ai)).performScrollTo()
        screen.onNodeWithText(text(R.string.about_ai_access_everyone)).assertExists()
        screen.onNodeWithText(plural(R.plurals.about_ai_limits, 40, 40, 1000)).assertExists()
        // Ollama has no choice of the endpoints its requests may reach, and nothing is said of one.
        listOf(R.string.about_ai_policy_no_training, R.string.about_ai_policy_no_retention, R.string.about_ai_policy_any)
            .forEach { screen.onNodeWithText(text(it)).assertDoesNotExist() }
        screen.keepScreenshot("about-the-instance")
        screen.onNodeWithText(BuildConfig.VERSION_NAME).performScrollTo()
        screen.onNodeWithText(text(R.string.about_notice, ATTRIBUTION)).performScrollTo()
        screen.onNodeWithText(ATTRIBUTION_URL).performScrollTo()
        screen.onNodeWithText(COPYRIGHT).performScrollTo()
        screen.keepScreenshot("about-the-legal-notices")

        // Pages outside the instance are given to the browser as they are.
        opensTheBrowserAt(ATTRIBUTION_URL) {
            screen.onNodeWithText(ATTRIBUTION_URL).performScrollTo().performClick()
        }
        opensTheBrowserAt(HOME_URL) {
            screen.onNodeWithText(COPYRIGHT).performScrollTo().performFirstLinkClick()
        }
        opensTheBrowserAt(LICENCE_URL) {
            screen.onNodeWithText(text(R.string.about_licence_text)).performScrollTo().performClick()
        }
        opensTheBrowserAt(SOURCE_URL) {
            screen.onNodeWithText(text(R.string.about_source)).performScrollTo().performClick()
        }
        // Who took the photographs the application shows, and under what licence, is said on the list among them.
        opensTheBrowserAt(PHOTO_CREDITS_URL) {
            screen.onNodeWithText(text(R.string.about_photos)).performScrollTo().performClick()
        }
        screen.keepScreenshot("about-the-links")
        // The instance's terms are a page anyone may read: opened as it is, without signing the browser in.
        opensTheBrowserAt("${webApp}terms") {
            screen.onNodeWithText(text(R.string.about_terms)).performScrollTo().performClick()
        }

        // What the phone keeps and sends out, and the instance's page of it, open to anyone as the terms are.
        screen.onNodeWithText(text(R.string.about_privacy_page)).performScrollTo()
        screen.onNodeWithText(text(R.string.about_privacy_session)).assertExists()
        screen.keepScreenshot("about-privacy")
        opensTheBrowserAt("${webApp}privacy") {
            screen.onNodeWithText(text(R.string.about_privacy_page)).performScrollTo().performClick()
        }
        // The app's own privacy policy, wherever the app was installed from, is a page outside the instance.
        opensTheBrowserAt(PRIVACY_POLICY_URL) {
            screen.onNodeWithText(text(R.string.about_privacy_policy)).performScrollTo().performClick()
        }

        // The libraries the application ships, with their licences, as the build listed them.
        screen.onNodeWithText(text(R.string.about_libraries)).performScrollTo().performClick()
        screen.waitForText("AboutLibraries Core Library")
        screen.keepScreenshot("about-the-libraries")
    }
}
