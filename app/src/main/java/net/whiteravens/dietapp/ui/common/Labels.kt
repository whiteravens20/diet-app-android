// Copyright (C) 2026 White Ravens. AGPL-3.0-only with an additional term; see LICENSE and NOTICE.

package net.whiteravens.dietapp.ui.common

import android.content.res.Resources
import android.icu.text.DateFormat
import android.icu.text.DateIntervalFormat
import android.icu.text.DateTimePatternGenerator
import android.icu.text.ListFormatter
import android.icu.util.DateInterval
import android.icu.util.TimeZone
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonPrimitive
import net.whiteravens.dietapp.R
import net.whiteravens.dietapp.data.remote.ApiException
import net.whiteravens.dietapp.domain.NotificationAbout
import net.whiteravens.dietapp.domain.OLDER_FASTEST_PACE_KG
import net.whiteravens.dietapp.domain.ProteinPerKg
import net.whiteravens.dietapp.domain.TargetNote
import java.io.IOException
import java.text.DecimalFormat
import java.text.FieldPosition
import java.text.NumberFormat
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.util.Locale
import kotlin.math.roundToInt
import net.whiteravens.dietapp.domain.ThawAhead
import net.whiteravens.dietapp.domain.ThawFood
import net.whiteravens.dietapp.ui.screens.profiles.WeightUnit

/**
 * Wire-code → localized-label mapping, mirroring the web's `enums.*` message
 * namespace. Unknown codes (a value added on the platform later) fall back to
 * a humanised form of the code itself, so nothing ever renders blank.
 */

private fun humanise(code: String) =
    code.replace('_', ' ').replaceFirstChar { it.titlecase(Locale.getDefault()) }

@Composable
fun dietTypeLabel(code: String): String = when (code) {
    "balanced" -> stringResource(R.string.diet_balanced)
    "high_protein" -> stringResource(R.string.diet_high_protein)
    "low_carb" -> stringResource(R.string.diet_low_carb)
    "vegetarian" -> stringResource(R.string.diet_vegetarian)
    "vegan" -> stringResource(R.string.diet_vegan)
    "keto" -> stringResource(R.string.diet_keto)
    "mediterranean" -> stringResource(R.string.diet_mediterranean)
    "custom" -> stringResource(R.string.diet_custom)
    else -> humanise(code)
}

/** A kind of protein by name, as the limits on one kind in a day and in seven days name it. */
@Composable
fun proteinKindLabel(code: String): String = when (code) {
    "chicken" -> stringResource(R.string.protein_kind_chicken)
    "turkey" -> stringResource(R.string.protein_kind_turkey)
    "beef" -> stringResource(R.string.protein_kind_beef)
    "pork" -> stringResource(R.string.protein_kind_pork)
    "fish" -> stringResource(R.string.protein_kind_fish)
    "seafood" -> stringResource(R.string.protein_kind_seafood)
    "eggs" -> stringResource(R.string.protein_kind_eggs)
    "dairy" -> stringResource(R.string.protein_kind_dairy)
    "legumes" -> stringResource(R.string.protein_kind_legumes)
    else -> humanise(code)
}

@Composable
fun mealTypeLabel(code: String): String = when (code) {
    "breakfast" -> stringResource(R.string.meal_breakfast)
    "second_breakfast" -> stringResource(R.string.meal_second_breakfast)
    "lunch" -> stringResource(R.string.meal_lunch)
    "snack" -> stringResource(R.string.meal_snack)
    "dinner" -> stringResource(R.string.meal_dinner)
    else -> humanise(code)
}

@Composable
fun categoryLabel(code: String): String = when (code) {
    "vegetables" -> stringResource(R.string.category_vegetables)
    "fruits" -> stringResource(R.string.category_fruits)
    "dairy" -> stringResource(R.string.category_dairy)
    "meat" -> stringResource(R.string.category_meat)
    "fish" -> stringResource(R.string.category_fish)
    "grains" -> stringResource(R.string.category_grains)
    "legumes" -> stringResource(R.string.category_legumes)
    "nuts_seeds" -> stringResource(R.string.category_nuts_seeds)
    "fats_oils" -> stringResource(R.string.category_fats_oils)
    "spices" -> stringResource(R.string.category_spices)
    "pantry" -> stringResource(R.string.category_pantry)
    "beverages" -> stringResource(R.string.category_beverages)
    "other" -> stringResource(R.string.category_other)
    else -> humanise(code)
}

@Composable
fun activityLevelLabel(code: String): String = when (code) {
    "sedentary" -> stringResource(R.string.activity_sedentary)
    "light" -> stringResource(R.string.activity_light)
    "moderate" -> stringResource(R.string.activity_moderate)
    "active" -> stringResource(R.string.activity_active)
    "very_active" -> stringResource(R.string.activity_very_active)
    else -> humanise(code)
}

@Composable
fun sexLabel(code: String?): String = when (code) {
    "male" -> stringResource(R.string.sex_male)
    "female" -> stringResource(R.string.sex_female)
    "non_binary" -> stringResource(R.string.sex_non_binary)
    null -> stringResource(R.string.profile_prefer_not_to_say)
    else -> humanise(code)
}

@Composable
fun allergenLabel(code: String): String = when (code) {
    "gluten" -> stringResource(R.string.allergen_gluten)
    "dairy" -> stringResource(R.string.allergen_dairy)
    "eggs" -> stringResource(R.string.allergen_eggs)
    "nuts" -> stringResource(R.string.allergen_nuts)
    "peanuts" -> stringResource(R.string.allergen_peanuts)
    "soy" -> stringResource(R.string.allergen_soy)
    "fish" -> stringResource(R.string.allergen_fish)
    "shellfish" -> stringResource(R.string.allergen_shellfish)
    "sesame" -> stringResource(R.string.allergen_sesame)
    "celery" -> stringResource(R.string.allergen_celery)
    "mustard" -> stringResource(R.string.allergen_mustard)
    else -> humanise(code)
}

@Composable
fun cuisineLabel(code: String): String = when (code) {
    "polish" -> stringResource(R.string.cuisine_polish)
    "italian" -> stringResource(R.string.cuisine_italian)
    "greek" -> stringResource(R.string.cuisine_greek)
    "asian" -> stringResource(R.string.cuisine_asian)
    "mediterranean" -> stringResource(R.string.cuisine_mediterranean)
    "middle_eastern" -> stringResource(R.string.cuisine_middle_eastern)
    "mexican" -> stringResource(R.string.cuisine_mexican)
    "american" -> stringResource(R.string.cuisine_american)
    "indian" -> stringResource(R.string.cuisine_indian)
    else -> humanise(code)
}

@Composable
fun reminderCadenceLabel(code: String): String = when (code) {
    "off" -> stringResource(R.string.profile_reminder_off)
    "daily" -> stringResource(R.string.profile_reminder_daily)
    "weekly" -> stringResource(R.string.profile_reminder_weekly)
    else -> humanise(code)
}

@Composable
fun difficultyLabel(code: String): String = when (code) {
    "easy" -> stringResource(R.string.difficulty_easy)
    "medium" -> stringResource(R.string.difficulty_medium)
    "hard" -> stringResource(R.string.difficulty_hard)
    else -> humanise(code)
}

/**
 * What a person is shown for a failure, worded as the web application words it. A request held up
 * says for how long, where the server said and its refusal has no words of its own for it; a refusal
 * is said in the API's own words for its code, in the language of the app's texts
 * (contract/errors.json, written into resources by the build); a code this version has no words for
 * is shown as the API put it, which is English but says something; an answer that is not the API's
 * own, such as a proxy's page, is named as that; no answer at all is a connection that failed.
 */
@Composable
fun errorMessage(error: Throwable): String = when (error) {
    is ApiException -> refusalText(error)
    is IOException -> stringResource(R.string.error_network)
    else -> stringResource(R.string.error_generic)
}

/**
 * Refusals whose own words say what to do better than a count of minutes would: a wait of up to a
 * day, and a mail that is on its way.
 */
private val SAYS_ITS_OWN_WAIT = setOf(
    "TOO_MANY_SIGN_UPS",
    "VERIFICATION_SENT_RECENTLY",
    "VERIFICATION_DAILY_LIMIT",
    "EMAIL_CHANGE_DAILY_LIMIT",
)

/** How long a refusal asks to wait, in seconds, to be said as a wait; null where it names none, or says it in its own words. */
internal fun heldUpSeconds(error: ApiException): Int? =
    error.retryAfterSeconds?.takeIf { error.statusCode == 429 && it > 0 && error.code !in SAYS_ITS_OWN_WAIT }

@Composable
private fun refusalText(error: ApiException): String {
    val wait = heldUpSeconds(error)
    if (wait != null) {
        if (wait <= 90) return pluralStringResource(R.plurals.error_held_up_seconds, wait, wait)
        val minutes = (wait + 59) / 60
        return pluralStringResource(R.plurals.error_held_up_minutes, minutes, minutes)
    }
    unfilledMeal(error)?.let { return it }
    ERROR_TEXTS[error.code]?.let { return stringResource(it) }
    if (error.code.startsWith(ApiException.NOT_THE_API)) return stringResource(R.string.error_not_the_api, error.statusCode)
    return error.message.ifBlank { stringResource(R.string.error_generic) }
}

// ── Value formatting ─────────────────────────────────────────────────────────

/** A number in the language of the app's texts, to at most [fractionDigits] decimals, nothing between its thousands: `2150`, `0,25`. */
@Composable
fun formatNumber(value: Number, fractionDigits: Int = 0): String = numberIn(LocalConfiguration.current.locales[0], value, fractionDigits)

/** A part of one as the language writes a share of a hundred: `45%`, `45 %`. */
@Composable
fun formatPercent(part: Double): String = percentIn(LocalConfiguration.current.locales[0], part)

/** A whole number that always says which way it goes: `+120`, `−80`, `+0`. */
@Composable
fun formatSigned(value: Double): String = signedIn(LocalConfiguration.current.locales[0], value)

/** [formatNumber] in [locale]. */
internal fun numberIn(locale: Locale, value: Number, fractionDigits: Int = 0): String =
    minus(NumberFormat.getNumberInstance(locale).apply { isGroupingUsed = false; maximumFractionDigits = fractionDigits }.format(value))

/** [formatPercent] in [locale]. */
internal fun percentIn(locale: Locale, part: Double): String =
    minus(NumberFormat.getPercentInstance(locale).apply { isGroupingUsed = false; maximumFractionDigits = 0 }.format(part))

/** [formatSigned] in [locale]. */
internal fun signedIn(locale: Locale, value: Double): String =
    minus((NumberFormat.getIntegerInstance(locale) as DecimalFormat).apply { isGroupingUsed = false; positivePrefix = "+" }.format(value.roundToInt()))

/** A negative number with the minus sign, as print sets it, where the number formats write a hyphen: `−2`, not `-2`. */
private fun minus(text: String): String = text.replaceFirst('-', '\u2212')

/** Several things named one after another, as the language joins them: `rice, oats and tofu`. */
@Composable
fun formatList(items: List<String>): String = ListFormatter.getInstance(LocalConfiguration.current.locales[0]).format(items)

/** A weight kept in kilograms, in [unit] (`kg` or `lb`) to at most [fractionDigits] decimals: `64.5 kg`. */
@Composable
fun weightLabel(kg: Double, unit: String, fractionDigits: Int = 1): String =
    "${formatNumber(if (unit == "lb") kg / KG_PER_LB else kg, fractionDigits)}\u00A0$unit"

/** One pound in kilograms, as the pound is defined. */
private const val KG_PER_LB = 0.45359237

/** A [date] with the number of its day held to its month, `12 Jul`, `Jul 12`, so that no line breaks between the two. */
internal fun heldDay(date: String): String = date.replace(DAY_AND_MONTH, "$1\u00A0")

/** The space between the two, whichever of them the language puts first; not the one before a year. */
private val DAY_AND_MONTH = Regex("""([\d\p{L}]\.?) (?=\p{L}|\d{1,2}(?!\d))""")

/** `2026-07-12` → `12 Jul 2026` in the device locale. */
fun formatDate(iso: String): String =
    heldDay(LocalDate.parse(iso).format(DateTimeFormatter.ofPattern("d MMM yyyy", Locale.getDefault())))

/** The days from [from] to [to] (yyyy-MM-dd) as one span, the way the language writes one: `15–21 Oct 2026`. */
@Composable
fun formatDates(from: String, to: String): String {
    val format = DateIntervalFormat.getInstance(DateFormat.YEAR_ABBR_MONTH_DAY, LocalConfiguration.current.locales[0])
    format.timeZone = TimeZone.GMT_ZONE
    fun midnight(day: String) = LocalDate.parse(day).atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
    return heldDay(format.format(DateInterval(midnight(from), midnight(to)), StringBuffer(), FieldPosition(0)).toString())
}

/** `2026-07-12` → `12 Jul` in the device locale. */
fun formatDayMonth(iso: String): String =
    heldDay(LocalDate.parse(iso).format(DateTimeFormatter.ofPattern("d MMM", Locale.getDefault())))

/** `2026-07-12` → `Sun, 12 Jul` in the device locale. */
fun formatDayDate(iso: String): String =
    heldDay(LocalDate.parse(iso).format(DateTimeFormatter.ofPattern("EEE, d MMM", Locale.getDefault())))

/** When what a screen shows was read, for its offline banner: `14:03` today, `12 Jul, 14:03` on another day. */
fun formatSyncedAt(epochMillis: Long, today: LocalDate = LocalDate.now()): String {
    val at = Instant.ofEpochMilli(epochMillis).atZone(ZoneId.systemDefault())
    val pattern = if (at.toLocalDate() == today) "HH:mm" else "d MMM, HH:mm"
    return heldDay(at.format(DateTimeFormatter.ofPattern(pattern, Locale.getDefault())))
}

/** A moment in the phone's time zone, as the language of the app's texts writes a day and an hour: `17 Oct 2026, 10:42`. */
@Composable
fun formatMoment(at: Instant): String =
    heldDay(
        DateTimeFormatter.ofLocalizedDateTime(FormatStyle.MEDIUM, FormatStyle.SHORT)
            .withLocale(LocalConfiguration.current.locales[0])
            .format(at.atZone(ZoneId.systemDefault())),
    )

/** An hour of the day as the language of the app's texts writes it on a clock: `21:00`, `9:00 PM`. */
@Composable
fun formatHour(hour: Int): String =
    DateTimeFormatter.ofLocalizedTime(FormatStyle.SHORT)
        .withLocale(LocalConfiguration.current.locales[0])
        .format(LocalTime.of(hour, 0))

/**
 * An amount as the server rounds it and names its unit: `120 g`, `2 slices`, `0.5 pieces`; with
 * what it weighs beside it where it is in pieces of some kind and [grams] says: `2 pieces (110 g)`.
 */
@Composable
fun amountLabel(quantity: Double, unit: String, grams: Double? = null): String {
    val shown = countedLabel(quantity, unit)
    return if (grams == null || grams <= 0.0 || unit == "g" || unit == "ml") shown
    else stringResource(R.string.amount_with_grams, shown, stringResource(R.string.amount_g, formatNumber(grams, 0)))
}

@Composable
private fun countedLabel(quantity: Double, unit: String): String {
    val locale = LocalConfiguration.current.locales[0]
    val number = NumberFormat.getNumberInstance(locale).apply { isGroupingUsed = false; maximumFractionDigits = 2 }.format(quantity)
    return when (unit) {
        "g" -> stringResource(R.string.amount_g, number)
        "ml" -> stringResource(R.string.amount_ml, number)
        "tsp" -> {
            val (shown, form) = teaspoons(quantity)
            when (form) {
                SpoonForm.PART -> stringResource(R.string.amount_tsp_part, shown)
                SpoonForm.MIXED -> stringResource(R.string.amount_tsp_mixed, shown)
                SpoonForm.WHOLE -> pluralStringResource(R.plurals.amount_tsp, quantity.toInt(), shown)
            }
        }
        "pinch" -> pluralStringResource(R.plurals.amount_pinch, quantity.toInt(), number)
        else -> {
            val (counted, part) = when (unit) {
                "slice" -> R.plurals.amount_slice to R.string.amount_part_slice
                "clove" -> R.plurals.amount_clove to R.string.amount_part_clove
                "handful" -> R.plurals.amount_handful to R.string.amount_part_handful
                else -> R.plurals.amount_piece to R.string.amount_part_piece
            }
            // A part of a piece takes the form the language gives a fraction ("1,5 ząbka", as the web writes it); whole
            // ones are counted in the language's own forms.
            if (quantity % 1.0 == 0.0) pluralStringResource(counted, quantity.toInt(), number)
            else stringResource(part, number)
        }
    }
}

/** Which form of the noun follows a number of teaspoons: a part of one, a whole one and a part, or whole ones counted. */
internal enum class SpoonForm { PART, MIXED, WHOLE }

/** A number of teaspoons as a cook writes it, ¼, ½, 1½, 2, and the form of the noun after it. */
internal fun teaspoons(quantity: Double): Pair<String, SpoonForm> {
    val whole = kotlin.math.floor(quantity).toInt()
    val part = quantity - whole
    val fraction = when {
        part >= 0.75 -> "¾"
        part >= 0.5 -> "½"
        part >= 0.25 -> "¼"
        else -> ""
    }
    return when {
        fraction.isEmpty() -> whole.toString() to SpoonForm.WHOLE
        whole == 0 -> fraction to SpoonForm.PART
        else -> "$whole$fraction" to SpoonForm.MIXED
    }
}

/** What a unit is called beside a number somebody types: `g`, `ml`, `pieces`, `slices`. */
@Composable
fun unitName(unit: String): String = when (unit) {
    "g", "ml" -> unit
    "slice" -> stringResource(R.string.unit_name_slice)
    "clove" -> stringResource(R.string.unit_name_clove)
    "handful" -> stringResource(R.string.unit_name_handful)
    "tsp" -> stringResource(R.string.unit_name_tsp)
    "pinch" -> stringResource(R.string.unit_name_pinch)
    else -> stringResource(R.string.unit_name_piece)
}

/** A weight in the account's unit, as the paces to choose from say it: kilograms to the hundredth, pounds, where none is round, to the tenth. */
@Composable
internal fun weightAmount(kg: Double, unit: WeightUnit): String = weightIn(LocalConfiguration.current.locales[0], kg, unit)

/** [weightAmount] in [locale]. */
internal fun weightIn(locale: Locale, kg: Double, unit: WeightUnit): String =
    if (unit == WeightUnit.LB) "${numberIn(locale, unit.shown(kg), 1)}\u00A0lb" else "${numberIn(locale, kg, 2)}\u00A0kg"

/** What a note of the calorie target says, as the web application's profile summary says it; a weight in [unit]. */
@Composable
fun noteText(note: TargetNote, unit: WeightUnit = WeightUnit.KG): String = when (note) {
    TargetNote.GoalHeld -> stringResource(R.string.target_note_goal_held)
    TargetNote.Minor -> stringResource(R.string.target_note_minor)
    TargetNote.Underweight -> stringResource(R.string.target_note_underweight)
    is TargetNote.MaintenanceUnderFloor ->
        stringResource(R.string.target_note_maintenance_under_floor, note.floor.roundToInt())
    is TargetNote.SafetyFloorApplied ->
        stringResource(R.string.target_note_safety_floor_applied, note.floor.roundToInt(), note.deficit.roundToInt())
    is TargetNote.DeficitCapped ->
        stringResource(
            R.string.target_note_deficit_capped,
            note.requested.roundToInt(),
            note.deficit.roundToInt(),
            weightAmount(note.weeklyLossKg, unit),
            weightAmount(note.countedKg, unit),
        )
    TargetNote.Older -> stringResource(R.string.target_note_older)
    is TargetNote.PaceHeldForAge ->
        stringResource(R.string.target_note_pace_held_for_age, weightAmount(note.chosenKg, unit), weightAmount(OLDER_FASTEST_PACE_KG, unit))
    is TargetNote.CorrectionHeld -> stringResource(R.string.target_note_correction_held, note.target.roundToInt())
    is TargetNote.Protein ->
        stringResource(
            when {
                note.held.lifted && note.held.onRealWeight -> R.string.target_note_protein_lifted_own
                note.held.lifted -> R.string.target_note_protein_lifted_reference
                note.held.onRealWeight -> R.string.target_note_protein_cut_own
                else -> R.string.target_note_protein_cut_reference
            },
            note.held.grams,
            numberIn(LocalConfiguration.current.locales[0], note.held.perKg, 2),
        )
    is TargetNote.GramsProteinOutside -> {
        val locale = LocalConfiguration.current.locales[0]
        stringResource(
            if (note.over) R.string.target_note_grams_protein_over else R.string.target_note_grams_protein_under,
            numberIn(locale, note.perKg, 2),
            numberIn(locale, if (note.over) ProteinPerKg.MOST else ProteinPerKg.LEAST, 1),
        )
    }
    is TargetNote.BelowFloor -> stringResource(R.string.target_note_below_floor, note.floor.roundToInt())
    is TargetNote.BelowBmr -> stringResource(R.string.target_note_below_bmr, note.bmr.roundToInt())
    TargetNote.LowTarget -> stringResource(R.string.target_note_low_target)
    TargetNote.Help -> stringResource(R.string.target_note_help)
}

/**
 * A plan that could not be made names the meal no recipe was left for (`NO_ELIGIBLE_RECIPE` with its
 * `details`), and tells a catalogue without one from a profile that rules out what there is.
 */
@Composable
private fun unfilledMeal(error: ApiException): String? {
    if (error.code != "NO_ELIGIBLE_RECIPE") return null
    val details = error.details ?: return null
    val slot = details["slot"]?.jsonPrimitive?.contentOrNull ?: return null
    val diet = details["dietType"]?.jsonPrimitive?.contentOrNull ?: return null
    val ruledOut = details["ruledOut"]?.jsonPrimitive?.intOrNull ?: return null
    val meal = mealTypeLabel(slot)
    val dietName = dietTypeLabel(diet)
    // A breakfast held to dishes without meat or fish, or to sweet ones: turning that off would help, which the text says.
    val meatless = details["meatless"]?.jsonPrimitive?.booleanOrNull == true
    val sweet = details["sweet"]?.jsonPrimitive?.booleanOrNull == true
    return when {
        sweet && ruledOut > 0 -> stringResource(R.string.plans_no_sweet_left, dietName)
        sweet -> stringResource(R.string.plans_no_sweet_in_catalogue, dietName)
        meatless && ruledOut > 0 -> stringResource(R.string.plans_no_meatless_left, dietName)
        meatless -> stringResource(R.string.plans_no_meatless_in_catalogue, dietName)
        ruledOut > 0 -> pluralStringResource(R.plurals.plans_no_recipe_left, ruledOut, ruledOut, meal, dietName)
        // Fewer meals a day help only with a meal that the shortest day does not have.
        slot !in SHORTEST_DAY -> stringResource(R.string.plans_no_recipe_in_catalogue_fewer, meal, dietName)
        else -> stringResource(R.string.plans_no_recipe_in_catalogue, meal, dietName)
    }
}

/** The meals of a day of two meals, the fewest a plan has. */
private val SHORTEST_DAY = setOf("breakfast", "dinner")

/** Where a value goes in a line, to be set apart in it: no text holds it. */
const val MARK = "\u0000"

/** [line], made with [MARK] in the place of [value], with [value] set apart in it. */
fun emphasized(line: String, value: String): AnnotatedString {
    val (head, tail) = line.split(MARK, limit = 2).let { it[0] to it.getOrElse(1) { "" } }
    return buildAnnotatedString {
        append(head)
        withStyle(SpanStyle(fontWeight = FontWeight.SemiBold)) { append(value) }
        append(tail)
    }
}

/** The text of each reason the API gives for the engine standing in where a model was asked (`AiFallbackReason`). */
internal val FALLBACK_TEXTS: Map<String, Int> = mapOf(
    "quota_exhausted" to R.string.ai_fallback_quota_exhausted,
    "instance_quota_exhausted" to R.string.ai_fallback_instance_quota_exhausted,
    "new_accounts_quota_exhausted" to R.string.ai_fallback_new_accounts_quota_exhausted,
    "not_permitted" to R.string.ai_fallback_not_permitted,
    "no_provider" to R.string.ai_fallback_no_provider,
    "all_providers_failed" to R.string.ai_fallback_all_providers_failed,
    "data_policy_refused" to R.string.ai_fallback_data_policy_refused,
    "instance_data_policy_refused" to R.string.ai_fallback_instance_data_policy_refused,
    "key_refused" to R.string.ai_fallback_key_refused,
    "no_credits" to R.string.ai_fallback_no_credits,
    "request_refused" to R.string.ai_fallback_request_refused,
    "instance_provider_refused" to R.string.ai_fallback_instance_provider_refused,
    "no_retention_busy" to R.string.ai_fallback_no_retention_busy,
    "provider_busy" to R.string.ai_fallback_provider_busy,
    "provider_timeout" to R.string.ai_fallback_provider_timeout,
    "key_unreadable" to R.string.ai_fallback_key_unreadable,
    "invalid_output" to R.string.ai_fallback_invalid_output,
)

/** Why the engine stood in where a model was asked; null for a reason this version does not know. */
@Composable
fun fallbackText(reason: String): String? = FALLBACK_TEXTS[reason]?.let { stringResource(it) }

/** What a notification says, in the words of the web application. */
@Composable
fun notificationText(about: NotificationAbout): String = notificationText(LocalResources.current, about)

/** [notificationText] where there is no composition: the phone's notification of it says the same. */
fun notificationText(resources: Resources, about: NotificationAbout): String = when (about) {
    is NotificationAbout.WeightReminder -> about.daysSinceLastEntry
        ?.let { days -> resources.getQuantityString(R.plurals.notifications_weight_reminder, days, days) }
        ?: resources.getString(R.string.notifications_weight_first)
    NotificationAbout.PreferencesReview -> resources.getString(R.string.notifications_preferences_review)
    is NotificationAbout.ProductAccepted -> resources.getString(R.string.notifications_product_accepted, about.name)
    is NotificationAbout.ProductRejected -> resources.getString(R.string.notifications_product_rejected, about.name, about.reason)
    is NotificationAbout.ProductWithdrawn -> resources.getString(R.string.notifications_product_withdrawn, about.name, about.reason)
    is NotificationAbout.ProductReplaced -> resources.getString(
        if (about.fromOpenFoodFacts) R.string.notifications_product_replaced_open_food_facts else R.string.notifications_product_replaced_instance,
        about.name,
    )
    // A reminder of a day gone, read after it, names its day.
    is NotificationAbout.WaterReminder ->
        if (about.day == LocalDate.now()) {
            resources.getString(R.string.notifications_water_reminder, liters(resources, about.ml), liters(resources, about.target))
        } else {
            resources.getString(R.string.notifications_water_reminder_day, dayMonth(resources, about.day), liters(resources, about.ml), liters(resources, about.target))
        }
    is NotificationAbout.CookingReminder -> listOfNotNull(
        about.dishes.takeIf { it.isNotEmpty() }?.let { resources.getString(R.string.notifications_cooking_reminder, cookedAhead(resources, about)) },
        // Food by food where the reminder says it so; a reminder made before that, each portion as it was said.
        (
            about.foods.takeIf { it.isNotEmpty() }?.let { thawWords(resources, it) }
                ?: about.thaw.takeIf { it.isNotEmpty() }?.let { thawed(resources, it) }
            )?.let { resources.getString(R.string.notifications_thaw_reminder, it) },
    ).joinToString(" ")
    is NotificationAbout.DiaryReminder ->
        if (about.day == LocalDate.now()) {
            resources.getString(R.string.notifications_diary_reminder)
        } else {
            resources.getString(R.string.notifications_diary_reminder_day, dayMonth(resources, about.day))
        }
    is NotificationAbout.Other -> resources.getString(R.string.notifications_unknown)
}

/** A calendar day by its day and its month in words, as a sentence of the app's language names it: `2 grudnia`, `December 2`. */
fun dayMonth(resources: Resources, day: LocalDate): String {
    val locale = resources.configuration.locales[0]
    return heldDay(day.format(DateTimeFormatter.ofPattern(DateTimePatternGenerator.getInstance(locale).getBestPattern("dMMMM"), locale)))
}

/** Millilitres in litres, to two decimals at most, kept with their unit: `0.5 L`. */
private fun liters(resources: Resources, ml: Int): String {
    val number = NumberFormat.getNumberInstance(resources.configuration.locales[0]).apply { isGroupingUsed = false; maximumFractionDigits = 2 }
    return "${number.format(ml / 1000.0)}\u00A0${resources.getString(R.string.unit_liter)}"
}

/** The dishes of a reminder to cook ahead by what else they cover, the day after or another meal of their day, as the web says them. */
private fun cookedAhead(resources: Resources, about: NotificationAbout.CookingReminder): String {
    val list = ListFormatter.getInstance(resources.configuration.locales[0])
    return about.dishes.groupBy { dish -> dish.alsoMealType.takeIf { dish.alsoDate == about.date } }.map { (meal, cooked) ->
        resources.getString(R.string.notifications_cooking_group, list.format(cooked.map { it.dish }), cover(resources, meal))
    }.joinToString("; ")
}

/** What a reminder says to take out of the freezer: each food and its amount, with the meal where it is the profile's own. */
private fun thawed(resources: Resources, thaw: List<ThawAhead>): String {
    val number = NumberFormat.getNumberInstance(resources.configuration.locales[0]).apply { isGroupingUsed = false }
    return thaw.joinToString("; ") { taken ->
        val amount = resources.getString(if (taken.unit == "ml") R.string.amount_ml else R.string.amount_g, number.format(taken.amount))
        if (taken.mealType == null) resources.getString(R.string.notifications_thaw_item, taken.name, amount)
        else resources.getString(R.string.notifications_thaw_item_meal, taken.name, amount, cover(resources, taken.mealType))
    }
}

/**
 * What foods taken out of the freezer for a day say, food after food ([ThawFood]), as the web says them: the packages
 * and what they hold, the meals of the day that eat them, what is kept for the next day, and what the plan does not eat.
 */
fun thawWords(resources: Resources, foods: List<ThawFood>): String {
    val locale = resources.configuration.locales[0]
    val number = NumberFormat.getNumberInstance(locale).apply { isGroupingUsed = false }
    val list = ListFormatter.getInstance(locale)
    return foods.joinToString("; ") { food ->
        fun amount(numbers: String) =
            resources.getString(if (food.unit == "ml") R.string.amount_ml else R.string.amount_g, numbers)
        val sizes = amount(list.format(food.parcels.map { number.format(it.amount) }))
        val parcels = if (food.parcels.size == 1) {
            resources.getString(R.string.notifications_thaw_parcel_one, sizes)
        } else {
            resources.getQuantityString(
                R.plurals.notifications_thaw_parcels,
                food.parcels.size,
                food.parcels.size,
                sizes,
                amount(number.format(food.amount)),
            )
        }
        var said = if (food.mealTypes.isEmpty()) {
            resources.getString(R.string.notifications_thaw_food, food.name, parcels)
        } else {
            resources.getString(R.string.notifications_thaw_food_for, food.name, parcels, list.format(food.mealTypes.map { cover(resources, it) }))
        }
        food.later?.let { later ->
            val laterFor = later.mealType?.let {
                resources.getString(R.string.notifications_thaw_later_for, cover(resources, it), onWeekday(resources, LocalDate.parse(later.date)))
            } ?: resources.getString(R.string.notifications_thaw_later_next_day)
            said = resources.getString(R.string.notifications_thaw_later, said, amount(number.format(later.amount)), laterFor)
        }
        if (food.left > 0) said = resources.getString(R.string.notifications_thaw_left, said, amount(number.format(food.left)))
        said
    }
}

/** The day of the week of [day] as a later meal of a thaw is said on it: `w niedzielę`, `on Sunday`. */
private fun onWeekday(resources: Resources, day: LocalDate): String = resources.getString(
    when (day.dayOfWeek!!) {
        java.time.DayOfWeek.MONDAY -> R.string.notifications_thaw_day_mon
        java.time.DayOfWeek.TUESDAY -> R.string.notifications_thaw_day_tue
        java.time.DayOfWeek.WEDNESDAY -> R.string.notifications_thaw_day_wed
        java.time.DayOfWeek.THURSDAY -> R.string.notifications_thaw_day_thu
        java.time.DayOfWeek.FRIDAY -> R.string.notifications_thaw_day_fri
        java.time.DayOfWeek.SATURDAY -> R.string.notifications_thaw_day_sat
        java.time.DayOfWeek.SUNDAY -> R.string.notifications_thaw_day_sun
    },
)

/** What else a dish cooked ahead covers: the day after (null), or a meal of its day. */
private fun cover(resources: Resources, meal: String?): String = when (meal) {
    null -> resources.getString(R.string.notifications_cooking_cover_next_day)
    "breakfast" -> resources.getString(R.string.notifications_cooking_cover_breakfast)
    "second_breakfast" -> resources.getString(R.string.notifications_cooking_cover_second_breakfast)
    "lunch" -> resources.getString(R.string.notifications_cooking_cover_lunch)
    "snack" -> resources.getString(R.string.notifications_cooking_cover_snack)
    "dinner" -> resources.getString(R.string.notifications_cooking_cover_dinner)
    else -> meal
}

/** The name of a meal inside a sentence, as the language writes it there. */
@Composable
internal fun mealSaid(slot: String): String = when (slot) {
    "breakfast" -> stringResource(R.string.meal_said_breakfast)
    "second_breakfast" -> stringResource(R.string.meal_said_second_breakfast)
    "lunch" -> stringResource(R.string.meal_said_lunch)
    "snack" -> stringResource(R.string.meal_said_snack)
    "dinner" -> stringResource(R.string.meal_said_dinner)
    else -> mealTypeLabel(slot)
}
