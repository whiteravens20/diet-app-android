// Copyright (C) 2026 White Ravens. AGPL-3.0-only with an additional term; see LICENSE and NOTICE.

package net.whiteravens.dietapp.ui.screens.diary

import net.whiteravens.dietapp.data.remote.DiaryExportDto
import net.whiteravens.dietapp.data.remote.ExportDayDto
import net.whiteravens.dietapp.data.remote.ExportEntryDto
import net.whiteravens.dietapp.data.remote.ExportFiguresDto
import net.whiteravens.dietapp.domain.CsvDialect
import net.whiteravens.dietapp.domain.csvOf
import org.junit.Assert.assertEquals
import org.junit.Test

/** The two files of the diary, as the web writes them: the entries a row each, the days a row each. */
class DiaryFilesTest {
    private val file = DiaryExportDto(
        from = "2026-12-04",
        to = "2026-12-04",
        days = listOf(ExportDayDto("2026-12-04", ExportFiguresDto(2135.0, 120.0, 70.0, 250.0), ExportFiguresDto(1820.5, 98.25, 60.0, 210.0), 1500, 80.4)),
        entries = listOf(ExportEntryDto("2026-12-04", "lunch", "=SUM(A1:A9)", quantity = 150.0, unit = "g", calories = 320.5, protein = 20.0, fat = 11.0, carbs = 36.0, estimated = true)),
    )
    private val words = DiaryFileWords(
        entriesHeader = listOf("Data", "Posiłek", "Nazwa", "Ilość", "Zjedzone (kcal)", "Białko (g)", "Tłuszcz (g)", "Węglowodany (g)", "Alkohol (g)", "Szacunek", "Z planu"),
        daysHeader = listOf("Data", "Cel (kcal)", "Zjedzone (kcal)", "Białko (g)", "Tłuszcz (g)", "Węglowodany (g)", "Woda (ml)", "Waga (kg)"),
        yes = "tak",
        no = "nie",
        meal = { if (it == "lunch") "Obiad" else it },
        amount = { "${it.quantity?.toInt()} ${it.unit}" },
    )

    private fun lines(text: String) = text.removePrefix("\uFEFF").removeSuffix("\r\n").split("\r\n")

    @Test
    fun theEntriesAreARowEachInThePolishDialectATypedFormulaKeptAText() {
        assertEquals(
            listOf(
                "Data;Posiłek;Nazwa;Ilość;Zjedzone (kcal);Białko (g);Tłuszcz (g);Węglowodany (g);Alkohol (g);Szacunek;Z planu",
                "2026-12-04;Obiad;'=SUM(A1:A9);150 g;320,5;20;11;36;;tak;nie",
            ),
            lines(csvOf(entriesRows(file, words), CsvDialect.of("pl"))),
        )
    }

    @Test
    fun theDaysAreARowEachWithWhatTheyAimedAtAteDrankAndWeighed() {
        assertEquals(
            listOf(
                "Data;Cel (kcal);Zjedzone (kcal);Białko (g);Tłuszcz (g);Węglowodany (g);Woda (ml);Waga (kg)",
                "2026-12-04;2135;1820,5;98,25;60;210;1500;80,4",
            ),
            lines(csvOf(daysRows(file, words), CsvDialect.of("pl"))),
        )
    }
}
