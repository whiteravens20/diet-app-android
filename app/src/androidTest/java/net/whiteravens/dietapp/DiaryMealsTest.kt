// Copyright (C) 2026 White Ravens. AGPL-3.0-only with an additional term; see LICENSE and NOTICE.

package net.whiteravens.dietapp

import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import net.whiteravens.dietapp.testing.Instance
import net.whiteravens.dietapp.testing.keepScreenshot
import net.whiteravens.dietapp.testing.openTab
import net.whiteravens.dietapp.testing.scrollTo
import net.whiteravens.dietapp.testing.startSignedIn
import net.whiteravens.dietapp.testing.text
import net.whiteravens.dietapp.testing.waitForText
import net.whiteravens.dietapp.ui.common.numberIn
import org.json.JSONObject
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalDate
import net.whiteravens.dietapp.testing.waitForScreen

/**
 * The meals of the diary, as an account holder meets them: a day no plan holds shows the profile's meals with nothing
 * in them, each with its add, and with the shares switched on, what each meal ate of its part of the day, "≈" where an
 * entry is an estimate.
 */
@RunWith(AndroidJUnit4::class)
class DiaryMealsTest {
    @get:Rule
    val screen = createAndroidComposeRule<MainActivity>()

    /** A number as the app says it in the phone's language. */
    private fun said(value: Double) = numberIn(InstrumentationRegistry.getInstrumentation().targetContext.resources.configuration.locales[0], value, 0)

    @Test
    fun aDayNoPlanHoldsShowsTheProfilesMealsEachWithItsAddAndWithTheSharesWhatEachAteOfItsPart() {
        val account = Instance.newAccount()
        val profileId = Instance.newProfile(account, name = "Ala")
        Instance.changeProfile(account, profileId, JSONObject().put("mealShares", true))
        Instance.writeEntry(account, profileId, JSONObject().put("kind", "meal").put("name", "Soup").put("nutrition", JSONObject().put("calories", 320)), LocalDate.now(), "lunch")
        val meals = Instance.diaryDay(account, profileId).getJSONArray("meals")
        val target = (0 until meals.length()).associate { meals.getJSONObject(it).let { meal -> meal.getString("mealType") to meal.getInt("target") } }

        screen.startSignedIn(account)
        screen.openTab(text(R.string.nav_more))
        screen.onNodeWithText(text(R.string.diary_title)).performClick()
        screen.waitForScreen(text(R.string.diary_title))

        for (name in listOf(R.string.meal_breakfast, R.string.meal_lunch, R.string.meal_dinner)) {
            screen.scrollTo(hasContentDescription(text(R.string.diary_add_to, text(name))))
        }
        screen.scrollTo(hasText(text(R.string.diary_meal_share, said(0.0), target.getValue("breakfast"))))
        // An own meal written by its energy alone is an estimate, and the meal's figure says so.
        screen.scrollTo(hasText(text(R.string.diary_meal_share, "≈ ${said(320.0)}", target.getValue("lunch"))))
        screen.keepScreenshot("diary-meals-shares")
    }
}
