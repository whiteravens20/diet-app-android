// Copyright (C) 2026 White Ravens. AGPL-3.0-only with an additional term; see LICENSE and NOTICE.

package net.whiteravens.dietapp.notify

import android.app.NotificationManager
import android.content.Context
import dagger.hilt.android.qualifiers.ApplicationContext
import java.time.LocalDate
import javax.inject.Inject
import javax.inject.Singleton

/**
 * What the phone shows of the reminders to write the day down. Once a profile's day is written in the app (an entry
 * added, another day copied into it, a meal of a plan marked eaten), the reminder of that day goes, as the server then
 * reads it: who wrote the day is not told to. A reminder of another day stays.
 */
@Singleton
class DiaryReminderShade @Inject constructor(@ApplicationContext private val context: Context) {
    /** Takes down what the phone shows of [profileId]'s reminder to write [day] down. */
    fun takeDown(profileId: String, day: LocalDate) {
        val manager = context.getSystemService(NotificationManager::class.java) ?: return
        manager.activeNotifications
            .filter { PhoneNotifier.remindsOfTheDiary(it.notification, profileId, day) }
            .forEach { manager.cancel(it.tag, it.id) }
    }
}
