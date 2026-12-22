// Copyright (C) 2026 White Ravens. AGPL-3.0-only with an additional term; see LICENSE and NOTICE.

package net.whiteravens.dietapp.ui.screens.plans

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import net.whiteravens.dietapp.R
import net.whiteravens.dietapp.domain.MealPlanSummary
import net.whiteravens.dietapp.ui.common.WhenShownAgain
import net.whiteravens.dietapp.ui.common.errorMessage
import net.whiteravens.dietapp.ui.components.AiMark
import net.whiteravens.dietapp.ui.components.AppCard
import net.whiteravens.dietapp.ui.components.AppIcons
import net.whiteravens.dietapp.ui.components.EmptyState
import net.whiteravens.dietapp.ui.components.ErrorBanner
import net.whiteravens.dietapp.ui.components.GrowingCard
import net.whiteravens.dietapp.ui.components.OfflineAsOf
import net.whiteravens.dietapp.ui.components.OfflineBanner
import net.whiteravens.dietapp.ui.components.PullToRead
import net.whiteravens.dietapp.ui.components.Skeleton
import java.time.LocalDate
import java.time.YearMonth
import net.whiteravens.dietapp.ui.components.AppScreen
import net.whiteravens.dietapp.ui.components.RowMotion
import net.whiteravens.dietapp.ui.components.Text
import net.whiteravens.dietapp.ui.components.growingCard
import net.whiteravens.dietapp.ui.components.nameOf
import net.whiteravens.dietapp.ui.components.wordsOf
import net.whiteravens.dietapp.ui.components.screenPadding

/** Plans per profile: profile chips, a new plan, the profile's plans as a calendar, and the offline-first list of them. */
@Composable
fun MealPlansScreen(
    onOpenPlan: (planId: String, day: String?, card: GrowingCard?) -> Unit,
    onNewPlan: (profileId: String, startDate: String?) -> Unit,
    onCreateProfile: () -> Unit,
    onSplit: () -> Unit,
    viewModel: MealPlansViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    // Read again on being shown again: a plan may have been made, changed or deleted in the meantime.
    WhenShownAgain(viewModel::shownAgain)
    val today = remember { LocalDate.now() }

    AppScreen(title = stringResource(R.string.nav_meal_plans), note = stringResource(R.string.plans_subtitle)) {
        PullToRead(state.pulled, viewModel::pull) {
            when {
                state.loading -> ListSkeleton()

                state.profiles.isEmpty() && state.error == null -> Box(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
                    EmptyState(
                        icon = AppIcons.DateRange,
                        title = stringResource(R.string.plans_no_profile),
                        description = stringResource(R.string.plans_no_profile_body),
                        photo = R.drawable.empty_plans,
                        cta = {
                            Button(onClick = onCreateProfile, shape = MaterialTheme.shapes.medium) {
                                Text(stringResource(R.string.plans_no_profile_cta))
                            }
                        },
                    )
                }

                else -> LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = screenPadding(),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    item { SplitLine(onSplit) }
                    item {
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(state.profiles, key = { it.id }) { profile ->
                                FilterChip(
                                    selected = profile.id == state.selectedProfileId,
                                    onClick = { viewModel.selectProfile(profile.id) },
                                    label = { Text(profile.name) },
                                )
                            }
                        }
                    }
                    state.error?.let { error ->
                        item {
                            Column {
                                ErrorBanner(errorMessage(error))
                                Button(onClick = viewModel::retry, modifier = Modifier.padding(top = 12.dp)) {
                                    Text(stringResource(R.string.common_retry))
                                }
                            }
                        }
                    }
                    if (state.offline) {
                        item {
                            state.syncedAt?.let { readAt -> OfflineAsOf(readAt) }
                                ?: OfflineBanner(stringResource(R.string.offline_cached, "—"))
                        }
                    }
                    val profileId = state.selectedProfileId
                    item {
                        Button(
                            onClick = { profileId?.let { onNewPlan(it, null) } },
                            enabled = profileId != null,
                            shape = MaterialTheme.shapes.medium,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Icon(AppIcons.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                            Text(stringResource(R.string.plans_generate), Modifier.padding(start = 8.dp))
                        }
                    }
                    if (profileId != null) {
                        item {
                            Text(
                                state.profiles.find { it.id == profileId }?.let { stringResource(R.string.plans_for, it.name) } ?: stringResource(R.string.nav_meal_plans),
                                style = MaterialTheme.typography.titleMedium,
                                modifier = Modifier.padding(top = 8.dp).semantics { heading() },
                            )
                        }
                    }
                    // Without plans only where they could be read: a failure to read them is said above.
                    if (state.plans.isEmpty() && !state.refreshing && profileId != null && state.error == null) {
                        item {
                            EmptyState(
                                icon = AppIcons.DateRange,
                                title = stringResource(R.string.plans_empty),
                                description = stringResource(R.string.plans_empty_body),
                                photo = R.drawable.empty_plans,
                            )
                        }
                    }
                    // The plan under way first, the rest in the list's order: today's plan is what the screen is opened for.
                    items(underWayFirst(state.plans, today), key = { it.id }) { plan ->
                        // The plan of a card in sight is had at hand, so that its screen has it from its first moment.
                        LaunchedEffect(plan.id) { viewModel.makeReady(plan.id) }
                        RowMotion { PlanCard(plan, onOpen = { card -> onOpenPlan(plan.id, null, card) }) }
                    }
                    if (state.hasMore) {
                        item {
                            OutlinedButton(
                                onClick = viewModel::showMore,
                                enabled = !state.loadingMore,
                                modifier = Modifier.fillMaxWidth(),
                            ) { Text(stringResource(R.string.plans_show_more)) }
                        }
                    }
                    // The calendar after the plans, as the web has it.
                    if (profileId != null) {
                        item {
                            PlanCalendar(
                                calendar = state.calendar,
                                today = today,
                                onLeaf = viewModel::leaf,
                                onThisMonth = { viewModel.showMonth(YearMonth.from(today)) },
                                onRetry = viewModel::retryCalendar,
                                onOpen = { planId, date -> onOpenPlan(planId, date.toString(), null) },
                                // A day without a plan is where the next one can begin: the form starts on it.
                                onStart = { date -> onNewPlan(profileId, date.toString()) },
                            )
                        }
                    }
                }
            }
        }
    }
}

/** The plans of the list with those under way on [today] first, the rest in the list's order. */
internal fun underWayFirst(plans: List<MealPlanSummary>, today: LocalDate): List<MealPlanSummary> {
    val runs = { plan: MealPlanSummary ->
        val start = LocalDate.parse(plan.startDate)
        !start.isAfter(today) && !start.plusDays(plan.durationDays - 1L).isBefore(today)
    }
    return plans.filter(runs) + plans.filterNot(runs)
}

/** A plan in the list: what it is, when it begins, what a day of it holds on average, with whom it is made, and a model's hand in it. */
@Composable
private fun PlanCard(plan: MealPlanSummary, onOpen: (GrowingCard?) -> Unit) {
    // The card grows into the plan's screen, its name into the screen's title and the line under it into the screen's first.
    val card = growingCard(plan.id, planSummary(plan.durationDays, plan.dietType))
    AppCard(onClick = { onOpen(card) }, grows = card) {
        val name = MaterialTheme.typography.titleMedium
        Text(planSummary(plan.durationDays, plan.dietType), style = name, modifier = Modifier.nameOf(card, name))
        val words = MaterialTheme.typography.bodySmall
        Text(
            planMeta(plan.startDate, plan.averageDailyNutrition.calories, plan.ingredientReuse),
            style = words,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = 4.dp).wordsOf(card, words),
        )
        plan.joint?.let { joint ->
            Text(
                stringResource(R.string.plans_joint_with, joint.profileName),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        if (plan.byModel) AiMark(stringResource(R.string.ai_mark_plan), Modifier.padding(top = 8.dp))
    }
}

@Composable
private fun ListSkeleton() {
    Column(Modifier.fillMaxSize().padding(screenPadding()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Skeleton(Modifier.height(32.dp).fillMaxWidth(0.5f))
        Skeleton(Modifier.height(32.dp).fillMaxWidth(0.7f))
        repeat(3) { Skeleton(Modifier.fillMaxWidth().height(88.dp)) }
    }
}

/** The line that leads to splitting a cooked dish on its own screen, its name a link, as the web's plans page has it. */
@Composable
private fun SplitLine(onSplit: () -> Unit) {
    val link = stringResource(R.string.plans_split_link)
    val whole = stringResource(R.string.plans_split_line, link)
    val linked = MaterialTheme.colorScheme.primary
    val text = buildAnnotatedString {
        append(whole)
        val start = whole.indexOf(link)
        if (start >= 0) {
            addLink(
                LinkAnnotation.Clickable(
                    tag = "split",
                    styles = TextLinkStyles(SpanStyle(color = linked, fontWeight = FontWeight.Medium, textDecoration = TextDecoration.Underline)),
                ) { onSplit() },
                start,
                start + link.length,
            )
        }
    }
    Text(text, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
}
