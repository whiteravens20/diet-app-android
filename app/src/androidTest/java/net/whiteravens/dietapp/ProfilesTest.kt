// Copyright (C) 2026 White Ravens. AGPL-3.0-only with an additional term; see LICENSE and NOTICE.

package net.whiteravens.dietapp

import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasStateDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.isPopup
import androidx.compose.ui.test.isToggleable
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performImeAction
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import net.whiteravens.dietapp.testing.Instance
import net.whiteravens.dietapp.testing.assertLaidOutAs
import net.whiteravens.dietapp.ui.screens.profiles.BODY_FIGURES
import net.whiteravens.dietapp.testing.airplaneMode
import net.whiteravens.dietapp.testing.awaitTheKeyboard
import net.whiteravens.dietapp.testing.heldTogether
import net.whiteravens.dietapp.testing.keepScreenshot
import net.whiteravens.dietapp.testing.openProfileSection
import net.whiteravens.dietapp.testing.openTab
import net.whiteravens.dietapp.testing.opensSignedInTheBrowser
import net.whiteravens.dietapp.testing.putKeyboardAway
import net.whiteravens.dietapp.testing.scrollToText
import net.whiteravens.dietapp.testing.signIn
import net.whiteravens.dietapp.testing.startSignedIn
import net.whiteravens.dietapp.testing.text
import net.whiteravens.dietapp.testing.waitForText
import net.whiteravens.dietapp.testing.waitForTheApi
import net.whiteravens.dietapp.ui.screens.profiles.WeightUnit
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.util.Locale
import kotlin.math.abs
import net.whiteravens.dietapp.testing.pressTheBackArrow
import net.whiteravens.dietapp.testing.waitForScreen
import net.whiteravens.dietapp.testing.pressInSight

/**
 * Profiles as an account holder makes and keeps them: the first one in three steps from the empty
 * dashboard, with the target the typed figures come to, and found by the screens that had said there
 * was none; one edited, its preferences changed in place and deleted; several ingredients of one
 * search ticked and added at once; and the calculator, which begins with a profile's figures. What
 * the screens say is checked against what the API keeps.
 */
@RunWith(AndroidJUnit4::class)
class ProfilesTest {
    @get:Rule
    val screen = createAndroidComposeRule<MainActivity>()

    /** The unit the app shows weights in for an account that has chosen none: that of where the phone is. */
    private val unit = WeightUnit.of(null, Locale.getDefault())

    private fun type(label: String, value: String) = screen.onNodeWithText(label).performScrollTo().performTextInput(value)

    /** A journey that takes the network away gives it back, whatever happened to it. */
    @After
    fun backOnline() = screen.airplaneMode(false)

    private fun press(label: String) {
        screen.putKeyboardAway()
        screen.onNodeWithText(label).performScrollTo().performClick()
    }

    @Test
    fun aChangeOfAKeptProfileIsKeptAsItIsMadeAndOneThatMetNoNetworkIsSaidAskedAboutAndSentOnceTheNetworkIsBack() {
        val account = Instance.newAccount()
        val profileId = Instance.newProfile(account, name = "Ala")
        screen.startSignedIn(account)
        screen.openTab(text(R.string.nav_more))
        screen.onNodeWithText(text(R.string.profiles_title)).performClick()
        screen.waitForText("Ala")
        press(text(R.string.common_edit))
        screen.waitForText(text(R.string.profiles_editing, "Ala"))
        screen.waitForText(text(R.string.profile_autosave_hint))

        // A choice is kept the moment it is made, with no button to press.
        press(text(R.string.profile_activity_level))
        screen.onNode(hasText(text(R.string.activity_active)) and hasAnyAncestor(isPopup())).performScrollTo().performClick()
        screen.waitForTheApi(20_000) { Instance.profile(account, profileId).getString("activityLevel") == "active" }

        // A kept profile opens with its first section, the others folded to a line of what they hold.
        screen.onNode(hasText(text(R.string.profile_section_goal)) and SemanticsMatcher.keyIsDefined(SemanticsActions.Expand)).assertExists()
        screen.keepScreenshot("profiles-kept-folded")

        // A field with a label of two lines, chosen: the label stands above the frame, whole.
        screen.openProfileSection(R.string.profile_section_variety)
        val kindPerDay = hasText(text(R.string.profile_max_meals_per_day_same_kind)) and hasSetTextAction()
        screen.onNode(kindPerDay).performScrollTo().performClick()
        screen.keepScreenshot("profiles-long-label-chosen")
        screen.onNode(kindPerDay).performTextInput("2")
        // Left for the next field, as the keyboard's key does.
        screen.onNode(kindPerDay).performImeAction()
        screen.waitForTheApi(20_000) { Instance.profile(account, profileId).getJSONObject("preferences").optInt("maxMealsPerDaySameKind") == 2 }

        // Folded while one of its fields is still being typed in, a section keeps what the field holds, and its line says it.
        screen.openProfileSection(R.string.profile_section_goal)
        val target = hasText(text(R.string.profile_target_weight, unit.code)) and hasSetTextAction()
        val typed = if (unit == WeightUnit.LB) "150" else "68"
        screen.onNode(target).performScrollTo().performTextReplacement(typed)
        screen.awaitTheKeyboard()
        screen.onNode(hasText(text(R.string.profile_section_goal)) and hasClickAction()).performScrollTo().performClick()
        val kg = if (unit == WeightUnit.LB) 150 * 0.45359237 else 68.0
        screen.waitForTheApi(20_000) { abs(Instance.profile(account, profileId).optDouble("targetWeightKg", 0.0) - kg) < 0.1 }
        screen.waitForText(text(R.string.profile_summary_target, "$typed\u00A0${unit.code}"), substring = true)

        // A field typed into without a network: leaving says it is not kept and asks whether to leave it behind.
        screen.airplaneMode(true)
        screen.onNodeWithText(text(R.string.profile_age)).performScrollTo().performTextReplacement("33")
        press(text(R.string.profile_autosave_done))
        screen.waitForText(text(R.string.profile_leave_title))
        screen.keepScreenshot("profiles-leave-without-network")
        // The window's own button: the window does not scroll.
        screen.onNodeWithText(text(R.string.profile_leave_stay)).performClick()
        screen.waitForText(text(R.string.profile_autosave_offline))
        screen.keepScreenshot("profiles-not-kept-without-network")

        // The network back, the change goes by itself, and the form is left.
        screen.airplaneMode(false)
        screen.waitForTheApi(40_000) { Instance.profile(account, profileId).getInt("age") == 33 }
        screen.waitForText(text(R.string.profile_autosave_saved))
        press(text(R.string.profile_autosave_done))
        screen.waitForText(text(R.string.profiles_add))
    }

    @Test
    fun aFirstProfileIsSetUpInThreeStepsFromTheEmptyDashboard() {
        val account = Instance.newAccount()
        screen.signIn(account)

        screen.waitForText(text(R.string.dashboard_welcome))
        screen.onNodeWithText(text(R.string.dashboard_create_first_profile_cta)).performClick()
        screen.waitForText(text(R.string.profile_wizard_title))

        type(text(R.string.profile_name), "Ala")
        type(text(R.string.profile_age), "30")
        type(text(R.string.profile_height_cm), "168")
        // About 70 kg in the unit of where the phone is: a body the paces are not held for.
        val weight = if (unit == WeightUnit.LB) "154" else "70"
        type(text(R.string.profile_weight, unit.code), weight)
        screen.onNode(hasText(text(R.string.profile_weight, unit.code)) and hasSetTextAction())
            .assert(!hasStateDescription(text(R.string.common_optional)))
        // Age, height and weight stand side by side, or one under another at a size of text they do not fit beside.
        screen.assertLaidOutAs(
            BODY_FIGURES,
            *listOf(text(R.string.profile_age), text(R.string.profile_height_cm), text(R.string.profile_weight, unit.code))
                .map { hasText(it) and hasSetTextAction() }.toTypedArray(),
        )
        // What the body comes to is shown as it is typed, said to be no medical advice: maintenance and
        // the figure at rest, as the step chooses no pace. The target follows on the step that does.
        screen.waitForText(text(R.string.calorie_preview_maintenance))
        screen.waitForText(text(R.string.calorie_preview_target_next))
        screen.onAllNodesWithText(text(R.string.calorie_preview_daily_target)).assertCountEquals(0)
        screen.waitForText(text(R.string.calorie_preview_not_advice, text(R.string.calorie_preview_terms)))
        screen.putKeyboardAway()
        screen.onNodeWithText(text(R.string.calorie_preview_target_next)).performScrollTo()
        screen.keepScreenshot("profiles-first-body")
        press(text(R.string.common_next))

        screen.waitForText(text(R.string.profile_wizard_goal_lead))
        screen.waitForText(text(R.string.calorie_preview_daily_target))
        // The weight to work towards and a typed target may stay empty and say so in their outline; a
        // field the body needs does not.
        val optional = hasStateDescription(text(R.string.common_optional))
        screen.onNode(hasText(text(R.string.profile_target_weight, unit.code)) and hasSetTextAction()).assert(optional)
        screen.onNode(hasText(text(R.string.profile_own_target)) and hasSetTextAction()).assert(optional)
        screen.onAllNodesWithText(text(R.string.calorie_preview_target_next)).assertCountEquals(0)
        screen.onNodeWithText(text(R.string.calorie_preview_daily_target)).performScrollTo()
        screen.keepScreenshot("profiles-first-goal")
        press(text(R.string.common_next))

        screen.waitForText(text(R.string.profile_wizard_food_lead))
        press(text(R.string.allergen_peanuts))
        screen.keepScreenshot("profiles-first-food")
        // Breakfasts without meat or fish and sweet ones ticked on the same step go with the profile it makes.
        press(text(R.string.meatless_label))
        press(text(R.string.sweet_label))
        press(text(R.string.profile_create))

        screen.waitForText(text(R.string.profile_wizard_made, "Ala"))
        screen.keepScreenshot("profiles-first-made")
        val made = Instance.profiles(account).single()
        assertEquals("Ala", made.getString("name"))
        assertEquals(unit.toKilograms(weight.toDouble()), made.getDouble("weightKg"), 0.0)
        assertEquals("0.5", made.getString("weeklyLossTarget"))
        assertEquals("peanuts", made.getJSONObject("preferences").getJSONArray("allergens").getString(0))
        assertEquals(true, made.getJSONObject("preferences").getBoolean("meatlessBreakfasts"))
        assertEquals(true, made.getJSONObject("preferences").getBoolean("sweetBreakfasts"))

        // The dashboard shows the target the profile now has, as the day's figure ("0 z 2298 kcal").
        val target = Instance.dailyTarget(account, made.getString("id"))
        screen.pressTheBackArrow()
        screen.waitForText(heldTogether("$target ${text(R.string.unit_kcal)}"), substring = true)
    }

    @Test
    fun aFirstProfileThatKeepsTheDiaryAloneEndsAtTheDiaryAndItsDashboardShowsNoCardOfThePlanner() {
        val account = Instance.newAccount()
        screen.signIn(account)

        screen.waitForText(text(R.string.dashboard_welcome))
        screen.onNodeWithText(text(R.string.dashboard_create_first_profile_cta)).performClick()
        screen.waitForText(text(R.string.profile_wizard_title))
        type(text(R.string.profile_name), "Ola")
        type(text(R.string.profile_age), "30")
        type(text(R.string.profile_height_cm), "168")
        type(text(R.string.profile_weight, unit.code), if (unit == WeightUnit.LB) "154" else "70")
        press(text(R.string.common_next))
        screen.waitForText(text(R.string.profile_wizard_goal_lead))
        press(text(R.string.common_next))

        // The last step asks first how the profile is used, where the instance names it; the diary alone leaves the
        // planner's choices out of sight.
        screen.waitForText(text(R.string.profile_use))
        press(text(R.string.profile_use_diary))
        screen.waitForText(text(R.string.profile_wizard_food_lead_diary))
        screen.onAllNodesWithText(text(R.string.allergen_peanuts)).assertCountEquals(0)
        screen.onAllNodesWithText(text(R.string.meatless_label)).assertCountEquals(0)
        screen.onAllNodesWithText(text(R.string.sweet_label)).assertCountEquals(0)
        screen.onNodeWithText(text(R.string.profile_use)).performScrollTo()
        screen.keepScreenshot("profiles-first-food-diary")
        press(text(R.string.profile_create))

        screen.waitForText(text(R.string.profile_wizard_made_next_diary))
        screen.keepScreenshot("profiles-first-made-diary")
        assertEquals(true, Instance.profiles(account).single().getBoolean("diaryOnly"))
        press(text(R.string.profile_wizard_made_cta_diary))
        screen.waitForScreen(text(R.string.diary_title))

        // Its dashboard leaves the planner's cards out: no plan to make, and under "Więcej" the week and the macros alone.
        // The diary has no bar of tabs: its way back leads to the dashboard it was opened over.
        screen.pressTheBackArrow()
        screen.scrollToText(text(R.string.dashboard_more_diary))
        screen.onAllNodesWithText(text(R.string.overview_none_cta)).assertCountEquals(0)
        listOf(R.string.dashboard_more, R.string.dashboard_more_no_plan).forEach { screen.onAllNodesWithText(text(it)).assertCountEquals(0) }
        screen.onNodeWithText(text(R.string.dashboard_more_diary)).performScrollTo()
        screen.keepScreenshot("dashboard-diary-only")
    }

    @Test
    fun aFirstProfileIsFoundByTheScreensThatSaidThereWasNoneOnComingBackToThem() {
        val account = Instance.newAccount()
        screen.startSignedIn(account)
        // The shopping lists stay open on their tab while the pantry, on another, leads to the profiles.
        screen.openTab(text(R.string.nav_shopping))
        screen.waitForText(text(R.string.shopping_no_profile_body))
        screen.openTab(text(R.string.nav_more))
        screen.onNodeWithText(text(R.string.pantry_title)).performClick()
        screen.waitForText(text(R.string.pantry_no_profile_body))
        screen.onNodeWithText(text(R.string.pantry_no_profile_cta)).performScrollTo().performClick()
        screen.waitForScreen(text(R.string.profiles_title))

        // Made through the API, as the web application makes it.
        Instance.newProfile(account)
        screen.pressTheBackArrow()
        screen.waitForText(text(R.string.pantry_empty_title))
        // The pantry has no bar of tabs: its way back leads to the screen it was opened from, which has.
        screen.pressTheBackArrow()
        screen.openTab(text(R.string.nav_shopping))
        screen.waitForText(text(R.string.shopping_no_plans_body))
    }

    @Test
    fun aProfileIsEditedItsPreferencesChangedInPlaceAndItIsDeleted() {
        val account = Instance.newAccount()
        val profileId = Instance.newProfile(account, name = "Ala")
        screen.signIn(account)

        screen.openTab(text(R.string.nav_more))
        screen.onNodeWithText(text(R.string.profiles_title)).performClick()
        screen.waitForText("Ala")
        screen.keepScreenshot("profiles-list")

        press(text(R.string.common_edit))
        screen.waitForText(text(R.string.profiles_editing, "Ala"))
        screen.onNodeWithText(text(R.string.profile_age)).performScrollTo().performTextReplacement("31")
        // A choice of neither of the two is kept as it was made.
        press(text(R.string.profile_sex))
        screen.onNode(hasText(text(R.string.sex_non_binary)) and hasAnyAncestor(isPopup())).performScrollTo().performClick()
        // What the chosen level of activity means stands under its field, and follows the choice.
        press(text(R.string.profile_activity_level))
        screen.onNode(hasText(text(R.string.activity_very_active)) and hasAnyAncestor(isPopup())).performScrollTo().performClick()
        screen.waitForText(text(R.string.profile_activity_hint_very_active))
        screen.keepScreenshot("profiles-what-a-level-means")
        // The water a day may stay empty and says so; the profile drinks more, and is reminded to.
        screen.openProfileSection(R.string.profile_section_goal)
        val water = hasText(text(R.string.profile_water_target)) and hasSetTextAction()
        screen.onNode(water).assert(hasStateDescription(text(R.string.common_optional)))
        screen.onNode(water).performScrollTo().performTextReplacement("2500")
        press(text(R.string.profile_water_reminders))
        screen.onNodeWithText(text(R.string.profile_water_reminders)).performScrollTo()
        screen.keepScreenshot("profiles-water-and-reminders")
        // Each change is kept as it is made: "Gotowe" keeps what the field being typed in holds, and leaves.
        press(text(R.string.profile_autosave_done))
        screen.waitForText(text(R.string.profiles_add))

        val edited = Instance.profile(account, profileId)
        assertEquals(31, edited.getInt("age"))
        assertEquals("non_binary", edited.getString("sex"))
        assertEquals("very_active", edited.getString("activityLevel"))
        assertEquals(2500, edited.getInt("waterTargetMl"))
        assertEquals(true, edited.getBoolean("waterReminders"))
        assertEquals(true, edited.getBoolean("cookingReminders"))
        // A weight shown in another unit and left as it was is kept to the hundredth it was.
        assertEquals(80.0, edited.getDouble("weightKg"), 0.0)

        press(text(R.string.allergen_soy))
        screen.waitForTheApi(20_000) {
            Instance.profile(account, profileId).getJSONObject("preferences").getJSONArray("allergens").let { it.length() == 1 && it.getString(0) == "soy" }
        }
        press(text(R.string.cuisine_italian))
        screen.waitForTheApi(20_000) {
            Instance.profile(account, profileId).getJSONObject("preferences").getJSONArray("preferredCuisines").let { it.length() == 1 && it.getString(0) == "italian" }
        }
        // Greek, which the instance names, is kept beside it in the instance's order.
        press(text(R.string.cuisine_greek))
        screen.waitForTheApi(20_000) {
            Instance.profile(account, profileId).getJSONObject("preferences").getJSONArray("preferredCuisines")
                .let { it.length() == 2 && it.getString(0) == "italian" && it.getString(1) == "greek" }
        }
        press(text(R.string.meatless_label))
        screen.waitForTheApi(20_000) { Instance.profile(account, profileId).getJSONObject("preferences").getBoolean("meatlessBreakfasts") }
        press(text(R.string.sweet_label))
        screen.waitForTheApi(20_000) { Instance.profile(account, profileId).getJSONObject("preferences").getBoolean("sweetBreakfasts") }
        screen.keepScreenshot("profiles-preferences")

        // Deleting stands in the card's menu, and asks first.
        screen.putKeyboardAway()
        screen.onNodeWithContentDescription(text(R.string.plans_action_for, text(R.string.profiles_options), "Ala")).performScrollTo().performClick()
        screen.onNode(hasText(text(R.string.common_delete)) and hasAnyAncestor(isPopup())).performScrollTo().performClick()
        screen.onNode(hasText(text(R.string.common_delete)) and hasAnyAncestor(isDialog())).pressInSight()
        screen.waitForText(text(R.string.profile_wizard_title))
        assertEquals(0, Instance.profiles(account).size)
    }

    @Test
    fun severalIngredientsOfOneSearchAreTickedAndAddedAtOnce() {
        val account = Instance.newAccount()
        val profileId = Instance.newProfile(account, name = "Ala")
        screen.startSignedIn(account)

        screen.openTab(text(R.string.nav_more))
        screen.onNodeWithText(text(R.string.profiles_title)).performClick()
        screen.waitForText("Ala")
        screen.onNode(hasSetTextAction() and hasText(text(R.string.profile_favourites)))
            .performScrollTo()
            .performTextInput(if (text(R.string.api_language) == "pl") "ser" else "cheese")
        // A result is a box to tick, as the preferences of breakfasts above it are.
        val result = isToggleable() and !hasText(text(R.string.meatless_label)) and !hasText(text(R.string.sweet_label))
        screen.waitUntil(20_000) { screen.onAllNodes(result).fetchSemanticsNodes().size >= 2 }
        screen.putKeyboardAway()

        // Every result is a row a finger can take, as tall as a button.
        val results = screen.onAllNodes(result)
        results.fetchSemanticsNodes().indices.forEach { results[it].assertHeightIsAtLeast(48.dp) }
        results[0].performScrollTo().performClick()
        results[1].performScrollTo().performClick()
        press(text(R.string.pickers_add_ticked, 2))
        screen.waitForTheApi {
            Instance.profile(account, profileId).optJSONObject("preferences")?.optJSONArray("favoriteIngredientIds")?.length() == 2
        }

        // So is each limit from labels to turn on, in the profile's form.
        press(text(R.string.common_edit))
        screen.waitForText(text(R.string.profiles_editing, "Ala"))
        screen.openProfileSection(R.string.profile_label_limits)
        listOf(
            R.string.profile_label_limit_salt_at_most,
            R.string.profile_label_limit_fiber_at_least,
            R.string.profile_label_limit_saturated_fat_at_most,
            R.string.profile_label_limit_sugars_at_most,
        ).forEach { screen.onNode(hasText(text(it)) and isToggleable()).performScrollTo().assertHeightIsAtLeast(48.dp) }

        // Saturated fat turned on starts at a tenth of the profile's target in whole grams, as the line under them says.
        val grams = Math.round(Instance.profileTarget(account, profileId) * 0.1 / 9).toInt()
        screen.waitForText(text(R.string.profile_label_limit_starts, grams))
        screen.onNode(hasText(text(R.string.profile_label_limit_saturated_fat_at_most)) and isToggleable()).performScrollTo().performClick()
        screen.onNode(hasSetTextAction() and hasText(grams.toString())).performScrollTo().assertExists()
    }

    @Test
    fun aFoodAddedToTheFoodsToAvoidOffersItsKinToAvoidAsWell() {
        val account = Instance.newAccount()
        val profileId = Instance.newProfile(account, name = "Ala")
        val polish = text(R.string.api_language) == "pl"
        screen.startSignedIn(account)

        screen.openTab(text(R.string.nav_more))
        screen.onNodeWithText(text(R.string.profiles_title)).performClick()
        screen.waitForText("Ala")
        screen.onNode(hasSetTextAction() and hasText(text(R.string.profile_avoided)))
            .performScrollTo()
            .performTextInput(if (polish) "cebula" else "onion")
        val onion = hasText(if (polish) "Cebula" else "Onion") and isToggleable()
        screen.waitUntil(20_000) { screen.onAllNodes(onion).fetchSemanticsNodes().isNotEmpty() }
        screen.putKeyboardAway()
        screen.onNode(onion).performScrollTo().performClick()
        press(text(R.string.pickers_add_ticked, 1))
        val avoided = { Instance.profile(account, profileId).optJSONObject("preferences")?.optJSONArray("excludedIngredientIds")?.length() }
        screen.waitForTheApi { avoided() == 1 }

        // Its kin are offered to avoid as well. The red onion is taken and leaves the offer; the rest goes with a no.
        val asks = text(R.string.profile_avoided_kin)
        screen.waitForText(asks)
        val kin = hasText(text(R.string.pickers_add_kin, if (polish) "Cebula czerwona" else "Red onion")) and hasClickAction()
        screen.onNode(kin).performScrollTo()
        screen.keepScreenshot("profiles-the-kin-of-a-food-to-avoid")
        screen.onNode(kin).performClick()
        screen.waitForTheApi { avoided() == 2 }
        screen.waitUntil(20_000) { screen.onAllNodes(kin).fetchSemanticsNodes().isEmpty() }
        press(text(R.string.pickers_kin_no))
        screen.waitUntil(20_000) { screen.onAllNodesWithText(asks).fetchSemanticsNodes().isEmpty() }
    }

    @Test
    fun theCalculatorIsTheWebApplicationsAndOpensInTheBrowser() {
        val account = Instance.newAccount()
        screen.startSignedIn(account)

        screen.openTab(text(R.string.nav_more))
        screen.waitForText(text(R.string.web_opens_in_the_browser))
        screen.keepScreenshot("more-the-calculator-in-the-browser")
        opensSignedInTheBrowser("/calculator") {
            screen.onNodeWithText(text(R.string.calculator_title)).performClick()
        }
    }
}
