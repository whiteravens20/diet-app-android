// Copyright (C) 2026 White Ravens. AGPL-3.0-only with an additional term; see LICENSE and NOTICE.

package net.whiteravens.dietapp

import android.Manifest
import android.app.LocaleConfig
import android.app.LocaleManager
import android.app.NotificationManager
import android.os.Build
import android.os.LocaleList
import android.os.SystemClock
import android.view.accessibility.AccessibilityNodeInfo
import androidx.annotation.RequiresApi
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasScrollToNodeAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.runner.lifecycle.ActivityLifecycleMonitorRegistry
import androidx.test.runner.lifecycle.Stage
import net.whiteravens.dietapp.notify.PhoneNotifier
import net.whiteravens.dietapp.testing.Account
import net.whiteravens.dietapp.testing.Instance
import net.whiteravens.dietapp.testing.airplaneMode
import net.whiteravens.dietapp.testing.boxOf
import net.whiteravens.dietapp.testing.clickFirst
import net.whiteravens.dietapp.testing.keepScreenshot
import net.whiteravens.dietapp.testing.openAccountSection
import net.whiteravens.dietapp.testing.openAccountSettings
import net.whiteravens.dietapp.testing.openTab
import net.whiteravens.dietapp.testing.plural
import net.whiteravens.dietapp.testing.pressTheBackArrow
import net.whiteravens.dietapp.testing.pullDown
import net.whiteravens.dietapp.testing.scrollToText
import net.whiteravens.dietapp.testing.shown
import net.whiteravens.dietapp.testing.startSignedIn
import net.whiteravens.dietapp.testing.text
import net.whiteravens.dietapp.testing.unfoldOnTheDashboard
import net.whiteravens.dietapp.testing.waitForScreen
import net.whiteravens.dietapp.testing.waitForText
import net.whiteravens.dietapp.testing.waitUntilInTheApp
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.ExternalResource
import org.junit.rules.Timeout
import org.junit.runner.RunWith
import java.time.LocalDate
import java.util.Locale
import java.util.concurrent.TimeUnit

/**
 * A language of the application's own, chosen on the page of the phone's settings that the account's settings lead to:
 * the application's words, and the names of dishes and foods, which the API gives in the language asked in.
 */
@RunWith(AndroidJUnit4::class)
class AppLanguageTest {
    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val app = instrumentation.targetContext

    /** The language of the phone, which the application speaks until another is chosen for it, and the other one it ships. */
    private val ours = Locale.getDefault().language
    private val other = if (ours == "pl") "en" else "pl"

    /** A journey that waits on the system's own page fails within minutes where that page does not come. */
    @get:Rule(order = 0)
    val limit: Timeout = Timeout.builder().withTimeout(6, TimeUnit.MINUTES).withLookingForStuckThread(true).build()

    /** The language chosen outlives the application's screens: once they are closed, the phone's is given back to the journeys that follow. */
    @get:Rule(order = 1)
    val given = object : ExternalResource() {
        override fun after() {
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return
            app.getSystemService(LocaleManager::class.java).applicationLocales = LocaleList.getEmptyLocaleList()
            val deadline = SystemClock.uptimeMillis() + PAGE_MILLIS
            while (Locale.getDefault().language != ours && SystemClock.uptimeMillis() < deadline) SystemClock.sleep(100)
        }
    }

    @get:Rule(order = 2)
    val screen = createAndroidComposeRule<MainActivity>()

    @After
    fun backOnline() = screen.airplaneMode(false)

    /** What the screens name from the account's data, as the API names it in one language. */
    private class Names(val dish: String, val recipe: String, val bought: String, val kept: String, val leftOut: String)

    /** An account of one profile with a plan of two days, the list of what it takes, eggs at home and garlic left out. */
    private inner class Kitchen {
        val account: Account = Instance.newAccount()
        private val profileId = Instance.newProfile(account, name = "Ala")
        private val planId: String

        init {
            Instance.leaveOut(account, profileId, listOf("Garlic"))
            planId = Instance.newPlan(account, profileId)
            Instance.newShoppingList(account, planId, LocalDate.now(), LocalDate.now().plusDays(1))
            Instance.stock(account, profileId, Instance.ingredient(account, "Large egg", "en").first, 6.0, "piece", LocalDate.now().plusDays(9))
        }

        fun namesIn(language: String): Names {
            val elsewhere = Instance.shoppingRows(account, planId, if (language == "pl") "en" else "pl").keys
            return Names(
                dish = Instance.firstDayRecipes(account, planId, language).first(),
                recipe = Instance.recipes(account, 1, language).single().second,
                bought = Instance.shoppingRows(account, planId, language).keys.first { it !in elsewhere },
                kept = Instance.ingredient(account, "Large egg", language).second,
                leftOut = Instance.ingredient(account, "Garlic", language).second,
            )
        }
    }

    @Test
    fun aLanguageChosenOnThePhonesPageIsTheApplicationsWithEveryDishAndFoodNamedInItUntilThePhonesIsChosenAgain() {
        assumeTrue(NO_PAGE, Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU)
        val kitchen = Kitchen()
        val (before, after) = kitchen.namesIn(ours) to kitchen.namesIn(other)
        instrumentation.uiAutomation.grantRuntimePermission(app.packageName, Manifest.permission.POST_NOTIFICATIONS)
        // The phone is where it is, whatever the application speaks: body weights are in the unit of that country.
        val unit = if (app.getSystemService(LocaleManager::class.java).systemLocales[0].country == "US") "lb" else "kg"

        screen.startSignedIn(kitchen.account)
        screen.unfoldOnTheDashboard(text(R.string.weight_line_title))
        screen.scrollToText(text(R.string.weight_today, unit))
        everyScreenNames(before)
        // The application's notifications have a name in the phone's settings.
        screen.openAccountSection(kitchen.account, R.string.phone_notifications_title)
        screen.onNodeWithText(text(R.string.phone_notifications_show)).performScrollTo().performClick()
        screen.waitUntil(10_000) { nameOfTheNotifications() == text(R.string.phone_notifications_channel) }
        screen.pressTheBackArrow()
        screen.pressTheBackArrow()

        // The page of the phone's settings offers the languages the application ships, and no other.
        assertEquals(listOf("en", "pl"), LocaleConfig(app).supportedLocales?.let { list -> (0 until list.size()).map { list[it].toLanguageTag() } }?.sorted())
        // The phone's language chosen as the application's own changes no word, and the row says whose it is. Given back, it
        // leaves nothing for Android to make the screen anew for: the row reads whose it is when the screen is in front again.
        assertSaid(kitchen.account, text(R.string.app_language_phone, nameOf(ours)))
        screen.keepScreenshot("language-as-on-the-phone")
        openThePage()
        screen.keepScreenshot("language-the-phones-page")
        pressOnThePage(ours) { rows -> rows.of(ours) }
        assertSaid(ofItsOwn(ours))
        openThePage()
        pressOnThePage(ours) { rows -> rows.asOnThePhone() }
        assertSaid(text(R.string.app_language_phone, nameOf(ours)))

        // The other language chosen: the application comes back in it, and every screen names what it shows in it.
        openThePage()
        pressOnThePage(other) { rows -> rows.of(other) }
        assertSaid(ofItsOwn(other))
        screen.keepScreenshot("language-of-its-own")
        screen.waitUntil(10_000) { nameOfTheNotifications() == text(R.string.phone_notifications_channel) }
        screen.pressTheBackArrow()
        everyScreenNames(after)
        screen.openTab(text(R.string.tab_dashboard))
        screen.scrollToText(text(R.string.weight_today, unit))
        screen.keepScreenshot("language-the-weights-unit-of-the-country")

        // The phone's own again.
        screen.openAccountSettings(kitchen.account)
        openThePage()
        pressOnThePage(ours) { rows -> rows.asOnThePhone() }
        assertSaid(text(R.string.app_language_phone, nameOf(ours)))
        screen.pressTheBackArrow()
        everyScreenNames(before)
    }

    @Test
    fun aPlanOpenWhileTheLanguageChangesIsNamedInTheNewOneAtOnceAndSoIsTheListBehindIt() {
        assumeTrue(NO_PAGE, Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU)
        val kitchen = Kitchen()
        val (before, after) = kitchen.namesIn(ours) to kitchen.namesIn(other)
        screen.startSignedIn(kitchen.account)
        openThePlan()
        val opened = SystemClock.uptimeMillis()
        screen.scrollToText(before.dish)

        choose(other)
        screen.scrollToText(after.dish)
        // Sooner than a screen that comes back to the front reads anew what it shows: the language is what had it read.
        assertTrue("the plan was read anew before it was due", SystemClock.uptimeMillis() - opened < DUE_MILLIS)
        screen.keepScreenshot("language-a-plan-open-meanwhile")
        screen.pressTheBackArrow()
        screen.waitUntilInTheApp(20_000) { screen.onAllNodes(theCard()).fetchSemanticsNodes().isNotEmpty() }
    }

    @Test
    fun aLanguageChosenWithoutANetworkChangesTheWordsAtOnceAndTheNamesWithTheNextReadThatHasOne() {
        assumeTrue(NO_PAGE, Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU)
        val kitchen = Kitchen()
        val (before, after) = kitchen.namesIn(ours) to kitchen.namesIn(other)
        screen.startSignedIn(kitchen.account)
        openThePlan()
        screen.scrollToText(before.dish)

        screen.airplaneMode(true)
        choose(other)
        // The copy on the phone is all there is: said to be one in the new language, its dishes named as they were read.
        screen.waitForText(text(R.string.offline_cached, TIME).substringBefore(TIME), substring = true, timeoutMillis = 40_000)
        screen.scrollToText(before.dish)
        screen.keepScreenshot("language-changed-without-a-network")

        screen.airplaneMode(false)
        screen.pullDown()
        screen.scrollToText(after.dish)
    }

    @Test
    fun aPhoneThatKeepsNoLanguageForOneApplicationHasNoRowForIt() {
        assumeTrue("the phone's settings have a page for the application's language", Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU)
        val account = Instance.newAccount()
        screen.startSignedIn(account)
        screen.openAccountSettings(account)
        screen.onNodeWithText(text(R.string.appearance_palette)).performScrollTo()
        screen.onAllNodesWithText(text(R.string.app_language_title)).assertCountEquals(0)
        screen.keepScreenshot("language-no-row-on-an-older-android")
    }

    /** Goes to each screen that names dishes and foods, and waits for it to name them as [names] has them; ends on the list of "More". */
    private fun everyScreenNames(names: Names) {
        val language = text(R.string.api_language)
        openThePlan()
        screen.scrollToText(names.dish)
        screen.keepScreenshot("language-$language-plan")
        screen.pressTheBackArrow()

        screen.openTab(text(R.string.nav_recipes))
        // The list's first, at its top as the tab opens: waited for while the list is read anew in the language, for a scroll
        // that looks for it before that goes through the whole list, a page at a time, and outlasts any wait.
        screen.waitUntilInTheApp(30_000) { screen.onAllNodes(hasText(shown(names.recipe)) and hasClickAction()).fetchSemanticsNodes().isNotEmpty() }
        screen.keepScreenshot("language-$language-recipes")

        screen.openTab(text(R.string.nav_shopping))
        // The list itself is scrolled, not the row of plans above it, which scrolls sideways.
        val list = hasScrollToNodeAction() and SemanticsMatcher.keyIsDefined(SemanticsProperties.VerticalScrollAxisRange)
        val row = boxOf(names.bought)
        screen.waitUntilInTheApp(30_000) { runCatching { screen.onNode(list).performScrollToNode(row) }.isSuccess }
        screen.keepScreenshot("language-$language-shopping")

        screen.openTab(text(R.string.nav_more))
        screen.onNodeWithText(text(R.string.pantry_title)).performClick()
        screen.scrollToText(names.kept)
        screen.keepScreenshot("language-$language-pantry")
        screen.pressTheBackArrow()

        screen.onNodeWithText(text(R.string.diary_title)).performClick()
        screen.waitForScreen(text(R.string.diary_title))
        screen.scrollToText(names.dish)
        screen.keepScreenshot("language-$language-diary")
        screen.pressTheBackArrow()

        // What a profile leaves out is named on its card, in the column of the profiles.
        screen.onNodeWithText(text(R.string.profiles_title)).performClick()
        screen.waitForText(names.leftOut)
        screen.pressTheBackArrow()
    }

    /** The card of the plan in the list of plans. */
    private fun theCard() = hasText(shown(plural(R.plurals.plans_plan_summary, 2, 2, text(R.string.diet_balanced)))) and hasClickAction()

    private fun openThePlan() {
        screen.openTab(text(R.string.tab_meal_plans))
        screen.clickFirst(theCard())
    }

    /** What the row of the application's language says, once it does: opened from the account's settings, or on them already. */
    private fun assertSaid(account: Account, words: String) {
        screen.openAccountSettings(account)
        assertSaid(words)
    }

    private fun assertSaid(words: String) {
        val row = hasText(text(R.string.app_language_title)) and hasText(shown(words)) and hasClickAction()
        screen.waitUntilInTheApp(20_000) { screen.onAllNodes(row).fetchSemanticsNodes().isNotEmpty() }
        screen.onNode(row).performScrollTo()
    }

    /** A language named in itself, and as the row names one of the application's own. */
    private fun nameOf(language: String): String = Locale.forLanguageTag(language).let { it.getDisplayLanguage(it) }
    private fun ofItsOwn(language: String): String = nameOf(language).replaceFirstChar { it.titlecase(Locale.forLanguageTag(language)) }

    /** The name the phone's settings give the application's notifications. */
    private fun nameOfTheNotifications(): String? =
        app.getSystemService(NotificationManager::class.java).getNotificationChannel(PhoneNotifier.CHANNEL)?.name?.toString()

    /** Chooses [language] for the application as the phone's settings do, with no page in front of the screen that is open. */
    @RequiresApi(Build.VERSION_CODES.TIRAMISU)
    private fun choose(language: String) {
        app.getSystemService(LocaleManager::class.java).applicationLocales = LocaleList.forLanguageTags(language)
        waitForTheScreenIn(language)
    }

    /**
     * Waits for the application's screen to be in front in [language]: Android makes it anew for another one. Asked of
     * Android, not of Compose, whose wait for the next frame of a screen that goes meanwhile has no end.
     */
    private fun waitForTheScreenIn(language: String) = waitForThePhone("the application is in front in \"$language\"") {
        var spoken: String? = null
        instrumentation.runOnMainSync {
            val inFront = ActivityLifecycleMonitorRegistry.getInstance().getActivitiesInStage(Stage.RESUMED).singleOrNull()
            spoken = inFront?.takeIf { it.hasWindowFocus() }?.resources?.configuration?.locales?.get(0)?.language
        }
        spoken == language
    }

    /** Presses the row of the application's language, and waits for the page of the phone's settings it leads to. */
    private fun openThePage() {
        screen.onNode(hasText(text(R.string.app_language_title)) and hasClickAction()).performScrollTo().performClick()
        waitForThePhone("the page of the application's language is in front") { inFront()?.packageName == SETTINGS && rowsOf(inFront()).of(ours) != null }
    }

    /**
     * Presses, on the page of the phone's settings in front, the row [of] finds among its rows, and waits for the
     * application to be in front again, in [language]. Android 17 makes the rows of the page anew right after it has shown
     * them: a row found before that takes no press any more, and the one in its place is found and pressed instead.
     */
    private fun pressOnThePage(language: String, of: (List<Row>) -> Row?) {
        waitForThePhone("the row to be pressed takes a press") {
            val page = inFront()
            when (page?.packageName) {
                SETTINGS -> of(rowsOf(page))?.pressed?.performAction(AccessibilityNodeInfo.ACTION_CLICK) == true
                // A press the page was slow to answer was made all the same.
                app.packageName -> true
                else -> false
            }
        }
        waitForTheScreenIn(language)
    }

    /** A row of the page: what it says, and what takes its press. */
    private class Row(val said: String, val pressed: AccessibilityNodeInfo)

    /** The rows of [page] in the order they stand, each a text in something that takes a press. */
    private fun rowsOf(page: AccessibilityNodeInfo?): List<Row> {
        if (page == null) return emptyList()
        val said = page.text?.toString()
        val pressed = generateSequence(page) { it.parent }.firstOrNull { it.isClickable }
        return listOfNotNull(if (said.isNullOrBlank() || pressed == null) null else Row(said, pressed)) +
            (0 until page.childCount).flatMap { rowsOf(page.getChild(it)) }
    }

    /** The row of [language], named in itself: where there is one with a country, that one, which the phone suggests. */
    private fun List<Row>.of(language: String): Row? =
        filter { it.said.startsWith(ofItsOwn(language)) }.let { named -> named.firstOrNull { "(" in it.said } ?: named.firstOrNull() }

    /** The row of the phone's own language: the one that names neither a language the application ships nor the application, as the page's head does. */
    private fun List<Row>.asOnThePhone(): Row? {
        val named = listOf(ofItsOwn(ours), ofItsOwn(other), app.applicationInfo.loadLabel(app.packageManager).toString())
        return firstOrNull { row -> named.none { row.said.startsWith(it) } }
    }

    private fun inFront(): AccessibilityNodeInfo? = instrumentation.uiAutomation.rootInActiveWindow

    private fun waitForThePhone(what: String, holds: () -> Boolean) {
        val deadline = SystemClock.uptimeMillis() + PAGE_MILLIS
        while (!holds()) {
            check(SystemClock.uptimeMillis() < deadline) {
                "$what: not within $PAGE_MILLIS ms, ${inFront()?.packageName} is in front with ${rowsOf(inFront()).map { it.said }}"
            }
            SystemClock.sleep(200)
        }
    }

    private companion object {
        /** Why a journey on the page of the phone's settings does not run. */
        const val NO_PAGE = "the phone's settings have no page for the application's language before Android 13"

        /** The application of the phone's settings. */
        const val SETTINGS = "com.android.settings"

        /** How long a page of the phone's settings, or the application behind it, is waited for. */
        const val PAGE_MILLIS = 20_000L

        /** How long after a read a screen that comes back to the front reads again. */
        const val DUE_MILLIS = 30_000L

        /** Stands in the offline line where the time goes, to be split at. */
        const val TIME = "\u0000"
    }
}
