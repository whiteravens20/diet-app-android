// Copyright (C) 2026 White Ravens. AGPL-3.0-only with an additional term; see LICENSE and NOTICE.

package net.whiteravens.dietapp

import net.whiteravens.dietapp.ui.components.DOT
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.w3c.dom.Element
import java.io.File
import javax.xml.parsers.DocumentBuilderFactory

/**
 * A line of figures joined by dots, `Białko 136 z 134 g · tłuszcz 82 z 71 g`, breaks only after a
 * dot on a narrow screen: a name keeps its figure and unit, and the dot keeps a no-break space before
 * it, so no line starts with a lone unit, figure or dot. A longer phrase may still break between its
 * words. The strings of every folder are read as they stand, and the code is held to the same dot.
 */
class FigureLinesTest {
    private fun Element.children(tag: String): List<Element> =
        getElementsByTagName(tag).let { list -> (0 until list.length).map { list.item(it) as Element } }

    /** Every string and plural form of a folder, by its name (`plans_plan_summary/few` for a form). */
    private fun texts(folder: String): Map<String, String> {
        val root = DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(File("src/main/res/$folder/strings.xml")).documentElement
        return root.children("string").associate { it.getAttribute("name") to it.textContent } +
            root.children("plurals").flatMap { plural ->
                plural.children("item").map { "${plural.getAttribute("name")}/${it.getAttribute("quantity")}" to it.textContent }
            }
    }

    /**
     * The folders of the languages the app ships (`app.languages`, from the build): a folder off that
     * list may hold a translation still being made, and is held only to what it has
     * (`TranslationsTest`), never to how its lines break.
     */
    private val folders = checkNotNull(System.getProperty("app.languages")) { "The build names the languages it ships." }
        .split(",")
        .map { if (it == "en") "values" else "values-$it" }

    /**
     * The pieces a narrow screen may break a line into: at a plain space, and after a dash with no word
     * joiner after it, as between the two numbers of a range. A no-break space reads as the space it is,
     * and a word joiner, written as `\u2060` or as itself, as nothing.
     */
    private fun pieces(text: String): List<String> =
        text.replace("\\u2060", "\u2060").split(Regex(" |(?<=–)(?!\u2060)")).map { it.replace('\u00A0', ' ').replace("\u2060", "") }

    @Test
    fun `the two numbers of a range keep together after its dash, in every language the app ships`() {
        for (folder in folders) {
            val parted = texts(folder).filterValues { Regex("""(\$[sd]|\d)–(?!\\u2060|\u2060)(%|\d)""").containsMatchIn(it) }.keys.toList()
            assertEquals(folder, emptyList<String>(), parted)
        }
    }

    @Test
    fun `no dot of a language the app ships starts a line`() {
        for (folder in folders) {
            assertEquals(folder, emptyList<String>(), texts(folder).filterValues { it.contains(" ·") }.keys.toList())
        }
    }

    /**
     * A number of a text with a plain space before the word or sign after it, which a narrow screen may
     * leave alone at the end of a line: a placeholder of a number (`%d`, `%1$d`) or one written out.
     */
    private val looseCount = Regex("""(%(?:\d+\$)?d|(?<![\p{L}\p{N}.,%$])\d+(?:[.,]\d+)?) (?=[\p{L}%])""")

    @Test
    fun `no number of a language the app ships is parted from the word after it`() {
        for (folder in folders) {
            assertEquals(folder, emptyList<String>(), texts(folder).filterValues { looseCount.containsMatchIn(it) }.keys.toList())
        }
    }

    @Test
    fun `finds a number apart from its word, whether a placeholder or written out`() {
        assertTrue(looseCount.containsMatchIn("Cele kaloryczne dla %d profili."))
        assertTrue(looseCount.containsMatchIn("%1\$d z %2\$d dni"))
        assertTrue(looseCount.containsMatchIn("Co najmniej 12 znaków"))
        assertTrue(looseCount.containsMatchIn("1,5 l"))
        assertFalse(looseCount.containsMatchIn("Co najmniej 12\u00A0znaków, %d\u00A0dni, 7 · 8"))
        assertFalse(looseCount.containsMatchIn("Krok2 i %1\$s z %2\$s"))
    }

    @Test
    fun `the average day of a plan breaks only after a dot, while its opening words may break`() {
        val polish = texts("values-pl")
        val english = texts("values")
        assertEquals(
            listOf("Dzień", "tego", "planu", "ma", "średnio:", "białko 136 z 134 g ·", "tłuszcz 82 z 71 g ·", "węglowodany 250 z 249 g."),
            pieces(polish.getValue("plans_plan_macros").format(polish.amount("136", "134"), polish.amount("82", "71"), polish.getValue("macros_carbs_of").format("250", "249"))),
        )
        assertEquals(
            listOf("Protein 136 of 134 g ·", "fat 82 of 71 g ·", "carbs 250 of 249 g"),
            pieces(english.getValue("plans_day_macros_of").format(english.amount("136", "134"), english.amount("82", "71"), english.getValue("macros_carbs_of").format("250", "249"))),
        )
    }

    @Test
    fun `a day's carbohydrate on low-carb or keto, said as the diet's band, breaks only after its comma`() {
        val polish = texts("values-pl")
        val english = texts("values")
        assertEquals(
            listOf("Białko 156 z 163 g ·", "tłuszcz 152 z 142 g ·", "węglowodany 59 g,", "w normie 54–108 g"),
            pieces(polish.getValue("plans_day_macros_of").format(polish.amount("156", "163"), polish.amount("152", "142"), polish.getValue("macros_carbs_band").format("59", "54", "108"))),
        )
        assertEquals(
            listOf("Protein 156 of 163 g ·", "fat 152 of 142 g ·", "carbs 20 g,", "at most 27 g"),
            pieces(english.getValue("plans_day_macros_of").format(english.amount("156", "163"), english.amount("152", "142"), english.getValue("macros_carbs_ceiling").format("20", "27"))),
        )
        // Over or under the band, it says so, and breaks there only after its comma too.
        assertEquals(
            listOf("Białko 156 z 163 g ·", "tłuszcz 152 z 142 g ·", "węglowodany 140 g,", "ponad normę 54–108 g"),
            pieces(polish.getValue("plans_day_macros_of").format(polish.amount("156", "163"), polish.amount("152", "142"), polish.getValue("macros_carbs_band_over").format("140", "54", "108"))),
        )
        assertEquals(
            listOf("Białko 156 z 163 g ·", "tłuszcz 152 z 142 g ·", "węglowodany 40 g,", "poniżej normy 54–108 g"),
            pieces(polish.getValue("plans_day_macros_of").format(polish.amount("156", "163"), polish.amount("152", "142"), polish.getValue("macros_carbs_band_under").format("40", "54", "108"))),
        )
        assertEquals(
            listOf("Protein 156 of 163 g ·", "fat 152 of 142 g ·", "carbs 35 g,", "above the limit of 27 g"),
            pieces(english.getValue("plans_day_macros_of").format(english.amount("156", "163"), english.amount("152", "142"), english.getValue("macros_carbs_ceiling_over").format("35", "27"))),
        )
    }

    /** A macro's amount against its target as an aim says it, as the lines of a day's macros take it. */
    private fun Map<String, String>.amount(grams: String, target: String): String = getValue("macro_amount_of").format(grams, target)

    /** Every way an amount of protein or fat is said against its target: an aim, a least and a most, each where it stands. */
    private val AMOUNTS = listOf("macro_amount_of", "macro_amount_least_under", "macro_amount_least_in", "macro_amount_most_over", "macro_amount_most_in")

    @Test
    fun `a macro judged by its kind says where it stands, and breaks only after its comma`() {
        val polish = texts("values-pl")
        val english = texts("values")
        assertEquals(
            listOf("Białko 120 g,", "poniżej normy od 140 g ·", "tłuszcz 80 g,", "ponad normę do 70 g ·", "węglowodany 250 z 249 g"),
            pieces(
                polish.getValue("plans_day_macros_of").format(
                    polish.getValue("macro_amount_least_under").format("120", "140"),
                    polish.getValue("macro_amount_most_over").format("80", "70"),
                    polish.getValue("macros_carbs_of").format("250", "249"),
                ),
            ),
        )
        assertEquals(
            listOf("Protein 150 g,", "at least 140 g ·", "fat 60 g,", "at most 70 g ·", "carbs 200 g,", "at most 220 g"),
            pieces(
                english.getValue("week_macros").format(
                    english.getValue("macro_amount_least_in").format("150", "140"),
                    english.getValue("macro_amount_most_in").format("60", "70"),
                    english.getValue("macros_carbs_ceiling").format("200", "220"),
                ),
            ),
        )
    }

    /** A text as the app shows it: a no-break space written as `\u00A0` read as the space it is. */
    private fun shown(text: String): String = text.replace("\\u00A0", "\u00A0")

    /**
     * The widest figures a line that says carbohydrate against a diet's band may hold: grams of three digits, calories
     * of four. A piece longer than [longest] would be cut inside a word on the emulator's 320 dp: on the web the
     * narrowest box of such a line is 236 px of a 320 px screen at 12 px, the calculator's 254 px at 14 px (2026-11-30).
     */
    private val widest = "888"
    private val longest = 36

    /**
     * The panel of what a profile's figures come to is narrower than the screen: its line holds about 30 characters on a
     * screen of 320 dp, as the web's panel on a screen of 320 px does (measured 2026-12-05 on the web).
     */
    private val narrowest = mapOf("calorie_preview_macros" to 30)

    /** The carbohydrate a line says, each way it can, filled with [widest] figures. */
    private fun carbsParts(texts: Map<String, String>): Map<String, String> =
        listOf("", "_less_fibre").flatMap { kind ->
            listOf(
                "macros_carbs${kind}_band" to 3, "macros_carbs${kind}_band_over" to 3, "macros_carbs${kind}_band_under" to 3,
                "macros_carbs${kind}_ceiling" to 2, "macros_carbs${kind}_ceiling_over" to 2,
                "macros_carbs${kind}_target_band" to 2, "macros_carbs${kind}_target_ceiling" to 1,
            ).map { (key, figures) -> key to texts.getValue(key).format(*Array(figures) { widest }) }
        }.toMap() + ("macros_carbs_of" to texts.getValue("macros_carbs_of").format(widest, widest))

    @Test
    fun `every piece of a line that says carbohydrate against a band is short enough for a narrow screen, a name with its figure`() {
        val names = Regex("""(?i)(białko|tłuszcz|węglowodany|błonnika|protein|fat|carbs|fibre|carbohydrate)$""")
        for (folder in folders) {
            val texts = texts(folder)
            val lines = carbsParts(texts).flatMap { (part, carbs) ->
                AMOUNTS.flatMap { kind ->
                    val amount = texts.getValue(kind).format(widest, widest)
                    listOf(
                        "plans_day_macros_of" to texts.getValue("plans_day_macros_of").format(amount, amount, carbs),
                        "plans_plan_macros" to texts.getValue("plans_plan_macros").format(amount, amount, carbs),
                        "week_macros" to texts.getValue("week_macros").format(amount, amount, carbs),
                    ).map { (line, text) -> "$line with $kind and $part" to pieces(shown(text)) }
                } + (
                    // What a profile's figures come to says a target (`carbsTarget`), and fat beside a band as the range it
                    // moves in (`fatRange`), at its widest.
                    if ("_target_" in part) {
                        listOf(
                            "calorie_preview_macros with $part" to
                                pieces(shown(texts.getValue("calorie_preview_macros").format(widest, "$widest\u2013\u2060$widest", carbs))),
                        )
                    } else {
                        emptyList()
                    }
                    )
            } + listOf("plans_ways_day_line", "plans_ways_day_line_less_fibre").map { key ->
                key to pieces(shown(texts.getValue(key).format("8888", "8888", widest, widest, widest)))
            }
            assertEquals(
                folder,
                emptyList<String>(),
                lines.flatMap { (line, pieces) ->
                    pieces.filter { it.length > (narrowest[line.substringBefore(' ')] ?: longest) }.map { "$line: $it" }
                },
            )
            // A name of a macronutrient never ends a piece: it goes to a line with its figure.
            assertEquals(folder, emptyList<String>(), lines.flatMap { (line, pieces) -> pieces.filter { names.containsMatchIn(it) }.map { "$line: $it" } })
        }
    }

    @Test
    fun `the carbohydrate an instance counts less its fibre is named so in every language the app ships, and no other is`() {
        for (folder in folders) {
            val texts = texts(folder)
            val lessFibre = if (folder == "values") "less fibre" else "bez błonnika"
            val named = carbsParts(texts).mapValues { (_, carbs) -> lessFibre in shown(carbs).replace('\u00A0', ' ') }
            assertEquals(folder, named.keys.filter { "_less_fibre" in it }.toSet(), named.filterValues { it }.keys)
            assertTrue(folder, lessFibre in shown(texts.getValue("plans_ways_day_line_less_fibre")).replace('\u00A0', ' '))
            assertFalse(folder, lessFibre in shown(texts.getValue("plans_ways_day_line")).replace('\u00A0', ' '))
        }
    }

    @Test
    fun `every line of figures of a language the app ships breaks only after a dot, its opening words aside`() {
        for (folder in folders) {
            val loose = texts(folder)
                .filterKeys { "macros" in it || "figures" in it }
                .mapValues { (_, text) -> shown(text) }
                .filterValues { DOT in it && it.substringAfterLast(": ").split(DOT).any { pair -> ' ' in pair } }
                .keys.toList()
            assertEquals(folder, emptyList<String>(), loose)
        }
    }

    @Test
    fun `the letters of a diary entry keep their grams, and a counted wording its words`() {
        val polish = texts("values-pl")
        assertEquals(listOf("B 12 g ·", "T 5 g ·", "W 30 g"), pieces(polish.getValue("diary_entry_macros").format("12", "5", "30")))
        assertEquals(listOf("Plan na 7 dni ·", "Zbilansowana"), pieces(polish.getValue("plans_plan_summary/few").format(7, "Zbilansowana")))
    }

    /** A dot with a plain space before it, which a narrow screen may put at the start of a line: `"$day · $meal"`. */
    private val looseDot = Regex("""[^\s] ·""")

    /** The code without its comments, whose examples show a line as the eye reads it. */
    private fun withoutComments(code: String): String =
        code.replace(Regex("""/\*[\s\S]*?\*/"""), "").replace(Regex("""(^|[^:])//.*$""", RegexOption.MULTILINE), "$1")

    @Test
    fun `the code joins with the held dot, not with a plain space before it`() {
        val loose = File("src/main/java").walkTopDown()
            .filter { it.extension == "kt" && looseDot.containsMatchIn(withoutComments(it.readText())) }
            .map { it.name }
            .toList()
        assertEquals(emptyList<String>(), loose)
    }

    @Test
    fun `finds a plain space before a dot in a template, and none in a comment`() {
        assertTrue(looseDot.containsMatchIn("\"\${day} · \${meal}\""))
        assertTrue(looseDot.containsMatchIn("\"\$name · \${provider.model}\""))
        assertFalse(looseDot.containsMatchIn("\"\${day}\$DOT\${meal}\""))
        assertFalse(looseDot.containsMatchIn(withoutComments("/** `Protein 25 g · Fat 10 g` */\n// a · b\n")))
    }

    /** The units and counted words that follow a value put in as text. */
    private val unit = """(?:g|kg|mg|µg|kcal|ml|l|lb|cm|min|h|dni|dnia|dzień|days?|sztuk[ai]?|porcj[ie]|porcji|servings?|pieces?)"""

    /** A value put in as text, `%1$s kcal`, with a plain space before its unit: a narrow screen may leave the number at a line's end. */
    private val looseUnit = Regex("""%(?:\d+\$)?s $unit(?=[\s.,;:)!?\u00A0<]|$)""")

    @Test
    fun `no value put in as text in a language the app ships is parted from its unit`() {
        for (folder in folders) {
            assertEquals(folder, emptyList<String>(), texts(folder).filterValues { looseUnit.containsMatchIn(shown(it)) }.keys.toList())
        }
    }

    @Test
    fun `finds a value put in as text apart from its unit`() {
        assertTrue(looseUnit.containsMatchIn("Średnio, przy celu %1\$s kcal."))
        assertTrue(looseUnit.containsMatchIn("Na %1\$s porcji"))
        assertFalse(looseUnit.containsMatchIn("Średnio, przy celu %1\$s\u00A0kcal, %2\$s gotuje."))
    }

    /** A figure the code joins to its unit with a plain space: in a string template, or a unit kept with a space before it. */
    private val looseFigure =
        Regex("""\$\{[^{}\n]*\} (?:g|kg|mg|kcal|ml|l|lb|min|%)(?![\p{L}\p{N}])|\$\{[^{}\n]*\} \$\{?(?:unit|kcal)\b|\$\w+ \$\{?(?:unit|kcal)\b|" (?:g|kg|kcal|ml)""" + "\"")

    @Test
    fun `the code holds a figure to its unit`() {
        val loose = File("src/main/java").walkTopDown()
            .filter { it.extension == "kt" && looseFigure.containsMatchIn(withoutComments(it.readText())) }
            .map { it.name }
            .toList()
        assertEquals(emptyList<String>(), loose)
    }

    /** A figure a journey writes for itself with a plain space before its unit, where the app holds them. */
    private val looseJourneyFigure = Regex("""\$\{?[\w.()]+\}? (?:kg|kcal|g|ml|lb|min)\b|\$\{?[\w.()]+\}? \$\{text\(R\.string\.unit_""")

    @Test
    fun `no journey waits for a figure parted from its unit`() {
        val loose = File("src/androidTest/java").walkTopDown()
            .filter { it.extension == "kt" }
            .flatMap { file -> file.readLines().filter { looseJourneyFigure.containsMatchIn(it) && "heldTogether(" !in it }.map { "${file.name}: ${it.trim()}" } }
            .toList()
        assertEquals(emptyList<String>(), loose)
    }

    @Test
    fun `finds a figure the code parts from its unit`() {
        assertTrue(looseFigure.containsMatchIn("\"\${formatNumber(kcal)} kcal\""))
        assertTrue(looseFigure.containsMatchIn("\"\${plainNumber(amount)} \$unit\""))
        assertTrue(looseFigure.containsMatchIn("\"\$number \$unit\""))
        assertTrue(looseFigure.containsMatchIn("val unit = if (grams) \" g\" else \"\""))
        assertFalse(looseFigure.containsMatchIn("\"\${formatNumber(kcal)}\\u00A0kcal\""))
        assertFalse(looseFigure.containsMatchIn("\"\${name} gotuje\""))
    }

    /** A sign that ends a sentence with a plain space before it: a narrow screen may begin a line with it alone. */
    private val looseSign = Regex("""(?<=\S) [≈≥≤](?=[.,;:!?)<]|$)""")

    /** A per cent sign with any space before it: the app writes it right after its number in every language, as the number formats do. */
    private val spacedPercent = Regex("""(?:%(?:\d+\$)?[sd]|\d)(?: |\u00A0|\\u00A0)%%""")

    /** The same in the code: a value put into a string, then a space and the sign. */
    private val spacedPercentCode = Regex("""\$(?:\{[^{}]+\}|\w+)(?: |\\u00A0)%(?![\d$])""")

    @Test
    fun `no per cent sign of a language the app ships stands apart from its number`() {
        for (folder in folders) {
            assertEquals(folder, emptyList<String>(), texts(folder).filterValues { spacedPercent.containsMatchIn(it) }.keys.toList())
        }
    }

    @Test
    fun `finds a per cent sign apart from its number, whatever the space`() {
        assertTrue(spacedPercent.containsMatchIn("Własna (%1${'$'}s %% białka)"))
        assertTrue(spacedPercent.containsMatchIn("ok.\u00A0%1${'$'}s\u00A0%% zapasów"))
        assertTrue(spacedPercent.containsMatchIn("do 100\\u00A0%%."))
        assertFalse(spacedPercent.containsMatchIn("Własna (%1${'$'}s%% białka), 100%% dnia"))
    }

    @Test
    fun `the code writes a per cent sign right after its number`() {
        val spaced = File("src/main/java").walkTopDown().filter { it.extension == "kt" }
            .filter { spacedPercentCode.containsMatchIn(it.readText()) }.map { it.name }.toList()
        assertEquals(emptyList<String>(), spaced)
    }

    @Test
    fun `finds a per cent sign the code parts from its number`() {
        assertTrue(spacedPercentCode.containsMatchIn("val share = \"${'$'}{formatNumber(part)} %\""))
        assertTrue(spacedPercentCode.containsMatchIn("\"${'$'}value\\u00A0%\""))
        assertTrue(spacedPercentCode.containsMatchIn("\"${'$'}{effect?.fewerRecipes} %\""))
        assertFalse(spacedPercentCode.containsMatchIn("\"${'$'}{formatNumber(part)}%\""))
    }

    @Test
    fun `no sign of a language the app ships that ends a sentence is parted from the word before it`() {
        for (folder in folders) {
            assertEquals(folder, emptyList<String>(), texts(folder).filterValues { looseSign.containsMatchIn(shown(it)) }.keys.toList())
        }
    }

    @Test
    fun `finds a sign left alone at the end of a sentence`() {
        assertTrue(looseSign.containsMatchIn("Dziennik oszacuje i oznaczy ≈."))
        assertFalse(looseSign.containsMatchIn("Dziennik oznaczy\u00A0≈. Suma ≥ 12 g"))
    }

    /** A Polish word of one letter with a plain space after it: a narrow screen may leave it alone at a line's end. */
    private val looseLetter = Regex("""(?:^|[\s(„"»>\u00A0]|\\n)[wziaouWZIAOU] (?=\S)""")

    @Test
    fun `no Polish word of one letter is parted from the word after it`() {
        assertEquals(emptyList<String>(), texts("values-pl").filterValues { looseLetter.containsMatchIn(shown(it)) }.keys.toList())
    }

    @Test
    fun `finds a Polish word of one letter left alone`() {
        assertTrue(looseLetter.containsMatchIn("Wyłączysz ją w profilu."))
        assertTrue(looseLetter.containsMatchIn("W tym przepisie"))
        assertTrue(looseLetter.containsMatchIn("Koniec.\\nW tym"))
        assertFalse(looseLetter.containsMatchIn("Wyłączysz ją w\u00A0profilu i\u00A0tyle, B 12 g"))
    }
}
