// Copyright (C) 2026 White Ravens. AGPL-3.0-only with an additional term; see LICENSE and NOTICE.

package net.whiteravens.dietapp

import org.junit.Assert.assertEquals
import org.junit.Test
import java.io.File

/**
 * What a screen reader needs to be told and nobody who sees the screen would miss: that a title is one, that something
 * is pressed, that something new came. Read from the sources, so that a screen written later says it too.
 */
class ScreenReaderTest {
    private val sources = File("src/main/java").walkTopDown().filter { it.extension == "kt" }

    /** The arguments of each call [name] finds in [code], up to the parenthesis that closes it. */
    private fun calls(code: String, name: Regex): List<String> = name.findAll(code).map { call ->
        val from = call.range.last + 1
        var at = from
        var depth = 1
        while (at < code.length && depth > 0) {
            when (code[at]) {
                '(' -> depth++
                ')' -> depth--
            }
            at++
        }
        code.substring(from, at - 1)
    }.toList()

    private val text = Regex("""(?<![\w.])Text\(""")
    private val inATitlesStyle = Regex("""typography\.(title(Small|Medium|Large)|headline\w+)\b""")

    /** What the texts that are set as titles and are none say, by the file they stand in: figures, and the names in a row read and pressed as one. */
    private val noTitles = setOf(
        "MacroRing.kt" to "\"\${nutrition.calories.roundToInt()}\"",
        "WaterCard.kt" to "shown.target",
        "PlanOverviewCard.kt" to "figure.value",
        "DiaryScreen.kt" to "figure",
        "PlanDetailScreen.kt" to "figure",
        "PlanDetailScreen.kt" to "value",
        "PlanDetailScreen.kt" to "mealName(meal)",
        "SplitCalculator.kt" to "amounts",
        "ProfileFields.kt" to "kcal(c.maintenance)",
        "ProfileFields.kt" to "kcal(c.bmr)",
        "ProfileFields.kt" to "kcal(c.dailyTarget)",
        "AccountScreen.kt" to "user.displayName",
        "PlanDetailScreen.kt" to "formatDayDate(day.date)",
        "PlanDetailScreen.kt" to "name",
        "ProfileFields.kt" to "value",
        // What a week and a day's change come to, set large as a figure is.
        "WeekSummaryCard.kt" to "stringResource(R.string.week_eaten",
        "DaySettingsDialog.kt" to "if (now == then) stringResource(R.string.plans_settings_target_same",
        // What folds more of a form is a button by its name.
        "NewPlanScreen.kt" to "stringResource(R.string.plans_advanced_toggle)",
        "RecipeFiltersDialog.kt" to "if (narrower > 0) pluralStringResource(R.plurals.recipes_more_filters_on",
        "PlanDetailScreen.kt" to "stringResource(R.string.plans_facts)",
        "DashboardScreen.kt" to "label",
        // The title of a card that folds is marked on the row that folds it.
        "WeekSummaryCard.kt" to "title",
        "DiaryFiles.kt" to "stringResource(R.string.diary_files_title)",
        "ProfileFormScreen.kt" to "stringResource(section.title)",
    )

    /** The texts of [code] set as titles that nothing marks as ones, each as `name: what it says`. */
    private fun unmarkedTitles(name: String, code: String): List<String> = calls(code, text)
        .filter { inATitlesStyle.containsMatchIn(it) && ".title()" !in it }
        .map { it.trim().substringBefore(",").trim() }
        .filterNot { says -> noTitles.any { (file, begins) -> file == name && (says == begins || says.startsWith("$begins.") || says.startsWith("$begins?.")) } }
        .map { "$name: $it" }

    @Test
    fun `every title is a heading, by which a screen reader goes from one to the next`() {
        assertEquals(emptyList<String>(), sources.flatMap { unmarkedTitles(it.name, it.readText()) }.toList())
    }

    @Test
    fun `finds a title nothing marks, over lines as in one`() {
        assertEquals(listOf("A.kt: \"Water\""), unmarkedTitles("A.kt", "Text(\"Water\", style = MaterialTheme.typography.titleMedium)"))
        assertEquals(
            listOf("A.kt: stringResource(R.string.water)"),
            unmarkedTitles("A.kt", "Text(\n    stringResource(R.string.water),\n    style = MaterialTheme.typography.titleLarge,\n    modifier = Modifier.padding(4.dp),\n)"),
        )
        assertEquals(emptyList<String>(), unmarkedTitles("A.kt", "Text(\"Water\", style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(4.dp).title())"))
        assertEquals(emptyList<String>(), unmarkedTitles("A.kt", "Text(\"Water\", style = MaterialTheme.typography.bodyMedium)"))
        // A figure of one file is no pass for another's title.
        assertEquals(listOf("A.kt: figure"), unmarkedTitles("A.kt", "Text(figure, style = MaterialTheme.typography.titleMedium)"))
    }

    private val press = Regex("""\.clickable\(""")
    private val pressWithNothingSaid = Regex("""\.clickable\s*\{""")

    /** How many presses of [code] do not say what is pressed. */
    private fun unnamedPresses(code: String): Int = calls(code, press).count { "role = " !in it } + pressWithNothingSaid.findAll(code).count()

    @Test
    fun `everything pressed is said to be a button`() {
        assertEquals(emptyMap<String, Int>(), sources.associate { it.name to unnamedPresses(it.readText()) }.filterValues { it > 0 })
    }

    @Test
    fun `finds a press that does not say what it is`() {
        assertEquals(2, unnamedPresses("Row(Modifier.clickable { open() })\nRow(Modifier.clickable(enabled = on, onClick = open))"))
        assertEquals(0, unnamedPresses("Row(Modifier.clickable(role = Role.Button) { open() })\nRow(Modifier.clickable(\n    enabled = on,\n    role = Role.Button,\n    onClick = open,\n))"))
    }

    private val slider = Regex("""(?<![\w.])(Range)?Slider\(""")

    /** By itself a slider is read as a share of its length, of nothing named. */
    @Test
    fun `every slider is read by its name and its amount`() {
        val unnamed = sources.associate { file -> file.name to calls(file.readText(), slider).count { "contentDescription = " !in it || "stateDescription = " !in it } }
        assertEquals(emptyMap<String, Int>(), unnamed.filterValues { it > 0 })
    }

    private val liveRegion = Regex("""\bliveRegion\s*=""")

    /** A region marked as live is not said as it comes, nor as a text in it changes: `saidByItself` says why, and has it said. */
    @Test
    fun `what is to be said by itself is said by the one way that has it said`() {
        val past = sources.filter { it.name != "SaidByItself.kt" && liveRegion.containsMatchIn(it.readText()) }.map { it.name }.toList()
        assertEquals(emptyList<String>(), past)
    }
}
