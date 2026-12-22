// Copyright (C) 2026 White Ravens. AGPL-3.0-only with an additional term; see LICENSE and NOTICE.

package net.whiteravens.dietapp.ui.screens.recipes

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconToggleButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.withLink
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.foundation.layout.width
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import net.whiteravens.dietapp.R
import net.whiteravens.dietapp.ui.components.DishDrawing
import net.whiteravens.dietapp.ui.components.GrowingCard
import net.whiteravens.dietapp.ui.components.Text
import net.whiteravens.dietapp.ui.components.dishOf
import net.whiteravens.dietapp.ui.components.onceInPlace
import net.whiteravens.dietapp.ui.components.wordsOf
import net.whiteravens.dietapp.ui.screens.plans.sameServings
import net.whiteravens.dietapp.ui.screens.plans.servingsWord
import net.whiteravens.dietapp.domain.ProfileDetails
import net.whiteravens.dietapp.domain.Recipe
import net.whiteravens.dietapp.domain.RecipeIngredient
import net.whiteravens.dietapp.domain.RecipeSource
import net.whiteravens.dietapp.ui.common.MARK
import net.whiteravens.dietapp.ui.common.WhenShownAgain
import net.whiteravens.dietapp.ui.common.allergenLabel
import net.whiteravens.dietapp.ui.common.amountLabel
import net.whiteravens.dietapp.ui.common.cuisineLabel
import net.whiteravens.dietapp.ui.common.dietTypeLabel
import net.whiteravens.dietapp.ui.common.difficultyLabel
import net.whiteravens.dietapp.ui.common.errorMessage
import net.whiteravens.dietapp.ui.common.formatNumber
import net.whiteravens.dietapp.ui.common.mealTypeLabel
import net.whiteravens.dietapp.ui.components.AiMark
import net.whiteravens.dietapp.ui.components.LabelGrid
import net.whiteravens.dietapp.ui.components.AppCard
import net.whiteravens.dietapp.ui.components.AppIcons
import net.whiteravens.dietapp.ui.components.ErrorBanner
import net.whiteravens.dietapp.ui.components.LabelChip
import net.whiteravens.dietapp.ui.components.MacroLegend
import net.whiteravens.dietapp.ui.components.MacroRing
import net.whiteravens.dietapp.ui.components.OfflineAsOf
import net.whiteravens.dietapp.ui.components.PullToRead
import net.whiteravens.dietapp.ui.components.Skeleton
import net.whiteravens.dietapp.ui.components.modelPartText
import net.whiteravens.dietapp.ui.components.WaitingMark
import net.whiteravens.dietapp.ui.screens.favorites.sentimentLabel
import net.whiteravens.dietapp.ui.components.DOT
import kotlin.math.roundToInt
import net.whiteravens.dietapp.ui.components.AppScreen
import net.whiteravens.dietapp.ui.components.screenPadding
import java.io.IOException

/**
 * Full recipe: the drawing of its kind of dish, meta chips, how each profile marked it, per-serving
 * nutrition, ingredients, steps; one of the account's own to [onEdit], or to delete, after which the
 * screen goes [onBack]. Beside the list of the recipes, in a wide window ([inAPane]), it has no way
 * back of its own. Opened from the recipe's card, it grows out of the card ([from]) and shows the
 * recipe the card's list was read with ([listed]) until it is read by itself, or where there is no
 * network to read it.
 */
@Composable
fun RecipeDetailScreen(
    /** Opened from a meal of a plan: how many servings the meal takes, and whether that is the whole of a cooking. */
    portion: Double? = null,
    whole: Boolean = false,
    onBack: () -> Unit,
    onEdit: (String) -> Unit,
    inAPane: Boolean = false,
    from: GrowingCard? = null,
    listed: Recipe? = null,
    viewModel: RecipeDetailViewModel = hiltViewModel(),
) {
    val read by viewModel.state.collectAsStateWithLifecycle()
    val state by onceInPlace(from, read)
    // Read again on being shown again: the recipe or its marks may have been changed elsewhere.
    WhenShownAgain(viewModel::shownAgain)
    val recipe = state.recipe ?: listed?.takeIf { state.error == null || state.error is IOException }
    var deleting by rememberSaveable { mutableStateOf(false) }
    if (deleting) {
        Confirm(stringResource(R.string.recipes_delete_confirm), stringResource(R.string.common_delete), onYes = viewModel::delete, onDone = { deleting = false })
    }
    LaunchedEffect(state.deleted) { if (state.deleted) onBack() }

    AppScreen(
        // The recipe's name beside the way back, whole on as many lines as it takes, and none while it is read; the bar
        // goes as the recipe is read on, a long name with it.
        title = recipe?.title.orEmpty(),
        onBack = onBack.takeUnless { inAPane },
        pinned = false,
        from = from,
        actions = {
            recipe?.let { RecipeShareMenu(toSend(it)) }
            if (recipe?.own == true) {
                IconButton(onClick = { onEdit(recipe.id) }) {
                    Icon(AppIcons.Edit, contentDescription = stringResource(R.string.own_recipe_edit_title))
                }
                IconButton(onClick = { deleting = true }, enabled = !state.deleting) {
                    Icon(AppIcons.Delete, contentDescription = stringResource(R.string.recipe_delete_title))
                }
            }
        },
    ) {
        PullToRead(state.pulled, viewModel::pull) {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = screenPadding(),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                state.deleteFailed?.let { item { ErrorBanner(stringResource(R.string.recipes_delete_failed)) } }
                state.readAt?.takeIf { state.offline }?.let { readAt -> item { OfflineAsOf(readAt) } }

                state.error?.let {
                    item {
                        Column {
                            ErrorBanner(errorMessage(it))
                            Button(onClick = viewModel::load, modifier = Modifier.padding(top = 12.dp)) {
                                Text(stringResource(R.string.common_retry))
                            }
                        }
                    }
                }

                // Where the web's window has it: the drawing of the recipe's kind of dish under its name. Only the recipe
                // read by itself names its kind: until then the drawing's field keeps its place.
                if (state.error == null) item(key = "dish") { DishDrawing(state.recipe?.let { dishOf(it.form) }) }

                if (recipe == null) {
                    if (state.loading) skeletonItems()
                    return@LazyColumn
                }

                // The amounts below are those of the recipe as written: what the meal takes is another number.
                if (portion != null) {
                    item {
                        val ofTheRecipe = pluralStringResource(R.plurals.plans_portion_recipe, recipe.servings, recipe.servings)
                        Text(
                            if (sameServings(recipe.servings, portion)) {
                                stringResource(if (whole) R.string.recipe_portion_whole_same else R.string.recipe_portion_meal_same, ofTheRecipe)
                            } else {
                                stringResource(
                                    if (whole) R.string.recipe_portion_whole else R.string.recipe_portion_meal,
                                    ofTheRecipe,
                                    servingsWord(portion),
                                )
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }

                item(key = "recipe") {
                    val prefs = state.prefsProfile
                    RecipeBody(
                        recipe,
                        from = from,
                        marks = {
                            if (state.marksRead) {
                                Marks(state.shownMarks, state.waitingProfiles, marking = state.marking, failed = state.markFailed, onToggle = viewModel::toggleMark)
                            } else {
                                // As high as a row of the profiles, so that what is under it stays where it is when they come.
                                Skeleton(Modifier.padding(vertical = 8.dp).fillMaxWidth(0.6f).height(32.dp))
                            }
                        },
                        prefsFor = {
                            if (prefs != null) PrefsFor(state.profiles, prefs.id, state.savingPrefs, state.prefsFailed, onPick = viewModel::pickPrefsProfile)
                        },
                        lineMarks = if (prefs == null) {
                            null
                        } else {
                            { line ->
                                LineMarks(
                                    favourite = line.ingredientId in prefs.preferences.favoriteIngredientIds,
                                    avoided = line.ingredientId in prefs.preferences.excludedIngredientIds,
                                    saving = state.savingPrefs,
                                    onToggle = { avoid -> viewModel.toggleIngredient(line.ingredientId, avoid) },
                                )
                            }
                        },
                    )
                }
            }
        }
    }
}

/**
 * The profile whose favourite and avoided ingredients the lines show, to choose among where there
 * are two or more, and why a change of them was refused.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PrefsFor(profiles: List<ProfileDetails>, chosen: String, saving: Boolean, failed: Throwable?, onPick: (String) -> Unit) {
    if (profiles.size > 1) {
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            itemVerticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(bottom = 4.dp),
        ) {
            Text(
                stringResource(R.string.recipe_prefs_for),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            profiles.forEach { profile ->
                FilterChip(selected = profile.id == chosen, onClick = { onPick(profile.id) }, enabled = !saving, label = { Text(profile.figures.name) })
            }
        }
    }
    failed?.let { ErrorBanner("${stringResource(R.string.recipe_prefs_save_failed)} ${errorMessage(it)}", Modifier.padding(bottom = 4.dp)) }
}

/** A line's ingredient marked as a favourite of the profile, or as one it avoids: each a toggle, as the web's two buttons are. */
@Composable
private fun LineMarks(favourite: Boolean, avoided: Boolean, saving: Boolean, onToggle: (avoid: Boolean) -> Unit) {
    Row {
        IconToggleButton(checked = favourite, onCheckedChange = { onToggle(false) }, enabled = !saving) {
            Icon(
                if (favourite) AppIcons.Star else AppIcons.StarOutline,
                contentDescription = stringResource(R.string.recipe_mark_favorite),
                tint = if (favourite) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        IconToggleButton(checked = avoided, onCheckedChange = { onToggle(true) }, enabled = !saving) {
            Icon(
                AppIcons.Block,
                contentDescription = stringResource(R.string.recipe_mark_avoid),
                tint = if (avoided) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

/**
 * Each profile of the account, as a chip that puts the recipe among its favourites or takes its mark
 * off, as the web's view has them; a mark other than a favourite is said by its name, and one whose
 * change is [waiting] to be sent says so.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Marks(
    marks: List<RecipeDetailViewModel.ProfileMark>,
    waiting: Set<String>,
    marking: String?,
    failed: RecipeDetailViewModel.MarkFailed?,
    onToggle: (profileId: String) -> Unit,
) {
    if (marks.isEmpty()) return
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
        itemVerticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            stringResource(R.string.recipe_save_to_favorites),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        // The profiles stay together: on a narrow screen they go under the words as one, as the ways to share do.
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
            itemVerticalAlignment = Alignment.CenterVertically,
        ) {
            marks.forEach { mark ->
                val sentiment = mark.sentiment
                FilterChip(
                    selected = sentiment != null,
                    onClick = { onToggle(mark.profileId) },
                    enabled = marking == null,
                    label = { Text(if (sentiment == null || sentiment == "favorite") mark.name else "${mark.name}$DOT${sentimentLabel(sentiment)}") },
                    leadingIcon = if (sentiment != null) {
                        { Icon(AppIcons.Star, contentDescription = null, modifier = Modifier.size(FilterChipDefaults.IconSize)) }
                    } else {
                        null
                    },
                )
                if (mark.profileId in waiting) WaitingMark()
            }
        }
    }
    failed?.let {
        val lead = stringResource(if (it.removing) R.string.favorites_err_remove else R.string.favorites_err_save)
        ErrorBanner("$lead ${errorMessage(it.error)}")
    }
}

/** [recipe] as it is sent: as it is written here, its own servings, whatever meal it was opened from. */
@Composable
private fun toSend(recipe: Recipe): SharedRecipe = sharedRecipe(
    title = recipe.title,
    servings = recipe.servings.toDouble(),
    lines = recipe.ingredients.map { SharedLine(it.name, amountLabel(it.quantity, it.unit, it.grams), it.note) },
    steps = recipe.steps,
    source = recipe.source,
    byModel = recipe.byModel != null,
)

private fun androidx.compose.foundation.lazy.LazyListScope.skeletonItems() {
    item { Skeleton(Modifier.fillMaxWidth().height(24.dp)) }
    item { Skeleton(Modifier.fillMaxWidth().height(180.dp)) }
    item { Skeleton(Modifier.fillMaxWidth().height(240.dp)) }
}

/**
 * The recipe as the web's view has it: a model's part in it, what it is, its difficulty, meals,
 * diets and cuisine, where it is from and under what licence, how the profiles marked it ([marks]),
 * what a serving holds, how many servings it makes and how long it takes, its lines with their
 * ingredients marked for a profile ([prefsFor], [lineMarks]), its method and its allergens.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun RecipeBody(
    recipe: Recipe,
    /** The card the recipe was opened from, which the words about it come from. */
    from: GrowingCard?,
    marks: @Composable () -> Unit,
    prefsFor: @Composable () -> Unit,
    lineMarks: (@Composable (RecipeIngredient) -> Unit)?,
) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        recipe.byModel?.let { AiMark(modelPartText(it), spelledOut = true) }
        if (recipe.description.isNotBlank()) {
            val style = MaterialTheme.typography.bodyMedium
            Text(recipe.description, style = style, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.wordsOf(from, style))
        }

        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            LabelChip(difficultyLabel(recipe.difficulty))
            recipe.mealTypes.forEach { LabelChip(mealTypeLabel(it)) }
            recipe.dietTags.forEach { LabelChip(dietTypeLabel(it)) }
            // The kitchen the recipe belongs to, for the recipes that belong to one.
            recipe.cuisine?.let { LabelChip(stringResource(R.string.recipe_cuisine, cuisineLabel(it))) }
        }
        recipe.source?.let { SourceLine(it) }
        marks()

        AppCard {
            Text(
                stringResource(R.string.recipes_nutrition_per_serving),
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.padding(bottom = 12.dp),
            )
            Column(
                Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                MacroRing(
                    nutrition = recipe.nutritionPerServing,
                    centerLabel = stringResource(R.string.unit_kcal),
                    size = 130.dp,
                    strokeWidth = 14.dp,
                )
                MacroLegend(
                    labels = listOf(
                        stringResource(R.string.macro_protein),
                        stringResource(R.string.macro_fat),
                        stringResource(R.string.macro_carbs),
                    ),
                    grams = listOf(
                        recipe.nutritionPerServing.protein,
                        recipe.nutritionPerServing.fat,
                        recipe.nutritionPerServing.carbs,
                    ),
                )
                recipe.labelPerServing?.let { LabelGrid(it) }
            }
            Text(
                pluralStringResource(R.plurals.recipe_serving_meta, recipe.servings, recipe.servings, formatNumber(recipe.prepMinutes), formatNumber(recipe.cookMinutes)),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 12.dp),
            )
        }

        AppCard {
            Text(
                stringResource(R.string.recipes_ingredients),
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.padding(bottom = 4.dp),
            )
            prefsFor()
            recipe.ingredients.forEachIndexed { index, ingredient ->
                if (index > 0) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                Row(
                    Modifier.fillMaxWidth().padding(vertical = if (lineMarks != null) 2.dp else 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(ingredient.name, style = MaterialTheme.typography.bodyMedium)
                        ingredient.note?.let {
                            Text(
                                it,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                    Text(
                        amountLabel(ingredient.quantity, ingredient.unit, ingredient.grams),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    lineMarks?.invoke(ingredient)
                }
            }
        }

        AppCard {
            Text(
                stringResource(R.string.recipes_steps),
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.padding(bottom = 8.dp),
            )
            // Every number as wide as the widest, in figures of one width, against its dot: the text of each step begins at
            // the same place, the first's as well, whatever the typeface and its size.
            val numbers = MaterialTheme.typography.bodyMedium.copy(fontFeatureSettings = "tnum")
            val measurer = rememberTextMeasurer()
            val widest = with(LocalDensity.current) { measurer.measure("${recipe.steps.size}.", numbers).size.width.toDp() }
            recipe.steps.forEachIndexed { index, step ->
                Row(Modifier.padding(vertical = 6.dp)) {
                    Text(
                        "${index + 1}.",
                        style = numbers,
                        color = MaterialTheme.colorScheme.primary,
                        textAlign = TextAlign.End,
                        modifier = Modifier.padding(end = 10.dp).width(widest),
                    )
                    Text(step, style = MaterialTheme.typography.bodyMedium)
                }
            }
        }

        if (recipe.allergens.isNotEmpty()) {
            Text(
                buildAnnotatedString {
                    withStyle(SpanStyle(fontWeight = FontWeight.Medium)) { append(stringResource(R.string.recipe_allergens)) }
                    append(" ")
                    append(recipe.allergens.map { allergenLabel(it) }.joinToString(", "))
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

/**
 * Where a recipe taken in from elsewhere is from, and the licence it is passed on under: each a
 * link where it is an address of the web, which the browser opens; anything else is said as it is.
 */
@Composable
private fun SourceLine(source: RecipeSource) {
    val links = TextLinkStyles(SpanStyle(color = MaterialTheme.colorScheme.primary, textDecoration = TextDecoration.Underline))
    val from = webAddress(source.url)
    val licence = webAddress(source.license)
    val fromLine = stringResource(R.string.recipe_source, MARK)
    val licenceLine = stringResource(R.string.recipe_source_licence, MARK)
    Text(
        buildAnnotatedString {
            if (from != null) {
                linked(fromLine, siteOf(from), from, links)
                append(DOT)
            }
            linked(licenceLine, licence?.let(::siteOf) ?: source.license, licence, links)
        },
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

/** [line] with [label] in the place of [MARK], a link to [url] where there is one. */
private fun AnnotatedString.Builder.linked(line: String, label: String, url: String?, style: TextLinkStyles) {
    val (head, tail) = line.split(MARK, limit = 2).let { it[0] to it.getOrElse(1) { "" } }
    append(head)
    if (url != null) withLink(LinkAnnotation.Url(url, style)) { append(label) } else append(label)
    append(tail)
}
