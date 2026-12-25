// Copyright (C) 2026 White Ravens. AGPL-3.0-only with an additional term; see LICENSE and NOTICE.

package net.whiteravens.dietapp

import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import androidx.test.ext.junit.runners.AndroidJUnit4
import net.whiteravens.dietapp.testing.Instance
import net.whiteravens.dietapp.testing.keepScreenshot
import net.whiteravens.dietapp.testing.openTab
import net.whiteravens.dietapp.testing.opensSignedInTheBrowser
import net.whiteravens.dietapp.testing.pressTheBackArrow
import net.whiteravens.dietapp.testing.pressToSignIn
import net.whiteravens.dietapp.testing.putKeyboardAway
import net.whiteravens.dietapp.testing.scrollTo
import net.whiteravens.dietapp.testing.shownAddress
import net.whiteravens.dietapp.testing.signIn
import net.whiteravens.dietapp.testing.text
import net.whiteravens.dietapp.testing.unfoldOnTheDashboard
import net.whiteravens.dietapp.testing.waitForEnabled
import net.whiteravens.dietapp.testing.waitForText
import net.whiteravens.dietapp.testing.waitForTheApi
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class AccountTest {
    @get:Rule
    val screen = createAndroidComposeRule<MainActivity>()

    @Test
    fun theAccountIsShownWithTheServerAndSigningOutLeadsBackToTheSignIn() {
        val account = Instance.newAccount()
        screen.signIn(account)

        // The account's settings are under "More", as the web application's menu has them.
        screen.openTab(text(R.string.nav_more))
        screen.keepScreenshot("more")
        screen.onNodeWithText(text(R.string.account_title)).performClick()
        screen.waitForText(account.email)
        screen.onNodeWithText(account.displayName).assertIsDisplayed()
        screen.onNodeWithText(shownAddress).performScrollTo().assertIsDisplayed()
        // The settings are a list of rows under the web's groups, each a name and its value.
        screen.onNodeWithText(text(R.string.account_group_security)).performScrollTo().assertIsDisplayed()
        screen.keepScreenshot("account-settings")

        // The password, the address, the name and the language of the mails are changed in the web
        // application, whose settings the account's section of them opens in the browser, signed in.
        screen.onNode(hasText(text(R.string.account_web_settings)) and hasClickAction()).performScrollTo().performClick()
        screen.onNodeWithText(text(R.string.web_open)).performScrollTo()
        screen.keepScreenshot("account-the-web-applications-settings")
        val first = opensSignedInTheBrowser("/settings?tab=account") {
            screen.onNodeWithText(text(R.string.web_open)).performClick()
        }
        // A code uses up the session's refresh token: the next one is asked for with the token that
        // came with the first, or the instance would not give it.
        val second = opensSignedInTheBrowser("/settings?tab=account") {
            screen.onNodeWithText(text(R.string.web_open)).performClick()
        }
        assertNotEquals(first, second)

        // Back on the list, which the section's screen came from. The rows of the account's sessions say whose sign-out
        // they are; the account's own button says nothing more.
        screen.onNodeWithContentDescription(text(R.string.common_back)).performClick()
        screen.waitForText(text(R.string.account_group_general))
        screen.onNode(hasText(text(R.string.account_sign_out)) and SemanticsMatcher.keyNotDefined(SemanticsProperties.ContentDescription))
            .performScrollTo().performClick()
        screen.waitForText(text(R.string.auth_sign_in_title))
    }

    @Test
    fun theAccountIsDeletedForItsPasswordOnceItsAddressIsTypedAgainAndTheSignInFollows() {
        val account = Instance.newAccount()
        screen.signIn(account)

        screen.openTab(text(R.string.nav_more))
        screen.onNodeWithText(text(R.string.account_title)).performClick()
        screen.waitForText(account.email)
        screen.onNode(hasText(text(R.string.account_delete)) and hasClickAction()).performScrollTo().performClick()
        screen.waitForText(text(R.string.account_delete_what))
        screen.keepScreenshot("account-delete")

        // As on the web, the button waits for the account's address typed again, case and spaces aside, and a password.
        val button = hasText(text(R.string.account_delete_confirm)) and hasClickAction()
        screen.onNode(button).performScrollTo().assertIsNotEnabled()
        screen.onNode(hasText(text(R.string.account_delete_email)) and hasSetTextAction()).performScrollTo()
            .performTextInput(" ${account.email.uppercase()} ")
        val password = hasText(text(R.string.account_delete_password)) and hasSetTextAction()
        screen.onNode(password).performScrollTo().performTextInput("not-${account.password}")
        screen.putKeyboardAway()

        // A wrong password is refused and said, and the account stays.
        screen.onNode(button).performScrollTo().assertIsEnabled().performClick()
        screen.waitForText(text(R.string.account_delete_failed), substring = true)
        screen.keepScreenshot("account-delete-refused")
        assertTrue(Instance.stillSignedIn(account.accessToken))

        // The right one deletes it: its sessions end with it, and the phone is back at the sign-in.
        screen.onNode(password).performScrollTo().performTextReplacement(account.password)
        screen.putKeyboardAway()
        screen.onNode(button).performScrollTo().performClick()
        screen.waitForText(text(R.string.auth_sign_in_title))
        assertFalse(Instance.stillSignedIn(account.accessToken))
    }

    @Test
    fun withTwoStepSignInOnTheAccountIsDeletedOnlyWithACodeOfTheSecondStepToo() {
        val account = Instance.newAccount()
        val recoveryCodes = Instance.switchSecondStepOn(account)
        screen.onNodeWithText(text(R.string.auth_email)).performTextInput(account.email)
        screen.onNodeWithText(text(R.string.auth_password)).performTextInput(account.password)
        screen.putKeyboardAway()
        screen.pressToSignIn()
        screen.waitForText(text(R.string.auth_second_step_title))
        screen.onNodeWithText(text(R.string.account_second_factor_use_recovery)).performScrollTo().performClick()
        screen.onNodeWithText(text(R.string.account_second_factor_recovery_code)).performTextInput(recoveryCodes[0])
        screen.putKeyboardAway()
        screen.pressToSignIn()
        screen.waitForText(text(R.string.dashboard_welcome))

        screen.openTab(text(R.string.nav_more))
        screen.onNodeWithText(text(R.string.account_title)).performClick()
        screen.waitForText(account.email)
        screen.onNode(hasText(text(R.string.account_delete)) and hasClickAction()).performScrollTo().performClick()
        screen.waitForText(text(R.string.account_delete_what))

        // As on the web, the button waits for a code of the second step as well.
        val button = hasText(text(R.string.account_delete_confirm)) and hasClickAction()
        screen.onNode(hasText(text(R.string.account_delete_email)) and hasSetTextAction()).performScrollTo()
            .performTextInput(account.email)
        screen.onNode(hasText(text(R.string.account_delete_password)) and hasSetTextAction()).performScrollTo()
            .performTextInput(account.password)
        screen.putKeyboardAway()
        screen.onNode(button).performScrollTo().assertIsNotEnabled()
        screen.keepScreenshot("account-delete-second-step")

        screen.onNodeWithText(text(R.string.account_second_factor_use_recovery)).performScrollTo().performClick()
        screen.onNodeWithText(text(R.string.account_second_factor_recovery_code)).performTextInput(recoveryCodes[1])
        screen.putKeyboardAway()
        screen.keepScreenshot("account-delete-second-step-recovery")
        screen.onNode(button).performScrollTo().assertIsEnabled().performClick()
        screen.waitForText(text(R.string.auth_sign_in_title))
        assertFalse(Instance.stillSignedIn(account.accessToken))
    }

    @Test
    fun theUnitOfWeightsIsChosenForTheAccountAndAWeightIsThenTypedInIt() {
        val account = Instance.newAccount()
        val profileId = Instance.newProfile(account)
        screen.signIn(account)

        screen.openTab(text(R.string.nav_more))
        screen.onNodeWithText(text(R.string.account_title)).performClick()
        screen.waitForText(account.email)
        screen.onNode(hasText(text(R.string.account_weight_unit)) and hasClickAction()).performScrollTo().performClick()

        // Each choice is kept with the account at once, and "by where I am" gives the choice back.
        for ((label, kept) in listOf(R.string.account_weight_unit_kg to "kg", R.string.account_weight_unit_by_region to null, R.string.account_weight_unit_lb to "lb")) {
            screen.waitForEnabled(text(label))
            screen.onNodeWithText(text(label)).performScrollTo().performClick()
            screen.waitForTheApi(20_000) { Instance.weightUnit(account) == kept }
        }
        screen.keepScreenshot("account-weight-unit")
        // The list says the unit chosen beside the setting's name.
        screen.onNodeWithContentDescription(text(R.string.common_back)).performClick()
        screen.waitUntil(20_000) {
            screen.onAllNodes(hasText(text(R.string.account_weight_unit)) and hasText(text(R.string.account_weight_unit_lb))).fetchSemanticsNodes().isNotEmpty()
        }

        // On the dashboard, reached from the bar the account's screen does not show, a weight is typed
        // in pounds, and the API keeps it in kilograms.
        screen.pressTheBackArrow()
        screen.openTab(text(R.string.tab_dashboard))
        screen.unfoldOnTheDashboard(text(R.string.weight_line_title))
        val field = hasText(text(R.string.weight_today, "lb"))
        screen.scrollTo(field)
        screen.onNode(field).performScrollTo().performTextInput("180")
        screen.putKeyboardAway()
        screen.onNode(hasText(text(R.string.weight_log)) and hasClickAction()).performScrollTo().performClick()
        screen.waitForTheApi(20_000) { Instance.weights(account, profileId) == listOf(81.65) }
    }
}
