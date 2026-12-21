// Copyright (C) 2026 White Ravens. AGPL-3.0-only with an additional term; see LICENSE and NOTICE.

package net.whiteravens.dietapp

import android.Manifest
import android.app.Notification
import android.app.NotificationManager
import android.content.Context
import android.os.Build
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasAnyDescendant
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasParent
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.isPopup
import androidx.compose.ui.test.isSelected
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import net.whiteravens.dietapp.domain.AccountNotification
import net.whiteravens.dietapp.domain.NotificationAbout
import net.whiteravens.dietapp.notify.PhoneNotifier
import net.whiteravens.dietapp.testing.Account
import net.whiteravens.dietapp.testing.Instance
import net.whiteravens.dietapp.testing.keepScreenshot
import net.whiteravens.dietapp.testing.openProfileSection
import net.whiteravens.dietapp.testing.openTab
import net.whiteravens.dietapp.testing.plural
import net.whiteravens.dietapp.testing.putKeyboardAway
import net.whiteravens.dietapp.testing.scrollTo
import net.whiteravens.dietapp.testing.startSignedIn
import net.whiteravens.dietapp.testing.text
import net.whiteravens.dietapp.testing.waitForText
import net.whiteravens.dietapp.testing.waitForTheApi
import net.whiteravens.dietapp.testing.waitUntilInTheApp
import net.whiteravens.dietapp.ui.common.formatDayDate
import net.whiteravens.dietapp.ui.common.notificationText
import net.whiteravens.dietapp.ui.components.DOT
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.util.UUID
import net.whiteravens.dietapp.testing.waitForScreen
import net.whiteravens.dietapp.testing.pressInSight

/**
 * The reminder to write the day down, as an account holder meets it: switched on in the profile's form with an hour of
 * the evening, each kept the moment it changes; the reminders the worker's first pass made for the two accounts CI names
 * in `diaryEmail` and `diaryPhoneEmail` (Ala and Ola of each, in a time zone where it was nine in the evening, had
 * written nothing), each opening its own day of its own profile's diary and read, from the list of notifications and
 * from the phone's; and a reminder the phone shows going once its day is written in the app.
 */
@RunWith(AndroidJUnit4::class)
class DiaryReminderTest {
    @get:Rule
    val screen = createAndroidComposeRule<MainActivity>()

    private val context: Context get() = InstrumentationRegistry.getInstrumentation().targetContext

    private fun press(label: String) {
        screen.putKeyboardAway()
        screen.onNodeWithText(label).performScrollTo().performClick()
    }

    /** Brings the bell into view, counting [unread], and opens the notifications. */
    private fun openTheBell(unread: Int) {
        val bell = hasContentDescription(plural(R.plurals.notifications_unread, unread, unread)) and hasClickAction()
        screen.scrollTo(bell)
        screen.onNode(bell).performClick()
        screen.waitForText(text(R.string.notifications_title))
    }

    /** The account the worker reminded that CI names as [named] (`<named>Email`), signed in; the test is skipped where CI named none. */
    private fun reminded(named: String): Account {
        val arguments = InstrumentationRegistry.getArguments()
        val email = arguments.getString("${named}Email")
        val password = arguments.getString("${named}Password")
        assumeTrue("no account reminded to write the day down", email != null && password != null)
        return Instance.signedIn(email!!, password!!)
    }

    /** The diary open on [day] of the profile [name]: its chip chosen (the first profile is chosen where nothing says), the day's line under the date. */
    private fun diaryOf(name: String, day: LocalDate) {
        screen.waitForScreen(text(R.string.diary_title))
        screen.waitUntilInTheApp(20_000) { screen.onAllNodes(hasText(name) and isSelected()).fetchSemanticsNodes().isNotEmpty() }
        screen.waitForText(formatDayDate(day.toString()))
    }

    /** What is clickable in the window in front: the same words may stand on the screen under it. */
    private fun inTheWindow(words: String): SemanticsMatcher = hasText(words) and hasClickAction() and hasAnyAncestor(isDialog())

    @Test
    fun theReminderIsSwitchedOnAndItsHourChosenEachKeptTheMomentItChanges() {
        val account = Instance.newAccount()
        val profileId = Instance.newProfile(account, name = "Ala")
        screen.startSignedIn(account)
        screen.openTab(text(R.string.nav_more))
        screen.onNodeWithText(text(R.string.profiles_title)).performClick()
        screen.waitForText("Ala")
        press(text(R.string.common_edit))
        screen.waitForText(text(R.string.profiles_editing, "Ala"))

        // Where the instance names it, the reminder stands under the others, off, at eight in the evening.
        screen.openProfileSection(R.string.profile_section_goal)
        press(text(R.string.profile_diary_reminders))
        screen.waitForTheApi(20_000) { Instance.profile(account, profileId).optBoolean("diaryReminders") }
        val ten = DateTimeFormatter.ofLocalizedTime(FormatStyle.SHORT).withLocale(context.resources.configuration.locales[0]).format(LocalTime.of(22, 0))
        press(text(R.string.profile_diary_reminder_hour))
        screen.onNode(hasText(ten) and hasAnyAncestor(isPopup())).performScrollTo().performClick()
        screen.waitForTheApi(20_000) { Instance.profile(account, profileId).optInt("diaryReminderHour") == 22 }
        screen.onNodeWithText(text(R.string.profile_diary_reminders_hint)).performScrollTo()
        screen.keepScreenshot("diary-reminder-profile")
    }

    @Test
    fun aReminderInTheListOpensItsDayOfItsProfilesDiaryAndIsRead() {
        val account = reminded("diary")
        val ola = Instance.remindedOfTheDiary(account, "Ola")!!
        screen.startSignedIn(account)
        // As the app says it: of today, or naming its day where the account's evening was the day before.
        val said = "Ola$DOT${notificationText(context.resources, NotificationAbout.DiaryReminder(ola.day))}"
        val open = hasText(text(R.string.notifications_diary_go)) and hasClickAction() and hasParent(hasAnyDescendant(hasText(said)))

        // The reminder says the day holds nothing yet, with the way to that day of the diary under it.
        openTheBell(Instance.unreadNotifications(account))
        screen.scrollTo(hasText(said))
        screen.scrollTo(open)
        screen.keepScreenshot("diary-reminder-in-the-list")

        // Ola's, the second profile: her chip is chosen by the reminder, not by being first.
        screen.onNode(open).performClick()
        diaryOf("Ola", ola.day)
        screen.keepScreenshot("diary-reminder-opened")
        screen.waitForTheApi(20_000) { Instance.remindedOfTheDiary(account, "Ola") == null }
    }

    @Test
    fun aTapOnTheReminderOnThePhoneOpensItsDayOfItsProfilesDiaryAndReadsIt() {
        val account = reminded("diaryPhone")
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            InstrumentationRegistry.getInstrumentation().uiAutomation.grantRuntimePermission(context.packageName, Manifest.permission.POST_NOTIFICATIONS)
        }
        val ola = Instance.remindedOfTheDiary(account, "Ola")!!
        screen.startSignedIn(account)
        // Shown as of the day before its own: the day the diary opens on is the reminder's, never the diary's first.
        val day = ola.day.minusDays(1)
        val reminder = AccountNotification(ola.id, ola.profileId, NotificationAbout.DiaryReminder(day), Instant.now())
        PhoneNotifier.show(context, listOf(reminder), mapOf(ola.profileId to "Ola"), private = false)

        // Ola's, by the profile it names: the phone may show Ala's beside it, saying the same.
        val manager = context.getSystemService(NotificationManager::class.java)
        val said = notificationText(context.resources, NotificationAbout.DiaryReminder(day)).replace('\u00A0', ' ')
        fun posted() = manager.activeNotifications.firstOrNull {
            it.notification.extras.getCharSequence(Notification.EXTRA_TITLE)?.toString() == "Ola" &&
                it.notification.extras.getCharSequence(Notification.EXTRA_TEXT).toString().replace('\u00A0', ' ') == said
        }
        screen.waitUntil(10_000) { posted() != null }

        posted()!!.notification.contentIntent.send()
        diaryOf("Ola", day)
        screen.keepScreenshot("diary-reminder-tapped")
        screen.waitForTheApi(20_000) { Instance.remindedOfTheDiary(account, "Ola") == null }
        manager.cancelAll()
    }

    @Test
    fun aReminderThePhoneShowsGoesOnceItsDayIsWrittenInTheAppAndOneOfAnotherDayStays() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            InstrumentationRegistry.getInstrumentation().uiAutomation.grantRuntimePermission(context.packageName, Manifest.permission.POST_NOTIFICATIONS)
        }
        val account = Instance.newAccount()
        val profileId = Instance.newProfile(account, name = "Ala")
        screen.startSignedIn(account)
        val today = LocalDate.now()
        val yesterday = today.minusDays(1)
        val manager = context.getSystemService(NotificationManager::class.java)
        fun reminder(day: LocalDate) = AccountNotification(UUID.randomUUID().toString(), profileId, NotificationAbout.DiaryReminder(day), Instant.now())
        fun remindsOf(day: LocalDate) = manager.activeNotifications.any { PhoneNotifier.remindsOfTheDiary(it.notification, profileId, day) }
        PhoneNotifier.show(context, listOf(reminder(today), reminder(yesterday)), mapOf(profileId to "Ala"), private = false)
        screen.waitUntil(10_000) { remindsOf(today) && remindsOf(yesterday) }

        // A meal of one's own written for today from the dashboard: who wrote the day is not told to; yesterday's stays.
        // The button reached first, once the dashboard has laid it out.
        val add = hasText(text(R.string.diary_add)) and hasClickAction()
        screen.scrollTo(add)
        screen.onNode(add).performScrollTo().performClick()
        screen.onAllNodes(inTheWindow(text(R.string.diary_kind_meal)))[0].pressInSight()
        screen.onNode(hasText(text(R.string.diary_meal_name)) and hasSetTextAction()).performScrollTo().performTextInput("Soup")
        screen.onNode(hasText(text(R.string.diary_calories)) and hasSetTextAction()).performScrollTo().performTextInput("300")
        screen.putKeyboardAway()
        screen.onNode(inTheWindow(text(R.string.diary_submit))).pressInSight()
        screen.waitUntil(10_000) { !remindsOf(today) }
        assertTrue(remindsOf(yesterday))
        manager.cancelAll()
    }
}
