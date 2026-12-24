// Copyright (C) 2026 White Ravens. AGPL-3.0-only with an additional term; see LICENSE and NOTICE.

package net.whiteravens.dietapp.ui.screens.notifications

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import net.whiteravens.dietapp.R
import net.whiteravens.dietapp.domain.AccountNotification
import net.whiteravens.dietapp.domain.NotificationAbout
import net.whiteravens.dietapp.domain.WATER_AMOUNTS_ML
import net.whiteravens.dietapp.ui.common.WhenShownAgain
import net.whiteravens.dietapp.ui.common.errorMessage
import net.whiteravens.dietapp.ui.common.formatMoment
import net.whiteravens.dietapp.ui.common.notificationText
import net.whiteravens.dietapp.ui.components.AppCard
import net.whiteravens.dietapp.ui.components.AppIcons
import net.whiteravens.dietapp.ui.components.DOT
import net.whiteravens.dietapp.ui.components.ErrorBanner
import net.whiteravens.dietapp.ui.components.OfflineAsOf
import net.whiteravens.dietapp.ui.components.PullToRead
import net.whiteravens.dietapp.ui.components.Skeleton
import net.whiteravens.dietapp.ui.components.Text
import java.time.LocalDate
import net.whiteravens.dietapp.ui.components.AppScreen
import net.whiteravens.dietapp.ui.components.RowMotion
import net.whiteravens.dietapp.ui.components.screenPadding

/**
 * The account's notifications not read yet, the newest first, each with the profile it is for. One
 * opened is read and leads where it points: a weight reminder to its profile's weights on the
 * dashboard ([onWeight]), a reminder of water to its water there ([onWater]), a reminder to write the
 * day down to that day of its profile's diary ([onDiary]), a review of preferences to the profiles
 * ([onPreferences]). One put away is read where it stands, and all can be read at once.
 */
@Composable
fun NotificationsScreen(
    onBack: () -> Unit,
    onWeight: (profileId: String) -> Unit,
    onWater: (profileId: String) -> Unit,
    onDiary: (profileId: String, day: LocalDate) -> Unit,
    /** A plan's day, where "Wybierz paczki" of a reminder of what to take out of the freezer opens. */
    onPlan: (planId: String, day: String) -> Unit = { _, _ -> },
    onPreferences: () -> Unit,
    onProducts: () -> Unit,
    viewModel: NotificationsViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    // Read again on being shown again: a notification may have come, or been read elsewhere.
    WhenShownAgain(viewModel::shownAgain)

    AppScreen(title = stringResource(R.string.notifications_title), onBack = onBack) {
        PullToRead(state.pulled, viewModel::pull) {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = screenPadding(),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                state.readAt?.takeIf { state.offline }?.let { readAt -> item { OfflineAsOf(readAt) } }
                if (state.shownItems.isNotEmpty()) {
                    item {
                        // On a line of its own: beside the title, the words would squeeze it on a narrow phone.
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                            TextButton(onClick = viewModel::readAll, enabled = state.marking == null) {
                                Text(stringResource(R.string.notifications_read_all))
                            }
                        }
                    }
                }
                state.error?.let { error ->
                    item {
                        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            ErrorBanner(errorMessage(error))
                            // What could not be read is asked for again; a notification not marked read stays to try again.
                            if (state.shownItems.isEmpty()) {
                                Button(onClick = viewModel::load) { Text(stringResource(R.string.common_retry)) }
                            }
                        }
                    }
                }
                when {
                    state.loading -> items(2) { Skeleton(Modifier.fillMaxWidth().height(72.dp)) }

                    state.shownItems.isEmpty() && state.error == null -> item {
                        Text(
                            stringResource(R.string.notifications_empty),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }

                    else -> items(state.shownItems, key = { it.id }) { notification -> RowMotion {
                            val go: (() -> Unit)? = when (val about = notification.about) {
                                is NotificationAbout.WeightReminder -> { { onWeight(notification.profileId) } }
                                // The profile's water card, as the web's link under a reminder's amounts.
                                is NotificationAbout.WaterReminder -> { { onWater(notification.profileId) } }
                                // The day in the diary, as the web's link under the reminder.
                                is NotificationAbout.DiaryReminder -> { { onDiary(notification.profileId, about.day) } }
                                NotificationAbout.PreferencesReview -> onPreferences
                                is NotificationAbout.ProductAccepted,
                                is NotificationAbout.ProductRejected,
                                is NotificationAbout.ProductWithdrawn,
                                is NotificationAbout.ProductReplaced,
                                -> onProducts
                                // The web opens nothing from it either: what it cooks is in the plan's day.
                                is NotificationAbout.CookingReminder,
                                is NotificationAbout.Other,
                                -> null
                            }
                            NotificationCard(
                                notification,
                                profileName = state.names[notification.profileId],
                                enabled = state.marking == null,
                                onOpen = go?.let { { viewModel.open(notification, it) } },
                                onDismiss = { viewModel.dismiss(notification) },
                                opensDiary = notification.about is NotificationAbout.DiaryReminder,
                                water = (notification.about as? NotificationAbout.WaterReminder)?.let {
                                    WaterPress(
                                        adding = notification.id in state.adding,
                                        added = state.added[notification.id],
                                        failed = notification.id in state.notAdded,
                                        onAdd = { ml -> viewModel.addWater(notification, ml) },
                                    )
                                },
                                // Its answers while its day has not passed, and a reminder made before they were said has none.
                                thaw = (notification.about as? NotificationAbout.CookingReminder)
                                    ?.takeIf { it.foods.isNotEmpty() && !it.date.isBefore(LocalDate.now()) }
                                    ?.let { about ->
                                        ThawPress(
                                            answering = notification.id in state.thawing,
                                            answered = state.thawed[notification.id],
                                            failed = notification.id in state.notThawed,
                                            onAnswer = { none -> viewModel.answerThaw(notification, none) },
                                            // The day before the meal holds the note of what comes out for it, with the window.
                                            onPick = { onPlan(about.foods.first().planId, about.date.minusDays(1).toString()) },
                                        )
                                    },
                            )
                        }
                    }
                }
            }
        }
    }
}

/** What a reminder of water's amounts are at: one on its way, the ml one added, or a refusal. */
internal class WaterPress(val adding: Boolean, val added: Int?, val failed: Boolean, val onAdd: (Int) -> Unit)

/**
 * What a reminder of what to take out of the freezer's answers are at: one on its way, the one given ([answered]: true
 * for nothing taken out), or a refusal.
 */
internal class ThawPress(
    val answering: Boolean,
    val answered: Boolean?,
    val failed: Boolean,
    val onAnswer: (none: Boolean) -> Unit,
    val onPick: () -> Unit,
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun NotificationCard(
    notification: AccountNotification,
    profileName: String?,
    enabled: Boolean,
    onOpen: (() -> Unit)?,
    onDismiss: () -> Unit,
    opensDiary: Boolean = false,
    water: WaterPress? = null,
    thaw: ThawPress? = null,
) {
    AppCard {
        // The text has the card's whole width, which a small phone needs, the profile's name its first word; the
        // moment and the dismissal share the row under it.
        Column(
            Modifier
                .fillMaxWidth()
                .then(if (onOpen != null) Modifier.clickable(enabled = enabled, role = Role.Button, onClick = onOpen) else Modifier),
        ) {
            // What an amount added says in the reminder's place for a moment, as the web's bell says it.
            val added = water?.added?.let { ml ->
                stringResource(R.string.notifications_water_added_amount, "$ml\u00A0${stringResource(R.string.unit_ml)}")
            }
            val answered = thaw?.answered?.let { none ->
                stringResource(if (none) R.string.notifications_thaw_none_done else R.string.notifications_thaw_taken_done)
            }
            val said = added ?: answered ?: notificationText(notification.about)
            val named = MaterialTheme.colorScheme.primary
            Text(
                buildAnnotatedString {
                    profileName?.let { name ->
                        withStyle(SpanStyle(color = named, fontWeight = FontWeight.Medium)) { append(name) }
                        append(DOT)
                    }
                    append(said)
                },
                style = MaterialTheme.typography.bodyMedium,
            )
        }
        if (water != null && water.added == null) {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                WATER_AMOUNTS_ML.forEach { ml ->
                    Button(onClick = { water.onAdd(ml) }, enabled = enabled && !water.adding) {
                        Text(stringResource(R.string.water_add_ml, ml))
                    }
                }
            }
            if (water.failed) {
                Text(stringResource(R.string.water_add_failed), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
            }
            onOpen?.let { open ->
                TextButton(onClick = open, enabled = enabled && !water.adding) { Text(stringResource(R.string.notifications_water_go)) }
            }
        }
        if (thaw != null && thaw.answered == null) {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                OutlinedButton(onClick = { thaw.onAnswer(false) }, enabled = enabled && !thaw.answering) {
                    Text(stringResource(R.string.notifications_thaw_taken))
                }
                OutlinedButton(onClick = { thaw.onAnswer(true) }, enabled = enabled && !thaw.answering) {
                    Text(stringResource(R.string.notifications_thaw_none))
                }
            }
            if (thaw.failed) {
                Text(stringResource(R.string.notifications_thaw_failed), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
            }
            TextButton(onClick = thaw.onPick, enabled = enabled && !thaw.answering) { Text(stringResource(R.string.notifications_thaw_pick)) }
        }
        if (opensDiary) {
            onOpen?.let { open -> TextButton(onClick = open, enabled = enabled) { Text(stringResource(R.string.notifications_diary_go)) } }
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                formatMoment(notification.createdAt),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.weight(1f),
            )
            TextButton(onClick = onDismiss, enabled = enabled) { Text(stringResource(R.string.notifications_dismiss)) }
        }
    }
}

/** The bell in the dashboard's header, with the number of notifications not read yet; it opens them. */
@Composable
fun NotificationsBell(unread: Int, onClick: () -> Unit) {
    val said = if (unread > 0) pluralStringResource(R.plurals.notifications_unread, unread, unread) else stringResource(R.string.notifications_title)
    IconButton(onClick = onClick) {
        // The badge's number is in what the button says already.
        BadgedBox(badge = { if (unread > 0) Badge(Modifier.clearAndSetSemantics {}) { Text(if (unread > MOST_COUNTED) "$MOST_COUNTED+" else "$unread") } }) {
            Icon(AppIcons.Notifications, contentDescription = said)
        }
    }
}

/** The most notifications the bell counts one by one, as the web's does. */
private const val MOST_COUNTED = 9
