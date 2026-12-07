// Copyright (C) 2026 White Ravens. AGPL-3.0-only with an additional term; see LICENSE and NOTICE.

package net.whiteravens.dietapp

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.performScrollTo
import androidx.test.ext.junit.runners.AndroidJUnit4
import net.whiteravens.dietapp.testing.keepScreenshot
import net.whiteravens.dietapp.testing.shown
import net.whiteravens.dietapp.testing.text
import net.whiteravens.dietapp.ui.screens.profiles.LimitFields
import net.whiteravens.dietapp.ui.screens.profiles.ProfileForm
import net.whiteravens.dietapp.ui.screens.profiles.ProfileMarks
import net.whiteravens.dietapp.ui.theme.DietAppTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * What the limits on meals with one kind of protein say they cost a day's protein: on the vegan diet, whose protein comes
 * mostly from one kind, and on the vegetarian diet, whose protein comes from three, each its own hint; on any other diet
 * neither, as on the web.
 */
@RunWith(AndroidJUnit4::class)
class KindLimitHintTest {
    @get:Rule
    val compose = createComposeRule()

    private val vegan get() = shown(text(R.string.profile_same_kind_vegan_hint))
    private val vegetarian get() = shown(text(R.string.profile_same_kind_vegetarian_hint))

    private fun shownFor(diet: String) {
        compose.setContent {
            DietAppTheme {
                Column(Modifier.verticalScroll(rememberScrollState())) {
                    LimitFields(ProfileForm(dietType = diet), ProfileMarks()) {}
                }
            }
        }
    }

    @Test
    fun theVegetarianDietSaysWhatStrictLimitsCostItsProtein() {
        shownFor("vegetarian")

        compose.onNode(hasText(vegetarian)).performScrollTo().assertIsDisplayed()
        compose.onAllNodes(hasText(vegan)).assertCountEquals(0)
        compose.keepScreenshot("kind-limit-hint-vegetarian")
    }

    @Test
    fun theVeganDietSaysWhatALimitCostsItsProtein() {
        shownFor("vegan")

        compose.onNode(hasText(vegan)).performScrollTo().assertIsDisplayed()
        compose.onAllNodes(hasText(vegetarian)).assertCountEquals(0)
    }

    @Test
    fun anotherDietSaysNeither() {
        shownFor("balanced")

        compose.onNode(hasText(shown(text(R.string.profile_same_kind_hint)))).performScrollTo().assertIsDisplayed()
        compose.onAllNodes(hasText(vegan)).assertCountEquals(0)
        compose.onAllNodes(hasText(vegetarian)).assertCountEquals(0)
    }
}
