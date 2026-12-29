// Copyright (C) 2026 White Ravens. AGPL-3.0-only with an additional term; see LICENSE and NOTICE.

package net.whiteravens.dietapp

import android.content.pm.ActivityInfo
import android.content.res.Configuration
import android.os.ParcelFileDescriptor
import androidx.activity.BackEventCompat
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.runner.lifecycle.ActivityLifecycleMonitorRegistry
import androidx.test.runner.lifecycle.Stage
import net.whiteravens.dietapp.testing.Instance
import net.whiteravens.dietapp.testing.eatenToday
import net.whiteravens.dietapp.testing.hasShownText
import net.whiteravens.dietapp.testing.keepScreenshot
import net.whiteravens.dietapp.testing.openTab
import net.whiteravens.dietapp.testing.openTheDashboardsMore
import net.whiteravens.dietapp.testing.plural
import net.whiteravens.dietapp.testing.pressBack
import net.whiteravens.dietapp.testing.shown
import net.whiteravens.dietapp.testing.signIn
import net.whiteravens.dietapp.testing.text
import net.whiteravens.dietapp.testing.waitForText
import net.whiteravens.dietapp.testing.waitForTheDay
import net.whiteravens.dietapp.testing.waitForTheShell
import net.whiteravens.dietapp.ui.common.formatDayDate
import net.whiteravens.dietapp.ui.navigation.WIDE_FROM
import net.whiteravens.dietapp.ui.navigation.isWide
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.Timeout
import org.junit.runner.RunWith
import java.time.LocalDate
import java.util.concurrent.TimeUnit

/**
 * The app in a wide window, a tablet held sideways: its tabs stand in a rail down the window's start in place of the
 * bar at its bottom, each opening its screen beside the rail, and a screen no tab opens has the window to itself; the
 * account's settings stand beside the section open, the pantry beside the shopping list, a recipe beside the list of
 * them and a plan's days beside the day open; a window made narrower has each on a screen of its own; a phone held
 * sideways, however wide, keeps the bar. The workflow's tablet runs these told that its window is wide (`wide=true`),
 * so that one that is not fails them; on a phone the tablet's journeys are skipped, and on a tablet the phone's.
 */
@RunWith(AndroidJUnit4::class)
class WideScreenTest {
    /**
     * A journey that hangs, as one could where the window's size changes under it, fails within minutes and says where
     * it stood, rather than holding the run until its limit ends every journey after it unread.
     */
    @get:Rule(order = 0)
    val limit: Timeout = Timeout.builder().withTimeout(4, TimeUnit.MINUTES).withLookingForStuckThread(true).build()

    @get:Rule(order = 1)
    val screen = createAndroidComposeRule<MainActivity>()

    private val isTab = SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Tab)

    /**
     * The window's width and height as it is now: the activity in front's, read on its thread without waiting for its
     * screen to settle; none while no activity is in front or its window has no size yet, as while it starts again.
     */
    private fun windowNow(): Pair<Dp, Dp>? {
        var size: Pair<Dp, Dp>? = null
        InstrumentationRegistry.getInstrumentation().runOnMainSync {
            val shown = ActivityLifecycleMonitorRegistry.getInstance().getActivitiesInStage(Stage.RESUMED).firstOrNull()
            val view = shown?.window?.decorView
            if (view != null && view.width > 0) {
                val density = shown.resources.displayMetrics.density
                size = (view.width / density).dp to (view.height / density).dp
            }
        }
        return size
    }

    /** The window's width and height, once an activity in front has one. */
    private fun window(): Pair<Dp, Dp> {
        var size: Pair<Dp, Dp>? = null
        screen.waitUntil(10_000) { windowNow()?.also { size = it } != null }
        return size!!
    }

    /** The labels of the app's five tabs, which a screen's own tabs, such as the recipes' two, are not among. */
    private val labels by lazy {
        listOf(R.string.tab_dashboard, R.string.tab_meal_plans, R.string.nav_recipes, R.string.nav_shopping, R.string.nav_more)
            .map { shown(text(it)) }
    }

    /**
     * Runs [narrowed] in a window 800 dp across, as a tablet folded or a window made narrower has it, the window's own
     * size again afterwards, however [narrowed] ends.
     */
    private fun inANarrowerWindow(narrowed: () -> Unit) {
        val density = screen.activity.resources.displayMetrics.density
        val (_, height) = window()
        val automation = InstrumentationRegistry.getInstrumentation().uiAutomation
        // Read to its end: the command has done its work once its output closes.
        fun wm(size: String) = ParcelFileDescriptor.AutoCloseInputStream(automation.executeShellCommand("wm size $size")).use { it.readBytes() }
        fun wideNow() = windowNow()?.let { (width, height) -> isWide(width, height) }
        wm("${(800 * density).toInt()}x${(height.value * density).toInt()}")
        try {
            screen.waitUntil(10_000) { wideNow() == false }
            narrowed()
        } finally {
            wm("reset")
            screen.waitUntil(10_000) { wideNow() == true }
        }
    }

    /** Where each of the app's tabs stands in the window, in their order. */
    private fun tabs(): List<Rect> = screen.onAllNodes(isTab).fetchSemanticsNodes()
        .filter { node -> node.config.getOrNull(SemanticsProperties.Text).orEmpty().any { it.text in labels } }
        .map { it.boundsInRoot }

    /** Where each of [sought] stands in the window now; null for one that is not there. */
    private fun places(vararg sought: SemanticsMatcher): List<Offset?> =
        sought.map { screen.onAllNodes(it).fetchSemanticsNodes().firstOrNull()?.positionInRoot }

    /** Where each of [sought] stands in every frame of the change of screens [act] begins, which a test's clock would otherwise run through. */
    private fun throughTheChange(vararg sought: SemanticsMatcher, act: () -> Unit): List<List<Offset?>> {
        screen.waitForIdle()
        screen.mainClock.autoAdvance = false
        try {
            act()
            val frames = List(FRAMES) {
                screen.mainClock.advanceTimeByFrame()
                places(*sought)
            }
            return sought.indices.map { which -> frames.map { it[which] } }
        } finally {
            screen.mainClock.autoAdvance = true
            screen.waitForIdle()
        }
    }

    /** Goes on in a wide window only: fails in one that is not where the run says it is wide, else skips there. */
    private fun inAWideWindow() {
        val (width, height) = window()
        if (InstrumentationRegistry.getArguments().getString("wide") == "true") {
            assertTrue("a window of $width by $height is not wide", isWide(width, height))
        } else {
            assumeTrue("a window of $width by $height is not wide", isWide(width, height))
        }
    }

    @Test
    fun theTabsStandInARailDownTheWindowsStartAndEachOpensItsScreenBesideIt() {
        inAWideWindow()
        val account = Instance.newAccount()
        val profileId = Instance.newProfile(account, name = "Ala")
        Instance.newPlan(account, profileId, days = 7)
        screen.signIn(account)
        screen.waitForTheShell()
        screen.waitForTheDay()

        // Five tabs one under another, in a rail at the window's start.
        val (width, _) = window()
        val density = screen.activity.resources.displayMetrics.density
        val rail = tabs()
        assertEquals("$rail", 5, rail.size)
        rail.zipWithNext().forEach { (above, below) ->
            assertEquals("one under another: $rail", above.center.x, below.center.x, 1f)
            assertTrue("one under another: $rail", below.top >= above.bottom - 1f)
        }
        assertTrue("at the window's start: $rail", rail.all { it.right <= width.value * density / 4 })
        // The dashboard, a screen of one column, stands in a column of 840 dp at most in the middle of the room the rail
        // leaves it: what was eaten of its day starts no nearer the rail than half of what the column leaves of the room.
        val railEnd = rail.maxOf { it.right }
        val eaten = screen.onAllNodes(hasShownText(eatenToday("0", "\u0000").substringAfter("\u0000"), substring = true))[0].fetchSemanticsNode().boundsInRoot
        val margin = (width.value * density - railEnd - 840 * density) / 2
        assertTrue("in the middle: $eaten, the rail to ${railEnd}px", eaten.left >= railEnd + margin - 1)
        screen.keepScreenshot("wide-dashboard")

        // Each tab opens its screen beside the rail, which stays, the tab chosen.
        listOf(
            Triple(R.string.tab_meal_plans, text(R.string.nav_meal_plans), "wide-plans"),
            Triple(R.string.nav_recipes, text(R.string.nav_recipes), "wide-recipes"),
            Triple(R.string.nav_shopping, text(R.string.nav_shopping), "wide-shopping"),
            Triple(R.string.nav_more, text(R.string.about_title), "wide-more"),
        ).forEach { (tab, title, picture) ->
            screen.openTab(text(tab))
            // The screen's own title, not the tab's label, which may be the same words.
            screen.waitUntil(20_000) { screen.onAllNodes(hasText(shown(title)) and !isTab).fetchSemanticsNodes().isNotEmpty() }
            screen.onNode(hasText(shown(text(tab))) and isTab).assertIsSelected()
            assertEquals(rail, tabs())
            screen.keepScreenshot(picture)
        }

        // A plan, which no tab opens, has the window to itself; back on the dashboard, the rail is there again.
        screen.openTab(text(R.string.tab_dashboard))
        screen.openTheDashboardsMore()
        screen.onNodeWithText(text(R.string.overview_open)).performScrollTo().performClick()
        screen.waitUntil(20_000) { screen.onAllNodes(hasContentDescription(text(R.string.plans_options))).fetchSemanticsNodes().isNotEmpty() }
        assertEquals(emptyList<Rect>(), tabs())
        screen.keepScreenshot("wide-a-plan")
        screen.onNodeWithContentDescription(text(R.string.common_back)).performClick()
        screen.waitForTheShell()
        assertEquals(rail, tabs())
    }

    @Test
    fun theListOfPlansAndThePlanOpenedFromItStandWhereTheyAreAsTheRailGoesAndComes() {
        inAWideWindow()
        val account = Instance.newAccount()
        val profileId = Instance.newProfile(account, name = "Ala")
        Instance.newPlan(account, profileId)
        screen.signIn(account)
        screen.waitForTheShell()
        screen.openTab(text(R.string.tab_meal_plans))
        val card = hasText(shown(plural(R.plurals.plans_plan_summary, 2, 2, text(R.string.diet_balanced)))) and hasClickAction()
        screen.waitUntil(30_000) { screen.onAllNodes(card).fetchSemanticsNodes().isNotEmpty() }
        val list = hasText(shown(text(R.string.nav_meal_plans))) and !isTab
        val back = hasContentDescription(text(R.string.common_back))
        val listStands = setOf(places(list)[0])
        val open = { screen.onAllNodes(card)[0].performClick() }

        // The plan has the window to itself, and grows into it with the list in sight around it.
        val opening = throughTheChange(list) { open() }
        assertEquals("The list as the rail goes", listStands, opening[0].filterNotNull().toSet())
        assertEquals("The rail is gone", emptyList<Rect>(), tabs())
        val planStands = places(back)[0]!!

        // It goes back into its card from the whole of the window, the rail already there.
        val (lists, plans) = throughTheChange(list, back) { screen.onNode(back).performClick() }
        assertEquals("The list as the rail comes", listStands, lists.filterNotNull().toSet())
        val moved = (plans.first()!! - planStands).getDistance() / screen.activity.resources.displayMetrics.density
        assertTrue("The plan sets off from where it stands: ${plans.filterNotNull()}, from $planStands", moved < 8)
        assertEquals("The rail is there", 5, tabs().size)

        // Under the back gesture the rail is there with the list, under the plan the finger holds.
        open()
        screen.waitForIdle()
        val dispatcher = screen.activity.onBackPressedDispatcher
        val gone = { far: Float -> BackEventCompat(touchX = 600f * far, touchY = 900f, progress = far, swipeEdge = BackEventCompat.EDGE_LEFT) }
        val held = throughTheChange(list) {
            screen.runOnUiThread { dispatcher.dispatchOnBackStarted(gone(0f)) }
            screen.runOnUiThread { dispatcher.dispatchOnBackProgressed(gone(0.5f)) }
        }
        assertEquals("The list under the plan held half way", listStands, held[0].filterNotNull().toSet())
        assertEquals("The rail under the plan held half way", 5, tabs().size)
        screen.onNode(isTab and hasText(text(R.string.tab_meal_plans))).assertIsSelected()
        val letGo = throughTheChange(list) { screen.runOnUiThread { dispatcher.onBackPressed() } }
        assertEquals("The list as the plan is let go", listStands, letGo[0].filterNotNull().toSet())
        assertEquals("The rail is there after the gesture", 5, tabs().size)
    }

    @Test
    fun theAccountsSettingsStandBesideTheSectionOpenAndGoingBackLeavesThem() {
        inAWideWindow()
        val account = Instance.newAccount()
        Instance.newProfile(account, name = "Ala")
        screen.signIn(account)
        screen.waitForTheShell()
        screen.openTab(text(R.string.nav_more))
        screen.onNodeWithText(text(R.string.account_title)).performClick()

        // The list, and beside it its first section open, its row marked.
        screen.waitForText(account.email)
        screen.waitForText(text(R.string.account_weight_unit_hint))
        val unit = hasText(shown(text(R.string.account_weight_unit))) and hasClickAction()
        screen.onNode(unit).assertIsSelected()
        screen.keepScreenshot("wide-account-settings")

        // Another section opens beside the list, which stays, the mark on its row.
        val palette = hasText(shown(text(R.string.appearance_palette))) and hasClickAction()
        screen.onNode(palette).performScrollTo().performClick()
        screen.onNode(palette).assertIsSelected()
        screen.onNode(unit).assertIsNotSelected()
        screen.onNodeWithText(account.email).assertIsDisplayed()
        screen.keepScreenshot("wide-account-settings-palette")

        // In a narrower window the section chosen has the screen, and goes back to the list.
        inANarrowerWindow {
            screen.waitUntil(20_000) { screen.onAllNodesWithText(account.email).fetchSemanticsNodes().isEmpty() }
            screen.onNodeWithContentDescription(text(R.string.common_back)).performClick()
            screen.waitForText(account.email)
        }

        // Going back leaves the settings, with the list on the screen there is nothing to go back to within them.
        screen.pressBack()
        screen.waitForText(text(R.string.about_title))
    }

    @Test
    fun thePantryStandsBesideTheShoppingList() {
        inAWideWindow()
        val account = Instance.newAccount()
        val profileId = Instance.newProfile(account, name = "Ala")
        val planId = Instance.newPlan(account, profileId, days = 3)
        Instance.newShoppingList(account, planId, LocalDate.now(), LocalDate.now().plusDays(2))
        val language = text(R.string.api_language)
        val (eggId, egg) = Instance.ingredient(account, "Large egg", language)
        Instance.stock(account, profileId, eggId, 6.0, "piece", LocalDate.now().plusDays(10))
        screen.signIn(account)
        screen.waitForTheShell()

        // The list and the pantry, each with its own title; the pantry has no way back beside the list.
        screen.openTab(text(R.string.nav_shopping))
        screen.waitUntil(20_000) { screen.onAllNodes(hasText(shown(text(R.string.nav_shopping))) and !isTab).fetchSemanticsNodes().isNotEmpty() }
        screen.waitForText(text(R.string.pantry_title))
        screen.waitForText(egg, substring = true)
        assertEquals(0, screen.onAllNodesWithContentDescription(text(R.string.common_back)).fetchSemanticsNodes().size)
        screen.keepScreenshot("wide-shopping-and-pantry")
    }

    @Test
    fun aRecipeOpensBesideTheListAndGoesOnOnItsOwnScreenInANarrowerWindow() {
        inAWideWindow()
        val account = Instance.newAccount()
        screen.signIn(account)
        screen.waitForTheShell()
        screen.openTab(text(R.string.nav_recipes))

        // Nothing open yet: the pane beside the list says what opens there. The first recipe of the list is opened by
        // its card, which says whether it is the one open, as the tabs, the app's and the list's own, say it too. No
        // search: a keyboard put away just before the window changes its size has left the screen never settling.
        screen.waitForText(text(R.string.recipes_pick))
        val cards = SemanticsMatcher.keyIsDefined(SemanticsProperties.Selected) and hasClickAction() and !isTab
        screen.waitUntil(20_000) { screen.onAllNodes(cards).fetchSemanticsNodes().isNotEmpty() }
        // The card says the meals the recipe is for before its name.
        val title = screen.onAllNodes(cards)[0].fetchSemanticsNode().config[SemanticsProperties.Text][1].text
        val card = cards and hasText(title)
        screen.onAllNodes(card)[0].performClick()

        // The recipe beside the list, which marks its card; the rail stays, and the recipe has no way back of its own.
        screen.waitForText(text(R.string.recipes_ingredients))
        screen.onAllNodes(card)[0].assertIsSelected()
        assertEquals(5, tabs().size)
        assertEquals(0, screen.onAllNodesWithContentDescription(text(R.string.common_back)).fetchSemanticsNodes().size)
        screen.keepScreenshot("wide-recipes-a-recipe")

        // A narrower window: the recipe goes on on a screen of its own, which goes back to the list.
        inANarrowerWindow {
            screen.waitUntil(20_000) { screen.onAllNodesWithContentDescription(text(R.string.common_back)).fetchSemanticsNodes().isNotEmpty() }
            screen.waitForText(text(R.string.recipes_ingredients))
            screen.waitForText(title)
            assertEquals(emptyList<Rect>(), tabs())
            screen.keepScreenshot("narrower-a-recipe")
        }

        // Wide again, the recipe is back beside the list, which marks it.
        screen.waitUntil(20_000) { tabs().size == 5 }
        screen.waitForText(text(R.string.recipes_ingredients))
        screen.onAllNodes(card)[0].assertIsSelected()
    }

    @Test
    fun aPlansDaysStandBesideTheDayOpenWhichStaysOpenInANarrowerWindow() {
        inAWideWindow()
        val account = Instance.newAccount()
        val profileId = Instance.newProfile(account, name = "Ala")
        val planId = Instance.newPlan(account, profileId, days = 7)
        Instance.skipDay(account, planId, 2)
        screen.signIn(account)
        screen.waitForTheShell()
        screen.waitForTheDay()
        screen.openTheDashboardsMore()
        screen.onNodeWithText(text(R.string.overview_open)).performScrollTo().performClick()
        screen.waitUntil(20_000) { screen.onAllNodes(hasContentDescription(text(R.string.plans_options))).fetchSemanticsNodes().isNotEmpty() }

        // The days in a list beside the day open, today's at first, marked.
        val today = LocalDate.now()
        val day = { date: LocalDate -> hasText(shown(formatDayDate(date.toString())), substring = true) and hasClickAction() }
        screen.onNode(day(today)).assertIsSelected()
        screen.keepScreenshot("wide-a-plans-days")

        // Another day chosen opens beside the list, which marks it: the day skipped says so.
        val skipped = today.plusDays(2)
        screen.onNode(day(skipped)).performScrollTo().performClick()
        screen.waitForText(text(R.string.plans_day_skipped))
        screen.onNode(day(skipped)).assertIsSelected()
        screen.onNode(day(today)).assertIsNotSelected()
        screen.keepScreenshot("wide-a-plan-a-day-skipped")

        // In a narrower window the day chosen stays open, under the row of the days' chips.
        inANarrowerWindow {
            screen.waitForText(text(R.string.plans_day_skipped))
            screen.keepScreenshot("narrower-a-plan")
        }
    }

    @Test
    fun aPhoneHeldSidewaysKeepsTheTabsInTheBarAtTheBottom() {
        val (width, height) = window()
        assumeTrue("a window of $width by $height is not a phone's held upright", width < WIDE_FROM && height > width)
        val account = Instance.newAccount()
        Instance.newProfile(account, name = "Ala")
        screen.signIn(account)
        screen.waitForTheShell()

        try {
            screen.activity.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE
            screen.waitUntil(10_000) { screen.activity.resources.configuration.orientation == Configuration.ORIENTATION_LANDSCAPE }
            screen.waitForTheShell()
            val (across, down) = window()
            // Held sideways, the phone is as wide as a tablet's window: only its height keeps it a phone.
            assumeTrue("a phone of $across by $down held sideways is narrower than a wide window", across >= WIDE_FROM)
            screen.waitForTheDay()

            // Five tabs side by side, in the bar at the bottom of the window.
            val density = screen.activity.resources.displayMetrics.density
            val bar = tabs()
            assertEquals("$bar", 5, bar.size)
            bar.zipWithNext().forEach { (before, after) ->
                assertEquals("side by side: $bar", before.center.y, after.center.y, 1f)
                assertTrue("side by side: $bar", after.left >= before.right - 1f)
            }
            assertTrue("at the window's bottom: $bar", bar.all { it.top >= down.value * density / 2 })
            screen.keepScreenshot("phone-held-sideways")
        } finally {
            screen.activity.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
        }
    }

    private companion object {
        /** A change of screens takes three tenths of a second, 19 frames; the rest are the frames it starts in and stands in. */
        const val FRAMES = 28
    }
}
