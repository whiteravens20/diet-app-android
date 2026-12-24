// Copyright (C) 2026 White Ravens. AGPL-3.0-only with an additional term; see LICENSE and NOTICE.

package net.whiteravens.dietapp.ui.screens.diary

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.collapse
import androidx.compose.ui.semantics.expand
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import net.whiteravens.dietapp.R
import net.whiteravens.dietapp.data.remote.DiaryExportDto
import net.whiteravens.dietapp.data.remote.ExportEntryDto
import net.whiteravens.dietapp.domain.CsvDialect
import net.whiteravens.dietapp.domain.DIARY_DAYS_BACK
import net.whiteravens.dietapp.domain.csvOf
import net.whiteravens.dietapp.ui.common.mealTypeLabel
import net.whiteravens.dietapp.ui.common.numberIn
import net.whiteravens.dietapp.ui.components.AppCard
import net.whiteravens.dietapp.ui.components.AppIcons
import net.whiteravens.dietapp.ui.components.DateField
import net.whiteravens.dietapp.ui.components.Text
import net.whiteravens.dietapp.ui.components.title
import java.time.LocalDate
import net.whiteravens.dietapp.ui.components.FoldArrow
import net.whiteravens.dietapp.ui.components.FoldBody

/** The words of the diary's files in the app's language: the two headers, yes and no, a meal's name and an amount. */
data class DiaryFileWords(
    val entriesHeader: List<String>,
    val daysHeader: List<String>,
    val yes: String,
    val no: String,
    val meal: (String) -> String,
    val amount: (ExportEntryDto) -> String,
)

/** The entries of a span, a row each, as the web's file of entries holds them. */
fun entriesRows(file: DiaryExportDto, words: DiaryFileWords): List<List<Any?>> =
    listOf(words.entriesHeader) + file.entries.map { entry ->
        listOf(
            entry.date, words.meal(entry.mealType), entry.name, words.amount(entry), entry.calories, entry.protein, entry.fat,
            entry.carbs, entry.alcohol, if (entry.estimated) words.yes else words.no, if (entry.fromPlan) words.yes else words.no,
        )
    }

/** The days of a span, a row each: what they aimed at and ate, their water and weight. */
fun daysRows(file: DiaryExportDto, words: DiaryFileWords): List<List<Any?>> =
    listOf(words.daysHeader) + file.days.map { day ->
        listOf(day.date, day.target.calories, day.eaten.calories, day.eaten.protein, day.eaten.fat, day.eaten.carbs, day.waterMl, day.weightKg)
    }

/**
 * The diary of a span as two files a spreadsheet opens, folded under the week at first: two days (the last 30 at first,
 * at most as far back as the diary keeps) and a button for each file, which asks the system where to save it. Nothing
 * goes to another app.
 */
@Composable
fun DiaryFilesCard(profileId: String, viewModel: DiaryViewModel) {
    val today = LocalDate.now()
    val earliest = today.minusDays(DIARY_DAYS_BACK.toLong())
    var open by rememberSaveable { mutableStateOf(false) }
    var from by rememberSaveable { mutableStateOf(today.minusDays(29).toString()) }
    var to by rememberSaveable { mutableStateOf(today.toString()) }
    var failed by rememberSaveable { mutableStateOf(false) }
    var asked by rememberSaveable { mutableStateOf<String?>(null) }
    val context = LocalContext.current
    val resources = LocalResources.current
    val scope = rememberCoroutineScope()
    val locale = LocalConfiguration.current.locales[0]
    val dialect = CsvDialect.of(locale.language)
    val first = LocalDate.parse(from)
    val last = LocalDate.parse(to)
    val fits = !first.isBefore(earliest) && !last.isAfter(today) && !first.isAfter(last)
    val words = DiaryFileWords(
        entriesHeader = listOf(
            stringResource(R.string.diary_files_date), stringResource(R.string.diary_files_meal), stringResource(R.string.diary_files_name),
            stringResource(R.string.diary_files_amount), stringResource(R.string.diary_files_kcal), stringResource(R.string.diary_files_protein),
            stringResource(R.string.diary_files_fat), stringResource(R.string.diary_files_carbs), stringResource(R.string.diary_files_alcohol),
            stringResource(R.string.diary_files_estimated), stringResource(R.string.diary_files_from_plan),
        ),
        daysHeader = listOf(
            stringResource(R.string.diary_files_date), stringResource(R.string.diary_files_target), stringResource(R.string.diary_files_kcal),
            stringResource(R.string.diary_files_protein), stringResource(R.string.diary_files_fat), stringResource(R.string.diary_files_carbs),
            stringResource(R.string.diary_files_water), stringResource(R.string.diary_files_weight),
        ),
        yes = stringResource(R.string.diary_files_yes),
        no = stringResource(R.string.diary_files_no),
        meal = mealNames(),
        amount = { entry ->
            val quantity = entry.quantity
            val unit = entry.unit
            if (quantity == null || unit == null) {
                // Servings as the diary says them: whole ones in the language's forms, a part of one to the hundredth.
                val rounded = Math.round((entry.servings ?: 1.0) * 100) / 100.0
                if (rounded % 1.0 == 0.0) {
                    resources.getQuantityString(R.plurals.diary_servings, rounded.toInt(), rounded.toInt())
                } else {
                    resources.getString(R.string.diary_servings_part, numberIn(locale, rounded, 2))
                }
            } else {
                "${numberIn(locale, quantity, 2)}\u00A0$unit"
            }
        },
    )
    val save = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/csv")) { uri ->
        val which = asked
        asked = null
        if (uri == null || which == null) return@rememberLauncherForActivityResult
        scope.launch {
            failed = !viewModel.saveFile(uri, context.contentResolver, profileId, first, last) { file ->
                csvOf(if (which == "entries") entriesRows(file, words) else daysRows(file, words), dialect)
            }
        }
    }
    val entriesName = stringResource(R.string.diary_files_entries_name)
    val daysName = stringResource(R.string.diary_files_days_name)
    AppCard {
        Row(
            Modifier
                .fillMaxWidth()
                .clickable(role = Role.Button) { open = !open }
                .semantics { if (open) collapse { open = false; true } else expand { open = true; true } }
                .padding(vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(stringResource(R.string.diary_files_title), style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
            FoldArrow(open)
        }
        FoldBody(open) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(stringResource(R.string.diary_files_hint), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                DateField(stringResource(R.string.diary_files_from), first, onPick = { from = it.toString() }, years = earliest.year..today.year, latest = today)
                DateField(stringResource(R.string.diary_files_to), last, onPick = { to = it.toString() }, years = earliest.year..today.year, latest = today)
                if (!fits) Text(stringResource(R.string.diary_files_wrong_span, DIARY_DAYS_BACK), color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = { asked = "entries"; save.launch("$entriesName-${from}_$to.csv") }, enabled = fits, shape = MaterialTheme.shapes.medium) {
                        Text(stringResource(R.string.diary_files_entries))
                    }
                    OutlinedButton(onClick = { asked = "days"; save.launch("$daysName-${from}_$to.csv") }, enabled = fits, shape = MaterialTheme.shapes.medium) {
                        Text(stringResource(R.string.diary_files_days))
                    }
                }
                if (failed) Text(stringResource(R.string.diary_files_failed), color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
            }
        }
    }
}

/** The name of each meal in the app's language, for a file. */
@Composable
private fun mealNames(): (String) -> String {
    val names = listOf("breakfast", "second_breakfast", "lunch", "snack", "dinner").associateWith { mealTypeLabel(it) }
    return { slot -> names[slot] ?: slot }
}
