// Copyright (C) 2026 White Ravens. AGPL-3.0-only with an additional term; see LICENSE and NOTICE.

package net.whiteravens.dietapp.ui.screens.recipes

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.InputChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import net.whiteravens.dietapp.R
import net.whiteravens.dietapp.domain.DIFFICULTIES
import net.whiteravens.dietapp.domain.FieldRefusal
import net.whiteravens.dietapp.domain.IngredientChoice
import net.whiteravens.dietapp.domain.MEAL_TYPES
import net.whiteravens.dietapp.domain.Profile
import net.whiteravens.dietapp.domain.RECIPE_DIET_TAGS
import net.whiteravens.dietapp.domain.RecipeFilter
import net.whiteravens.dietapp.ui.common.cuisineLabel
import net.whiteravens.dietapp.ui.common.dietTypeLabel
import net.whiteravens.dietapp.ui.common.difficultyLabel
import net.whiteravens.dietapp.ui.common.Bound
import net.whiteravens.dietapp.ui.common.refusalText
import net.whiteravens.dietapp.ui.common.mealTypeLabel
import net.whiteravens.dietapp.ui.components.AppIcons
import net.whiteravens.dietapp.ui.components.CheckRow
import net.whiteravens.dietapp.ui.components.ChoiceChip
import net.whiteravens.dietapp.ui.components.FoldArrow
import net.whiteravens.dietapp.ui.components.FoldColumn
import net.whiteravens.dietapp.ui.components.ScreenDialog
import net.whiteravens.dietapp.ui.components.SearchAnswer
import net.whiteravens.dietapp.ui.components.Text
import net.whiteravens.dietapp.ui.components.folds
import net.whiteravens.dietapp.ui.screens.profiles.AllergenChoice
import net.whiteravens.dietapp.ui.components.OutlinedField
import net.whiteravens.dietapp.ui.components.goesAlong
import net.whiteravens.dietapp.ui.components.title

/** The filters as chosen, not applied yet, over a turn of the phone; the figures are kept as they are typed. */
private val ChosenFilterSaver = listSaver<RecipeFilter, Any?>(
    save = {
        listOf(
            it.search,
            it.dietType,
            it.mealType,
            it.difficulty,
            it.cuisine,
            it.profileId,
            it.marked,
            it.favoriteIngredients,
            it.withoutAllergens,
            it.ingredients.flatMap { one -> listOf(one.id, one.name, one.category) },
        )
    },
    restore = {
        RecipeFilter(
            search = it[0] as String,
            dietType = it[1] as String?,
            mealType = it[2] as String?,
            difficulty = it[3] as String?,
            cuisine = it[4] as String?,
            profileId = it[5] as String?,
            marked = it[6] as String?,
            favoriteIngredients = it[7] as Boolean,
            withoutAllergens = (it[8] as List<*>).map { one -> one as String },
            ingredients = (it[9] as List<*>).chunked(3) { (id, name, category) -> IngredientChoice(id as String, name as String, category as String) },
        )
    },
)

/**
 * Every way the library can be narrowed, as the web's page has them: the diet, the meal, the
 * difficulty, the energy and the time of a serving; behind "More filters" the cuisine, what a
 * serving holds, the ingredients every recipe holds and the allergens none holds; and what a
 * profile marked and favours. Nothing is asked of the API until the filters are applied; a figure
 * the API [refused] says why in its field, until it is typed again.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun RecipeFiltersDialog(
    filter: RecipeFilter,
    refused: Map<String, FieldRefusal>,
    profiles: List<Profile>,
    /** The cuisines and the allergens the instance names. */
    cuisines: List<String>,
    allergens: List<String>,
    ingredientSearch: RecipesViewModel.IngredientSearch,
    onSearchIngredients: (String) -> Unit,
    onApply: (RecipeFilter) -> Unit,
    onDismiss: () -> Unit,
) {
    var draft by rememberSaveable(filter, stateSaver = ChosenFilterSaver) { mutableStateOf(filter) }
    // The figures as typed, read when the filters are applied.
    var calories by rememberSaveable { mutableStateOf(filter.maxCalories?.toString().orEmpty()) }
    var minutes by rememberSaveable { mutableStateOf(filter.maxPrepMinutes?.toString().orEmpty()) }
    var protein by rememberSaveable { mutableStateOf(filter.minProtein?.let(::plain).orEmpty()) }
    var fat by rememberSaveable { mutableStateOf(filter.maxFat?.let(::plain).orEmpty()) }
    var carbs by rememberSaveable { mutableStateOf(filter.maxCarbs?.let(::plain).orEmpty()) }
    var more by rememberSaveable { mutableStateOf(filter.more > 0) }
    // The figures typed again since the API refused them say nothing of the refusal any more.
    var retyped by remember(refused) { mutableStateOf(emptySet<FilterFigure>()) }
    @Composable
    fun problemOf(figure: FilterFigure): String? =
        refused[figure.key]?.takeIf { figure !in retyped }?.let { refusalText(it, Bound.Number(decimals = if (figure.whole) 0 else 1)) }
    fun applied() = draft.copy(
        maxCalories = calories.trim().toIntOrNull(),
        maxPrepMinutes = minutes.trim().toIntOrNull(),
        minProtein = decimal(protein),
        maxFat = decimal(fat),
        maxCarbs = decimal(carbs),
    )

    ScreenDialog(onDismiss) {
        val scroll = rememberScrollState()
        Column(
            Modifier.fillMaxSize().goesAlong(scroll).verticalScroll(scroll).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(stringResource(R.string.recipes_filters), style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f).title())
                TextButton(onClick = onDismiss) { Text(stringResource(R.string.common_close)) }
            }
            ChipChoice(stringResource(R.string.recipes_diet_type), RECIPE_DIET_TAGS.toList(), draft.dietType, { dietTypeLabel(it) }) { draft = draft.copy(dietType = it) }
            ChipChoice(stringResource(R.string.recipes_meal_type), MEAL_TYPES, draft.mealType, { mealTypeLabel(it) }) { draft = draft.copy(mealType = it) }
            ChipChoice(stringResource(R.string.recipes_difficulty), DIFFICULTIES, draft.difficulty, { difficultyLabel(it) }) { draft = draft.copy(difficulty = it) }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Figure(stringResource(R.string.recipes_max_calories), calories, FilterFigure.CALORIES, problemOf(FilterFigure.CALORIES), Modifier.weight(1f)) {
                    calories = it
                    retyped += FilterFigure.CALORIES
                }
                Figure(stringResource(R.string.recipes_max_prep), minutes, FilterFigure.MINUTES, problemOf(FilterFigure.MINUTES), Modifier.weight(1f)) {
                    minutes = it
                    retyped += FilterFigure.MINUTES
                }
            }

            // The narrower ways to look stay folded until they are wanted; the count says when one of them is at work.
            val narrower = applied().more
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .folds(more) { more = it }
                    .padding(vertical = 8.dp),
            ) {
                Text(
                    if (narrower > 0) pluralStringResource(R.plurals.recipes_more_filters_on, narrower, narrower) else stringResource(R.string.recipes_more_filters),
                    style = MaterialTheme.typography.titleSmall,
                    modifier = Modifier.weight(1f),
                )
                FoldArrow(more)
            }
            FoldColumn(more, 16.dp) {
                ChipChoice(stringResource(R.string.recipes_cuisine), cuisines, draft.cuisine, { cuisineLabel(it) }) { draft = draft.copy(cuisine = it) }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Figure(stringResource(R.string.recipes_min_protein), protein, FilterFigure.PROTEIN, problemOf(FilterFigure.PROTEIN), Modifier.weight(1f)) {
                        protein = it
                        retyped += FilterFigure.PROTEIN
                    }
                    Figure(stringResource(R.string.recipes_max_fat), fat, FilterFigure.FAT, problemOf(FilterFigure.FAT), Modifier.weight(1f)) {
                        fat = it
                        retyped += FilterFigure.FAT
                    }
                    Figure(stringResource(R.string.recipes_max_carbs), carbs, FilterFigure.CARBS, problemOf(FilterFigure.CARBS), Modifier.weight(1f)) {
                        carbs = it
                        retyped += FilterFigure.CARBS
                    }
                }
                Text(stringResource(R.string.recipes_per_serving), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                IngredientChooser(
                    chosen = draft.ingredients,
                    search = ingredientSearch,
                    onSearch = onSearchIngredients,
                    onAdd = { draft = draft.copy(ingredients = (draft.ingredients + it).take(RecipeFilter.MAX_INGREDIENTS)) },
                    onRemove = { id -> draft = draft.copy(ingredients = draft.ingredients.filterNot { it.id == id }) },
                )
                AllergenChoice(
                    offer = allergens,
                    selected = draft.withoutAllergens,
                    onChange = { draft = draft.copy(withoutAllergens = it) },
                    title = stringResource(R.string.recipes_without_allergens),
                    hint = stringResource(R.string.recipes_without_allergens_hint),
                )
            }

            // What a profile marked and favours, for the profile chosen where there is more than one.
            if (profiles.isNotEmpty()) {
                if (profiles.size > 1) {
                    ChipChoice(stringResource(R.string.recipes_favorites_profile), profiles.map { it.id }, draft.profileId, { id -> profiles.first { it.id == id }.name }, any = false) {
                        draft = draft.copy(profileId = it)
                    }
                }
                CheckRow(stringResource(R.string.recipes_uses_favorites), checked = draft.favoriteIngredients) { draft = draft.copy(favoriteIngredients = it) }
                ChipChoice(stringResource(R.string.recipes_marked), MARKS, draft.marked, { markLabel(it) }, anyLabel = stringResource(R.string.recipes_marked_any)) { draft = draft.copy(marked = it) }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                TextButton(
                    onClick = {
                        draft = draft.cleared()
                        calories = ""
                        minutes = ""
                        protein = ""
                        fat = ""
                        carbs = ""
                    },
                ) { Text(stringResource(R.string.recipes_clear_filters)) }
                Button(onClick = { onApply(applied()) }) { Text(stringResource(R.string.recipes_filters_apply)) }
            }
        }
    }
}

private val MARKS = listOf("marked", "often", "avoid")

@Composable
private fun markLabel(mark: String): String = when (mark) {
    "often" -> stringResource(R.string.recipes_marked_often)
    "avoid" -> stringResource(R.string.recipes_marked_avoid)
    else -> stringResource(R.string.recipes_marked_marked)
}

/** One of [options] under [title], or none ("Any", where [any]), each a chip: a filter window's choice. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun ChipChoice(
    title: String,
    options: List<String>,
    selected: String?,
    label: @Composable (String) -> String,
    any: Boolean = true,
    anyLabel: String = stringResource(R.string.recipes_any),
    onSelect: (String?) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(title, style = MaterialTheme.typography.titleSmall, modifier = Modifier.title())
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            if (any) ChoiceChip(selected = selected == null, onClick = { onSelect(null) }, label = { Text(anyLabel) })
            options.forEach { option ->
                ChoiceChip(selected = selected == option, onClick = { onSelect(option) }, label = { Text(label(option)) })
            }
        }
    }
}

/** A figure of the filters, by the name the API gives it, and whether it is whole or has decimals. */
internal enum class FilterFigure(val key: String, val whole: Boolean) {
    CALORIES("maxCalories", whole = true),
    MINUTES("maxPrepMinutes", whole = true),
    PROTEIN("minProtein", whole = false),
    FAT("maxFat", whole = false),
    CARBS("maxCarbs", whole = false),
}

/** A number typed with a comma or a point; nothing where it is not one. */
internal fun decimal(text: String): Double? = text.trim().replace(',', '.').toDoubleOrNull()?.takeIf { it.isFinite() }

/** A figure typed in, whole or with decimals as [figure] is, with [problem] where the API refused it. */
@Composable
private fun Figure(label: String, value: String, figure: FilterFigure, problem: String?, modifier: Modifier, onValue: (String) -> Unit) {
    OutlinedField(
        value = value,
        onValueChange = onValue,
        accept = { typed -> typed.takeIf { typed.isEmpty() || typed.all { it.isDigit() || (!figure.whole && (it == '.' || it == ',')) } } },
        label = { Text(label) },
        singleLine = true,
        isError = problem != null,
        supportingText = problem?.let { { Text(it) } },
        keyboardOptions = KeyboardOptions(keyboardType = if (figure.whole) KeyboardType.Number else KeyboardType.Decimal),
        modifier = modifier,
    )
}

/**
 * The ingredients every recipe is to hold: those chosen, each to take away, and a search of the
 * catalogue that suggests others once two letters are typed, up to [RecipeFilter.MAX_INGREDIENTS].
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun IngredientChooser(
    chosen: List<IngredientChoice>,
    search: RecipesViewModel.IngredientSearch,
    onSearch: (String) -> Unit,
    onAdd: (IngredientChoice) -> Unit,
    onRemove: (String) -> Unit,
) {
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(stringResource(R.string.recipes_with_ingredients), style = MaterialTheme.typography.titleSmall, modifier = Modifier.title())
        Text(
            stringResource(R.string.recipes_with_ingredients_hint, RecipeFilter.MAX_INGREDIENTS.toString()),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        if (chosen.isNotEmpty()) {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                chosen.forEach { ingredient ->
                    InputChip(
                        selected = false,
                        onClick = { onRemove(ingredient.id) },
                        label = { Text(ingredient.name) },
                        trailingIcon = { Icon(AppIcons.Close, contentDescription = stringResource(R.string.pickers_remove, ingredient.name), modifier = Modifier.size(16.dp)) },
                    )
                }
            }
        }
        if (chosen.size < RecipeFilter.MAX_INGREDIENTS) {
            OutlinedField(
                value = search.text,
                onValueChange = onSearch,
                placeholder = { Text(stringResource(R.string.pickers_ingredient_search)) },
                label = { Text(stringResource(R.string.recipes_with_ingredients)) },
                singleLine = true,
                shape = MaterialTheme.shapes.medium,
                modifier = Modifier.fillMaxWidth(),
            )
            if (search.text.trim().length >= RecipesViewModel.SEARCH_FROM) {
                val available = search.found.filter { found -> chosen.none { it.id == found.id } }.take(20)
                if (available.isNotEmpty()) {
                    Surface(
                        shape = MaterialTheme.shapes.medium,
                        color = Color.Transparent,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column {
                            available.forEach { ingredient ->
                                Text(
                                    ingredient.name,
                                    style = MaterialTheme.typography.bodyMedium,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable(role = Role.Button) { onAdd(ingredient) }
                                        .padding(horizontal = 12.dp, vertical = 10.dp),
                                )
                            }
                        }
                    }
                } else {
                    SearchAnswer(search.searched, search.failed, onAgain = { onSearch(search.text) })
                }
            }
        }
    }
}


/** A figure as it is typed back into its field: `30`, `12.5`. */
private fun plain(value: Double): String = if (value % 1.0 == 0.0) value.toLong().toString() else value.toString()
