// Copyright (C) 2026 White Ravens. AGPL-3.0-only with an additional term; see LICENSE and NOTICE.

package net.whiteravens.dietapp.ui.screens.plans

import android.icu.text.ListFormatter
import androidx.annotation.StringRes
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.toggleableState
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import net.whiteravens.dietapp.R
import net.whiteravens.dietapp.domain.CHOSEN_BY_HAND
import net.whiteravens.dietapp.domain.LabelNutrient
import net.whiteravens.dietapp.domain.MacroKinds
import net.whiteravens.dietapp.domain.MealTopping
import net.whiteravens.dietapp.domain.ThawFood
import net.whiteravens.dietapp.domain.ThawParcel
import net.whiteravens.dietapp.ui.components.AlertDialog
import net.whiteravens.dietapp.ui.components.DropdownMenu
import net.whiteravens.dietapp.ui.components.ReadFailed
import net.whiteravens.dietapp.ui.components.AppIcons
import net.whiteravens.dietapp.ui.components.EatenPantryDialog
import net.whiteravens.dietapp.ui.components.FreezingTips
import net.whiteravens.dietapp.ui.components.GrowingCard
import net.whiteravens.dietapp.ui.components.saidTogether
import net.whiteravens.dietapp.ui.components.Text
import net.whiteravens.dietapp.ui.navigation.wideWindow
import net.whiteravens.dietapp.ui.screens.recipes.RecipeShareMenu
import net.whiteravens.dietapp.ui.screens.recipes.SharedLine
import net.whiteravens.dietapp.ui.screens.recipes.sharedRecipe
import net.whiteravens.dietapp.ui.theme.InInk
import net.whiteravens.dietapp.ui.theme.LocalDayColors
import net.whiteravens.dietapp.domain.CustomMeal
import net.whiteravens.dietapp.domain.DiaryEntry
import net.whiteravens.dietapp.domain.MarkedRecipe
import net.whiteravens.dietapp.domain.Meal
import net.whiteravens.dietapp.domain.DietMoved
import net.whiteravens.dietapp.domain.MealCountMoved
import net.whiteravens.dietapp.domain.TargetMoved
import net.whiteravens.dietapp.domain.MealPlan
import net.whiteravens.dietapp.domain.ModelPart
import net.whiteravens.dietapp.domain.Nutrition
import net.whiteravens.dietapp.domain.OpenPack
import net.whiteravens.dietapp.domain.MacrosOffCause
import net.whiteravens.dietapp.domain.MacrosOffWhy
import net.whiteravens.dietapp.domain.PlanDay
import net.whiteravens.dietapp.domain.PlanPacks
import net.whiteravens.dietapp.domain.PlanWeek
import net.whiteravens.dietapp.domain.SharedMeal
import net.whiteravens.dietapp.domain.SwapAsk
import net.whiteravens.dietapp.domain.SwapOffer
import net.whiteravens.dietapp.domain.UseUpFound
import net.whiteravens.dietapp.domain.UseUpSwap
import net.whiteravens.dietapp.domain.UseUpTake
import net.whiteravens.dietapp.domain.fitsDiet
import net.whiteravens.dietapp.ui.common.amountAgainst
import net.whiteravens.dietapp.ui.common.carbsAgainst
import net.whiteravens.dietapp.ui.common.Bound
import net.whiteravens.dietapp.ui.common.MARK
import net.whiteravens.dietapp.ui.common.WhenShownAgain
import net.whiteravens.dietapp.ui.common.Waiting
import net.whiteravens.dietapp.ui.common.WaitingIn
import net.whiteravens.dietapp.ui.common.rememberShownAfter
import net.whiteravens.dietapp.ui.common.amountLabel
import net.whiteravens.dietapp.ui.common.dietTypeLabel
import net.whiteravens.dietapp.ui.common.emphasized
import net.whiteravens.dietapp.ui.common.errorMessage
import net.whiteravens.dietapp.ui.common.fallbackText
import net.whiteravens.dietapp.ui.common.formatDayDate
import net.whiteravens.dietapp.ui.common.formatList
import net.whiteravens.dietapp.ui.common.formatNumber
import net.whiteravens.dietapp.ui.common.formatSigned
import net.whiteravens.dietapp.ui.common.mealTypeLabel
import net.whiteravens.dietapp.ui.common.ofDay
import net.whiteravens.dietapp.ui.common.refusalText
import net.whiteravens.dietapp.ui.components.AccentChip
import net.whiteravens.dietapp.ui.components.AiMark
import net.whiteravens.dietapp.ui.components.LabelGrid
import net.whiteravens.dietapp.ui.components.LabelLegend
import net.whiteravens.dietapp.ui.components.labelFigureText
import net.whiteravens.dietapp.ui.components.LabelLine
import net.whiteravens.dietapp.ui.components.LabelNotes
import net.whiteravens.dietapp.ui.components.LocalOnCard
import net.whiteravens.dietapp.ui.components.AiOffNote
import net.whiteravens.dietapp.ui.components.AppCard
import net.whiteravens.dietapp.ui.components.CheckRow
import net.whiteravens.dietapp.ui.components.ErrorBanner
import net.whiteravens.dietapp.ui.components.Folded
import net.whiteravens.dietapp.ui.components.Foot
import net.whiteravens.dietapp.ui.components.OutcomeCard
import net.whiteravens.dietapp.ui.components.LIST_PANE
import net.whiteravens.dietapp.ui.components.LabelChip
import net.whiteravens.dietapp.ui.components.NameAndTrail
import net.whiteravens.dietapp.ui.components.NamedButton
import net.whiteravens.dietapp.ui.components.OfflineAsOf
import net.whiteravens.dietapp.ui.components.Panes
import net.whiteravens.dietapp.ui.components.PullToRead
import net.whiteravens.dietapp.ui.components.ScreenDialog
import net.whiteravens.dietapp.ui.components.FieldRow
import net.whiteravens.dietapp.ui.components.SideBySide
import net.whiteravens.dietapp.ui.components.WaitingMark
import net.whiteravens.dietapp.ui.components.Skeleton
import net.whiteravens.dietapp.ui.components.aiOffText
import net.whiteravens.dietapp.ui.components.calledWhereCut
import net.whiteravens.dietapp.ui.components.dishOf
import net.whiteravens.dietapp.ui.components.inOneLine
import net.whiteravens.dietapp.ui.components.modelPartText
import net.whiteravens.dietapp.ui.components.onceInPlace
import net.whiteravens.dietapp.ui.components.rememberWebPages
import net.whiteravens.dietapp.ui.components.saidAs
import net.whiteravens.dietapp.ui.components.saidAsItChanges
import net.whiteravens.dietapp.ui.components.saidByItself
import net.whiteravens.dietapp.ui.screens.diary.entryLine
import net.whiteravens.dietapp.ui.screens.diary.entryMacros
import net.whiteravens.dietapp.ui.screens.profiles.ChoiceField
import net.whiteravens.dietapp.ui.screens.profiles.FormField
import net.whiteravens.dietapp.ui.components.DOT
import net.whiteravens.dietapp.ui.components.DishSketch
import java.time.LocalDate
import kotlin.math.abs
import kotlin.math.roundToInt
import net.whiteravens.dietapp.domain.FrozenRest
import kotlin.math.pow
import kotlin.math.roundToLong
import net.whiteravens.dietapp.domain.EatenElsewhere
import net.whiteravens.dietapp.domain.FrozenKept
import net.whiteravens.dietapp.domain.InstanceRules
import net.whiteravens.dietapp.domain.NewDiaryEntry
import net.whiteravens.dietapp.ui.components.held
import net.whiteravens.dietapp.ui.screens.diary.EntryForm
import net.whiteravens.dietapp.ui.screens.diary.EntryKind
import net.whiteravens.dietapp.ui.screens.diary.EntryPick
import net.whiteravens.dietapp.ui.screens.diary.EntryWindow
import net.whiteravens.dietapp.ui.screens.diary.EntryWindowOverlays
import net.whiteravens.dietapp.ui.screens.diary.EntryWindowState
import net.whiteravens.dietapp.ui.screens.diary.KindChip
import net.whiteravens.dietapp.ui.screens.diary.MacrosInSmall
import net.whiteravens.dietapp.ui.screens.diary.dayMacros
import net.whiteravens.dietapp.ui.screens.diary.missingOf
import net.whiteravens.dietapp.domain.EffectList
import net.whiteravens.dietapp.ui.components.AppScreen
import net.whiteravens.dietapp.ui.components.ChoiceChip
import net.whiteravens.dietapp.ui.components.FoldArrow
import net.whiteravens.dietapp.ui.components.FoldBody
import net.whiteravens.dietapp.ui.components.FoldColumn
import net.whiteravens.dietapp.ui.components.FIGURE_PLACE
import net.whiteravens.dietapp.ui.components.Reading
import net.whiteravens.dietapp.ui.components.RowMotion
import net.whiteravens.dietapp.ui.components.fillApart
import net.whiteravens.dietapp.ui.components.folds
import net.whiteravens.dietapp.ui.components.goesAlong
import net.whiteravens.dietapp.ui.components.screenPadding
import net.whiteravens.dietapp.ui.components.title
import net.whiteravens.dietapp.ui.components.toggled
import net.whiteravens.dietapp.ui.components.wordsOf

/**
 * One plan: what it is and what a day of it holds on average, its days, and the selected day's
 * meals with what each says of itself; a meal opens as planned, and can be swapped.
 */
@Composable
fun PlanDetailScreen(
    onBack: () -> Unit,
    onOpenRecipe: (recipeId: String, portion: Double, whole: Boolean) -> Unit,
    onTurnAiOn: () -> Unit,
    onOpenDiary: (profileId: String, date: String) -> Unit,
    onOpenPlanMeal: (planId: String, date: String, mealId: String) -> Unit,
    onOpenList: (EffectList) -> Unit,
    /** The shopping screen proposing the household list of both plans of a plan made together. */
    onOpenHouseholdList: (profileId: String, planId: String) -> Unit = { _, _ -> },
    /** The plan's card the screen was opened from, which it grows out of. */
    from: GrowingCard? = null,
    viewModel: PlanDetailViewModel = hiltViewModel(),
) {
    val read by viewModel.state.collectAsStateWithLifecycle()
    val state by onceInPlace(from, read)
    // The day whose history is open ("Historia dnia").
    var historyFor by rememberSaveable { mutableStateOf<String?>(null) }
    // Read again on being shown again: the plan may have been changed elsewhere in the meantime.
    WhenShownAgain(viewModel::shownAgain)
    val plan = state.shown
    // The meal whose window is open; the one the plan was opened for, from the diary, at once.
    var openMealId by rememberSaveable { mutableStateOf(viewModel.askedMeal) }
    // The day a meal of one's own is being added to, while its form is open.
    var addingTo by rememberSaveable { mutableStateOf<String?>(null) }
    var confirmingDelete by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(state.deleted) { if (state.deleted) onBack() }
    // The plan as a table or on paper is the web application's: its page of the plan opens in the browser.
    val web = rememberWebPages()
    val readOnly = state.offline
    val busy = state.changing || state.taking

    val list = rememberLazyListState()
    // The meal a change was asked of. The list keeps its place by what it shows; should the meal
    // have left the screen all the same once the change has come back, the list goes back to it.
    var changedMeal by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(plan, busy) {
        if (busy) return@LaunchedEffect
        val meal = changedMeal ?: return@LaunchedEffect
        changedMeal = null
        val meals = plan?.days?.getOrNull(state.selectedDay)?.meals ?: return@LaunchedEffect
        val at = meals.indexOfFirst { it.id == meal }
        if (at < 0) return@LaunchedEffect
        // The list as this plan draws it.
        withFrameNanos { }
        val layout = list.layoutInfo
        if (layout.visibleItemsInfo.none { it.key == meal }) {
            // After the meals stand the button that adds one and, where the plan can be changed, the pantry's box.
            val after = if (readOnly) 1 else 2
            list.animateScrollToItem(layout.totalItemsCount - after - meals.size + at)
        }
    }

    state.leftoverWindow?.let { window ->
        LeftoverDialog(window = window, onSend = viewModel::putLeftover, onDismiss = viewModel::leftoverClosed)
    }
    state.undoingLeftover?.let { meal ->
        UndoLeftoverDialog(meal = meal, onUndo = viewModel::undoLeftover, onDismiss = { viewModel.askUndoLeftover(null) })
    }
    // What eating a meal does to the pantry, asked once the server has its mark.
    val pantryWindow by viewModel.pantryWindow.collectAsStateWithLifecycle()
    pantryWindow?.let { window ->
        EatenPantryDialog(window = window, onConfirm = viewModel::confirmPantry, onRemoveOnly = {}, onDismiss = viewModel::closePantry)
    }

    addingTo?.let { date ->
        // The window stays until the meal is added: a refusal is said by its fields.
        LaunchedEffect(state.customMeal?.added) {
            if (state.customMeal?.added == true) {
                addingTo = null
                viewModel.customMealClosed()
            }
        }
        val window by viewModel.mealWindowState.collectAsStateWithLifecycle()
        val rules by viewModel.mealWindow.rules.collectAsStateWithLifecycle()
        // A window brought back after the app was ended opens at its figures typed by hand, as it always opened.
        LaunchedEffect(window.form == null) { if (window.form == null) viewModel.openMealWindow() }
        CustomMealDialog(
            date = date,
            listed = plan?.days?.firstOrNull { it.date == date }?.listed == true,
            // A meal of one's own that waits to be added is not one the server can put another in the place of.
            meals = plan?.days?.firstOrNull { it.date == date }?.meals.orEmpty().filterNot { it.id in state.waitingAdditions },
            sent = state.customMeal,
            sending = state.changing,
            window = window,
            host = viewModel.mealWindow,
            rules = rules,
            onAdd = { meal, replaces -> viewModel.addCustomMeal(date, meal, replaces) },
            onAddOf = { of, slot, replaces -> viewModel.addMealOf(date, slot, of, replaces) },
            onDismiss = {
                addingTo = null
                viewModel.customMealClosed()
            },
        )
        // A product of one's own being written, and the camera: over the window.
        EntryWindowOverlays(window, viewModel.mealWindow)
    }

    // The meal whose removal from its day is to be confirmed, with what it does said in the window.
    var removing by rememberSaveable { mutableStateOf<String?>(null) }
    plan?.days?.flatMap { it.meals }?.firstOrNull { it.id == removing }?.let { meal ->
        // The other person's meal goes with it only where they have not eaten it.
        val forBoth = meal.shared?.with?.eaten == false
        val cancel: @Composable () -> Unit = { TextButton(onClick = { removing = null }) { Text(stringResource(R.string.common_cancel)) } }
        AlertDialog(
            onDismissRequest = { removing = null },
            title = { Text(stringResource(R.string.plans_remove_title, mealName(meal))) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(stringResource(if (meal.eaten) R.string.plans_remove_note_eaten else R.string.plans_remove_note))
                    plan.days.firstOrNull { day -> day.meals.any { it.id == meal.id } }?.let { day ->
                        apartNote(meal, day.date, LocalDate.now().toString())?.let { Text(it) }
                        meal.shared?.takeIf { forBoth }?.let { Text(stringResource(R.string.plans_remove_shared, it.with.profileName)) }
                        ListNote(day.listed)
                    }
                }
            },
            confirmButton = {
                // Of a meal both people still have, the two ways to take it off and the way back stand one under another.
                Column(horizontalAlignment = Alignment.End) {
                    if (forBoth) {
                        TextButton(
                            onClick = {
                                removing = null
                                viewModel.removeMeal(meal.id, forAll = true)
                            },
                        ) { Text(stringResource(R.string.plans_remove_for_all), color = MaterialTheme.colorScheme.error) }
                    }
                    TextButton(
                        onClick = {
                            removing = null
                            viewModel.removeMeal(meal.id)
                        },
                    ) { Text(stringResource(if (forBoth) R.string.plans_remove_for_me else R.string.plans_remove_confirm), color = MaterialTheme.colorScheme.error) }
                    if (forBoth) cancel()
                }
            },
            dismissButton = cancel.takeUnless { forBoth },
        )
    }

    // The day whose settings are open in a window, while it is open.
    var settingsFor by rememberSaveable { mutableStateOf<String?>(null) }
    plan?.days?.firstOrNull { it.id == settingsFor }?.let { day ->
        DaySettingsDialog(
            planId = plan.id,
            day = day,
            week = plan.weeks.weekOf(day.date),
            onSaved = { saved, cause ->
                settingsFor = null
                viewModel.dayTaken(saved, cause, day.date)
            },
            onStale = viewModel::readAgain,
            onDismiss = { settingsFor = null },
        )
    }

    if (confirmingDelete) {
        AlertDialog(
            onDismissRequest = { confirmingDelete = false },
            text = {
                val joint = plan?.joint
                Text(
                    if (joint == null) stringResource(R.string.plans_delete_confirm)
                    else "${stringResource(R.string.plans_delete_confirm)} ${stringResource(R.string.plans_delete_joint_note, joint.profileName)}",
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        confirmingDelete = false
                        viewModel.delete()
                    },
                ) { Text(stringResource(R.string.common_delete), color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = { TextButton(onClick = { confirmingDelete = false }) { Text(stringResource(R.string.common_cancel)) } },
        )
    }

    plan?.days?.firstOrNull { day -> day.meals.any { it.id == openMealId } }?.let { day ->
        val meal = day.meals.first { it.id == openMealId }
        val toCook = mealToCook(plan, meal)
        MealDialog(
            meal = meal,
            date = day.date,
            toCook = toCook,
            cooking = mealsOfCooking(plan, meal),
            ownName = state.profileName ?: stringResource(R.string.plans_portion_you),
            joint = plan.joint != null,
            dietType = plan.dietType,
            onOpenRecipe = meal.recipeId?.let { id -> { openMealId = null; onOpenRecipe(id, toCook.servings, toCook.whole) } },
            // The window opened for the diary goes back to it on closing: the plan was only its way there.
            onDismiss = { if (openMealId == viewModel.askedMeal) onBack() else openMealId = null },
        )
    }

    // How much of the plan the window to make it again opens on, while it is open.
    var rerollScope by rememberSaveable { mutableStateOf<RerollScope?>(null) }
    var rerollDay by rememberSaveable { mutableStateOf<String?>(null) }
    var rerollHolds by rememberSaveable { mutableStateOf(false) }
    val openReroll: (RerollStart) -> Unit = { start ->
        rerollScope = start.scope
        rerollDay = start.day
        rerollHolds = start.holdLimits
    }
    rerollScope?.let { scope ->
        if (plan != null) {
            RerollDialog(
                plan = plan,
                start = RerollStart(scope, rerollDay, rerollHolds),
                onConfirm = { asked ->
                    rerollScope = null
                    viewModel.reroll(asked)
                },
                onDismiss = { rerollScope = null },
            )
        }
    }

    // The day other ways to fill are offered for, while their window is open.
    var waysFor by rememberSaveable { mutableStateOf<String?>(null) }
    plan?.days?.firstOrNull { it.id == waysFor }?.let { day ->
        DayWaysDialog(
            planId = plan.id,
            day = day,
            onTaken = { taken ->
                waysFor = null
                viewModel.dayTaken(taken, "day-variant", day.date)
            },
            onStale = viewModel::readAgain,
            onDismiss = { waysFor = null },
            onTurnAiOn = onTurnAiOn,
        )
    }

    // The day whose way to change it is explained in a window, while it is open.
    var helpFor by rememberSaveable { mutableStateOf<String?>(null) }
    plan?.days?.firstOrNull { it.id == helpFor }?.let { day ->
        DayChangeHelpDialog(
            date = day.date,
            joint = plan.joint != null,
            onVariants = {
                helpFor = null
                waysFor = day.id
            }.takeUnless { readOnly || busy },
            onReroll = {
                helpFor = null
                openReroll(RerollStart(RerollScope.DAY, day = day.date))
            }.takeUnless { readOnly || busy },
            onDismiss = { helpFor = null },
        )
    }

    // The meal an ingredient is being substituted in, while its window is open.
    var substitutingIn by rememberSaveable { mutableStateOf<String?>(null) }
    plan?.days?.flatMap { it.meals }?.firstOrNull { it.id == substitutingIn }?.let { meal ->
        SubstituteDialog(
            planId = plan.id,
            meal = meal,
            listed = plan.days.firstOrNull { day -> day.meals.any { it.id == meal.id } }?.listed == true,
            onApplied = { result ->
                substitutingIn = null
                changedMeal = meal.id
                viewModel.substituted(result, meal.id)
            },
            onDismiss = { substitutingIn = null },
            onTurnAiOn = onTurnAiOn,
        )
    }

    // The words of a recipe a substitution made, while their window is open.
    state.rewording?.let { recipeId ->
        RecipeTextDialog(recipeId = recipeId, onDone = viewModel::reworded, onDismiss = viewModel::stopRewording)
    }

    // The meal a favourite is being picked for, while the picker is open.
    var pickingFor by rememberSaveable { mutableStateOf<String?>(null) }
    plan?.days?.flatMap { it.meals }?.firstOrNull { it.id == pickingFor }?.let { meal ->
        FavoritePicker(
            meal = meal,
            planDiet = plan.dietType,
            liked = state.liked,
            failed = state.likedFailed,
            onReadAgain = viewModel::readFavorites,
            onPick = { recipeId, showingAll ->
                pickingFor = null
                viewModel.offerSwap(meal.id, SwapAsk("favorite", favoriteRecipeId = recipeId, allowOffDiet = showingAll))
            },
            onDismiss = { pickingFor = null },
        )
    }

    state.setWindow?.let { window ->
        if (plan != null) ApplySetDialog(plan, window, onApply = viewModel::applySet, onDismiss = viewModel::closeSetWindow)
    }

    state.offer?.let { offer ->
        SwapOfferDialog(
            offer = offer,
            listedDates = plan?.days.orEmpty().filter { it.listed }.map { it.date }.toSet(),
            offerDate = plan?.days?.firstOrNull { day -> day.meals.any { it.id == offer.mealId } }?.date,
            busy = state.taking || state.offering != null,
            asking = state.offering == offer.mealId,
            taking = state.taking,
            shared = plan?.days?.firstNotNullOfOrNull { day -> day.meals.firstOrNull { it.id == offer.mealId } }?.shared,
            onFor = viewModel::offerFor,
            kinds = plan?.days?.firstOrNull { day -> day.meals.any { it.id == offer.mealId } }?.macroKinds,
            onTake = { together ->
                changedMeal = offer.mealId
                viewModel.takeOffer(together)
            },
            onAnother = viewModel::anotherOffer,
            onDismiss = viewModel::dismissOffer,
        )
    }

    // The cards at the foot stand over the end of the list: the list ends that much higher, so
    // that nothing of it stays under them.
    var footHeight by remember { mutableIntStateOf(0) }
    val shownCard = state.rebalance != null || state.lastSwap != null || state.notice != null || state.leftoverWent != null ||
        state.effects != null || state.changed != null || state.changeUndo != null
    // Where the last leftover went, said by the card at the foot of the plan.
    val leftoverNotice = state.leftoverWent?.let { went ->
        val (day, meal) = eatenWhen(went.date, went.slot)
        stringResource(if (went.otherPlan) R.string.plans_leftover_done_other_plan else R.string.plans_leftover_done, day, meal)
    }
    val underCard = if (footHeight > 0) with(LocalDensity.current) { footHeight.toDp() + 16.dp } else 0.dp
    // What the plan is, over its days: the head of its list, or of the list of its days beside the day open.
    val planItems: LazyListScope.() -> Unit = planItems@{
        item {
            Header(plan, from)
        }
        // How the dishes both eat are cooked, from today: a day, or a meal, is changed on its own.
        plan?.joint?.let { joint ->
            item(key = "cook-apart") {
                CheckRow(
                    label = stringResource(R.string.plans_joint_cook_apart),
                    hint = stringResource(R.string.plans_joint_cook_apart_from_today),
                    checked = joint.cookApart,
                    enabled = !readOnly && !busy,
                ) { apart -> viewModel.setCookApart(apart) }
            }
        }

        // Why a plan could not be read stands in its place; why a change of it was not made, at the foot of the screen.
        state.error?.takeIf { plan == null }?.let {
            item {
                Column {
                    ErrorBanner(errorMessage(it))
                    Button(onClick = viewModel::load, modifier = Modifier.padding(top = 12.dp)) {
                        Text(stringResource(R.string.common_retry))
                    }
                }
            }
        }
        if (state.offline) item { OfflineAsOf(state.readAt, works = R.string.offline_plan_works) }

        if (plan == null) {
            if (state.loading) {
                item { Skeleton(Modifier.fillMaxWidth().height(40.dp)) }
                items(3) { Skeleton(Modifier.fillMaxWidth().height(96.dp)) }
            }
            return@planItems
        }

        item {
            PlanFacts(
                plan,
                onReroll = openReroll.takeUnless { readOnly || busy },
                onKeepLeft = viewModel::keepLeft.takeUnless { readOnly || busy },
                useUp = if (readOnly) null else {
                    {
                        UseUpPanel(
                            found = state.useUp,
                            listedDates = plan.days.filter { it.listed }.map { it.date }.toSet(),
                            finding = state.findingUseUp,
                            aiOn = state.aiOn,
                            busy = busy,
                            onFind = viewModel::findUseUp,
                            onTake = viewModel::takeUseUp,
                            onTurnAiOn = onTurnAiOn,
                        )
                    }
                },
            )
        }
        if (plan.conflicts > 0) {
            item { ErrorBanner(pluralStringResource(R.plurals.plans_conflicts_notice, plan.conflicts, plan.conflicts), news = false) }
        }
        // The profile moved away from the plan since it was made: what moved said, and taken from today at a press.
        if (plan.targetMoved != null || plan.splitMoved || plan.dietMoved != null || plan.mealCountMoved != null || plan.weekMoved) {
            item(key = "profile-moved") {
                val today = LocalDate.now().toString()
                ProfileMovedNote(
                    ProfileMoved(plan.targetMoved, plan.splitMoved, plan.dietMoved, plan.mealCountMoved, plan.weekMoved),
                    listed = plan.days.any { it.date >= today && !it.skipped && it.listed },
                    enabled = !readOnly && !busy,
                    onRetarget = viewModel::retarget,
                    onTakeMealCount = viewModel::takeMealCount,
                    onReroll = { openReroll(RerollStart(RerollScope.WHOLE)) },
                )
            }
        }
    }
    // The days of the plan as a row of chips over the day open.
    val dayChips: LazyListScope.() -> Unit = dayChips@{
        if (plan == null) return@dayChips
        item {
            val chips = rememberLazyListState()
            // The day the plan opened at is in sight, however far into the plan it lies.
            LaunchedEffect(plan.id) { chips.scrollToItem(state.selectedDay) }
            // And so is a day chosen later, from wherever it was chosen.
            LaunchedEffect(state.selectedDay) {
                val layout = chips.layoutInfo
                val shown = layout.visibleItemsInfo.any { it.index == state.selectedDay && it.offset >= 0 && it.offset + it.size <= layout.viewportEndOffset }
                if (!shown) chips.animateScrollToItem(state.selectedDay)
            }
            // By the phone's date.
            val todayAt = plan.days.indexOfFirst { it.date == LocalDate.now().toString() }
            val thawToday = LocalDate.now().toString()
            LazyRow(state = chips, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                itemsIndexed(plan.days, key = { _, day -> day.id }) { index, day ->
                    ChoiceChip(
                        selected = index == state.selectedDay,
                        onClick = { viewModel.selectDay(index) },
                        label = {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text(formatDayDate(day.date))
                                if (index == todayAt) {
                                    LabelChip(
                                        stringResource(R.string.plans_today),
                                        container = MaterialTheme.colorScheme.primary,
                                        content = MaterialTheme.colorScheme.onPrimary,
                                    )
                                }
                                // What has to come out of the freezer that day is not to wait for the day to be chosen.
                                if (thawing(thawNotesOf(plan, day.date, thawToday))) {
                                    LabelChip(
                                        stringResource(R.string.plans_thaw_chip),
                                        container = MaterialTheme.colorScheme.secondaryContainer,
                                        content = MaterialTheme.colorScheme.onSecondaryContainer,
                                    )
                                }
                            }
                        },
                    )
                }
            }
        }
    }
    // In a wide window the days of the plan stand in a list beside the day open, in place of the chips over it.
    val dayList: LazyListScope.() -> Unit = dayList@{
        if (plan == null) return@dayList
        val today = LocalDate.now().toString()
        itemsIndexed(plan.days, key = { _, day -> "day-${day.id}" }) { index, day -> RowMotion {
                DayRow(day, chosen = index == state.selectedDay, today = day.date == today, thawing = thawing(thawNotesOf(plan, day.date, today))) {
                    viewModel.selectDay(index)
                }
            }
        }
    }
    // The day open: what it comes to, its meals and what the diary holds of it.
    val dayItems: LazyListScope.() -> Unit = dayItems@{
        if (plan == null) return@dayItems
        val day = plan.days.getOrNull(state.selectedDay) ?: return@dayItems
        val today = LocalDate.now().toString()
        // The week of the day, where a change of one of its days left it off the plan's target.
        plan.weeks.weekOf(day.date)?.takeIf { it.uneven && it.average != null }?.let { week ->
            item(key = "week-${week.from}") {
                WeekLine(week, enabled = !readOnly && !busy, onEven = { viewModel.evenWeek(week) })
            }
        }
        // Another day from today on can take a part of what this one is off its target by.
        val spreadable = plan.days.any { it.id != day.id && it.date >= today && !it.skipped }
        val (frozenAt, frozenOfTheDay) = frozenOfDay(plan, day)
        val keepFrozen = viewModel::keepFrozen.takeUnless { readOnly || busy }
        item(key = "summary-${day.id}") {
            DaySummary(
                day,
                over = day.date < today,
                // A day that is over keeps its dishes.
                onOtherWays = { waysFor = day.id }.takeUnless { readOnly || busy || day.date < today },
                onChange = { openReroll(RerollStart(RerollScope.DAY, day = day.date)) }.takeUnless { readOnly || busy || day.date < today },
                // How the day is changed, for a day it can be changed on.
                onHelp = { helpFor = day.id }.takeUnless { readOnly || day.date < today },
                // A day before today is history, and an instance without day settings has none to change.
                onSettings = { settingsFor = day.id }.takeUnless { readOnly || busy || day.settings == null || day.date < today },
                onSpread = { viewModel.spread(if (day.date < today) day.date else today, on = day.date) }.takeUnless { readOnly || busy || !spreadable },
                spreadListed = plan.days.any { it.listed && !it.skipped && it.date >= (if (day.date < today) day.date else today) },
                // A long plan is a long way along its days to the one it is now: one press takes the reader there.
                onToday = plan.days.indexOfFirst { it.date == today }.takeIf { it >= 0 && day.date != today }?.let { at -> { viewModel.selectDay(at) } },
                // The diary of a day that has come, and the history of every day, in sight.
                onDiary = { onOpenDiary(plan.profileId, day.date) }.takeIf { day.date <= today },
                onHistory = { historyFor = day.id },
                onCookDay = dayCooking(day).takeUnless { readOnly || busy }?.let { apart ->
                    (if (apart) R.string.plans_day_cook_together else R.string.plans_day_cook_apart) to { viewModel.setCookApart(!apart, day.date) }
                },
                // A day of today or after it is resized with its own meals, where the server says that would move one.
                onResize = { viewModel.resizeDay(day.date) }.takeUnless {
                    readOnly || busy || day.date < today || !day.resizes ||
                        day.meals.none { meal -> !meal.eaten && meal.recipeId != null && !meal.custom }
                },
                resizeLeft = state.resizeLeft?.takeIf { it.first == day.date }?.second,
                thaws = thawNotesOf(plan, day.date, today),
                onThaw = viewModel::answerThaw.takeUnless { readOnly || busy },
                onThawUndo = viewModel::undoThaw.takeUnless { readOnly || busy },
                thawToday = today,
                frozen = frozenOfTheDay,
                onKeepFrozen = keepFrozen,
            )
        }
        val written = day.diary?.items.orEmpty()
        // The diary of a day that has come opens from what it holds.
        val openDiary = { onOpenDiary(plan.profileId, day.date) }.takeIf { day.date <= today }
        // What another plan of the profile had eaten that day counts as the diary does, and opens in its plan.
        val others = day.diary?.otherPlans.orEmpty()
        val openOther = { other: EatenElsewhere -> onOpenPlanMeal(other.planId, day.date, other.meal.id) }
        // What the diary holds for a meal the day has none of stands where that meal would in the day.
        val apart = entriesApart(day.meals, written)
        val othersApart = linesApart(day.meals, others) { it.meal.slot }
        day.meals.forEachIndexed { index, meal ->
            apart[index].orEmpty().forEach { entry ->
                item(key = "entry-${entry.id}") { DiaryEntryCard(entry, openDiary) }
            }
            othersApart[index].orEmpty().forEach { other ->
                item(key = "other-${other.meal.id}") { OtherPlanMealCard(other) { openOther(other) } }
            }
            item(key = meal.id) {
                MealCard(
                    meal = meal,
                    date = day.date,
                    today = today,
                    // A meal of a day that is over, or that is skipped, keeps its dish.
                    changeable = !day.skipped && day.date >= today,
                    parted = partedFrom(plan, plan.days.getOrNull(state.selectedDay - 1), meal, today),
                    swapping = meal.id == state.offering,
                    waiting = meal.id in state.waitingMeals,
                    added = meal.id in state.waitingAdditions,
                    readOnly = readOnly,
                    busy = busy,
                    aiOn = state.aiOn == true,
                    onEaten = { eaten ->
                        changedMeal = meal.id
                        viewModel.setEaten(meal.id, eaten)
                    },
                    onEatenTogether = {
                        changedMeal = meal.id
                        viewModel.setEaten(meal.id, eaten = true, forAll = true)
                    },
                    onSetApart = { apart -> meal.shared?.let { viewModel.setApart(it.id, apart) } },
                    onChange = { how -> viewModel.offerSwap(meal.id, how) },
                    onPickFavorite = { pickingFor = meal.id },
                    onSubstitute = { substitutingIn = meal.id },
                    onRemove = { removing = meal.id },
                    onOpen = { openMealId = meal.id },
                    onLeftover = { viewModel.openLeftover(meal, day.date) },
                    onPotLeftover = { viewModel.openLeftover(meal, day.date, fromPot = true) },
                    onUndoLeftover = { viewModel.askUndoLeftover(meal) },
                    onHold = { held ->
                        changedMeal = meal.id
                        viewModel.holdPortion(meal.id, held)
                    },
                    frozen = frozenAt[meal.id].orEmpty(),
                    onKeepFrozen = keepFrozen,
                    onlyFor = state.profileName.takeIf { plan.joint != null },
                    joint = plan.joint != null,
                )
            }
            // What the diary holds for this meal of the day follows its last meal of that kind.
            if (day.meals.lastOrNull { it.slot == meal.slot } === meal) {
                written.filter { it.slot == meal.slot }.forEach { entry ->
                    item(key = "entry-${entry.id}") { DiaryEntryCard(entry, openDiary) }
                }
                others.filter { it.meal.slot == meal.slot }.forEach { other ->
                    item(key = "other-${other.meal.id}") { OtherPlanMealCard(other) { openOther(other) } }
                }
            }
        }
        apart[-1].orEmpty().forEach { entry ->
            item(key = "entry-${entry.id}") { DiaryEntryCard(entry, openDiary) }
        }
        othersApart[-1].orEmpty().forEach { other ->
            item(key = "other-${other.meal.id}") { OtherPlanMealCard(other) { openOther(other) } }
        }
        item(key = "add-${day.id}") {
            TextButton(
                onClick = {
                    viewModel.openMealWindow()
                    addingTo = day.date
                },
                enabled = !busy,
            ) { Text(stringResource(R.string.plans_add_custom_meal)) }
        }
        if (!readOnly) {
            // What every swap of the plan puts first: under the meals, out of their way.
            item(key = "pantry") {
                CheckRow(
                    label = stringResource(R.string.plans_swap_with_pantry),
                    hint = stringResource(R.string.plans_swap_with_pantry_hint),
                    checked = state.swapWithPantry,
                    onChange = viewModel::setSwapWithPantry,
                )
            }
        }
    }
    // Why a change of the plan was not made, over what the last one left to say: at the foot of the plan, or of the day
    // open beside its days.
    val changesSaid: @Composable ColumnScope.() -> Unit = {
        val refused = state.refused
        state.error?.takeIf { plan != null }?.let { error ->
            OutcomeCard(
                errorMessage(error),
                onClose = viewModel::failureSeen,
                // A re-roll refused for something the user can allow is asked for again with it allowed.
                way = refused?.let {
                    {
                        TextButton(onClick = viewModel::allowRefused, enabled = !busy) {
                            Text(
                                stringResource(
                                    if (it.allow == PlanDetailViewModel.INCLUDE_PAST) R.string.plans_include_past_and_retry else R.string.plans_drop_lock_and_retry,
                                ),
                            )
                        }
                    }
                },
            )
        }
        state.inTheWay?.let { inTheWay ->
            Surface(shape = MaterialTheme.shapes.medium, shadowElevation = 6.dp) {
                InTheWayBox(inTheWay.needed, busy = busy, onLetGiveWay = viewModel::letGiveWay, onCancel = viewModel::dismissInTheWay)
            }
        }
        if (shownCard) {
            // The day it speaks of: of the swap, of the first meal sized, or of the change answered with the plan.
            val about = state.lastSwap?.mealId ?: state.rebalance?.changes?.firstOrNull()?.mealId
            val cardDay = state.plan?.days?.firstOrNull { day -> day.meals.any { it.id == about } }
                ?: state.changed?.date?.let { date -> state.plan?.days?.firstOrNull { it.date == date } }
            RebalanceCard(
                rebalance = state.rebalance,
                swapRevision = state.lastSwap?.revision,
                day = cardDay,
                cause = state.changed?.cause,
                same = state.changed?.same.orEmpty(),
                effects = state.effects,
                onOpenList = onOpenList,
                onShowDay = { date -> plan?.days?.indexOfFirst { it.date == date }?.takeIf { it >= 0 }?.let(viewModel::selectDay) },
                onHistory = cardDay?.let { day -> { historyFor = day.id } },
                notice = state.notice,
                busy = busy,
                onUndo = viewModel::undoRebalance,
                onUndoSwap = viewModel::undoSwap,
                changeUndo = state.changeUndo,
                onUndoChange = viewModel::undoChange,
                reword = state.lastSwap?.reword,
                onReword = viewModel::reword,
                onRest = { viewModel.spread() },
                said = leftoverNotice,
                onDismiss = {
                    viewModel.dismissRebalance()
                    viewModel.leftoverWentSeen()
                },
            )
        }
    }
    val foot: @Composable BoxScope.() -> Unit = { Foot(onHeight = { footHeight = it }, cards = changesSaid) }
    val wide = wideWindow()
    val days = rememberLazyListState()
    // The day open is in sight in the list of the days beside it, from wherever it was chosen.
    LaunchedEffect(state.selectedDay, wide) {
        val count = plan?.days?.size ?: return@LaunchedEffect
        if (!wide) return@LaunchedEffect
        withFrameNanos { }
        val layout = days.layoutInfo
        val at = layout.totalItemsCount - count + state.selectedDay
        val shown = layout.visibleItemsInfo.any { it.index == at && it.offset >= 0 && it.offset + it.size <= layout.viewportEndOffset }
        if (at >= 0 && !shown) days.animateScrollToItem(at)
    }
    // The bar names the plan beside the way back, whole on as many lines as it takes, with what can be done with it; it
    // names none while the plan is read, and goes as the days are read on.
    AppScreen(
        title = plan?.let { planSummary(it.durationDays, it.dietType) }.orEmpty(),
        onBack = onBack,
        pinned = false,
        from = from,
        actions = {
            if (plan != null) PlanActions(
                onTableAndPrint = { web.open("meal-plans", "profile" to plan.profileId, "plan" to plan.id) },
                onApplySet = { viewModel.openSetWindow() }.takeUnless { readOnly || busy },
                onDelete = { confirmingDelete = true }.takeUnless { readOnly || busy },
                onHouseholdList = plan.takeIf { it.joint != null }?.let { together -> { onOpenHouseholdList(together.profileId, together.id) } },
            )
        },
    ) {
        Box(Modifier.fillMaxSize()) {
            PullToRead(state.pulled, viewModel::pull) {
                if (wide) {
                    Panes(
                        startWidth = LIST_PANE,
                        start = {
                            LazyColumn(
                                state = days,
                                modifier = Modifier.fillMaxSize().goesAlong(days),
                                contentPadding = screenPadding(),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                planItems()
                                dayList()
                            }
                        },
                        end = {
                            Box(Modifier.fillMaxSize()) {
                                LazyColumn(
                                    state = list,
                                    modifier = Modifier.fillMaxSize().goesAlong(list),
                                    contentPadding = screenPadding(underCard),
                                    verticalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    dayItems()
                                }
                                foot()
                            }
                        },
                    )
                } else {
                    LazyColumn(
                        state = list,
                        modifier = Modifier.fillMaxSize().goesAlong(list),
                        contentPadding = screenPadding(underCard),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        planItems()
                        dayChips()
                        dayItems()
                    }
                }
            }
            if (!wide) foot()
        }
    }
    val historyDay = historyFor?.let { id -> plan?.days?.firstOrNull { it.id == id } }
    if (plan != null && historyDay != null) {
        val today = LocalDate.now().toString()
        DayHistoryDialog(
            planId = plan.id,
            dayId = historyDay.id,
            date = historyDay.date,
            resizes = historyDay.resizes && historyDay.date >= today,
            today = today,
            fromDiary = false,
            onOpenOther = { onOpenDiary(plan.profileId, historyDay.date) }.takeIf { historyDay.date <= today },
            onChanged = viewModel::changedElsewhere,
            onDismiss = { historyFor = null },
        )
    }
}

/**
 * A day of the plan in the list of its days beside the day open, in a wide window: its date and what it is marked with,
 * as its chip over the day says them, and what it comes to against its target; [chosen] is the one open.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun DayRow(day: PlanDay, chosen: Boolean, today: Boolean, thawing: Boolean, onOpen: () -> Unit) {
    AppCard(onClick = onOpen, chosen = chosen, called = formatDayDate(day.date)) {
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
            itemVerticalAlignment = Alignment.CenterVertically,
        ) {
            Text(formatDayDate(day.date), style = MaterialTheme.typography.titleSmall)
            if (today) {
                LabelChip(
                    stringResource(R.string.plans_today),
                    container = MaterialTheme.colorScheme.primary,
                    content = MaterialTheme.colorScheme.onPrimary,
                )
            }
            if (thawing) {
                LabelChip(
                    stringResource(R.string.plans_thaw_chip),
                    container = MaterialTheme.colorScheme.secondaryContainer,
                    content = MaterialTheme.colorScheme.onSecondaryContainer,
                )
            }
        }
        Text(
            if (day.skipped) {
                stringResource(R.string.plans_skipped)
            } else {
                stringResource(
                    R.string.plans_calorie_line,
                    formatNumber(day.nutrition.calories.roundToInt()),
                    formatNumber(day.calorieTarget.roundToInt()),
                    formatSigned(day.calorieDelta),
                )
            },
            style = MaterialTheme.typography.bodySmall,
            color = if (!day.skipped && day.offTarget != null) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = 4.dp).then(if (day.skipped) Modifier else Modifier.saidAs(dayCalories(day))),
        )
    }
}

/** When the plan begins, what a day of it holds on average, whom it is made with, and whether a model had a hand in it: the bar names it. */
@Composable
private fun Header(plan: MealPlan?, card: GrowingCard?) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            if (plan != null) {
                val words = MaterialTheme.typography.bodySmall
                Text(
                    planMeta(plan.startDate, plan.averageDailyNutrition.calories, plan.ingredientReuse),
                    style = words,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 2.dp).wordsOf(card, words),
                )
                plan.joint?.let { joint ->
                    Text(
                        stringResource(R.string.plans_joint_with, joint.profileName),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                if (plan.byModel) AiMark(stringResource(R.string.ai_mark_plan), Modifier.padding(top = 6.dp), spelledOut = true)
            }
        }
    }
}

/**
 * What can be done with the plan as a whole, behind one button: a favourite set put on its days,
 * the plan as a table or printed in the web application, of a plan made together the household list
 * of both plans, or the plan deleted.
 */
@Composable
private fun PlanActions(onTableAndPrint: () -> Unit, onApplySet: (() -> Unit)?, onDelete: (() -> Unit)?, onHouseholdList: (() -> Unit)?) {
    var open by remember { mutableStateOf(false) }
    Box {
        IconButton(onClick = { open = true }) {
            Icon(AppIcons.MoreVert, contentDescription = stringResource(R.string.plans_options))
        }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            fun pick(action: () -> Unit) {
                open = false
                action()
            }
            DropdownMenuItem(text = { Text(stringResource(R.string.favorite_sets_apply)) }, onClick = { onApplySet?.let(::pick) }, enabled = onApplySet != null)
            DropdownMenuItem(text = { Text(stringResource(R.string.web_table_and_print)) }, onClick = { pick(onTableAndPrint) })
            // A plan made together is bought as one: the pot of its shared dishes by a household list of both plans.
            onHouseholdList?.let { DropdownMenuItem(text = { Text(stringResource(R.string.plans_joint_list)) }, onClick = { pick(it) }) }
            DropdownMenuItem(text = { Text(stringResource(R.string.common_delete)) }, onClick = { onDelete?.let(::pick) }, enabled = onDelete != null)
        }
    }
}

/**
 * The plan's card, one line high: its facts folded behind their name, with the way to make the plan again beside
 * them. What stands against the plan stays in sight under the line: its average off the target, its macros off
 * theirs, the limits it was let go outside of. Unfolded, what a day of it holds against its targets, the packs its
 * menu opens and does not finish, and what the pantry and wasting less had to do with it.
 */
@Composable
private fun PlanFacts(
    plan: MealPlan,
    onReroll: ((RerollStart) -> Unit)?,
    useUp: (@Composable () -> Unit)?,
    onKeepLeft: ((List<OpenPack>) -> Unit)? = null,
) {
    val average = plan.averageDailyNutrition
    val target = plan.targetMacros
    var open by rememberSaveable { mutableStateOf(false) }
    AppCard {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            val fold: @Composable () -> Unit = {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .folds(open) { open = it },
                ) {
                    Text(stringResource(R.string.plans_facts), style = MaterialTheme.typography.titleSmall)
                    FoldArrow(open, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            if (onReroll != null) {
                NameAndTrail(name = fold) {
                    OutlinedButton(onClick = { onReroll(RerollStart(RerollScope.WHOLE)) }) { Text(stringResource(R.string.plans_recalculate)) }
                }
            } else {
                fold()
            }
            plan.averageOff?.let { off ->
                Fact(stringResource(if (off == "over") R.string.plans_average_over else R.string.plans_average_under), color = MaterialTheme.colorScheme.tertiary)
            }
            if (plan.averageMacrosOff) Fact(stringResource(R.string.plans_average_macros), color = MaterialTheme.colorScheme.tertiary)
            if (plan.mayGiveWay.isNotEmpty()) {
                Fact(stringResource(R.string.plans_may_give_way, limitNames(plan.mayGiveWay)))
                if (onReroll != null) {
                    TextButton(onClick = { onReroll(RerollStart(RerollScope.WHOLE, holdLimits = true)) }) { Text(stringResource(R.string.plans_hold_limits)) }
                }
            }
            FoldColumn(open, 6.dp) {
                // Each macro by its kind, as the plan's profile keeps it now.
                val kinds = plan.macroKinds.ofDay(target.carbsFloor)
                Fact(
                    stringResource(
                        R.string.plans_plan_macros,
                        amountAgainst(average.protein, target.protein, kinds.protein),
                        amountAgainst(average.fat, target.fat, kinds.fat),
                        carbsAgainst(average.carbs, plan.averageCountedCarbs, target.carbs, target.carbsFloor, kinds.carbs),
                    ),
                )
                // What its day holds on average of fibre and saturated fat, at least so much where a day gives none.
                plan.averageLabel?.let { label ->
                    Fact(
                        stringResource(
                            R.string.plans_plan_label_average,
                            labelFigureText(label[LabelNutrient.FIBER]),
                            labelFigureText(label[LabelNutrient.SATURATED_FAT]),
                        ),
                    )
                    LabelLegend(label, nutrients = listOf(LabelNutrient.FIBER, LabelNutrient.SATURATED_FAT))
                }
                if (plan.breakfastsApart) Fact(stringResource(R.string.plans_joint_breakfasts_apart))
                if (plan.apart.isNotEmpty()) {
                    val locale = LocalConfiguration.current.locales[0]
                    Fact(stringResource(R.string.plans_joint_apart, formatList(plan.apart.map { mealTypeLabel(it).lowercase(locale) })))
                }
                if (plan.packs.bought > 0) PacksLine(plan.packs, plan.joint?.profileName, useUp.takeIf { plan.packs.open.any { it.wasted } }, onKeepLeft)
                when (plan.pantry) {
                    "counted" -> Fact(stringResource(R.string.plans_pantry_counted))
                    "left_out" -> Fact(stringResource(R.string.plans_pantry_left_out))
                    "unused" -> Fact(stringResource(R.string.plans_pantry_unused))
                }
                when {
                    plan.noWaste -> Fact(stringResource(R.string.plans_no_waste_line))
                    plan.lessWaste -> Fact(stringResource(R.string.plans_less_waste_line))
                }
            }
        }
    }
}

@Composable
private fun Fact(text: String, modifier: Modifier = Modifier, color: Color = MaterialTheme.colorScheme.onSurfaceVariant) {
    Text(text, style = MaterialTheme.typography.bodySmall, color = color, modifier = modifier)
}

/**
 * What the menu uses of the packs that do not keep once opened, unfolding into the packs it does not finish.
 * `together` names the other person of a joint plan, whose menu the server counts with this one: one kitchen.
 */
@Composable
private fun PacksLine(packs: PlanPacks, together: String?, useUp: (@Composable () -> Unit)?, onKeepLeft: ((List<OpenPack>) -> Unit)?) {
    var open by rememberSaveable { mutableStateOf(false) }
    val percent = formatNumber((packs.used / packs.bought * 100).roundToInt())
    val wasted = packs.open.count { it.wasted }
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .folds(open) { open = it },
        ) {
            Fact(
                when {
                    together != null && wasted == 0 -> stringResource(R.string.plans_packs_line_joint, together, percent)
                    together != null -> pluralStringResource(R.plurals.plans_packs_line_joint_wasted, wasted, wasted, percent, together)
                    wasted == 0 -> stringResource(R.string.plans_packs_line, percent)
                    else -> pluralStringResource(R.plurals.plans_packs_line_wasted, wasted, wasted, percent)
                },
                Modifier.weight(1f),
            )
            FoldArrow(open, tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        FoldBody(open) {
            Column(Modifier.padding(start = 12.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                if (packs.open.isEmpty() && packs.frozen.isEmpty()) Fact(stringResource(R.string.plans_packs_all_finished))
                foodsLeft(packs.open).forEach { food -> FoodLeftLine(food, onKeepLeft) }
                if (packs.frozen.isNotEmpty()) IntoFreezerLine(packs.frozen)
                if (packs.fromFreezer.isNotEmpty()) {
                    Fact(
                        stringResource(
                            R.string.plans_packs_from_freezer,
                            packs.fromFreezer.map { held ->
                                val whole = amountLabel(held.amount.toDouble(), held.unit)
                                if (held.eaten < held.amount) stringResource(R.string.plans_packs_from_freezer_item_left, held.name, whole, amountLabel(held.eaten.toDouble(), held.unit))
                                else stringResource(R.string.plans_thaw_item, held.name, whole)
                            }.joinToString("; "),
                        ),
                    )
                }
                // What the freezer holds of the menu's foods that the plan leaves there, and why.
                if (packs.staysFrozen.isNotEmpty()) StaysFrozenLines(packs.staysFrozen)
                // What the freezer held goes first only in a plan that took something out of it.
                Fact(stringResource(if (packs.fromFreezer.isNotEmpty()) R.string.plans_packs_explain_freezer else R.string.plans_packs_explain))
                useUp?.invoke()
            }
        }
    }
}

/**
 * What a swap takes more of a food, and what of it would then be left: nothing, the rest of its one pack, or the rests
 * of several, added up and said of how many.
 */
@Composable
internal fun useUpTakeText(taken: UseUpTake): String {
    val amount = amountLabel(taken.amount.toDouble(), taken.unit)
    val left = amountLabel(taken.left.toDouble(), taken.unit)
    return when {
        taken.left == 0 -> stringResource(R.string.plans_use_up_takes_all, amount, taken.name)
        taken.packs > 1 -> stringResource(R.string.plans_use_up_takes_packs, amount, taken.name, left, formatNumber(taken.packs))
        else -> stringResource(R.string.plans_use_up_takes, amount, taken.name, left)
    }
}

/**
 * The swaps that would use up what a plan opens, asked for under its line of packs: each with the
 * meal it is for, what it takes of the packs and what it does to the meal, a model's order and its
 * sentence on each where the user asks for it, and the one taken made as any swap is.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun UseUpPanel(
    found: UseUpFound?,
    /** The days of the plan a shopping list covers. */
    listedDates: Set<String>,
    finding: Boolean,
    aiOn: Boolean?,
    busy: Boolean,
    onFind: (weigh: Boolean) -> Unit,
    onTake: (UseUpSwap) -> Unit,
    onTurnAiOn: () -> Unit,
) {
    val working = busy || finding
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        // Side by side where the screen is wide enough for both.
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(onClick = { onFind(false) }, enabled = !working) {
                Text(stringResource(if (finding && found == null) R.string.plans_use_up_asking else R.string.plans_use_up_ask))
            }
            if (found?.swaps?.isNotEmpty() == true) {
                TextButton(onClick = { onFind(true) }, enabled = aiOn == true && !working) {
                    Text(stringResource(if (finding) R.string.weigh_asking else R.string.weigh_ask))
                }
            }
        }
        if (found?.swaps?.isNotEmpty() == true) {
            if (aiOn == false) AiOffNote(onTurnAiOn) else Fact(stringResource(R.string.weigh_tooltip))
        }
        Column(Modifier.saidAsItChanges(found?.let { it.weighed to it.fallbackReason })) {
            when {
                found == null -> Unit
                found.weighed -> Fact(stringResource(R.string.weigh_weighed))
                found.fallbackReason != null -> fallbackText(found.fallbackReason)?.let { Fact(it, color = MaterialTheme.colorScheme.tertiary) }
            }
        }
        if (found != null && found.swaps.isEmpty()) Fact(stringResource(R.string.plans_use_up_none), Modifier.saidByItself())
        found?.swaps?.forEach { swap ->
            val takes = swap.takes.map { useUpTakeText(it) }
            Surface(
                shape = MaterialTheme.shapes.medium,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                color = Color.Transparent,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(Modifier.padding(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        buildAnnotatedString {
                            append("${formatDayDate(swap.date)}$DOT${mealTypeLabel(swap.slot)}: ")
                            append(emphasized(stringResource(R.string.plans_use_up_swap, MARK, swap.fromTitle), swap.toTitle))
                        },
                        style = MaterialTheme.typography.bodySmall,
                    )
                    swap.reason?.let { AiMark(stringResource(R.string.ai_mark_weighed, it), spelledOut = true) }
                    // The figures count every meal the dish is cooked for.
                    CookingNote(swap.cooking)
                    Fact(takes.joinToString(DOT))
                    ListNote(swap.dates.any { it in listedDates })
                    Fact(
                        stringResource(
                            R.string.plans_use_up_energy,
                            formatNumber(swap.before.calories.roundToInt()),
                            formatNumber(swap.after.calories.roundToInt()),
                            formatNumber(swap.before.protein.roundToInt()),
                            formatNumber(swap.after.protein.roundToInt()),
                        ),
                    )
                    FilledTonalButton(onClick = { onTake(swap) }, enabled = !working) { Text(stringResource(R.string.plans_offer_take)) }
                }
            }
        }
    }
}

/**
 * A day against its target: its kind and the settings it has of its own, what it holds in kcal and
 * by how much it misses, its macros against theirs, and where it stands; a day off its target can
 * be spread over the remaining days of the plan, with what that does said beside it.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun DaySummary(
    day: PlanDay,
    over: Boolean,
    onOtherWays: (() -> Unit)?,
    onChange: (() -> Unit)?,
    /** How the day is changed, in a window; null for a day that is not changed any more. */
    onHelp: (() -> Unit)? = null,
    onSettings: (() -> Unit)?,
    onSpread: (() -> Unit)?,
    /** A shopping list covers a day that spreading changes. */
    spreadListed: Boolean = false,
    onToday: (() -> Unit)?,
    /** The diary of the day, for a day that has come: in sight beside its history. */
    onDiary: (() -> Unit)?,
    /** The history of the day ("Historia dnia"), on every day. */
    onHistory: () -> Unit,
    /** Of a joint plan, its shared dishes neither ate cooked the other way, by what it is called; null for none. */
    onCookDay: Pair<Int, () -> Unit>? = null,
    onResize: (() -> Unit)?,
    resizeLeft: Double?,
    /** What the day says to take out of the freezer: for tomorrow, and for itself where the day before is gone. */
    thaws: List<ThawNoteOf> = emptyList(),
    /** The answer to what a day takes out: the packages taken out, each with its food, or null for nothing. */
    onThaw: ((String, List<Pair<ThawFood, ThawParcel>>?) -> Unit)? = null,
    /** "Cofnij" of a day's answer. */
    onThawUndo: ((String) -> Unit)? = null,
    thawToday: String = LocalDate.now().toString(),
    /** The rests frozen that day of a meal of the other plan of the kitchen. */
    frozen: List<FrozenRest> = emptyList(),
    onKeepFrozen: ((FrozenRest) -> Unit)? = null,
) {
    AppCard {
        val kind = day.settings?.dayType
        if (kind == "training" || kind == "rest") {
            PlainChip(stringResource(if (kind == "training") R.string.plans_day_kind_chip_training else R.string.plans_day_kind_chip_rest))
        }
        if (day.skipped) {
            // A day the user skips is no shortfall, and there is nothing in it to fill; its settings can bring it back.
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(stringResource(R.string.plans_day_skipped), style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f).title())
                DayChanges(day, onOtherWays = null, onChange = null, onSettings, onToday)
            }
            DayLinks(onDiary, onHistory)
            return@AppCard
        }
        daySettingsLine(day)?.let { line ->
            Text(line, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(bottom = 4.dp))
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            // The day's figure read as the diary reads its own, large, without a bar: the plan holds the day at its target,
            // so a bar would stand at its mark day after day. Off its target the whole line is in the colour of an error.
            val off = day.offTarget != null
            Reading(
                stringResource(R.string.plans_calorie_line, FIGURE_PLACE, formatNumber(day.calorieTarget.roundToInt()), formatSigned(day.calorieDelta)),
                figure = formatNumber(day.nutrition.calories.roundToInt()),
                figureColor = if (off) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface,
                wordsColor = if (off) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.weight(1f).saidAs(dayCalories(day)),
            )
            DayChanges(day, onOtherWays, onChange, onSettings, onToday, onHelp = onHelp, onCookDay = onCookDay)
        }
        MacrosInSmall(dayMacros(day.nutrition, day.countedCarbs, day.targetMacros, day.macroKinds), Modifier.padding(top = 6.dp, bottom = 4.dp), figure = MaterialTheme.colorScheme.onSurface)
        DayLinks(onDiary, onHistory, onHelp)
        // What the label adds stands behind a tap: the figures above are what a day is planned by.
        day.label?.let { label ->
            var labelOpen by rememberSaveable(day.date) { mutableStateOf(false) }
            Folded(stringResource(R.string.plans_day_label), labelOpen, onOpen = { labelOpen = it }) {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    LabelLine(label)
                    LabelLegend(label)
                }
            }
        }
        LabelNotes(day.labelNotes, Modifier.padding(top = 4.dp))
        if (day.macrosOff) {
            Row(Modifier.padding(top = 4.dp)) { CautionChip(stringResource(R.string.plans_macros_off_chip)) }
            val why = day.macrosOffWhy
            if (why == null) Fact(stringResource(R.string.plans_macros_off_hint), Modifier.padding(top = 4.dp))
            else MacrosOffWhyLines(why, lessFibre = day.countedCarbs != null, Modifier.padding(top = 4.dp))
        }
        // Far less protein than the day aims at, which its split does not show.
        if (day.proteinShort && !day.skipped) ProteinShortLine(day.nutrition.protein, day.targetMacros.protein, Modifier.padding(top = 4.dp))
        if (over) Fact(stringResource(R.string.plans_day_is_over), Modifier.padding(top = 4.dp))
        thaws.forEach { note -> ThawNote(note, thawToday, onThaw, onThawUndo) }
        frozen.forEach { rest -> FreezeLine(rest, onKeepFrozen) }
        // What the diary adds to the day is counted in the figures above.
        day.diary?.let { diary ->
            val kcal = formatNumber(diary.nutrition.calories.roundToInt())
            Text(
                // What was eaten from the profile's other plans that day counts as the diary does.
                when {
                    diary.otherPlans.isEmpty() -> pluralStringResource(R.plurals.plans_diary_line, diary.entries, diary.entries, kcal)
                    diary.entries == 0 -> stringResource(R.string.plans_other_plans_line, kcal)
                    else -> stringResource(R.string.plans_diary_and_other_plans_line, kcal)
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 4.dp),
            )
        }
        val standing = day.offTarget
        if (standing != null) {
            val mark = stringResource(if (standing == "over") R.string.plans_day_over else R.string.plans_day_under)
            // A day the diary put off its target has not been resized with it: nothing says that resizing failed.
            val why = stringResource(
                when {
                    day.diary != null -> if (standing == "over") R.string.plans_day_over_diary_hint else R.string.plans_day_under_diary_hint
                    else -> if (standing == "over") R.string.plans_day_over_hint else R.string.plans_day_under_hint
                },
            )
            if (onResize != null || onSpread != null) {
                // The mark opens the question of what to do, with each way said before it is pressed.
                var asking by rememberSaveable(day.date) { mutableStateOf(false) }
                Surface(
                    onClick = { asking = true },
                    shape = RoundedCornerShape(999.dp),
                    color = MaterialTheme.colorScheme.tertiaryContainer,
                    modifier = Modifier.padding(top = 8.dp),
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(start = 8.dp, end = 4.dp, top = 3.dp, bottom = 3.dp)) {
                        Text(mark, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onTertiaryContainer)
                        Icon(
                            AppIcons.KeyboardArrowRight,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onTertiaryContainer,
                            modifier = Modifier.size(16.dp),
                        )
                    }
                }
                if (asking) {
                    OffTargetDialog(
                        day = day,
                        over = standing == "over",
                        why = why,
                        onResize = onResize,
                        onSpread = onSpread,
                        spreadListed = spreadListed,
                        onDismiss = { asking = false },
                    )
                }
            } else {
                // With no way to close the gap, the mark says why in a line of its own.
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.padding(top = 8.dp),
                ) {
                    CautionChip(mark)
                }
                Text(
                    // Held portions leave sizing nothing to move: a hold has to come off first.
                    if (day.holdsPortions) stringResource(R.string.history_held_off) else why,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 4.dp),
                )
            }
            // A press that changes nothing says so, or it looks as if it had not been heard.
            resizeLeft?.let { left ->
                Text(
                    when {
                        left == 0.0 -> stringResource(R.string.plans_resize_nothing)
                        left > 0 -> stringResource(R.string.plans_rebalance_left_over, formatNumber(left.roundToInt()))
                        else -> stringResource(R.string.plans_rebalance_left_under, formatNumber(abs(left).roundToInt()))
                    },
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.padding(top = 4.dp).saidByItself(left),
                )
            }
        }
        if (day.belowSafetyFloor) {
            Text(
                stringResource(R.string.plans_day_below_floor),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error,
                modifier = Modifier.padding(top = 8.dp),
            )
        }
    }
}

/**
 * The ways to change a day and to go from it, behind the day's options beside its sum, as the plan's own are beside
 * its name: its other versions, the day made again, its settings, of a joint plan its shared dishes cooked the other
 * way, and today's day of the plan, each where it has one;
 * the day's diary and history stand in sight under its figures ([DayLinks]).
 */
@Composable
private fun DayChanges(
    day: PlanDay,
    onOtherWays: (() -> Unit)?,
    onChange: (() -> Unit)?,
    onSettings: (() -> Unit)?,
    onToday: (() -> Unit)?,
    onHelp: (() -> Unit)? = null,
    onCookDay: Pair<Int, () -> Unit>? = null,
) {
    val ways = listOfNotNull(
        onOtherWays?.let { R.string.plans_other_ways to it },
        onChange?.let { R.string.plans_change_day to it },
        onSettings?.let { R.string.plans_day_settings to it },
        onCookDay,
        onHelp?.let { R.string.plans_day_help_link to it },
        onToday?.let { R.string.plans_go_to_today to it },
    )
    if (ways.isEmpty()) return
    var open by remember { mutableStateOf(false) }
    val named = stringResource(R.string.plans_action_for, stringResource(R.string.plans_day_options), formatDayDate(day.date))
    Box {
        IconButton(onClick = { open = true }) {
            Icon(AppIcons.MoreVert, contentDescription = named, tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        DayChangesMenu(ways, expanded = open, onDismiss = { open = false })
    }
}

/** The ways to change a day, each by what it is called, in the menu its options open: a pick closes the menu first. */
@Composable
internal fun DayChangesMenu(ways: List<Pair<Int, () -> Unit>>, expanded: Boolean, onDismiss: () -> Unit) {
    DropdownMenu(expanded = expanded, onDismissRequest = onDismiss) {
        ways.forEach { (label, action) ->
            DropdownMenuItem(
                text = { Text(stringResource(label)) },
                onClick = {
                    onDismiss()
                    action()
                },
            )
        }
    }
}

/**
 * How the shared dishes of [day] that neither person ate are cooked: true where all of them are apart, false where one
 * is in one pot; null for a day without such a dish, which has nothing to switch.
 */
internal fun dayCooking(day: PlanDay): Boolean? =
    day.meals.mapNotNull { meal -> meal.shared?.takeIf { !meal.eaten && !it.with.eaten } }
        .takeIf { it.isNotEmpty() }
        ?.all { it.apart }

/** The diary of a day that has come ([onDiary]) and the day's history, side by side and in sight, as the web's day has them. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun DayLinks(onDiary: (() -> Unit)?, onHistory: () -> Unit, onHelp: (() -> Unit)? = null) {
    // The first word stands under the figures, the button's own side taken off the row.
    val sides = PaddingValues(horizontal = 8.dp)
    FlowRow(Modifier.offset(x = (-8).dp)) {
        onDiary?.let { TextButton(onClick = it, contentPadding = sides) { Text(stringResource(R.string.plans_open_diary)) } }
        TextButton(onClick = onHistory, contentPadding = sides) { Text(stringResource(R.string.plans_history_link)) }
        onHelp?.let { TextButton(onClick = it, contentPadding = sides) { Text(stringResource(R.string.plans_day_help_link)) } }
    }
}

/** What a day holds of the energy it aims at, as it is read out: with no stroke between the two, and by how much it is off where it is. */
@Composable
private fun dayCalories(day: PlanDay): String {
    val held = stringResource(R.string.overview_day_of, formatNumber(day.nutrition.calories.roundToInt()), formatNumber(day.calorieTarget.roundToInt()))
    return if (day.calorieDelta.roundToInt() == 0) held else "$held, ${formatSigned(day.calorieDelta)}"
}

/** The settings a day has of its own, in words: what makes it differ from the plan's other days; null where none does. */
@Composable
private fun daySettingsLine(day: PlanDay): String? {
    val settings = day.settings ?: return null
    val said = listOfNotNull(
        settings.calorieTarget?.let { stringResource(R.string.plans_settings_line_own_target, formatNumber(it)) }
            ?: when (settings.dayType) {
                "training" -> stringResource(R.string.plans_settings_line_training)
                "rest" -> stringResource(R.string.plans_settings_line_rest)
                else -> null
            },
        settings.cookTimeMinutes?.let { stringResource(R.string.plans_settings_line_cook_time, it) },
        if (settings.useUpBy) stringResource(R.string.plans_settings_line_use_up) else null,
    )
    return said.takeIf { it.isNotEmpty() }?.joinToString(" ")
}

/** A meal's macros as a sentence, `Protein 25 g · Fat 10 g · Carbs 40 g · 420 kcal`, broken only after a dot. */
@Composable
private fun macrosLine(nutrition: Nutrition): String =
    inOneLine(
        listOf(
            "${stringResource(R.string.macros_protein)} ${formatNumber(nutrition.protein.roundToInt())}\u00A0g",
            "${stringResource(R.string.macros_fat)} ${formatNumber(nutrition.fat.roundToInt())}\u00A0g",
            "${stringResource(R.string.macros_carbs)} ${formatNumber(nutrition.carbs.roundToInt())}\u00A0g",
            "${formatNumber(nutrition.calories.roundToInt())}\u00A0kcal",
        ),
    )

/** A meal's name: its recipe's, the name its user gave it, or what a meal of one's own is called. */
@Composable
private fun mealName(meal: Meal): String = meal.name.ifEmpty { stringResource(R.string.plans_custom_meal) }

/**
 * A meal of the day: its time of day and the chips that say at a glance what there is to say of it,
 * its name and macros; one that is neither eaten nor the user's own can be swapped. It is marked
 * eaten or not and taken off its day without a network as well, where a change [waiting] to be sent
 * says so; one of one's own [added] and waiting is marked eaten once the server has it.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun MealCard(
    meal: Meal,
    date: String,
    today: String,
    changeable: Boolean,
    parted: Meal?,
    swapping: Boolean,
    waiting: Boolean,
    added: Boolean,
    readOnly: Boolean,
    busy: Boolean,
    aiOn: Boolean,
    onEaten: (Boolean) -> Unit,
    onChange: (SwapAsk) -> Unit,
    onPickFavorite: () -> Unit,
    onSubstitute: () -> Unit,
    onRemove: () -> Unit,
    onOpen: () -> Unit,
    onEatenTogether: () -> Unit = {},
    onSetApart: (Boolean) -> Unit = {},
    onLeftover: () -> Unit = {},
    onPotLeftover: () -> Unit = {},
    onUndoLeftover: () -> Unit = {},
    /** "Zablokuj porcję" (true) or "Odblokuj porcję" (false). */
    onHold: (Boolean) -> Unit = {},
    /** The rests of meat or fish of packs this meal opens, which go in the freezer. */
    frozen: List<FrozenRest> = emptyList(),
    onKeepFrozen: ((FrozenRest) -> Unit)? = null,
    /** Of a plan made together: the name of its person, which marks a meal only they eat; null for a plan of one. */
    onlyFor: String? = null,
    /** Whether the plan is made together: its topping goes on this person's plate alone, beside a dish both eat. */
    joint: Boolean = false,
) {
    val markEaten = stringResource(R.string.plans_action_for, stringResource(R.string.plans_mark_eaten), mealName(meal))
    val haptics = LocalHapticFeedback.current
    val colors = LocalDayColors.current.of(meal.slot)
    val large = LocalDensity.current.fontScale >= DRAWN_UNDER
    Surface(
        onClick = onOpen,
        shape = MaterialTheme.shapes.large,
        color = colors.ground,
        contentColor = MaterialTheme.colorScheme.onSurface,
        modifier = Modifier.fillMaxWidth(),
    ) {
        // A chip on the colour takes the bright tone, as one on the ground does.
        CompositionLocalProvider(LocalOnCard provides false) {
            Column(Modifier.calledWhereCut("${mealTypeLabel(meal.slot)}: ${mealName(meal)}", alone = false).padding(start = 4.dp, end = 4.dp, top = 4.dp, bottom = 12.dp)) {
                Row {
                    Checkbox(
                        checked = meal.eaten,
                        onCheckedChange = { eaten ->
                            haptics.toggled(eaten)
                            onEaten(eaten)
                        },
                        // A meal is marked as eaten from its day on.
                        enabled = !busy && !added && (meal.eaten || date <= today),
                        colors = CheckboxDefaults.colors(uncheckedColor = colors.ink),
                        modifier = Modifier.semantics { contentDescription = markEaten },
                    )
                    Column(Modifier.weight(1f).padding(top = 14.dp)) {
                        Text(mealTypeLabel(meal.slot), style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold, color = colors.ink)
                        Text(
                            mealName(meal),
                            style = MaterialTheme.typography.titleMedium,
                            maxLines = 3,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(top = 2.dp).alpha(if (meal.eaten) 0.75f else 1f),
                        )
                        Text(
                            held(stringResource(R.string.diary_meal_kcal, formatNumber(meal.nutrition.calories.roundToInt()))) + DOT +
                                stringResource(R.string.today_protein, formatNumber(meal.nutrition.protein.roundToInt())),
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.ink,
                            modifier = Modifier.padding(top = 2.dp),
                        )
                    }
                    Column(Modifier.padding(start = 8.dp), horizontalAlignment = Alignment.End) {
                        if (swapping) {
                            CircularProgressIndicator(Modifier.padding(14.dp).size(20.dp), strokeWidth = 2.dp)
                        } else {
                            // Without a network a meal is only taken off its day; a leftover is cooked already, and gets no other dish.
                            MealChanges(
                                meal,
                                parted,
                                date,
                                busy,
                                aiOn,
                                canSwap = !readOnly && changeable && !meal.eaten && !meal.custom && meal.leftover == null,
                                readOnly = readOnly,
                                // A meal both people eat is marked eaten for both from its day on; one of one's own waiting is not on the server yet.
                                eatenByBoth = meal.shared?.let { !meal.eaten && !it.with.eaten && date <= today && !added } == true,
                                onEatenTogether = onEatenTogether,
                                onSetApart = onSetApart,
                                onChange = onChange,
                                onPickFavorite = onPickFavorite,
                                onSubstitute = onSubstitute,
                                onRemove = onRemove,
                                onLeftover = onLeftover,
                                onPotLeftover = onPotLeftover,
                                onUndoLeftover = onUndoLeftover,
                                onHold = { onHold(!meal.portionHeld) },
                            )
                        }
                        if (!large) {
                            DishSketch(
                                dishOf(meal.recipeId.takeUnless { meal.custom }, meal.dish),
                                colors.fill,
                                colors.line,
                                Modifier.padding(end = 10.dp).size(width = 84.dp, height = 58.dp).alpha(if (meal.eaten) 0.55f else 1f),
                            )
                        }
                    }
                }
                Column(Modifier.padding(start = 48.dp, end = 12.dp)) {
                    MealChips(meal, date, changeable, waiting, onlyFor)
                    InInk(colors.ink) {
                        notCookedNote(meal, date, today)?.let { Hint(it, MaterialTheme.colorScheme.tertiary) }
                        leftoverHint(meal)?.let { Hint(it) }
                        potLine(meal)?.let { Hint(it) }
                        sameAgainHint(meal)?.let { Hint(it) }
                        frozen.forEach { rest -> FreezeLine(rest, onKeepFrozen) }
                    }
                    // What is put beside the dish, on this person's plate alone where both eat it: the day counts it, the dish's
                    // figures do not.
                    meal.topping?.let {
                        Text(
                            toppingWords(if (joint) R.string.plans_topping_line else R.string.plans_topping_line_own, it),
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.padding(top = 4.dp),
                        )
                    }
                }
            }
        }
    }
}

/** The size of text from which a meal's card has no drawing: the words take its room. */
private const val DRAWN_UNDER = 1.5f

/** The chips of a meal's card: what there is to say of it at a glance beside its time and its dish. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun MealChips(meal: Meal, date: String, changeable: Boolean, waiting: Boolean, onlyFor: String?) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp), modifier = Modifier.padding(top = 6.dp)) {
        meal.byModel?.let { AiMark(modelPartText(it)) }
        if (meal.custom) LabelChip(stringResource(R.string.plans_custom_chip))
        if (meal.estimated) LabelChip(stringResource(R.string.plans_estimated_chip))
        if (meal.offDiet) CautionChip(stringResource(R.string.plans_off_diet))
        meal.conflicts.forEach { conflict ->
            if (conflict in CHOSEN_BY_HAND) LabelChip(conflictLabel(conflict)) else WarningChip(conflictLabel(conflict))
        }
        if (meal.disliked.isNotEmpty()) LabelChip(stringResource(R.string.plans_disliked))
        if (meal.outsideLimits.isNotEmpty()) CautionChip(stringResource(R.string.plans_outside_limit_chip))
        if (meal.onlyRecipe) LabelChip(stringResource(R.string.plans_only_recipe_chip))
        // The portion in words once it is a tenth off the plan's: a smaller difference is the sizing of an ordinary day and
        // says nothing to the reader; the factor itself is in the meal's window. A leftover and the meal it was left of are
        // parts of a portion, not resized.
        portionChip(meal)?.let { LabelChip(servingsWord(it)) }
        cookChip(meal, date)?.let { LabelChip(it) }
        leftoverChip(meal)?.let { LabelChip(it) }
        // A portion the user holds: no sizing of the day moves it until the hold comes off.
        if (meal.portionHeld && changeable && !meal.eaten && !meal.custom && meal.leftover == null) HeldChip()
        // In a plan made together, whether both eat the dish and how it is cooked, or that it is one person's alone.
        when {
            meal.shared != null -> LabelChip(stringResource(if (meal.shared.apart) R.string.plans_shared_apart_chip else R.string.plans_shared_chip))
            onlyFor != null -> LabelChip(stringResource(R.string.plans_only_chip, onlyFor))
        }
        if (waiting) WaitingMark()
    }
}

/** A tenth of a serving, as a portion is said. */
private fun tenth(servings: Double): Double = (servings * 10).roundToInt() / 10.0

/**
 * What the pot cooked already a meal is eaten from says under it: what it will have left beside the portion, which can
 * go to the next day, or that it holds the portion where the day would have given it more. Nothing where the meal
 * takes what was cooked for it, nor once its rest went to the next day, which the leftover's line says.
 */
@Composable
internal fun potLine(meal: Meal): String? {
    val pot = meal.pot ?: return null
    return when {
        pot.rest > 0 -> stringResource(
            R.string.plans_pot_rest,
            servingsWord(tenth(pot.rest)),
            formatNumber(potRestCalories(meal, pot.rest)),
        )
        pot.held && meal.carriedTo == null -> stringResource(R.string.plans_pot_held, servingsWord(tenth(pot.cooked)))
        else -> null
    }
}

/** Why a meal its day made again gave the recipe it held has it still; said by the single recipe where the diet left one. */
@Composable
internal fun sameAgainHint(meal: Meal): String? =
    stringResource(R.string.plans_same_again_hint).takeIf { meal.sameAgain && !meal.onlyRecipe }

/**
 * An entry of the day's diary in a plan, under the meal it was written for: what it is, how much, what
 * it comes to and that it is the diary's, which changes and removes it. A press opens the diary of
 * that day, [onOpen], where the day has come.
 */
@Composable
internal fun DiaryEntryCard(entry: DiaryEntry, onOpen: (() -> Unit)?) {
    BesideTheMeals(entry.slot, entry.name, entryLine(entry), entryLine(entry, inFull = true), onOpen) {
        PlainChip(stringResource(R.string.plans_from_diary_chip))
        if (entry.estimated) LabelChip(stringResource(R.string.plans_estimated_chip))
    }
}

/**
 * A meal eaten that day from another plan of the profile, where the diary's entries stand: its time of the day, that
 * it is another plan's, its name and what it comes to. A press opens it in its plan.
 */
@Composable
internal fun OtherPlanMealCard(other: EatenElsewhere, onOpen: () -> Unit) {
    val meal = other.meal
    val kcal = meal.calories?.let { held(stringResource(R.string.diary_meal_kcal, formatNumber(it.roundToInt()))) }
    BesideTheMeals(
        meal.slot,
        meal.name,
        listOfNotNull(kcal, entryMacros(other.macros)).joinToString(DOT),
        listOfNotNull(kcal, entryMacros(other.macros, inFull = true)).joinToString(DOT),
        onOpen,
    ) { PlainChip(stringResource(R.string.plans_from_other_plan_chip)) }
}

/**
 * The card of what a day held beside this plan's meals, under those of its time of day ([slot]) and in their colour,
 * paler: when it was eaten and where it is from ([chips]), its [name], and what it comes to in one [line], which a
 * screen reader has with its words in full ([said]).
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun BesideTheMeals(slot: String, name: String, line: String, said: String, onOpen: (() -> Unit)?, chips: @Composable () -> Unit) {
    val colors = LocalDayColors.current.of(slot)
    val time = mealTypeLabel(slot)
    val called = Modifier.calledWhereCut("$time: $name", alone = false)
    val content = @Composable {
        // A chip on the colour takes the bright tone, as one on a meal's card does.
        CompositionLocalProvider(LocalOnCard provides false) {
            Column((if (onOpen != null) called else Modifier).fillMaxWidth().padding(12.dp)) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                    itemVerticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(time, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold, color = colors.ink)
                    chips()
                }
                Text(name, style = MaterialTheme.typography.titleSmall, maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 4.dp))
                Text(line, style = MaterialTheme.typography.bodySmall, color = colors.ink, modifier = Modifier.padding(top = 4.dp).saidAs(said))
            }
        }
    }
    val modifier = Modifier.padding(start = 24.dp).fillMaxWidth()
    val ground = colors.pale(MaterialTheme.colorScheme.surfaceContainerLow)
    val words = MaterialTheme.colorScheme.onSurface
    val edge = BorderStroke(1.dp, colors.edge)
    if (onOpen == null) Surface(modifier, MaterialTheme.shapes.large, ground, words, border = edge, content = content)
    else Surface(onOpen, modifier, shape = MaterialTheme.shapes.large, color = ground, contentColor = words, border = edge, content = content)
}

/** From how far off its plan's portion a meal's portion is worth a mark of its own on the card: a tenth. */
private const val PORTION_CHIP_FROM = 0.1

/** A meal's portion as the card says it: its servings as eaten, which the factor it was sized by is folded into already, to a tenth. */
internal fun portionOf(meal: Meal): Double = (meal.servings * 10).roundToInt() / 10.0

/** What [rest] servings left of a meal's pot hold, at what a serving of the meal holds. */
internal fun potRestCalories(meal: Meal, rest: Double): Int = (meal.nutrition.calories / meal.servings * rest).roundToInt()

/**
 * The portion a meal's card says in words, once it is a tenth off its plan's; null for a smaller sizing, and for a
 * leftover and the meal it was left of, which are parts of a portion, not resized. The rest of a pot is none of the
 * meal's portion, which keeps its mark.
 */
internal fun portionChip(meal: Meal): Double? =
    if (abs(meal.quantityScale - 1.0) >= PORTION_CHIP_FROM && meal.leftover == null && partOfItsPortionStays(meal)) portionOf(meal) else null

/** Nothing of the meal's own portion went to the next day: no rest went, or the rest of its pot did. */
internal fun partOfItsPortionStays(meal: Meal): Boolean = meal.carriedTo?.fromPot ?: true

/** How near its target a day with a dish offered stands as it is, as a share of the target, where the instance does not say what the fit of the day makes of it. */
private const val DAY_ON_TARGET = 0.02

/** The meal of the day before that this one was parted from, in a plan made for cooking ahead: a press brings the two together again. */
private fun partedFrom(plan: MealPlan, dayBefore: PlanDay?, meal: Meal, today: String): Meal? {
    if (!plan.cooksAhead || meal.cookAhead != null || dayBefore == null || dayBefore.date < today || dayBefore.skipped) return null
    return dayBefore.meals.firstOrNull {
        it.slot == meal.slot && it.recipeId != null && it.recipeId != meal.recipeId && it.cookAhead == null && !it.eaten && !it.custom
    }
}

/** The times of day a meal of one's own can be at, in the order the web application offers them. */
private val CUSTOM_MEAL_SLOTS = listOf("breakfast", "lunch", "dinner", "snack", "second_breakfast")

private val CustomMealFormSaver = listSaver<CustomMealForm, String>(
    save = { listOf(it.name, it.slot, it.calories, it.protein, it.fat, it.carbs, it.servings) },
    restore = { CustomMealForm(it[0], it[1], it[2], it[3], it[4], it[5], it[6]) },
)

/** The three macronutrients of a meal of one's own: the width their fields of grams need side by side at the font's usual size. */
internal val MACROS_SIDE_BY_SIDE = FieldRow(288.dp, 1f, 1f, 1f)

/**
 * A meal of the user's own added to a day: its name, its time of day, what one serving holds and
 * how many servings it is, and whether it comes beside the day's [meals] or in the place of one of
 * them. What that adds to the day, and what it does to the day's other meals, is shown before
 * anything is sent, so that nobody types the whole meal as one serving of several. A field the API
 * refused says why, from what came of the meal [sent] last.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CustomMealDialog(
    date: String,
    /** A shopping list covers the day. */
    listed: Boolean,
    meals: List<Meal>,
    sent: PlanDetailViewModel.CustomMealSent?,
    sending: Boolean,
    /** What the meal is of where it is not typed by its figures: a recipe, an ingredient or a product, as the diary picks it. */
    window: EntryWindowState,
    host: EntryWindow,
    rules: InstanceRules?,
    onAdd: (CustomMeal, replaces: String?) -> Unit,
    onAddOf: (NewDiaryEntry, slot: String, replaces: String?) -> Unit,
    onDismiss: () -> Unit,
) {
    var form by rememberSaveable(stateSaver = CustomMealFormSaver) { mutableStateOf(CustomMealForm()) }
    // The meal of the day this one is eaten in the place of; none for one beside them.
    var replaces by rememberSaveable { mutableStateOf<String?>(null) }
    var showProblems by rememberSaveable { mutableStateOf(false) }
    val problems = if (showProblems) form.problems() else emptySet()
    val refused = sent?.refused.orEmpty()

    @Composable
    fun problemOf(field: CustomMealField, bound: Bound): String? = when {
        field in problems -> stringResource(R.string.refusal_not_a_number)
        else -> refused[field.path]?.let { refusalText(it, bound) }
    }

    @Composable
    fun Amount(
        value: String,
        label: String,
        field: CustomMealField,
        change: (CustomMealForm, String) -> CustomMealForm,
        hint: String? = null,
        suffix: String? = null,
        modifier: Modifier = Modifier,
    ) {
        FormField(
            value = value,
            onValueChange = { typed -> form = change(form, typed) },
            label = label,
            modifier = modifier,
            hint = hint,
            problem = problemOf(field, Bound.Number(decimals = 2)),
            suffix = suffix,
            keyboardType = KeyboardType.Decimal,
        )
    }

    // A window over the whole screen: the form is long, and an open keyboard leaves room for little of it.
    ScreenDialog(onDismiss) {
        Column(Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Column {
                Text(stringResource(R.string.plans_custom_modal_title), style = MaterialTheme.typography.titleLarge, modifier = Modifier.title())
                Text(formatDayDate(date), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            // Figures typed first, as the window always had them; what the diary chooses beside them.
            val picking = window.form ?: EntryForm(kind = EntryKind.MEAL, slot = form.slot)
            val typed = picking.kind == EntryKind.MEAL
            Column(Modifier.weight(1f).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    KindChip(EntryKind.MEAL, R.string.plans_custom_kind_typed, picking, host)
                    if (rules?.productsOffered == true) KindChip(EntryKind.PRODUCT, R.string.diary_kind_product, picking, host)
                    KindChip(EntryKind.RECIPE, R.string.diary_kind_recipe, picking, host)
                    KindChip(EntryKind.INGREDIENT, R.string.diary_kind_ingredient, picking, host)
                }
                if (typed) {
                    FormField(
                        value = form.name,
                        onValueChange = { typed -> form = form.copy(name = typed) },
                        label = stringResource(R.string.plans_custom_name),
                        problem = problemOf(CustomMealField.NAME, Bound.Characters),
                        keyboardType = KeyboardType.Text,
                        capitalization = KeyboardCapitalization.Sentences,
                    )
                }
                ChoiceField(
                    label = stringResource(R.string.plans_custom_meal_type),
                    options = CUSTOM_MEAL_SLOTS,
                    selected = form.slot,
                    optionLabel = { mealTypeLabel(it) },
                    onSelect = { slot -> form = form.copy(slot = slot) },
                )
                val today = LocalDate.now().toString()
                ChoiceField(
                    label = stringResource(R.string.plans_custom_place),
                    options = listOf<String?>(null) + meals.map { it.id },
                    selected = replaces,
                    optionLabel = { id ->
                        meals.firstOrNull { it.id == id }?.let { meal -> stringResource(R.string.plans_custom_instead, mealTypeLabel(meal.slot), mealName(meal)) }
                            ?: stringResource(R.string.plans_custom_beside)
                    },
                    onSelect = { id -> replaces = id },
                )
                if (!typed) {
                    EntryPick(picking, picking.problems(), window, host, rules)
                    Text(
                        picking.adds()?.let { stringResource(R.string.diary_adds_line, formatNumber(it)) }
                            ?: stringResource(R.string.plans_custom_total_pending_chosen),
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.saidAsItChanges(picking.adds()),
                    )
                }
                if (typed) {
                    Text(stringResource(R.string.plans_custom_per_serving), style = MaterialTheme.typography.titleSmall, modifier = Modifier.title())
                    Hint(stringResource(R.string.plans_custom_macros_optional))
                    Amount(form.calories, stringResource(R.string.plans_custom_calories), CustomMealField.CALORIES, { f, v -> f.copy(calories = v) })
                    // The three macronutrients side by side, in grams, where they fit at the font's size; one under another where not.
                    val grams = stringResource(R.string.unit_g)
                    SideBySide(MACROS_SIDE_BY_SIDE) { place ->
                        Amount(form.protein, stringResource(R.string.plans_custom_protein), CustomMealField.PROTEIN, { f, v -> f.copy(protein = v) }, suffix = grams, modifier = place(0))
                        Amount(form.fat, stringResource(R.string.plans_custom_fat), CustomMealField.FAT, { f, v -> f.copy(fat = v) }, suffix = grams, modifier = place(1))
                        Amount(form.carbs, stringResource(R.string.plans_custom_carbs), CustomMealField.CARBS, { f, v -> f.copy(carbs = v) }, suffix = grams, modifier = place(2))
                    }
                    Amount(
                        form.servings,
                        stringResource(R.string.plans_custom_servings),
                        CustomMealField.SERVINGS,
                        { f, v -> f.copy(servings = v) },
                        hint = stringResource(R.string.plans_custom_servings_hint),
                    )
                    val adds = form.adds()
                    Text(
                        if (adds != null && !form.whole) {
                            stringResource(R.string.plans_custom_total_estimated, formatNumber(adds.calories))
                        } else if (adds != null) {
                            stringResource(
                                R.string.plans_custom_total,
                                formatNumber(adds.calories),
                                formatNumber(adds.protein),
                                formatNumber(adds.fat),
                                formatNumber(adds.carbs),
                            )
                        } else {
                            stringResource(R.string.plans_custom_total_pending)
                        },
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.saidAsItChanges(adds),
                    )
                }
                // What adding it does to the day, said before it is added.
                Text(
                    stringResource(if (replaces != null) R.string.plans_custom_instead_note else R.string.plans_custom_beside_note),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                meals.firstOrNull { it.id == replaces }?.let { meal -> apartNote(meal, date, today)?.let { Hint(it) } }
                ListNote(listed)
                (if (typed) sent?.error else window.windowError)?.let { ErrorBanner(errorMessage(it)) }
            }
            // What a meal picked still needs, over the buttons, as the diary's window says it.
            val missing = if (typed) null else missingOf(picking)
            missing?.let { Hint(stringResource(it)) }
            Row(Modifier.align(Alignment.End), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TextButton(onClick = onDismiss) { Text(stringResource(R.string.common_cancel)) }
                Button(
                    onClick = {
                        if (typed) {
                            val meal = form.meal()
                            if (meal != null) onAdd(meal, replaces) else showProblems = true
                        } else {
                            val of = picking.entry()
                            if (of != null) onAddOf(of, form.slot, replaces) else host.sayProblems()
                        }
                    },
                    enabled = !sending && !window.sending && missing == null,
                ) { Text(stringResource(R.string.plans_custom_submit)) }
            }
        }
    }
}

/**
 * The ways to change a meal, behind one button named by the meal, as the web folds them on a narrow
 * screen: any recipe of the plan's diet, a favourite picked by hand, a model's pick (off, and saying
 * why, on an account without a model), one with the profile's favourite ingredients, or one of its
 * ingredients substituted, and its portion held against every sizing of its day or let go, where it [canSwap]; and
 * taking it off its day, whichever it is. A meal both people of a joint
 * plan eat is marked eaten for both from there, where it is [eatenByBoth], and cooked apart or in one pot.
 */
@Composable
private fun MealChanges(
    meal: Meal,
    parted: Meal?,
    date: String,
    busy: Boolean,
    aiOn: Boolean,
    canSwap: Boolean,
    readOnly: Boolean,
    eatenByBoth: Boolean,
    onEatenTogether: () -> Unit,
    onSetApart: (Boolean) -> Unit,
    onChange: (SwapAsk) -> Unit,
    onPickFavorite: () -> Unit,
    onSubstitute: () -> Unit,
    onRemove: () -> Unit,
    onLeftover: () -> Unit,
    onPotLeftover: () -> Unit,
    onUndoLeftover: () -> Unit,
    onHold: () -> Unit,
) {
    var open by remember { mutableStateOf(false) }
    Box {
        IconButton(onClick = { open = true }, enabled = !busy) {
            Icon(
                AppIcons.MoreVert,
                contentDescription = stringResource(R.string.plans_action_for, stringResource(R.string.plans_change_meal), mealName(meal)),
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            fun pick(action: () -> Unit) {
                open = false
                action()
            }
            // One press marks it eaten in both plans, as the box beside the meal marks it in this plan alone.
            if (eatenByBoth) Change(stringResource(R.string.plans_eaten_together), null) { pick(onEatenTogether) }
            // How it is cooked is the same in both plans, and is said to the server at once; a leftover is cooked already.
            meal.shared?.takeIf { meal.leftover == null }?.let { shared ->
                Ticked(stringResource(R.string.plans_cook_apart), shared.apart, enabled = !readOnly) { pick { onSetApart(!shared.apart) } }
            }
            if (canSwap) {
                // The portion held against every sizing of its day, or let go again.
                Change(stringResource(if (meal.portionHeld) R.string.plans_release_portion else R.string.plans_hold_portion), null) { pick(onHold) }
                parted?.let { before ->
                    val dayBefore = LocalDate.parse(date).minusDays(1).toString()
                    Change(stringResource(R.string.plans_cooking_same, weekdayShort(dayBefore)), null) {
                        pick { onChange(SwapAsk("favorite", favoriteRecipeId = before.recipeId)) }
                    }
                }
                Change(stringResource(R.string.plans_swap), null) { pick { onChange(SwapAsk("random")) } }
                Change("${stringResource(R.string.plans_swap_to_fav)} ★", stringResource(R.string.plans_tooltip_swap_to_fav)) { pick(onPickFavorite) }
                Change(
                    stringResource(R.string.plans_ai_swap),
                    if (aiOn) stringResource(R.string.plans_tooltip_ai_swap) else aiOffText(),
                    enabled = aiOn,
                ) { pick { onChange(SwapAsk("ai")) } }
                Change(stringResource(R.string.plans_swap_fav_ingr), stringResource(R.string.plans_tooltip_swap_by_fav)) { pick { onChange(SwapAsk("favorite_ingredients")) } }
                Change("${stringResource(R.string.plans_substitute_ingr)} ⇄", stringResource(R.string.plans_tooltip_substitute)) { pick(onSubstitute) }
            }
            // What is left of a meal of today or yesterday goes to the next day; why it cannot is said under it.
            meal.leftoverOffer?.let { offer ->
                Change(
                    stringResource(R.string.plans_leftover_action),
                    when {
                        readOnly -> stringResource(R.string.plans_leftover_offline)
                        offer == "ok" -> null
                        else -> stringResource(leftoverOff(offer))
                    },
                    enabled = !readOnly && offer == "ok",
                ) { pick(onLeftover) }
            }
            // What the pot cooked already will have left beside the portion goes to the next day; why it cannot is said under it.
            meal.pot?.offer?.let { offer ->
                Change(
                    stringResource(R.string.plans_pot_action),
                    when {
                        readOnly -> stringResource(R.string.plans_leftover_offline)
                        offer == "ok" -> null
                        else -> stringResource(leftoverOff(offer))
                    },
                    enabled = !readOnly && offer == "ok",
                ) { pick(onPotLeftover) }
            }
            if (meal.leftover?.undoable == true) {
                Change(
                    stringResource(R.string.plans_leftover_undo),
                    stringResource(R.string.plans_leftover_offline).takeIf { readOnly },
                    enabled = !readOnly,
                ) { pick(onUndoLeftover) }
            }
            Change(stringResource(R.string.plans_remove), null) { pick(onRemove) }
        }
    }
}

/** A way a meal is made, ticked or not, among its changes: a press turns it the other way. */
@Composable
private fun Ticked(label: String, checked: Boolean, enabled: Boolean, onClick: () -> Unit) {
    DropdownMenuItem(
        text = { Text(label) },
        trailingIcon = { Checkbox(checked = checked, onCheckedChange = null, enabled = enabled) },
        onClick = onClick,
        enabled = enabled,
        modifier = Modifier.semantics {
            role = Role.Checkbox
            toggleableState = ToggleableState(checked)
        },
    )
}

/** A way to change a meal, with what it does under its name where the name alone does not say it. */
@Composable
private fun Change(label: String, hint: String?, enabled: Boolean = true, onClick: () -> Unit) {
    DropdownMenuItem(
        text = {
            Column {
                Text(label)
                hint?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
            }
        },
        onClick = onClick,
        enabled = enabled,
    )
}

/**
 * The profile's favourites a meal can be swapped to: those of the meal's time of day and the plan's
 * diet, or all of them where the user asks, each saying where it is of another time of day or off
 * the diet. Allergens, skipped ingredients and the mark to avoid hold either way; the API sees to it.
 * Where they could not be read, why ([failed]).
 */
@Composable
private fun FavoritePicker(
    meal: Meal,
    planDiet: String,
    liked: List<MarkedRecipe>,
    failed: Throwable?,
    onReadAgain: () -> Unit,
    onPick: (recipeId: String, showingAll: Boolean) -> Unit,
    onDismiss: () -> Unit,
) {
    var showingAll by rememberSaveable { mutableStateOf(false) }
    val offered = liked.filter { showingAll || (meal.slot in it.mealTypes && fitsDiet(it.dietTags, planDiet)) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.plans_tooltip_swap_to_fav)) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                CheckRow(label = stringResource(R.string.plans_show_all_favorites), checked = showingAll, onChange = { showingAll = it })
                if (failed != null) {
                    ReadFailed(failed, onReadAgain)
                } else if (offered.isEmpty()) {
                    Hint(
                        if (showingAll) stringResource(R.string.plans_no_favorites)
                        else stringResource(R.string.plans_no_favorites_for_slot, mealTypeLabel(meal.slot)),
                    )
                }
                offered.forEach { favorite ->
                    val times = favorite.mealTypes.map { mealTypeLabel(it) }
                    @OptIn(ExperimentalLayoutApi::class)
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable(role = Role.Button) { onPick(favorite.recipeId, showingAll) }
                            .padding(vertical = 8.dp),
                    ) {
                        Text(favorite.title, style = MaterialTheme.typography.bodyMedium)
                        if (meal.slot !in favorite.mealTypes) LabelChip(times.joinToString(DOT))
                        if (!fitsDiet(favorite.dietTags, planDiet)) CautionChip(stringResource(R.string.plans_off_diet_tag))
                    }
                }
            }
        },
        confirmButton = {},
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.common_cancel)) } },
    )
}

/** What an offer is, as the web says it: the recipe in bold, its servings, and its kcal in place of the meal's. */
@Composable
private fun offerLine(offer: SwapOffer): AnnotatedString {
    // To a tenth, as the plan's card then says the portion.
    val servings = servingsWord(tenth(offer.servings))
    val line = stringResource(
        R.string.plans_offer_line,
        MARK,
        servings,
        formatNumber(offer.after.calories.roundToInt()),
        formatNumber(offer.before.calories.roundToInt()),
    )
    return emphasized(line, offer.recipeTitle)
}

/** The recipe offered in the place of a meal, and what taking it does to the meal and to its day. */
@Composable
private fun SwapOfferDialog(
    offer: SwapOffer,
    /** The days of the plan a shopping list covers, and the day of the meal offered another recipe. */
    listedDates: Set<String>,
    offerDate: String?,
    busy: Boolean,
    onTake: (together: Boolean) -> Unit,
    onAnother: () -> Unit,
    onDismiss: () -> Unit,
    /** Another offer is being asked for the meal: by "Another", or for whom the meal is. */
    asking: Boolean = false,
    /** The offer is being taken. */
    taking: Boolean = false,
    /** What the meal shares with the other plan, of a meal both people eat. */
    shared: SharedMeal? = null,
    /** Asks the offer again for both people, or for this plan alone. */
    onFor: (Boolean) -> Unit = {},
    /** How the macros of the meal's day are judged; null for aims alone. */
    kinds: MacroKinds? = null,
) {
    var only by rememberSaveable(offer.mealId) { mutableStateOf(false) }
    // The control that last asked for another offer: where the wait is said, once it lasts long enough to notice.
    var askedBy by remember(offer.mealId) { mutableStateOf<OfferAskedBy?>(null) }
    val waitShown = rememberShownAfter(asking || taking)
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.plans_offer_title)) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                // A dish for both is held to what both may be given; for oneself alone the meal stops being shared that day.
                shared?.let { of ->
                    Column(Modifier.selectableGroup()) {
                        ForWhom(stringResource(R.string.plans_offer_for_all, of.with.profileName), offer.ask.forAll, !busy) {
                            askedBy = OfferAskedBy.FOR_WHOM
                            onFor(true)
                        }
                        ForWhom(stringResource(R.string.plans_offer_for_me), !offer.ask.forAll, !busy) {
                            askedBy = OfferAskedBy.FOR_WHOM
                            onFor(false)
                        }
                    }
                    if (waitShown && asking && askedBy == OfferAskedBy.FOR_WHOM) Waiting(stringResource(R.string.plans_offer_waiting))
                }
                // A model's own pick says so, with its reason, before it is taken; where a model was asked
                // and the engine picked, the offer says why.
                if (offer.pick != null) AiMark(modelPartText(ModelPart.Picked(offer.reason)), spelledOut = true)
                offer.fallbackReason?.let { reason -> fallbackText(reason)?.let { Hint(it, MaterialTheme.colorScheme.tertiary) } }
                // A topping the model named for this person's plate, put on in the amount the day needs.
                offer.toppingName?.let { Text(stringResource(R.string.plans_offer_topping, it), style = MaterialTheme.typography.bodySmall) }
                // What it comes to as it would be taken: on the other meals of its cooking too, or kept to its day.
                val said = if (only) offer.alone ?: offer else offer
                Text(offerLine(said), style = MaterialTheme.typography.bodyMedium)
                Hint(
                    stringResource(
                        R.string.plans_offer_macros,
                        formatNumber(said.after.protein.roundToInt()),
                        formatNumber(said.after.fat.roundToInt()),
                        formatNumber(said.after.carbs.roundToInt()),
                    ),
                )
                // An older instance gives the figures before the day is fitted to its target around the dish.
                val fitted = said.otherMeals != null || abs(said.dayAfter.calories - offer.calorieTarget) <= offer.calorieTarget * DAY_ON_TARGET
                Hint(
                    stringResource(
                        if (fitted) R.string.plans_offer_day_after else R.string.plans_offer_day,
                        formatNumber(said.dayAfter.calories.roundToInt()),
                        formatNumber(offer.calorieTarget.roundToInt()),
                    ),
                )
                said.targetMacros?.let { target ->
                    // Each macro by its kind, as the profile kept it on the meal's day.
                    val judged = kinds.ofDay(target.carbsFloor)
                    Hint(
                        stringResource(
                            R.string.plans_day_macros_of,
                            amountAgainst(said.dayAfter.protein, target.protein, judged.protein),
                            amountAgainst(said.dayAfter.fat, target.fat, judged.fat),
                            carbsAgainst(said.dayAfter.carbs, said.dayAfterCountedCarbs, target.carbs, target.carbsFloor, judged.carbs),
                        ),
                    )
                }
                said.otherMeals?.takeIf { it > 0 }?.let { Hint(pluralStringResource(R.plurals.plans_offer_other_meals, it, it)) }
                CookingNote(offer.cooking, only, onOnly = { only = it })
                // What taking it does to the plan's packs. An older instance counts them with the other meals of its cooking
                // alone: kept to its day, nothing is said that was not counted.
                if (!(only && offer.alone == null && offer.cooking?.changes?.isNotEmpty() == true)) OfferPacks(said)
                if (offer.outsideLimits.isNotEmpty()) Hint(stringResource(R.string.plans_offer_outside, limitNames(offer.outsideLimits)), MaterialTheme.colorScheme.tertiary)
                val together = if (only) emptyList() else offer.cooking?.changes.orEmpty().map { it.date }
                ListNote(
                    listed = (listOfNotNull(offerDate) + together).any { it in listedDates },
                    several = together.isNotEmpty(),
                )
            }
        },
        confirmButton = {
            Button(onClick = { onTake(!only && offer.cooking?.changes?.isNotEmpty() == true) }, enabled = !busy) {
                WaitingIn(waitShown && taking, stringResource(R.string.plans_take_waiting)) { Text(stringResource(R.string.plans_offer_take)) }
            }
        },
        dismissButton = {
            Row {
                // A favourite picked by hand is the one the user asked for: there is no other to offer.
                if (offer.ask.strategy != "favorite") {
                    TextButton(
                        onClick = {
                            askedBy = OfferAskedBy.ANOTHER
                            onAnother()
                        },
                        enabled = !busy,
                    ) {
                        WaitingIn(waitShown && asking && askedBy == OfferAskedBy.ANOTHER, stringResource(R.string.plans_offer_waiting)) {
                            Text(stringResource(R.string.plans_offer_another))
                        }
                    }
                }
                TextButton(onClick = onDismiss) { Text(stringResource(R.string.common_cancel)) }
            }
        },
    )
}

/** The controls of the offer's window that ask for another offer: where its wait is said. */
private enum class OfferAskedBy { ANOTHER, FOR_WHOM }

/**
 * What taking an offer does to the plan's packs: the foods of which it uses up what is left of an opened pack, and
 * those of which it leaves more than a fifth of one; nothing where it changes neither.
 */
@Composable
private fun OfferPacks(offer: SwapOffer) {
    if (offer.packsClosed.isNotEmpty()) {
        Hint(
            pluralStringResource(R.plurals.plans_offer_packs_closes, offer.packsClosed.size, formatList(offer.packsClosed)),
            MaterialTheme.colorScheme.primary,
        )
    }
    if (offer.packsOpened.isNotEmpty()) {
        Hint(
            pluralStringResource(R.plurals.plans_offer_packs_opens, offer.packsOpened.size, formatList(offer.packsOpened)),
            MaterialTheme.colorScheme.tertiary,
        )
    }
}

/** A choice for whom a change of a shared meal is, a finger high. */
@Composable
private fun ForWhom(label: String, selected: Boolean, enabled: Boolean, onClick: () -> Unit) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).selectable(selected = selected, enabled = enabled, role = Role.RadioButton, onClick = onClick),
    ) {
        RadioButton(selected = selected, onClick = null, enabled = enabled)
        Text(label, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(start = 8.dp))
    }
}

/**
 * A meal as planned, over the whole screen, so that what it takes and how to cook it are read in one
 * place: its name and what is marked of it, what it holds in a row, its own lines in the amounts the
 * plan gives it (of the whole cooking on the meal it is cooked at), the steps of its recipe from what
 * the plan holds, what stands against it in words, and the buttons at the foot. The recipe as written
 * opens from there, with one sentence on how far its amounts are from these.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun MealDialog(
    meal: Meal,
    date: String,
    toCook: MealToCook,
    cooking: List<Pair<Meal, String>>,
    dietType: String,
    onOpenRecipe: (() -> Unit)?,
    onDismiss: () -> Unit,
    /** What this plan's portion of a pot both people cook is called beside the other's. */
    ownName: String = "",
    /** Whether the plan is made together: its topping goes on this person's plate alone, never in the pot. */
    joint: Boolean = false,
) {
    val today = LocalDate.now().toString()
    // A pot both people cook is split into both portions of each meal it is eaten at; a leftover is in its containers already.
    val pot = meal.shared?.takeUnless { it.apart } != null && meal.leftover == null
    val split = cooking.ifEmpty { listOf(meal to date).takeIf { pot }.orEmpty() }
    // The dish cooked at this meal being split into the meals of its cooking, while its window is open.
    var splitting by rememberSaveable { mutableStateOf(false) }
    if (splitting) SplitDialog(split, ownName, onDismiss = { splitting = false })
    ScreenDialog(onDismiss) {
        Column(Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Column(Modifier.weight(1f).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(verticalAlignment = Alignment.Top) {
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(mealName(meal), style = MaterialTheme.typography.titleLarge, modifier = Modifier.title())
                        Text(
                            "${mealTypeLabel(meal.slot)}$DOT${formatDayDate(date)}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    // A meal of a recipe is sent as the window shows it: this meal's amounts, or those of the whole cooking.
                    if (meal.recipeId != null && toCook.lines.isNotEmpty()) {
                        RecipeShareMenu(
                            sharedRecipe(
                                title = meal.name,
                                servings = toCook.servings,
                                lines = toCook.lines.map { line ->
                                    val rest = line.rest?.let { stringResource(R.string.plans_rest_of_pack, amountLabel(it.quantity, it.unit, it.grams)) }
                                    SharedLine(line.name, amountLabel(line.quantity, line.unit, line.grams), listOfNotNull(line.note, rest).joinToString("; ").ifEmpty { null })
                                },
                                steps = meal.steps,
                                source = meal.recipeSource,
                                byModel = meal.recipeByModel,
                            ),
                        )
                    }
                }
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    meal.byModel?.let { AiMark(modelPartText(it), spelledOut = true) }
                    if (meal.custom) LabelChip(stringResource(R.string.plans_custom_chip))
                    if (meal.estimated) LabelChip(stringResource(R.string.plans_estimated_chip))
                    cookChip(meal, date)?.let { PlainChip(it) }
                    leftoverChip(meal)?.let { PlainChip(it) }
                    if (meal.eaten) AccentChip(stringResource(R.string.plans_eaten))
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Figure(formatNumber(meal.nutrition.calories.roundToInt()), "kcal")
                    Figure("${formatNumber(meal.nutrition.protein.roundToInt())}\u00A0g", stringResource(R.string.macros_protein))
                    Figure("${formatNumber(meal.nutrition.fat.roundToInt())}\u00A0g", stringResource(R.string.macros_fat))
                    Figure("${formatNumber(meal.nutrition.carbs.roundToInt())}\u00A0g", stringResource(R.string.macros_carbs))
                }
                meal.label?.let { LabelGrid(it) }
                cookHint(meal, date)?.let { Hint(it) }
                // The other person's portion of a dish each cooks apart, or of a leftover: a pot says both portions in its own line.
                meal.shared?.takeUnless { pot }?.let { shared ->
                    val other = shared.with
                    val line = stringResource(R.string.plans_shared_line, other.profileName, servingsWord((other.servings * 10).roundToInt() / 10.0), formatNumber(other.calories.roundToInt()))
                    Text(
                        if (other.eaten) "$line$DOT${stringResource(R.string.plans_shared_eaten)}" else line,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                // The topping of a plan made together is this person's alone: never in the pot, nor in what it is split into.
                meal.topping?.let {
                    Text(
                        toppingWords(if (joint) R.string.plans_topping_note else R.string.plans_topping_note_own, it),
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }
                // Whose plates differ from the recipe: those of the pot, or of a dish each person cooks apart.
                val plated = toCook.pot?.let { it.name to it.plates } ?: meal.shared?.let { it.with.profileName to platesOf(meal) }
                plated?.takeIf { it.second.isNotEmpty() }?.let { (name, plates) -> Plates(name, plates, pot, apart = meal.shared?.apart == true) }
                if (split.isNotEmpty()) {
                    TextButton(onClick = { splitting = true }) { Text(stringResource(R.string.split_open)) }
                }
                notCookedNote(meal, date, today)?.let { Hint(it, MaterialTheme.colorScheme.tertiary) }
                leftoverHint(meal)?.let { Hint(it) }
                potLine(meal)?.let { Hint(it) }
                if (meal.custom) Hint(stringResource(if (meal.estimated) R.string.plans_custom_estimated_note else R.string.plans_custom_macros_note))
                if (toCook.lines.isNotEmpty()) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(stringResource(R.string.recipes_ingredients), style = MaterialTheme.typography.titleMedium, modifier = Modifier.title())
                        meal.recipeServings?.let { servings ->
                            Hint(toCook.pot?.let { potNote(servings, toCook.servings, it) } ?: portionNote(servings, toCook.servings, toCook.whole))
                        }
                        // A cooking of several portions is split once it is cooked: in the pot it is weighed in, empty first.
                        if (toCook.whole) Hint(stringResource(R.string.split_empty_pot_hint))
                        toCook.lines.forEach { line ->
                            Row(Modifier.fillMaxWidth().saidTogether(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Column(Modifier.weight(1f)) {
                                    Text(line.name, style = MaterialTheme.typography.bodyMedium)
                                    line.note?.let {
                                        Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                    line.rest?.let {
                                        Text(
                                            stringResource(R.string.plans_rest_of_pack, amountLabel(it.quantity, it.unit, it.grams)),
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                }
                                Text(
                                    amountLabel(line.quantity, line.unit, line.grams),
                                    style = MaterialTheme.typography.bodyMedium,
                                    modifier = Modifier.padding(start = 12.dp),
                                )
                            }
                        }
                    }
                }
                if (meal.steps.isNotEmpty()) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(stringResource(R.string.recipes_steps), style = MaterialTheme.typography.titleMedium, modifier = Modifier.title())
                        meal.steps.forEachIndexed { index, step ->
                            Row(Modifier.saidTogether(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text(
                                    "${index + 1}.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                Text(step, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                            }
                        }
                    }
                }
                meal.conflicts.forEach { conflict ->
                    // A meal chosen by hand says so quietly: nothing in it is to mend.
                    if (conflict in CHOSEN_BY_HAND) {
                        Hint(conflictHint(conflict))
                    } else {
                        Text(
                            conflictHint(conflict),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error,
                        )
                    }
                }
                if (meal.offDiet) Hint(stringResource(R.string.plans_diet_override_hint, dietTypeLabel(dietType)), MaterialTheme.colorScheme.tertiary)
                if (meal.disliked.isNotEmpty()) Hint(stringResource(R.string.plans_disliked_hint, formatList(meal.disliked)))
                if (meal.outsideLimits.isNotEmpty()) Hint(stringResource(R.string.plans_outside_limit_hint, limitNames(meal.outsideLimits)))
                if (meal.onlyRecipe) Hint(stringResource(R.string.plans_only_recipe_hint))
                sameAgainHint(meal)?.let { Hint(it) }
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End)) {
                TextButton(onClick = onDismiss) { Text(stringResource(R.string.common_close)) }
                if (onOpenRecipe != null) Button(onClick = onOpenRecipe) { Text(stringResource(R.string.plans_open_recipe)) }
            }
        }
    }
}

/** A figure of a meal over what it is a figure of. */
@Composable
private fun Figure(value: String, label: String) {
    Column(Modifier.saidTogether(), horizontalAlignment = Alignment.CenterHorizontally) {
        Text(value, style = MaterialTheme.typography.titleMedium)
        Text(label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/** How many servings a meal is, in the forms the languages give whole numbers and fractions, to [fractionDigits] decimals at most. */
@Composable
internal fun servingsWord(servings: Double, fractionDigits: Int = 1): String =
    if (servings % 1.0 == 0.0) {
        pluralStringResource(R.plurals.plans_offer_servings, servings.toInt(), formatNumber(servings))
    } else {
        // A count with a fraction takes the form the languages give fractions.
        stringResource(R.string.plans_offer_servings_fraction, formatNumber(servings, fractionDigits = fractionDigits))
    }

/**
 * The lines of a dish both people eat whose plates differ from the recipe, or every line of one each cooks [apart]:
 * what each plate takes of them, under whose [name]; of a [pot], how the rest of it and each part are split, as near
 * as a split comes.
 */
@Composable
private fun Plates(name: String, plates: List<PlateRow>, pot: Boolean, apart: Boolean) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(stringResource(R.string.plans_plates_title), style = MaterialTheme.typography.titleMedium, modifier = Modifier.title())
        // A dish each person cooks apart has no pot to split.
        Hint(
            when {
                pot -> "${stringResource(R.string.plans_plates_intro)} ${stringResource(R.string.plans_plates_pot)}"
                apart -> stringResource(R.string.plans_plates_apart)
                else -> stringResource(R.string.plans_plates_intro)
            },
        )
        PlateRowLine(stringResource(R.string.plans_plates_ingredient), stringResource(R.string.plans_plates_you), name, head = true)
        plates.forEach { row ->
            HorizontalDivider()
            PlateRowLine(
                row.name,
                amountLabel(row.mine.quantity, row.mine.unit, row.mine.grams),
                amountLabel(row.theirs.quantity, row.theirs.unit, row.theirs.grams),
            )
        }
        if (pot) {
            Surface(color = fillApart(), shape = MaterialTheme.shapes.medium, modifier = Modifier.fillMaxWidth()) {
                Text(
                    stringResource(R.string.split_part_risk),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(12.dp),
                )
            }
        }
    }
}

/**
 * A row of the plates: the ingredient, then this plate's amount and the other's, or the heads of the three. Each amount
 * keeps a gap before it: one as wide as its column, pieces with their weight, would touch the amount before it.
 */
@Composable
private fun PlateRowLine(name: String, mine: String, theirs: String, head: Boolean = false) {
    val style = if (head) MaterialTheme.typography.labelMedium else MaterialTheme.typography.bodyMedium
    val color = if (head) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface
    Row(Modifier.fillMaxWidth().padding(vertical = 4.dp).saidTogether(), verticalAlignment = Alignment.CenterVertically) {
        Text(name, style = style, color = color, modifier = Modifier.weight(1f))
        Text(mine, style = style, color = color, textAlign = TextAlign.End, modifier = Modifier.width(96.dp).padding(start = 8.dp))
        Text(theirs, style = style, color = color, textAlign = TextAlign.End, modifier = Modifier.width(96.dp).padding(start = 8.dp))
    }
}

/**
 * Whether a meal holds as many servings as its recipe makes, as the note shows them: to [fractionDigits] decimals.
 * The note then says the number once, not the same number twice; 1.04 servings is shown as 1, the same as a recipe
 * of one serving.
 */
internal fun sameServings(recipeServings: Int, servings: Double, fractionDigits: Int = 1): Boolean {
    val scale = 10.0.pow(fractionDigits)
    return (servings * scale).roundToLong() == recipeServings * scale.roundToLong()
}

/** What the amounts of a pot both people cook are for, whose portions it holds, and what its recipe as written makes. */
@Composable
private fun potNote(recipeServings: Int, servings: Double, pot: PotPortions): String = stringResource(
    if (sameServings(recipeServings, servings, fractionDigits = 2)) R.string.plans_portion_pot_same else R.string.plans_portion_pot,
    pluralStringResource(R.plurals.plans_portion_recipe, recipeServings, recipeServings),
    // The whole and its two parts to the hundredth, as the API gives them: rounded to a tenth each, 1.95 and 1.95
    // were said as 2 and 2 of a pot of 3.9.
    servingsWord(servings, fractionDigits = 2),
    formatNumber(pot.mine, fractionDigits = 2),
    pot.name,
    formatNumber(pot.theirs, fractionDigits = 2),
)

/** What the amounts of a meal are for, and what its recipe as written makes: once, where the two are the same. */
@Composable
private fun portionNote(recipeServings: Int, servings: Double, whole: Boolean): String =
    if (sameServings(recipeServings, servings)) {
        stringResource(if (whole) R.string.plans_portion_whole_same else R.string.plans_portion_meal_same, servingsWord(servings))
    } else {
        stringResource(
            if (whole) R.string.plans_portion_whole else R.string.plans_portion_meal,
            pluralStringResource(R.plurals.plans_portion_recipe, recipeServings, recipeServings),
            servingsWord(servings),
        )
    }

/**
 * The question a day off its target asks, opened from the mark on the day: how far off it is, why, and the ways the
 * plan has to close it, each with what it does said before it is pressed; where held portions leave sizing nothing to
 * move, its button stays off and says to take a hold off first. Pressing one closes the window.
 */
@Composable
private fun OffTargetDialog(
    day: PlanDay,
    over: Boolean,
    why: String,
    onResize: (() -> Unit)?,
    onSpread: (() -> Unit)?,
    spreadListed: Boolean,
    onDismiss: () -> Unit,
) {
    val gap = formatNumber(abs(day.calorieDelta).roundToInt())
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(if (over) R.string.plans_off_target_question_over else R.string.plans_off_target_question_under, gap)) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(why, style = MaterialTheme.typography.bodyMedium)
                // Where held portions leave sizing nothing to move, the button stays and says a hold has to come off first.
                val heldOff = day.holdsPortions && !day.resizes
                if (onResize != null || heldOff) {
                    OutlinedButton(
                        onClick = {
                            onDismiss()
                            onResize?.invoke()
                        },
                        enabled = onResize != null,
                        modifier = Modifier.padding(top = 8.dp),
                    ) { Text(stringResource(R.string.plans_resize_day)) }
                    Text(
                        stringResource(
                            when {
                                heldOff -> R.string.history_held_off
                                day.diary != null -> R.string.plans_resize_day_note
                                else -> R.string.plans_resize_day_note_plain
                            },
                        ),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                onSpread?.let { spread ->
                    OutlinedButton(onClick = { onDismiss(); spread() }, modifier = Modifier.padding(top = 8.dp)) { Text(stringResource(R.string.plans_spread)) }
                    Text(
                        stringResource(if (over) R.string.plans_spread_note_over else R.string.plans_spread_note_under),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    ListNote(spreadListed, several = true)
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.common_close)) } },
    )
}

/** What the freezer holds of a plan's foods that the plan leaves there, and why: each package it does not thaw. */
@Composable
internal fun StaysFrozenLines(kept: List<FrozenKept>) {
    Fact(stringResource(R.string.plans_stays_frozen_title))
    kept.forEach { one ->
        val amount = amountLabel(one.amount.toDouble(), one.unit)
        val said = if (one.later) {
            stringResource(R.string.plans_stays_frozen_later, one.name, amount)
        } else {
            pluralStringResource(
                R.plurals.plans_stays_frozen_whole,
                one.packages,
                one.name,
                amount,
                formatNumber(one.packages),
                amountLabel(one.mostInTwoDays.toDouble(), one.unit),
            )
        }
        Fact("• $said")
    }
}

/** A day that lacks more than a fifth of its protein ([target]) with [protein], which its split does not show: it says so. */
@Composable
internal fun ProteinShortLine(protein: Double, target: Double, modifier: Modifier = Modifier) {
    Fact(
        stringResource(R.string.plans_protein_short, formatNumber(protein.roundToInt()), formatNumber(target.roundToInt())),
        modifier,
        color = MaterialTheme.colorScheme.tertiary,
    )
}

/** What a day off its split holds too much and too little of, or the one of the two that counts, and each thing that makes it so with what helps. */
@Composable
internal fun MacrosOffWhyLines(why: MacrosOffWhy, lessFibre: Boolean, modifier: Modifier = Modifier) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(2.dp)) {
        val over = why.over?.let { macroOf(it, lessFibre) }
        val under = why.under?.let { macroOf(it, lessFibre) }
        val lean = when {
            over != null && under != null -> stringResource(R.string.plans_macros_lean, over, under)
            over != null -> stringResource(R.string.plans_macros_lean_over, over)
            under != null -> stringResource(R.string.plans_macros_lean_under, under)
            else -> null
        }
        lean?.let { Fact(it, color = MaterialTheme.colorScheme.onSurface) }
        why.causes.forEach { cause -> Fact("• ${causeOf(cause)}") }
    }
}

/**
 * A macronutrient as the line of too much and too little names it: carbohydrate less its fibre where the day's diet
 * counts it so ([lessFibre]), as the day's figures name it.
 */
@Composable
private fun macroOf(name: String, lessFibre: Boolean): String = stringResource(
    when (name) {
        "protein" -> R.string.plans_macro_of_protein
        "fat" -> R.string.plans_macro_of_fat
        else -> if (lessFibre) R.string.plans_macro_of_carbs_less_fibre else R.string.plans_macro_of_carbs
    },
)

/** What keeps a day off its split, and what helps. */
@Composable
private fun causeOf(cause: MacrosOffCause): String = when (cause) {
    is MacrosOffCause.Fixed -> stringResource(R.string.plans_macros_cause_fixed, formatNumber(cause.share))
    is MacrosOffCause.CookTime -> stringResource(R.string.plans_macros_cause_cook_time, formatNumber(cause.minutes))
    is MacrosOffCause.FewerMeals -> pluralStringResource(R.plurals.plans_macros_cause_fewer_meals, cause.count, formatNumber(cause.count))
    MacrosOffCause.UseUp -> stringResource(R.string.plans_macros_cause_use_up)
    is MacrosOffCause.ByHand -> pluralStringResource(R.plurals.plans_macros_cause_by_hand, cause.count, formatNumber(cause.count))
    is MacrosOffCause.SingleDish -> {
        val names = mutableListOf<String>()
        for (slot in cause.slots) names += mealTypeLabel(slot).lowercase()
        stringResource(R.string.plans_macros_cause_single_dish, names.joinToString(", "))
    }
    MacrosOffCause.NoWaste -> stringResource(R.string.plans_macros_cause_no_waste)
    is MacrosOffCause.Repeats -> stringResource(R.string.plans_macros_cause_repeats, formatNumber(cause.count))
    MacrosOffCause.ProteinKinds -> stringResource(R.string.plans_macros_cause_protein_kinds)
    MacrosOffCause.Diet -> stringResource(R.string.plans_macros_cause_diet)
}

/** A chip for what is to be borne in mind: a day off its target, a recipe off the diet, a meal outside a limit. */
@Composable
private fun CautionChip(text: String) {
    LabelChip(text = text, container = MaterialTheme.colorScheme.tertiaryContainer, content = MaterialTheme.colorScheme.onTertiaryContainer)
}

/** A chip for what a meal is, without anything to mind in it: balanced by a factor, cooked ahead. */
@Composable
private fun PlainChip(text: String) {
    LabelChip(text = text, container = MaterialTheme.colorScheme.primary.copy(alpha = 0.1f), content = MaterialTheme.colorScheme.onSurface)
}

/** "Porcja zablokowana", with a lock before it: a portion no sizing of its day moves until the hold comes off. */
@Composable
private fun HeldChip() {
    Surface(shape = RoundedCornerShape(999.dp), color = fillApart()) {
        Row(
            Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Icon(AppIcons.Lock, contentDescription = null, tint = MaterialTheme.colorScheme.onSurface, modifier = Modifier.size(12.dp))
            Text(stringResource(R.string.plans_held_chip), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurface)
        }
    }
}

@Composable
private fun WarningChip(text: String) {
    LabelChip(
        text = text,
        container = MaterialTheme.colorScheme.errorContainer,
        content = MaterialTheme.colorScheme.onErrorContainer,
    )
}

/**
 * The words of each reason the API gives for what stands against a meal (`restrictionConflicts`): its chip's and its
 * hint's. A reason this version of the app does not know, which a newer server can give, is said as something to check
 * ([conflictTexts]), never as another reason.
 */
internal val CONFLICT_TEXTS: Map<String, Pair<Int, Int>> = mapOf(
    "allergen" to (R.string.plans_conflict_allergen to R.string.plans_conflict_allergen_hint),
    "excluded_ingredient" to (R.string.plans_conflict_excluded_ingredient to R.string.plans_conflict_excluded_ingredient_hint),
    "avoided" to (R.string.plans_conflict_avoided to R.string.plans_conflict_avoided_hint),
    "diet" to (R.string.plans_conflict_diet to R.string.plans_conflict_diet_hint),
    "meat_at_breakfast" to (R.string.plans_conflict_meat_at_breakfast to R.string.plans_conflict_meat_at_breakfast_hint),
    "savoury_breakfast" to (R.string.plans_conflict_savoury_breakfast to R.string.plans_conflict_savoury_breakfast_hint),
)

/** The chip's and the hint's words of [conflict]: its own, or those of a reason this version of the app does not know. */
internal fun conflictTexts(conflict: String): Pair<Int, Int> =
    CONFLICT_TEXTS[conflict] ?: (R.string.plans_conflict_unknown to R.string.unknown_reason_hint)

@Composable
private fun conflictLabel(conflict: String): String = stringResource(conflictTexts(conflict).first)

@Composable
private fun conflictHint(conflict: String): String = stringResource(conflictTexts(conflict).second)

/** The week of a plan that [date] is in. */
private fun List<PlanWeek>.weekOf(date: String): PlanWeek? = firstOrNull { it.from <= date && date <= it.to }

/**
 * A week of the plan whose days aim off the plan's target on average, as a change of one day left it:
 * what the average is, and a button that evens the week out, which says beforehand what it does.
 */
@Composable
private fun WeekLine(week: PlanWeek, enabled: Boolean, onEven: () -> Unit) {
    Column(
        Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.tertiaryContainer, MaterialTheme.shapes.medium)
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Text(
            stringResource(R.string.plans_week_uneven, formatNumber(week.average!!.roundToInt()), formatNumber(week.target.roundToInt())),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onTertiaryContainer,
        )
        OutlinedButton(onClick = onEven, enabled = enabled) { Text(stringResource(R.string.plans_even_week)) }
        Text(
            stringResource(R.string.plans_even_week_note),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onTertiaryContainer,
        )
        if (week.listOutOfDate) {
            Text(
                stringResource(R.string.plans_list_out_of_date_days),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onTertiaryContainer,
            )
        }
    }
}

/**
 * One note for a running plan whose profile moved away from it since it was made, as the web says it: its target (a
 * change of activity, the newest weight, a correction of the real expenditure), its split on the custom diet, its diet
 * its number of meals a day or the kinds of the days of its week. It names each, and offers what takes them from today:
 * where the diet moved, the whole plan made again ("Ułóż dni od dziś od nowa", in the window that makes a plan again),
 * which takes the diet, the number of meals and the target together; otherwise "Przyjmij od dziś" for the target, the
 * split and the week and "Uzupełnij lub odejmij" for the number of meals, both where both moved. Each says beforehand what it does, and what it does to a
 * shopping list.
 */
@Composable
internal fun ProfileMovedNote(
    moved: ProfileMoved,
    listed: Boolean,
    enabled: Boolean,
    onRetarget: () -> Unit,
    onTakeMealCount: () -> Unit,
    onReroll: () -> Unit,
) {
    val said = MaterialTheme.typography.bodyMedium
    AppCard {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            moved.diet?.let { Text(stringResource(R.string.plans_moved_diet, dietTypeLabel(it.profileDiet), dietTypeLabel(it.planDiet)), style = said) }
            moved.mealCount?.let { Text(pluralStringResource(R.plurals.plans_moved_meals, it.profileCount, it.profileCount, it.planCount), style = said) }
            moved.target?.let { Text(stringResource(R.string.plans_target_moved, it.profileTarget, it.planTarget), style = said) }
            if (moved.split && moved.target == null) Text(stringResource(R.string.plans_moved_split), style = said)
            if (moved.week) Text(stringResource(R.string.plans_moved_week), style = said)
            if (moved.diet != null) {
                MovedAction(stringResource(R.string.plans_moved_reroll), stringResource(R.string.plans_moved_reroll_note), enabled, onReroll)
            } else {
                if (moved.target != null || moved.split || moved.week) {
                    val note = if (moved.week) R.string.plans_retarget_week_note else R.string.plans_retarget_note
                    MovedAction(stringResource(R.string.plans_retarget), stringResource(note), enabled, onRetarget)
                }
                if (moved.mealCount != null) {
                    MovedAction(stringResource(R.string.plans_take_count), stringResource(R.string.plans_take_count_note), enabled, onTakeMealCount)
                }
            }
            ListNote(listed, several = true)
        }
    }
}

/**
 * What of a running plan's profile moved since the plan was made: its target, its split, its diet, its number of meals,
 * the kinds of the days of its week.
 */
internal data class ProfileMoved(
    val target: TargetMoved?,
    val split: Boolean,
    val diet: DietMoved?,
    val mealCount: MealCountMoved?,
    val week: Boolean = false,
)

/** What takes a change of the profile into the plan from today, with what it does said under it. */
@Composable
private fun MovedAction(label: String, note: String, enabled: Boolean, onClick: () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        OutlinedButton(onClick = onClick, enabled = enabled) { Text(label) }
        Text(note, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/** A topping in the words of [words]: its food, its amount as shown and the kcal it brings. */
@Composable
private fun toppingWords(@StringRes words: Int, topping: MealTopping): String = stringResource(
    words,
    topping.line.name,
    amountLabel(topping.line.quantity, topping.line.unit, topping.line.grams),
    topping.nutrition.calories.roundToInt(),
)

/**
 * What the menu leaves of one food's packs it does not finish: the rests of its [packs] added up, and how many of them
 * leave more than a fifth. [toGive] are those opened by today that leave a spoonful or more and were not given to the
 * pantry yet: before the day a pack is opened, the pantry would hold what was not even bought. [given]: the pantry was
 * given some of them.
 */
internal data class FoodLeft(
    val name: String,
    val unit: String,
    val packSize: Double,
    val left: Int,
    val packs: Int,
    val much: Int,
    val toGive: List<OpenPack> = emptyList(),
    val given: Boolean = false,
)

/** The packs left of each food, in the order the server gives them: one line a food, its rests added up, as the web's page says them. */
internal fun foodsLeft(open: List<OpenPack>, today: String = LocalDate.now().toString()): List<FoodLeft> =
    open.groupBy { it.ingredientId }.values.map { packs ->
        val first = packs.first()
        FoodLeft(
            first.name,
            first.unit,
            first.packSize,
            packs.sumOf { it.left },
            packs.size,
            packs.count { it.wasted },
            toGive = packs.filter { it.forThePantry && !it.inPantry && it.date <= today },
            given = packs.any { it.inPantry },
        )
    }

/**
 * One food's line of the packs left: its one pack as it is, or its packs added up and of how many of them more than a
 * fifth is left; marked where any is.
 */
@Composable
internal fun FoodLeftLine(food: FoodLeft, onKeep: ((List<OpenPack>) -> Unit)? = null) {
    val left = amountLabel(food.left.toDouble(), food.unit)
    val size = amountLabel(food.packSize, food.unit)
    val packs = formatNumber(food.packs)
    val text = when {
        food.packs == 1 -> stringResource(if (food.much > 0) R.string.plans_packs_left_much else R.string.plans_packs_left, food.name, left, size)
        food.much == 0 -> stringResource(R.string.plans_packs_left_total, food.name, left, packs, size)
        food.much == food.packs -> stringResource(R.string.plans_packs_left_total_all_much, food.name, left, packs, size)
        else -> pluralStringResource(R.plurals.plans_packs_left_total_much, food.much, food.name, left, packs, size, formatNumber(food.much))
    }
    if (food.much > 0) Fact(text, color = MaterialTheme.colorScheme.tertiary) else Fact(text)
    // "Dodaj do spiżarni": what its packs leave goes into the pantry as fresh food, once, from the day a pack is opened.
    if (onKeep != null) {
        if (food.toGive.isEmpty()) {
            if (food.given) Fact(stringResource(R.string.plans_packs_in_pantry))
        } else {
            val giving = stringResource(R.string.plans_packs_keep_for, food.name, amountLabel(food.toGive.sumOf { it.left }.toDouble(), food.unit))
            NamedButton(stringResource(R.string.plans_packs_keep), giving, onClick = { onKeep(food.toGive) })
        }
    }
}

/** What the plan puts in the freezer, one item a food: each of its rests with the day it goes in, as the web's page says it. */
@Composable
internal fun IntoFreezerLine(frozen: List<FrozenRest>) {
    val join = ListFormatter.getInstance(LocalConfiguration.current.locales[0])
    val items = frozen.groupBy { it.ingredientId }.values.map { rests ->
        val said = rests.map { rest ->
            stringResource(R.string.plans_packs_into_freezer_rest, amountLabel(rest.amount.toDouble(), rest.unit), weekdayShort(rest.date))
        }
        stringResource(R.string.plans_packs_into_freezer_item, rests.first().name, join.format(said))
    }
    Fact(stringResource(R.string.plans_packs_into_freezer, items.joinToString("; ")))
}

/**
 * A rest of meat or fish the plan freezes, said where it goes in: in the portions the plan takes later, each with its
 * day, and the one for later, frozen apart; with "Dodaj do spiżarni" for that one from the day it is frozen (before it,
 * the pantry would hold what was not even bought), or that the pantry has it. The rest of a pack, or of what was bought
 * by weight. Under it, the size to split the one for later into where it is bigger than two days of the plan eat, and
 * the rules of freezing.
 */
@Composable
internal fun FreezeLine(rest: FrozenRest, onKeep: ((FrozenRest) -> Unit)?, today: String = LocalDate.now().toString()) {
    // Room above each line: the rules of freezing of the line before end with nothing under them once open.
    Column(Modifier.padding(top = 8.dp)) {
        val left = amountLabel(rest.left.toDouble(), rest.unit)
        val portions = rest.thawed.map { taken ->
            stringResource(R.string.plans_freeze_portion_on, amountLabel(taken.amount.toDouble(), rest.unit), weekdayShort(taken.date))
        } + listOfNotNull(stringResource(R.string.plans_freeze_portion_later, left).takeIf { rest.left > 0 })
        val list = ListFormatter.getInstance(LocalConfiguration.current.locales[0])
        val said = if (portions.size == 1) stringResource(if (rest.loose) R.string.plans_freeze_rest_loose else R.string.plans_freeze_rest, rest.name, portions.single())
        else stringResource(if (rest.loose) R.string.plans_freeze_portions_loose else R.string.plans_freeze_portions, rest.name, list.format(portions))
        Hint(said, MaterialTheme.colorScheme.onSurface)
        if (rest.left > 0) {
            if (rest.inPantry) {
                Hint(stringResource(R.string.plans_freeze_in_pantry))
            } else if (rest.date <= today) {
                val named = stringResource(R.string.plans_freeze_keep_for, rest.name, left)
                NamedButton(stringResource(R.string.plans_freeze_keep), named, onClick = { onKeep?.invoke(rest) }, enabled = onKeep != null)
            }
        }
        val portion = rest.portion?.takeIf { rest.left > it }
        FreezingTips(
            portionLine = portion?.let { stringResource(R.string.freezing_portion_plan, amountLabel(it.toDouble(), rest.unit)) },
            key = "${rest.ingredientId}:${rest.date}",
        )
    }
}
