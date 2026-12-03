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
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isPopup
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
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
import net.whiteravens.dietapp.ui.common.formatDayDate
import net.whiteravens.dietapp.ui.components.DOT
import org.junit.Assume.assumeTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.time.Instant
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

/**
 * The reminder to write the day down, as an account holder meets it: switched on in the profile's form with an hour of
 * the evening, each kept the moment it changes; and the reminders the worker's first pass made for the account CI names
 * in `diaryEmail` and `diaryPassword` (Ala and Ola, in a time zone where it was nine in the evening, had written
 * nothing), each opening its day of the diary and read: Ala's from the list of notifications, Ola's from the phone's.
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

    /** The account the worker reminded, signed in; the test is skipped where CI named none. */
    private fun reminded(): Account {
        val arguments = InstrumentationRegistry.getArguments()
        val email = arguments.getString("diaryEmail")
        val password = arguments.getString("diaryPassword")
        assumeTrue("no account reminded to write the day down", email != null && password != null)
        return Instance.signedIn(email!!, password!!)
    }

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
        screen.onNode(hasText(ten) and hasAnyAncestor(isPopup())).performClick()
        screen.waitForTheApi(20_000) { Instance.profile(account, profileId).optInt("diaryReminderHour") == 22 }
        screen.onNodeWithText(text(R.string.profile_diary_reminders_hint)).performScrollTo()
        screen.keepScreenshot("diary-reminder-profile")
    }

    @Test
    fun aReminderInTheListOpensItsDayOfTheDiaryAndIsRead() {
        val account = reminded()
        val ala = Instance.remindedOfTheDiary(account, "Ala")!!
        screen.startSignedIn(account)
        val said = "Ala$DOT${text(R.string.notifications_diary_reminder)}"
        val open = hasText(text(R.string.notifications_diary_go)) and hasClickAction() and hasParent(hasAnyDescendant(hasText(said)))

        // The reminder says the day holds nothing yet, with the way to that day of the diary under it.
        openTheBell(Instance.unreadNotifications(account))
        screen.scrollTo(hasText(said))
        screen.scrollTo(open)
        screen.keepScreenshot("diary-reminder-in-the-list")

        screen.onNode(open).performClick()
        screen.waitForText(text(R.string.diary_subhead))
        screen.waitForText(formatDayDate(ala.day.toString()))
        screen.keepScreenshot("diary-reminder-opened")
        screen.waitForTheApi(20_000) { Instance.remindedOfTheDiary(account, "Ala") == null }
    }

    @Test
    fun aTapOnTheReminderOnThePhoneOpensItsDayOfTheDiaryAndReadsIt() {
        val account = reminded()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            InstrumentationRegistry.getInstrumentation().uiAutomation.grantRuntimePermission(context.packageName, Manifest.permission.POST_NOTIFICATIONS)
        }
        val ola = Instance.remindedOfTheDiary(account, "Ola")!!
        screen.startSignedIn(account)
        val reminder = AccountNotification(ola.id, ola.profileId, NotificationAbout.DiaryReminder(ola.day), Instant.now())
        PhoneNotifier.show(context, listOf(reminder), mapOf(ola.profileId to "Ola"), private = false)

        // Ola's, by the profile it names: the phone may show Ala's beside it, saying the same.
        val manager = context.getSystemService(NotificationManager::class.java)
        val said = text(R.string.notifications_diary_reminder).replace(' ', ' ')
        fun posted() = manager.activeNotifications.firstOrNull {
            it.notification.extras.getCharSequence(Notification.EXTRA_TITLE)?.toString() == "Ola" &&
                it.notification.extras.getCharSequence(Notification.EXTRA_TEXT).toString().replace(' ', ' ') == said
        }
        screen.waitUntil(10_000) { posted() != null }

        posted()!!.notification.contentIntent.send()
        screen.waitForText(text(R.string.diary_subhead))
        screen.waitForText(formatDayDate(ola.day.toString()))
        screen.keepScreenshot("diary-reminder-tapped")
        screen.waitForTheApi(20_000) { Instance.remindedOfTheDiary(account, "Ola") == null }
        manager.cancelAll()
    }
}
