// Copyright (C) 2026 White Ravens. AGPL-3.0-only with an additional term; see LICENSE and NOTICE.

@file:OptIn(ExperimentalLayoutApi::class)

package net.whiteravens.dietapp.ui.screens.profiles

import androidx.compose.runtime.remember
import androidx.compose.material3.IconButton
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.InputChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import net.whiteravens.dietapp.R
import net.whiteravens.dietapp.domain.BreakfastChoice
import net.whiteravens.dietapp.domain.InstanceRules
import net.whiteravens.dietapp.domain.Profile
import net.whiteravens.dietapp.domain.ProfileDetails
import net.whiteravens.dietapp.domain.allergensOffered
import net.whiteravens.dietapp.domain.cuisinesOffered
import net.whiteravens.dietapp.ui.common.WhenShownAgain
import net.whiteravens.dietapp.ui.common.cuisineLabel
import net.whiteravens.dietapp.ui.common.dietTypeLabel
import net.whiteravens.dietapp.ui.common.errorMessage
import net.whiteravens.dietapp.ui.common.formatNumber
import net.whiteravens.dietapp.ui.common.weightLabel
import net.whiteravens.dietapp.ui.components.AlertDialog
import net.whiteravens.dietapp.ui.components.DropdownMenu
import net.whiteravens.dietapp.ui.components.SearchAnswer
import net.whiteravens.dietapp.ui.components.AppCard
import net.whiteravens.dietapp.ui.components.AppIcons
import net.whiteravens.dietapp.ui.components.AppScreen
import net.whiteravens.dietapp.ui.components.BreakfastChoices
import net.whiteravens.dietapp.ui.components.ErrorBanner
import net.whiteravens.dietapp.ui.components.Foot
import net.whiteravens.dietapp.ui.components.OfflineAsOf
import net.whiteravens.dietapp.ui.components.OutcomeCard
import net.whiteravens.dietapp.ui.components.PullToRead
import net.whiteravens.dietapp.ui.components.Skeleton
import net.whiteravens.dietapp.ui.components.Text
import net.whiteravens.dietapp.ui.screens.profiles.ProfilesViewModel.IngredientList
import net.whiteravens.dietapp.ui.components.OutlinedField
import net.whiteravens.dietapp.ui.components.screenPadding
import net.whiteravens.dietapp.ui.components.title

/**
 * The account's profiles: each with what it is, to edit or delete; a new one up to what the
 * instance allows; the first one set up in three steps when there is none; and every profile's
 * preferences, changed in place.
 */
@Composable
fun ProfilesScreen(
    onBack: () -> Unit,
    onAdd: () -> Unit,
    onEdit: (String) -> Unit,
    onFirstPlan: () -> Unit,
    /** The diary of a first profile that keeps the diary alone. */
    onOpenDiary: (profileId: String) -> Unit,
    viewModel: ProfilesViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val rules by viewModel.rules.collectAsStateWithLifecycle()
    // Read again on being shown again, from a form that saved a profile among others.
    WhenShownAgain(viewModel::shownAgain)
    var deleting by rememberSaveable { mutableStateOf<String?>(null) }
    val maxProfiles = rules?.maxProfiles ?: InstanceRules.DEFAULT_MAX_PROFILES
    val list = state.list

    AppScreen(
        title = stringResource(R.string.profiles_title),
        onBack = onBack,
        note = pluralStringResource(R.plurals.profiles_subhead, maxProfiles, maxProfiles),
    ) {
        Box(Modifier.fillMaxSize()) {
            PullToRead(state.pulled, viewModel::pull) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .padding(screenPadding()),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    state.readAt?.takeIf { state.offline }?.let { readAt -> OfflineAsOf(readAt) }

                    when {
                        state.loading && list.isEmpty() -> {
                            Skeleton(Modifier.fillMaxWidth().height(96.dp))
                            Skeleton(Modifier.fillMaxWidth().height(96.dp))
                        }

                        state.loadError != null && list.isEmpty() -> {
                            ErrorBanner(errorMessage(state.loadError!!))
                            Button(onClick = viewModel::load) { Text(stringResource(R.string.common_retry)) }
                        }

                        else -> {
                            list.forEach { profile ->
                                ProfileCard(
                                    profile = profile,
                                    unit = state.unit,
                                    deleting = state.deleting,
                                    onEdit = { onEdit(profile.id) },
                                    onDelete = { deleting = profile.id },
                                )
                            }
                            if (list.isEmpty()) FirstProfile(rules = rules, onMade = viewModel::made)

                            state.made?.takeIf { made -> list.any { it.id == made.id } }?.let { made -> MadeCard(made, onFirstPlan, onOpenDiary) }

                            if (list.isNotEmpty() && list.size < maxProfiles) {
                                Button(onClick = onAdd, shape = MaterialTheme.shapes.medium) { Text(stringResource(R.string.profiles_add)) }
                            }
                            if (list.size >= maxProfiles) {
                                Text(
                                    pluralStringResource(R.plurals.profiles_at_limit, maxProfiles, maxProfiles),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }

                            if (list.isNotEmpty()) {
                                Text(
                                    stringResource(R.string.profile_preferences_title),
                                    style = MaterialTheme.typography.titleLarge,
                                    modifier = Modifier.padding(top = 8.dp).title(),
                                )
                                Text(
                                    stringResource(R.string.profile_preferences_subhead),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                list.forEach { profile -> PreferencesCard(profile, state, viewModel, rules) }
                            }
                        }
                    }
                }
            }
            // A change refused outside a form: a preference, a profile that could not be deleted.
            Foot { state.error?.let { OutcomeCard(errorMessage(it), viewModel::failureSeen) } }
        }
    }

    deleting?.let { id ->
        val profile = list.find { it.id == id }
        if (profile == null) {
            deleting = null
        } else {
            AlertDialog(
                onDismissRequest = { deleting = null },
                text = { Text(stringResource(R.string.profiles_delete_confirm, profile.figures.name)) },
                confirmButton = {
                    TextButton(
                        onClick = {
                            deleting = null
                            viewModel.delete(profile)
                        },
                    ) { Text(stringResource(R.string.common_delete), color = MaterialTheme.colorScheme.error) }
                },
                dismissButton = { TextButton(onClick = { deleting = null }) { Text(stringResource(R.string.common_cancel)) } },
            )
        }
    }
}

/** A profile in the list: its name and what it is, to edit, and to delete from its menu, which asks first. */
@Composable
private fun ProfileCard(profile: ProfileDetails, unit: WeightUnit, deleting: Boolean, onEdit: () -> Unit, onDelete: () -> Unit) {
    val figures = profile.figures
    AppCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(figures.name, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f).title())
            // Deleting stands apart from editing, in the card's menu: what cannot be undone is not a press away.
            var menu by remember { mutableStateOf(false) }
            Box {
                IconButton(onClick = { menu = true }, enabled = !deleting) {
                    Icon(AppIcons.MoreVert, contentDescription = stringResource(R.string.plans_action_for, stringResource(R.string.profiles_options), figures.name))
                }
                DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.common_delete), color = MaterialTheme.colorScheme.error) },
                        onClick = {
                            menu = false
                            onDelete()
                        },
                    )
                }
            }
        }
        Text(
            stringResource(
                R.string.profiles_summary,
                pluralStringResource(R.plurals.profiles_age, figures.age, figures.age),
                formatNumber(figures.heightCm, 3),
                weightLabel(figures.weightKg, unit.code),
                dietTypeLabel(figures.dietType),
            ),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        OutlinedButton(onClick = onEdit, shape = MaterialTheme.shapes.medium, modifier = Modifier.padding(top = 8.dp)) { Text(stringResource(R.string.common_edit)) }
    }
}

/**
 * The first profile of an account, set up in three steps: the body, the goal, and how its owner
 * eats. One form holds all three, a step at a time, so that going back finds everything as it was
 * left; beside it stand the figures that what is typed comes to. Nothing is kept before the last.
 */
@Composable
private fun FirstProfile(rules: InstanceRules?, onMade: (Profile) -> Unit) {
    val viewModel: ProfileFormViewModel = hiltViewModel(key = "first-profile")
    val state by viewModel.state.collectAsStateWithLifecycle()
    LaunchedEffect(state.saved) {
        state.saved?.let { made ->
            onMade(made)
            viewModel.startOver()
        }
    }
    val form = state.form
    val marks = state.marks
    val steps = listOf(R.string.profile_wizard_step_body, R.string.profile_wizard_step_goal, R.string.profile_wizard_step_food)
    val last = steps.lastIndex

    AppCard {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(stringResource(R.string.profile_wizard_title), style = MaterialTheme.typography.titleMedium, modifier = Modifier.title())
            Text(
                stringResource(R.string.profile_wizard_intro),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                stringResource(R.string.profile_wizard_progress, state.step + 1, steps.size, stringResource(steps[state.step])),
                style = MaterialTheme.typography.titleSmall,
                modifier = Modifier.padding(top = 4.dp).title(),
            )
            when (state.step) {
                0 -> {
                    Lead(R.string.profile_wizard_body_lead)
                    NameField(form, marks, viewModel::edit)
                    BodyFields(form, state.unit, marks, viewModel::edit)
                }

                1 -> {
                    Lead(R.string.profile_wizard_goal_lead)
                    PaceChoice(
                        form,
                        state.unit,
                        state.preview?.paces,
                        decidedBy = paceDecidedBy(state.preview?.calculation, typed = form.ownTarget.isNotBlank()),
                        onEdit = viewModel::edit,
                    )
                    RiskNote(reasons = state.risks)
                    TargetWeightField(form, state.unit, marks, viewModel::edit)
                    OwnTargetField(form, marks, viewModel::edit, least = state.preview?.calculation?.leastTypedTarget)
                }

                else -> {
                    // First, where the instance names it: the diary alone ends the steps at the diary.
                    if (rules?.diaryOnly == true) UseChoice(form, viewModel::edit)
                    Lead(if (form.diaryOnly) R.string.profile_wizard_food_lead_diary else R.string.profile_wizard_food_lead)
                    DietFields(form, marks, rules, viewModel::edit, target = state.ownTarget, weightKg = form.bodyWeightKg(state.unit), gramsNow = state.preview?.calculation?.targetMacros)
                    // The planner's choices, out of sight for the diary alone; what they hold is still sent.
                    if (!form.diaryOnly) {
                        AllergenChoice(
                            offer = rules.allergensOffered,
                            selected = form.allergens,
                            onChange = { chosen -> viewModel.edit { it.copy(allergens = chosen.toSet()) } },
                            enabled = !state.saving,
                        )
                        BreakfastChoices(
                            diet = form.dietType,
                            held = BreakfastChoice(form.meatless, form.sweet),
                            meatlessHint = stringResource(R.string.meatless_profile_hint),
                            sweetHint = stringResource(R.string.sweet_profile_hint),
                            rules = rules,
                            enabled = !state.saving,
                            onMeatless = { meatless -> viewModel.edit { it.copy(meatless = meatless) } },
                            onSweet = { sweet -> viewModel.edit { it.copy(sweet = sweet) } },
                        )
                    }
                }
            }
            state.error?.let { ErrorBanner(errorMessage(it)) }
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                if (state.step > 0) {
                    OutlinedButton(onClick = viewModel::back, enabled = !state.saving, shape = MaterialTheme.shapes.medium) {
                        Text(stringResource(R.string.common_back))
                    }
                }
                Button(
                    onClick = { if (state.step < last) viewModel.next() else viewModel.make() },
                    enabled = !state.saving,
                    shape = MaterialTheme.shapes.medium,
                ) {
                    Text(
                        stringResource(
                            when {
                                state.step < last -> R.string.common_next
                                state.saving -> R.string.profile_saving
                                else -> R.string.profile_create
                            },
                        ),
                    )
                }
            }
        }
    }
    // The first step chooses no pace: it shows what the body comes to, the target follows with the pace.
    CaloriePreviewCard(
        state.preview,
        state.behind,
        state.waiting,
        state.previewFailed,
        state.previewRefused,
        carbsLessFibre = rules?.carbsLessFibre?.contains(form.dietType) == true,
        withoutTarget = state.step == 0,
        unit = state.unit,
    )
}

@Composable
private fun Lead(text: Int) {
    Text(stringResource(text), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

/** What comes after the first profile: its first plan, or its diary where it keeps the diary alone. */
@Composable
private fun MadeCard(made: Profile, onFirstPlan: () -> Unit, onOpenDiary: (profileId: String) -> Unit) {
    Surface(
        shape = MaterialTheme.shapes.large,
        // What comes next, in the tone of a chosen card rather than an edge.
        color = MaterialTheme.colorScheme.secondaryContainer,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(stringResource(R.string.profile_wizard_made, made.name), style = MaterialTheme.typography.titleMedium, modifier = Modifier.title())
            Text(
                stringResource(if (made.diaryOnly) R.string.profile_wizard_made_next_diary else R.string.profile_wizard_made_next),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (made.diaryOnly) {
                Button(onClick = { onOpenDiary(made.id) }, shape = MaterialTheme.shapes.medium) { Text(stringResource(R.string.profile_wizard_made_cta_diary)) }
            } else {
                Button(onClick = onFirstPlan, shape = MaterialTheme.shapes.medium) { Text(stringResource(R.string.profile_wizard_made_cta)) }
            }
        }
    }
}

/**
 * A profile's preferences, each changed in place: its allergens, the ingredients it favours, the
 * cuisines it likes, what it would rather not eat and what it avoids. A change is shown from the
 * moment it is chosen, and the choices wait while one is on its way.
 */
@Composable
private fun PreferencesCard(
    profile: ProfileDetails,
    state: ProfilesViewModel.UiState,
    viewModel: ProfilesViewModel,
    /** What the instance says: of breakfasts without meat or fish and of sweet ones, the diets it has too few of them for. */
    rules: InstanceRules?,
) {
    val shown = state.preferencesOf(profile)
    val enabled = state.sending == null
    AppCard {
        Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Text(profile.figures.name, style = MaterialTheme.typography.titleMedium, modifier = Modifier.title())
            // A profile that keeps the diary alone has the planner's preferences out of sight, kept as they are.
            if (profile.figures.diaryOnly) {
                Text(
                    stringResource(R.string.profile_preferences_diary_only),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            } else {
                AllergenChoice(offer = rules.allergensOffered, selected = shown.allergens, onChange = { viewModel.changeAllergens(profile, it) }, enabled = enabled)
                BreakfastChoices(
                    diet = profile.figures.dietType,
                    held = shown.breakfasts,
                    meatlessHint = stringResource(R.string.meatless_profile_hint),
                    sweetHint = stringResource(R.string.sweet_profile_hint),
                    rules = rules,
                    enabled = enabled,
                    onMeatless = { viewModel.changeMeatless(profile, it) },
                    onSweet = { viewModel.changeSweet(profile, it) },
                )
                IngredientPicker(profile, IngredientList.FAVOURITE, R.string.profile_favourites, R.string.profile_favourites_hint, shown, state, enabled, viewModel)
                CuisineChoice(cuisines = rules.cuisinesOffered, selected = shown.cuisines, onChange = { viewModel.changeCuisines(profile, it) }, enabled = enabled)
                IngredientPicker(profile, IngredientList.DISLIKED, R.string.profile_disliked, R.string.profile_disliked_hint, shown, state, enabled, viewModel)
                IngredientPicker(profile, IngredientList.AVOIDED, R.string.profile_avoided, R.string.profile_avoided_hint, shown, state, enabled, viewModel)
            }
        }
    }
}

/** The cuisines a profile likes: a recipe of one of them scores a little higher. */
@Composable
private fun CuisineChoice(cuisines: List<String>, selected: List<String>, onChange: (List<String>) -> Unit, enabled: Boolean) {
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(stringResource(R.string.profile_cuisines), style = MaterialTheme.typography.titleSmall, modifier = Modifier.title())
        // Where the instance names Greek, a liking for Mediterranean takes Greek dishes in: said after the rest.
        val greek = if ("greek" in cuisines) " " + stringResource(R.string.profile_cuisines_greek) else ""
        Text(
            stringResource(R.string.profile_cuisines_hint) + greek,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            cuisines.forEach { cuisine ->
                val on = cuisine in selected
                FilterChip(
                    selected = on,
                    onClick = { onChange(cuisines.filter { if (it == cuisine) !on else it in selected }) },
                    label = { Text(cuisineLabel(cuisine)) },
                    enabled = enabled,
                )
            }
        }
    }
}

/**
 * A list of ingredients a profile keeps: the ones saved, each to remove, and a search of the
 * catalogue that suggests others once two letters are typed, each with a box to tick and the
 * ticked ones added at once.
 */
@Composable
private fun IngredientPicker(
    profile: ProfileDetails,
    list: IngredientList,
    label: Int,
    hint: Int,
    shown: ProfilesViewModel.Shown,
    state: ProfilesViewModel.UiState,
    enabled: Boolean,
    viewModel: ProfilesViewModel,
) {
    val ids = shown.ids(list)
    val search = state.searches[profile.id to list] ?: ProfilesViewModel.Search()
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(stringResource(label), style = MaterialTheme.typography.titleSmall, modifier = Modifier.title())
        Text(stringResource(hint), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        if (ids.isEmpty()) {
            Text(
                stringResource(R.string.pickers_none_yet),
                style = MaterialTheme.typography.bodySmall,
                fontStyle = FontStyle.Italic,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        } else {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ids.forEach { id ->
                    val name = state.names[id] ?: "…"
                    val remove = stringResource(R.string.pickers_remove, name)
                    InputChip(
                        selected = false,
                        onClick = { viewModel.remove(profile, list, id) },
                        label = { Text(name) },
                        trailingIcon = { Icon(AppIcons.Close, contentDescription = remove, modifier = Modifier.size(16.dp)) },
                        enabled = enabled,
                    )
                }
            }
        }
        // The kin of what was just added to foods to avoid or not liked: each offered to add as well, until declined.
        val kin = state.kin[profile.id to list].orEmpty().filterNot { it.id in ids }
        if (kin.isNotEmpty()) {
            Text(
                stringResource(if (list == IngredientList.AVOIDED) R.string.profile_avoided_kin else R.string.profile_disliked_kin),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                kin.forEach { one ->
                    OutlinedButton(onClick = { viewModel.addKin(profile, list, one) }, enabled = enabled) {
                        Text(stringResource(R.string.pickers_add_kin, one.name))
                    }
                }
                TextButton(onClick = { viewModel.declineKin(profile.id, list) }, enabled = enabled) { Text(stringResource(R.string.pickers_kin_no)) }
            }
        }
        OutlinedField(
            value = search.text,
            onValueChange = { viewModel.search(profile.id, list, it) },
            placeholder = { Text(stringResource(R.string.pickers_ingredient_search)) },
            label = { Text(stringResource(label)) },
            singleLine = true,
            enabled = enabled,
            shape = MaterialTheme.shapes.medium,
            modifier = Modifier.fillMaxWidth(),
        )
        if (search.text.trim().length >= ProfilesViewModel.SEARCH_FROM) {
            val available = search.shown(ids)
            if (available.isNotEmpty()) {
                // The results in a tone under the card's, as a list inside a card: no edge.
                Surface(
                    shape = MaterialTheme.shapes.medium,
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column {
                        available.forEach { ingredient ->
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp)
                                    .toggleable(
                                        value = ingredient.id in search.ticked,
                                        enabled = enabled,
                                        role = Role.Checkbox,
                                        onValueChange = { viewModel.tick(profile.id, list, ingredient.id) },
                                    )
                                    .padding(horizontal = 4.dp),
                            ) {
                                Checkbox(checked = ingredient.id in search.ticked, onCheckedChange = null, enabled = enabled)
                                Text(ingredient.name, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(start = 8.dp))
                            }
                        }
                    }
                }
                val chosen = search.chosen(ids).size
                OutlinedButton(onClick = { viewModel.addTicked(profile, list) }, enabled = enabled && chosen > 0) {
                    Text(stringResource(R.string.pickers_add_ticked, chosen))
                }
            } else {
                SearchAnswer(search.searched, search.failed, onAgain = { viewModel.search(profile.id, list, search.text) })
            }
        }
    }
}
