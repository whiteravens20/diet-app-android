// Copyright (C) 2026 White Ravens. AGPL-3.0-only with an additional term; see LICENSE and NOTICE.

package net.whiteravens.dietapp.ui.screens.recipes

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.flow.distinctUntilChanged
import net.whiteravens.dietapp.R
import net.whiteravens.dietapp.domain.MEAL_TYPES
import net.whiteravens.dietapp.domain.Recipe
import net.whiteravens.dietapp.domain.allergensOffered
import net.whiteravens.dietapp.domain.cuisinesOffered
import net.whiteravens.dietapp.ui.common.WhenShownAgain
import net.whiteravens.dietapp.ui.common.difficultyLabel
import net.whiteravens.dietapp.ui.common.errorMessage
import net.whiteravens.dietapp.ui.common.formatNumber
import net.whiteravens.dietapp.ui.common.mealSaid
import net.whiteravens.dietapp.ui.common.mealTypeLabel
import net.whiteravens.dietapp.ui.components.AiMark
import net.whiteravens.dietapp.ui.components.AiOffNote
import net.whiteravens.dietapp.ui.components.AlertDialog
import net.whiteravens.dietapp.ui.components.AppCard
import net.whiteravens.dietapp.ui.components.AppIcons
import net.whiteravens.dietapp.ui.components.EmptyState
import net.whiteravens.dietapp.ui.components.ErrorBanner
import net.whiteravens.dietapp.ui.components.GrowingCard
import net.whiteravens.dietapp.ui.components.OfflineAsOf
import net.whiteravens.dietapp.ui.components.PullToRead
import net.whiteravens.dietapp.ui.components.Skeleton
import net.whiteravens.dietapp.ui.components.Text
import net.whiteravens.dietapp.ui.components.dishOf
import net.whiteravens.dietapp.ui.components.fieldOf
import net.whiteravens.dietapp.ui.components.modelPartText
import kotlin.math.roundToInt
import net.whiteravens.dietapp.ui.components.AppScreen
import net.whiteravens.dietapp.ui.components.BESIDE_THE_NAME
import net.whiteravens.dietapp.ui.components.DishSketch
import net.whiteravens.dietapp.ui.components.Foot
import net.whiteravens.dietapp.ui.components.OutlinedField
import net.whiteravens.dietapp.ui.components.RowMotion
import net.whiteravens.dietapp.ui.components.growingCard
import net.whiteravens.dietapp.ui.components.heightWithTheName
import net.whiteravens.dietapp.ui.components.nameOf
import net.whiteravens.dietapp.ui.components.OutcomeCard
import net.whiteravens.dietapp.ui.components.recipeNameStyle
import net.whiteravens.dietapp.ui.components.screenPadding
import net.whiteravens.dietapp.ui.theme.mealColorsOf

/**
 * The recipe library: the shared recipes and the account's own, searched by words and narrowed by
 * every filter the API takes in a window of their own, scrolled without end; the account's own
 * recipes in a tab of their own, each to be suggested for the shared library or deleted; and a
 * recipe of one's own written by hand ([onWrite]) or drafted by a model, which opens once it is written.
 */
@Composable
fun RecipesScreen(
    /** Opens a recipe: one of the list as the list has it, out of its card; a drafted one by its id alone. */
    onOpenRecipe: (id: String, listed: Listed?, card: GrowingCard?) -> Unit,
    onTurnAiOn: () -> Unit,
    onWrite: () -> Unit,
    /** Beside a recipe open in a wide window, the list marks it: the id of the one open, none until one is. */
    beside: Boolean = false,
    open: String? = null,
    viewModel: RecipesViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val rules by viewModel.rules.collectAsStateWithLifecycle()
    // Read again on being shown again: a recipe may have been marked, made or changed in the meantime.
    WhenShownAgain(viewModel::shownAgain)
    val query by viewModel.query.collectAsStateWithLifecycle()
    val listState = rememberLazyListState()
    var filtering by rememberSaveable { mutableStateOf(false) }
    var drafting by rememberSaveable { mutableStateOf(false) }
    // A recipe of one's own waiting for a yes: to be suggested for the shared library, or deleted.
    var submitting by rememberSaveable { mutableStateOf<String?>(null) }
    var deleting by rememberSaveable { mutableStateOf<String?>(null) }

    // Fetch the next page when the scroll approaches the end of the list.
    LaunchedEffect(listState) {
        snapshotFlow {
            val info = listState.layoutInfo
            val last = info.visibleItemsInfo.lastOrNull()?.index ?: 0
            last >= info.totalItemsCount - 3
        }
            .distinctUntilChanged()
            .collect { nearEnd -> if (nearEnd) viewModel.loadMore() }
    }

    // Figures of the filters the API refused open the window again, where they say why.
    LaunchedEffect(state.filterRefused) {
        if (state.filterRefused.isNotEmpty()) filtering = true
    }
    if (filtering) {
        RecipeFiltersDialog(
            filter = state.filter,
            refused = state.filterRefused,
            profiles = state.profiles.orEmpty(),
            cuisines = rules.cuisinesOffered,
            allergens = rules.allergensOffered,
            ingredientSearch = state.ingredientSearch,
            onSearchIngredients = viewModel::searchIngredients,
            onApply = { filter ->
                filtering = false
                viewModel.narrow(filter)
            },
            onDismiss = { filtering = false },
        )
    }
    if (drafting) {
        RecipeDraftDialog(
            onDrafted = { id ->
                drafting = false
                viewModel.retry()
                onOpenRecipe(id, null, null)
            },
            onDismiss = { drafting = false },
        )
    }
    submitting?.let { id ->
        Confirm(stringResource(R.string.recipes_submit_confirm), stringResource(R.string.recipes_submit), onYes = { viewModel.submit(id) }, onDone = { submitting = null })
    }
    deleting?.let { id ->
        Confirm(stringResource(R.string.recipes_delete_confirm), stringResource(R.string.common_delete), onYes = { viewModel.delete(id) }, onDone = { deleting = null })
    }

    val mine = state.tab == RecipesViewModel.Tab.MINE
    AppScreen(title = stringResource(R.string.nav_recipes), note = stringResource(R.string.recipes_subtitle)) {
        Box(Modifier.fillMaxSize()) {
            PullToRead(state.pulled, viewModel::pull) {
                LazyColumn(
                    state = listState,
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = screenPadding(),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    state.readAt?.takeIf { state.offline }?.let { readAt -> item { OfflineAsOf(readAt) } }
                    item {
                        // A recipe drafted by a model is of a profile: there is none to draft for without one.
                        OwnRecipeButtons(drafts = !state.profiles.isNullOrEmpty(), aiOn = state.aiOn, onWrite = onWrite, onDraft = { drafting = true }, onTurnAiOn = onTurnAiOn)
                    }
                    item {
                        TabRow(selectedTabIndex = state.tab.ordinal) {
                            Tab(selected = !mine, onClick = { viewModel.selectTab(RecipesViewModel.Tab.LIBRARY) }, text = { Text(stringResource(R.string.recipes_tab_library)) })
                            Tab(selected = mine, onClick = { viewModel.selectTab(RecipesViewModel.Tab.MINE) }, text = { Text(stringResource(R.string.recipes_tab_mine)) })
                        }
                    }
                    if (!mine) {
                        item {
                            SearchAndFilters(
                                query,
                                onQuery = { viewModel.query.value = it },
                                atWork = state.filter.atWork,
                                narrowed = state.filter.narrowed,
                                onFilter = { filtering = true },
                                onClear = viewModel::clearFilters,
                            )
                        }
                    }

                    when {
                        state.loading -> items(4) { Skeleton(Modifier.fillMaxWidth().height(113.dp)) }

                        state.error != null && state.items.isEmpty() -> item {
                            Column {
                                ErrorBanner(errorMessage(state.error!!))
                                Button(onClick = viewModel::retry, modifier = Modifier.padding(top = 12.dp)) {
                                    Text(stringResource(R.string.common_retry))
                                }
                            }
                        }

                        state.items.isEmpty() && mine -> item {
                            EmptyState(
                                icon = AppIcons.Restaurant,
                                title = stringResource(R.string.recipes_mine_empty_title),
                                description = stringResource(R.string.recipes_mine_empty),
                            )
                        }

                        state.items.isEmpty() -> item {
                            Text(
                                stringResource(
                                    when {
                                        state.filter.favoriteIngredients -> R.string.recipes_none_favorites
                                        state.filter.narrowed || state.filter.search.isNotBlank() -> R.string.recipes_none_filtered
                                        else -> R.string.recipes_none_at_all
                                    },
                                ),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }

                        else -> {
                            items(state.items, key = { it.id }) { recipe -> RowMotion {
                                    RecipeCard(
                                        recipe,
                                        onOpen = { card -> onOpenRecipe(recipe.id, Listed(recipe, state.profiles?.map { it.name }), card) },
                                        mine = mine,
                                        busy = state.changing != null,
                                        onSubmit = { submitting = recipe.id },
                                        onDelete = { deleting = recipe.id },
                                        chosen = if (beside) recipe.id == open else null,
                                    )
                                }
                            }
                            if (state.loadingMore) {
                                item {
                                    Box(Modifier.fillMaxWidth().padding(8.dp), contentAlignment = Alignment.Center) {
                                        CircularProgressIndicator(Modifier.size(24.dp), strokeWidth = 2.dp)
                                    }
                                }
                            }
                            // The next page that could not be read is asked for again where it would have come.
                            state.moreError?.let { error ->
                                item {
                                    Column {
                                        ErrorBanner(errorMessage(error))
                                        Button(onClick = viewModel::loadMore, modifier = Modifier.padding(top = 12.dp)) {
                                            Text(stringResource(R.string.common_retry))
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
            Foot {
                // A recipe that could not be deleted. A list that could not be read says so in its place.
                state.error?.takeIf { state.items.isNotEmpty() }?.let { OutcomeCard(errorMessage(it), viewModel::outcomeSeen) }
                state.submitted?.let { sent ->
                    OutcomeCard(
                        sent.exceptionOrNull()?.let { stringResource(R.string.recipes_submit_failed) + " " + errorMessage(it) } ?: stringResource(R.string.recipes_submit_done),
                        viewModel::outcomeSeen,
                        ok = sent.isSuccess,
                    )
                }
            }
        }
    }
}

/**
 * The words the library is searched by, with the way to its filters beside them, and under them where the font leaves the
 * two no line together: how many are at work, and, once one is, the way to clear them all.
 */
@Composable
private fun SearchAndFilters(query: String, onQuery: (String) -> Unit, atWork: Int, narrowed: Boolean, onFilter: () -> Unit, onClear: () -> Unit) {
    val field: @Composable (Modifier) -> Unit = { place ->
        OutlinedField(
            value = query,
            onValueChange = onQuery,
            placeholder = { Text(stringResource(R.string.recipes_search_placeholder)) },
            leadingIcon = { Icon(AppIcons.Search, contentDescription = null) },
            singleLine = true,
            shape = MaterialTheme.shapes.medium,
            modifier = place,
        )
    }
    val filters: @Composable () -> Unit = {
        OutlinedButton(onClick = onFilter) {
            Text(if (atWork > 0) pluralStringResource(R.plurals.recipes_filters_on, atWork, atWork) else stringResource(R.string.recipes_filters))
        }
    }
    val clear: @Composable () -> Unit = { TextButton(onClick = onClear) { Text(stringResource(R.string.recipes_clear_filters)) } }
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        if (LocalDensity.current.fontScale < DRAWN_UNDER) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                field(Modifier.weight(1f))
                filters()
            }
            if (narrowed) clear()
        } else {
            field(Modifier.fillMaxWidth())
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                filters()
                if (narrowed) clear()
            }
        }
    }
}

/**
 * A recipe of the list: the drawing of its dish on the colour of the meal it is for first, the meals it is for, its name
 * and what a serving holds and takes, with a model's part; and, of one's own, what can be done with it. Its description
 * and its diets are the recipe's own to say. One card is as high as another ([heightWithTheName]), and what a short name
 * leaves is above and under the words alike.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun RecipeCard(
    recipe: Recipe,
    onOpen: (GrowingCard?) -> Unit,
    mine: Boolean,
    busy: Boolean,
    onSubmit: () -> Unit,
    onDelete: () -> Unit,
    chosen: Boolean? = null,
) {
    // The card grows into the recipe's screen, its name into the screen's title and its drawing into the screen's.
    val card = growingCard(recipe.id, recipe.title)
    val meals = MEAL_TYPES.filter { it in recipe.mealTypes }
    val colors = mealColorsOf(meals)
    val name = recipeNameStyle
    AppCard(onClick = { onOpen(card) }, chosen = chosen, grows = card, padding = PaddingValues(10.dp)) {
        Row(
            Modifier.heightIn(min = heightWithTheName(MaterialTheme.typography.labelMedium, MaterialTheme.typography.bodySmall)),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (LocalDensity.current.fontScale < DRAWN_UNDER) {
                Box(Modifier.size(width = 72.dp, height = 76.dp).fieldOf(card, colors.ground, MaterialTheme.shapes.medium).padding(8.dp)) {
                    DishSketch(dishOf(recipe.dish), colors.fill, colors.line, Modifier.matchParentSize(), of = card)
                }
            }
            Column(Modifier.weight(1f)) {
                if (meals.isNotEmpty()) {
                    Text(
                        (listOf(mealTypeLabel(meals.first())) + meals.drop(1).map { mealSaid(it) }).joinToString(", "),
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = colors.ink,
                    )
                }
                Text(recipe.title, style = name, modifier = Modifier.padding(top = BESIDE_THE_NAME).nameOf(card, name))
                Text(
                    stringResource(
                        R.string.recipes_card_meta,
                        formatNumber(recipe.nutritionPerServing.calories.roundToInt()),
                        difficultyLabel(recipe.difficulty),
                        formatNumber(recipe.totalMinutes),
                    ),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = BESIDE_THE_NAME),
                )
                recipe.byModel?.let { AiMark(modelPartText(it), Modifier.padding(top = 4.dp)) }
            }
        }
        if (mine) {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (!recipe.fromSwap && !recipe.submitted) TextButton(onClick = onSubmit, enabled = !busy) { Text(stringResource(R.string.recipes_submit)) }
                TextButton(onClick = onDelete, enabled = !busy) { Text(stringResource(R.string.common_delete), color = MaterialTheme.colorScheme.error) }
            }
        }
    }
}

/** The size of text from which a recipe's card has no drawing: the words take its room. */
private const val DRAWN_UNDER = 1.5f

/**
 * The ways to a recipe of one's own: written by hand, and drafted by a model where there are
 * [drafts]. Where the account has no model to ask, the draft's button stays in its place, off, over
 * a line that says what it waits for.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun OwnRecipeButtons(drafts: Boolean, aiOn: Boolean?, onWrite: () -> Unit, onDraft: () -> Unit, onTurnAiOn: () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(onClick = onWrite) { Text(stringResource(R.string.recipes_write)) }
            if (drafts) OutlinedButton(onClick = onDraft, enabled = aiOn == true) { Text(stringResource(R.string.recipes_ai_draft)) }
        }
        if (drafts && aiOn == false) AiOffNote(onTurnAiOn)
    }
}

/** A question to say yes to before [onYes] is done; [onDone] closes it either way. */
@Composable
internal fun Confirm(question: String, yes: String, onYes: () -> Unit, onDone: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDone,
        text = { Text(question) },
        confirmButton = {
            TextButton(
                onClick = {
                    onDone()
                    onYes()
                },
            ) { Text(yes) }
        },
        dismissButton = { TextButton(onClick = onDone) { Text(stringResource(R.string.common_cancel)) } },
    )
}
