// Copyright (C) 2026 White Ravens. AGPL-3.0-only with an additional term; see LICENSE and NOTICE.

package net.whiteravens.dietapp

import androidx.compose.ui.test.assert
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.isPopup
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import net.whiteravens.dietapp.testing.Instance
import net.whiteravens.dietapp.testing.keepScreenshot
import net.whiteravens.dietapp.testing.openTab
import net.whiteravens.dietapp.testing.scrollTo
import net.whiteravens.dietapp.testing.startSignedIn
import net.whiteravens.dietapp.testing.text
import net.whiteravens.dietapp.testing.waitForText
import net.whiteravens.dietapp.testing.waitForTheApi
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalDate
import net.whiteravens.dietapp.testing.waitForScreen
import net.whiteravens.dietapp.testing.pressInSight

/**
 * What the diary's add window offers before anything is chosen, as an account holder meets it: what was eaten often at
 * the window's meal, then lately, each in its last amount; a press takes one into the window, which writes it only at
 * its button.
 */
@RunWith(AndroidJUnit4::class)
class EatenBeforeTest {
    @get:Rule
    val screen = createAndroidComposeRule<MainActivity>()

    /** What is clickable in the window in front: the same words may stand on the screen under it. */
    private fun inTheWindow(words: String) = hasText(words) and hasClickAction() and hasAnyAncestor(isDialog())

    @Test
    fun theAddWindowOffersWhatWasEatenOftenAtItsMealAndLatelyAndAPressTakesOneIn() {
        val account = Instance.newAccount()
        val profileId = Instance.newProfile(account, name = "Ala")
        val language = InstrumentationRegistry.getInstrumentation().targetContext.resources.configuration.locales[0].language
        val today = LocalDate.now()
        // Coffee with milk twice at breakfast, a recipe once at lunch.
        val coffee = { JSONObject().put("kind", "meal").put("name", "Coffee with milk").put("nutrition", JSONObject().put("calories", 60).put("protein", 3)) }
        Instance.writeEntry(account, profileId, coffee(), today.minusDays(2), "breakfast")
        Instance.writeEntry(account, profileId, coffee(), today.minusDays(1), "breakfast")
        val (recipeId, title) = Instance.aRecipeFor(account, "lunch", language)
        Instance.writeEntry(account, profileId, JSONObject().put("kind", "recipe").put("recipeId", recipeId).put("servings", 1.5), today.minusDays(1), "lunch")
        screen.startSignedIn(account)

        screen.openTab(text(R.string.nav_more))
        screen.onNodeWithText(text(R.string.diary_title)).performClick()
        screen.waitForScreen(text(R.string.diary_title))
        val add = hasText(text(R.string.diary_add_title)) and hasClickAction()
        screen.scrollTo(add)
        screen.onNode(add).performScrollTo().performClick()
        // The window opens at the meal of the hour: breakfast is chosen in it, and its list read.
        screen.onNode(hasText(text(R.string.diary_meal_label)) and hasAnyAncestor(isDialog())).pressInSight()
        screen.onNode(hasText(text(R.string.meal_breakfast)) and hasAnyAncestor(isPopup())).performScrollTo().performClick()
        screen.waitForText(text(R.string.diary_recent_often))
        screen.waitForText(text(R.string.diary_recent_lately))
        screen.waitForText("Coffee with milk")
        screen.waitForText(title)
        screen.keepScreenshot("diary-recent-window")

        // A press takes the coffee in, as it was written; nothing is written until the window's button.
        screen.onNode(inTheWindow("Coffee with milk")).pressInSight()
        screen.onNode(hasText(text(R.string.diary_meal_name)) and hasSetTextAction()).assert(hasText("Coffee with milk"))
        screen.keepScreenshot("diary-recent-filled")
        assertEquals(emptyList<String>(), Instance.diaryEntries(account, profileId, today))
        screen.onNode(inTheWindow(text(R.string.diary_submit))).pressInSight()
        screen.waitForTheApi(20_000) { Instance.diaryEntries(account, profileId, today).contains("Coffee with milk") }
    }

    @Test
    fun aWindowOpenedFromTheDashboardOffersWhatWasEatenOftenWithoutTheMealBeingChosen() {
        val account = Instance.newAccount()
        val profileId = Instance.newProfile(account, name = "Ala")
        val today = LocalDate.now()
        // Coffee with milk twice at every meal: whichever the window opens at, by the hour, it is frequent there.
        val coffee = { JSONObject().put("kind", "meal").put("name", "Coffee with milk").put("nutrition", JSONObject().put("calories", 60)) }
        for (meal in listOf("breakfast", "second_breakfast", "lunch", "snack", "dinner")) {
            Instance.writeEntry(account, profileId, coffee(), today.minusDays(1), meal)
            Instance.writeEntry(account, profileId, coffee(), today.minusDays(2), meal)
        }
        screen.startSignedIn(account)

        // Today's card on the dashboard opens the diary's window at the meal of the hour; the meal is not touched.
        val add = hasText(text(R.string.diary_add)) and hasClickAction()
        screen.scrollTo(add)
        screen.onNode(add).performScrollTo().performClick()
        screen.waitForText(text(R.string.diary_recent_often))
        screen.waitForText("Coffee with milk")
    }
}
