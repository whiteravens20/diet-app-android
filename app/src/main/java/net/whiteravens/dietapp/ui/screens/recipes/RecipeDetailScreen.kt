// Copyright (C) 2026 White Ravens. AGPL-3.0-only with an additional term; see LICENSE and NOTICE.

package net.whiteravens.dietapp.ui.screens.recipes

import net.whiteravens.dietapp.ui.theme.mealColorsOf
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.ui.draw.alpha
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
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import net.whiteravens.dietapp.R
import net.whiteravens.dietapp.ui.components.DishDrawing
import net.whiteravens.dietapp.ui.components.GrowingCard
import net.whiteravens.dietapp.ui.components.saidTogether
import net.whiteravens.dietapp.ui.components.Text
import net.whiteravens.dietapp.ui.components.dishOf
import net.whiteravens.dietapp.ui.components.onceInPlace
import net.whiteravens.dietapp.ui.screens.plans.sameServings
import net.whiteravens.dietapp.ui.screens.plans.servingsWord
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
import net.whiteravens.dietapp.ui.components.MacroRingWithLegend
import net.whiteravens.dietapp.ui.components.OfflineAsOf
import net.whiteravens.dietapp.ui.components.PullToRead
import net.whiteravens.dietapp.ui.components.Skeleton
import net.whiteravens.dietapp.ui.components.modelPartText
import net.whiteravens.dietapp.ui.components.WaitingMark
import net.whiteravens.dietapp.ui.screens.favorites.sentimentLabel
import net.whiteravens.dietapp.ui.screens.recipes.RecipeDetailViewModel.ProfileMark
import net.whiteravens.dietapp.ui.components.DOT
import net.whiteravens.dietapp.ui.components.AppScreen
import net.whiteravens.dietapp.ui.components.ChoiceChip
import net.whiteravens.dietapp.ui.components.Foot
import net.whiteravens.dietapp.ui.components.OutcomeCard
import net.whiteravens.dietapp.ui.components.screenPadding
import net.whiteravens.dietapp.ui.components.title
import java.io.IOException

/**
 * What a list hands to the screen of a recipe it opens, to be shown from its first moment: the [recipe] as the list has it,
 * and the names of the account's [profiles], null where the list does not know them, by which what they say of the recipe
 * has its place before it is read.
 */
class Listed(val recipe: Recipe, val profiles: List<String>?)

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
    listed: Listed? = null,
    viewModel: RecipeDetailViewModel = hiltViewModel(),
) {
    val read by viewModel.state.collectAsStateWithLifecycle()
    val state by onceInPlace(from, read)
    // Read again on being shown again: the recipe or its marks may have been changed elsewhere.
    WhenShownAgain(viewModel::shownAgain)
    val recipe = state.recipe ?: listed?.recipe?.takeIf { state.error == null || state.error is IOException }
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
        Box(Modifier.fillMaxSize()) {
            PullToRead(state.pulled, viewModel::pull) {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = screenPadding(),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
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

                    // Where the web's window has it: the drawing of the recipe's kind of dish under its name. While the recipe is
                    // read, the drawing's field keeps its place.
                    if (recipe != null || state.error == null) {
                        item(key = "dish") { DishDrawing(recipe?.let { dishOf(it.dish) }, mealColorsOf(recipe?.mealTypes.orEmpty()), from) }
                    }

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
                        // What the profiles say of the recipe takes its place by their names until it is read.
                        val named = if (state.marksRead) null else listed?.profiles
                        val profiles = if (prefs != null) state.profiles.map { it.figures.name } else named.orEmpty()
                        RecipeBody(
                            recipe,
                            marks = {
                                if (state.marksRead || named != null) {
                                    Marks(
                                        named?.map { ProfileMark(it, it, sentiment = null) } ?: state.shownMarks,
                                        state.waitingProfiles,
                                        read = named == null,
                                        marking = state.marking != null,
                                        failed = state.markFailed,
                                        onToggle = viewModel::toggleMark,
                                    )
                                } else {
                                    // How many there are is not known: as high as one row of them.
                                    Skeleton(Modifier.padding(vertical = 8.dp).fillMaxWidth(0.6f).height(32.dp))
                                }
                            },
                            prefsFor = {
                                PrefsFor(
                                    profiles,
                                    chosen = state.profiles.indexOfFirst { it.id == prefs?.id },
                                    read = prefs != null,
                                    saving = state.savingPrefs,
                                    failed = state.prefsFailed,
                                    onPick = { viewModel.pickPrefsProfile(state.profiles[it].id) },
                                )
                            },
                            lineMarks = if (profiles.isEmpty()) {
                                null
                            } else {
                                { line ->
                                    LineMarks(
                                        line.name,
                                        favourite = prefs != null && line.ingredientId in prefs.preferences.favoriteIngredientIds,
                                        avoided = prefs != null && line.ingredientId in prefs.preferences.excludedIngredientIds,
                                        read = prefs != null,
                                        saving = state.savingPrefs,
                                        onToggle = { avoid -> viewModel.toggleIngredient(line.ingredientId, avoid) },
                                    )
                                }
                            },
                        )
                    }
                }
            }
            Foot { state.deleteFailed?.let { OutcomeCard(stringResource(R.string.recipes_delete_failed), viewModel::failureSeen) } }
        }
    }
}

/**
 * For what the profiles say of the recipe: seen, and said to a reader of the screen, once it is [read]. Until then it takes
 * the place it will have, so that what is around it stays where it is when it comes.
 */
private fun Modifier.onceRead(read: Boolean): Modifier = if (read) this else alpha(0f).clearAndSetSemantics {}

/** A [row] of what the profiles say, with a skeleton in its place until it is [read]. */
@Composable
private fun RowOnceRead(read: Boolean, modifier: Modifier = Modifier, row: @Composable () -> Unit) {
    Box(modifier) {
        Box(Modifier.onceRead(read)) { row() }
        if (!read) Skeleton(Modifier.matchParentSize().padding(vertical = 8.dp))
    }
}

/**
 * The profile whose favourite and avoided ingredients the lines show, the [chosen] of the [profiles] by their names, to
 * choose among where there are two or more, and why a change of them was refused.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PrefsFor(profiles: List<String>, chosen: Int, read: Boolean, saving: Boolean, failed: Throwable?, onPick: (Int) -> Unit) {
    if (profiles.size > 1) {
        RowOnceRead(read, Modifier.padding(bottom = 4.dp)) {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), itemVerticalAlignment = Alignment.CenterVertically) {
                Text(
                    stringResource(R.string.recipe_prefs_for),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                profiles.forEachIndexed { index, name ->
                    ChoiceChip(selected = index == chosen, onClick = { onPick(index) }, enabled = read && !saving, label = { Text(name) })
                }
            }
        }
    }
    failed?.let { ErrorBanner("${stringResource(R.string.recipe_prefs_save_failed)} ${errorMessage(it)}", Modifier.padding(bottom = 4.dp)) }
}

/** A line's ingredient, [name], marked as a favourite of the profile, or as one it avoids: each a toggle, as the web's two buttons are. */
@Composable
private fun LineMarks(name: String, favourite: Boolean, avoided: Boolean, read: Boolean, saving: Boolean, onToggle: (avoid: Boolean) -> Unit) {
    Row(Modifier.onceRead(read)) {
        IconToggleButton(checked = favourite, onCheckedChange = { onToggle(false) }, enabled = read && !saving) {
            Icon(
                if (favourite) AppIcons.Star else AppIcons.StarOutline,
                contentDescription = stringResource(R.string.plans_action_for, stringResource(R.string.recipe_mark_favorite), name),
                tint = if (favourite) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        IconToggleButton(checked = avoided, onCheckedChange = { onToggle(true) }, enabled = read && !saving) {
            Icon(
                AppIcons.Block,
                contentDescription = stringResource(R.string.plans_action_for, stringResource(R.string.recipe_mark_avoid), name),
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
    marks: List<ProfileMark>,
    waiting: Set<String>,
    read: Boolean,
    marking: Boolean,
    failed: RecipeDetailViewModel.MarkFailed?,
    onToggle: (profileId: String) -> Unit,
) {
    if (marks.isEmpty()) return
    RowOnceRead(read) {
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
                        enabled = read && !marking,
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
    marks: @Composable () -> Unit,
    prefsFor: @Composable () -> Unit,
    lineMarks: (@Composable (RecipeIngredient) -> Unit)?,
) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        recipe.byModel?.let { AiMark(modelPartText(it), spelledOut = true) }
        if (recipe.description.isNotBlank()) {
            Text(recipe.description, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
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
                modifier = Modifier.padding(bottom = 12.dp).title(),
            )
            Column(
                Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                MacroRingWithLegend(
                    nutrition = recipe.nutritionPerServing,
                    centerLabel = stringResource(R.string.unit_kcal),
                    labels = listOf(
                        stringResource(R.string.macro_protein),
                        stringResource(R.string.macro_fat),
                        stringResource(R.string.macro_carbs),
                    ),
                    size = 130.dp,
                    strokeWidth = 14.dp,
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
                modifier = Modifier.padding(bottom = 4.dp).title(),
            )
            prefsFor()
            recipe.ingredients.forEachIndexed { index, ingredient ->
                if (index > 0) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                Row(
                    Modifier.fillMaxWidth().padding(vertical = if (lineMarks != null) 2.dp else 10.dp).saidTogether(),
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
                modifier = Modifier.padding(bottom = 8.dp).title(),
            )
            // Every number as wide as the widest, in figures of one width, against its dot: the text of each step begins at
            // the same place, the first's as well, whatever the typeface and its size.
            val numbers = MaterialTheme.typography.bodyMedium.copy(fontFeatureSettings = "tnum")
            val measurer = rememberTextMeasurer()
            val widest = with(LocalDensity.current) { measurer.measure("${recipe.steps.size}.", numbers).size.width.toDp() }
            recipe.steps.forEachIndexed { index, step ->
                Row(Modifier.padding(vertical = 6.dp).saidTogether()) {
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
