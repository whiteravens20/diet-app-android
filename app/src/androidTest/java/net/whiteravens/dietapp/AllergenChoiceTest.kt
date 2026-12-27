// Copyright (C) 2026 White Ravens. AGPL-3.0-only with an additional term; see LICENSE and NOTICE.

package net.whiteravens.dietapp

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import net.whiteravens.dietapp.testing.keepScreenshot
import net.whiteravens.dietapp.testing.text
import net.whiteravens.dietapp.ui.screens.profiles.AllergenChoice
import net.whiteravens.dietapp.ui.theme.DietAppTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** The allergens of a profile as chips: those the instance names, and one chosen on the web that this app does not know. */
@RunWith(AndroidJUnit4::class)
class AllergenChoiceTest {
    @get:Rule
    val compose = createComposeRule()

    @Test
    fun anAllergenTheAppDoesNotKnowIsSeenKeptByAChangeOfTheOthersAndTakenOff() {
        var chosen by mutableStateOf(listOf("lupin"))
        compose.setContent {
            DietAppTheme { AllergenChoice(offer = listOf("gluten", "celery", "mustard"), selected = chosen, onChange = { chosen = it }) }
        }
        compose.keepScreenshot("allergen-choice")

        compose.onNodeWithText("Lupin").assertIsSelected()
        compose.onNodeWithText(text(R.string.allergen_celery)).assertIsNotSelected().performClick()
        assertEquals(listOf("celery", "lupin"), chosen)

        compose.onNodeWithText("Lupin").performClick()
        assertEquals(listOf("celery"), chosen)
        compose.onNodeWithText("Lupin").assertDoesNotExist()
    }
}
