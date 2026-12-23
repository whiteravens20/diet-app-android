// Copyright (C) 2026 White Ravens. AGPL-3.0-only with an additional term; see LICENSE and NOTICE.

package net.whiteravens.dietapp

import android.content.res.Configuration
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import net.whiteravens.dietapp.domain.AccountNotification
import net.whiteravens.dietapp.domain.NotificationAbout
import net.whiteravens.dietapp.domain.PantryRow
import net.whiteravens.dietapp.domain.PlanThawDay
import net.whiteravens.dietapp.domain.ThawFood
import net.whiteravens.dietapp.domain.ThawLater
import net.whiteravens.dietapp.domain.ThawParcel
import net.whiteravens.dietapp.testing.keepScreenshot
import net.whiteravens.dietapp.testing.opening
import net.whiteravens.dietapp.ui.screens.notifications.NotificationCard
import net.whiteravens.dietapp.ui.screens.notifications.ThawPress
import net.whiteravens.dietapp.ui.screens.pantry.PantryRowSheet
import net.whiteravens.dietapp.ui.screens.pantry.RowItem
import net.whiteravens.dietapp.ui.screens.plans.ThawNote
import net.whiteravens.dietapp.ui.screens.plans.ThawNoteOf
import net.whiteravens.dietapp.ui.theme.DietAppTheme
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.time.Instant
import java.time.LocalDate
import java.util.Locale

/**
 * What comes out of the freezer, as it looks in each language: a day's note of what is still to take out with its three
 * answers, what was taken out with "Cofnij", a day of nothing taken out, and the window that chooses the packages, which
 * sends the ones ticked; the evening's reminder with its answers; and the pantry's row of what was taken out.
 */
@RunWith(AndroidJUnit4::class)
class ThawNoteTest {
    @get:Rule
    val compose = createComposeRule()

    /** The live Saturday of 2026-12-12: breakfast's packages and lunch's, the rest for Sunday's breakfast. */
    private fun saturday(name: String, out: Boolean = false, quiet: Boolean = false) = PlanThawDay(
        "2026-12-12",
        listOf(
            ThawFood(
                "plan",
                "turkey",
                name,
                "g",
                listOf(
                    ThawParcel(1, "me", 50, "breakfast", "2026-12-12", out = out),
                    ThawParcel(2, "me", 165, "breakfast", "2026-12-12", out = out),
                    ThawParcel(3, "me", 210, "lunch", "2026-12-12", out = false),
                    ThawParcel(4, "me", 200, "lunch", "2026-12-12", out = false),
                ),
                625,
                listOf("breakfast", "lunch"),
                ThawLater(150, "2026-12-13", "breakfast"),
                0,
            ),
        ),
        quiet,
    )

    /** The phone's own language, given back after each test. */
    private val phone: Locale = Locale.getDefault()

    @After
    fun phoneLanguageBack() = Locale.setDefault(phone)

    /**
     * [content] as a phone set to [language] shows it. With [phone] the phone itself is in that language before the
     * content is drawn, so that what follows the phone's language, a day's date among it, comes out in it, and the picture
     * is checked as such a phone's. A window the content opens takes the phone's own settings, which a test cannot set:
     * a test that opens one leaves the phone as it is.
     */
    private fun show(language: String, phone: Boolean = true, content: @Composable () -> Unit) {
        if (phone) Locale.setDefault(Locale.forLanguageTag(language))
        compose.setContent {
            DietAppTheme {
                Surface {
                    val configuration = Configuration(LocalConfiguration.current).apply { setLocale(Locale.forLanguageTag(language)) }
                    val context = LocalContext.current.createConfigurationContext(configuration)
                    CompositionLocalProvider(
                        LocalContext provides context,
                        LocalConfiguration provides configuration,
                        LocalResources provides context.resources,
                    ) {
                        Column(Modifier.padding(16.dp)) { content() }
                    }
                }
            }
        }
        compose.waitForIdle()
    }

    private fun show(
        language: String,
        note: ThawNoteOf,
        answered: MutableList<Pair<String, List<Int>?>> = mutableListOf(),
        phone: Boolean = true,
    ) =
        show(language, phone) {
            ThawNote(
                note,
                today = "2026-12-11",
                onThaw = { date, taken -> answered += date to taken?.map { (_, one) -> one.amount } },
                onUndo = { answered += it to emptyList() },
            )
        }

    @Test
    fun whatIsStillToTakeOutHasItsThreeAnswersAndTheWindowSendsTheOnesTicked() {
        val answered = mutableListOf<Pair<String, List<Int>?>>()
        // The window that chooses the packages: the phone left as it is (see show).
        show("pl", ThawNoteOf(saturday("Pierś z indyka"), tomorrow = true), answered, phone = false)
        compose.keepScreenshot("thaw-note-pl")

        compose.onNodeWithText("Wyjęte").performClick()
        compose.onNodeWithText("Nic nie wyjmuję").performClick()
        compose.onNodeWithText("Wybierz paczki").performClick()
        compose.keepScreenshot("thaw-picker-pl")
        compose.onNodeWithText("Zapisz").performClick()
        compose.onNodeWithText("Zaznacz co najmniej jedną paczkę.").assertExists()
        // The app's Text holds "z" to the next word: the row is found by what follows it.
        compose.onNodeWithText("paczka 165", substring = true).performClick()
        compose.onNodeWithText("Zapisz").performClick()

        assertEquals(
            listOf("2026-12-12" to listOf(50, 165, 210, 200), "2026-12-12" to null, "2026-12-12" to listOf(165)),
            answered,
        )
    }

    @Test
    fun whatWasTakenOutHasItsUndoBeforeTheDay() {
        show("en", ThawNoteOf(saturday("Turkey breast", out = true), tomorrow = true))
        compose.keepScreenshot("thaw-note-out-en")
        compose.onNodeWithText("Undo").assertExists()
    }

    @Test
    fun aDayOfNothingTakenOutSaysOnlyThatWithItsUndo() {
        show("pl", ThawNoteOf(saturday("Pierś z indyka", quiet = true), tomorrow = true))
        compose.keepScreenshot("thaw-note-quiet-pl")
        compose.onNodeWithText("Nic nie wyjmujesz z\u00A0zamrażarki na jutro.").assertExists()
        compose.onNodeWithText("Cofnij").assertExists()
    }

    @Test
    fun theEveningsReminderSaysItFoodByFoodWithItsAnswers() {
        val pressed = mutableListOf<String>()
        val reminder = AccountNotification(
            "reminder",
            "me",
            NotificationAbout.CookingReminder(LocalDate.parse("2026-12-12"), emptyList(), foods = saturday("Pierś z indyka").foods),
            Instant.parse("2026-12-11T18:00:00Z"),
        )
        show("pl") {
            NotificationCard(
                reminder,
                profileName = null,
                enabled = true,
                onOpen = null,
                onDismiss = {},
                thaw = ThawPress(
                    answering = false,
                    answered = null,
                    failed = false,
                    onAnswer = { none -> pressed += if (none) "none" else "taken" },
                    onPick = { pressed += "pick" },
                ),
            )
        }
        compose.keepScreenshot("thaw-reminder-pl")

        compose.onNodeWithText("Wyjęte").performClick()
        compose.onNodeWithText("Nic nie wyjmuję").performClick()
        compose.onNodeWithText("Wybierz paczki").performClick()
        assertEquals(listOf("taken", "none", "pick"), pressed)
    }

    @Test
    fun aPantryRowOfFoodTakenOutSaysSoAndDoesNotGoBackIntoTheFreezer() {
        // What a row opens is a window: the phone left as it is (see show).
        show("pl", phone = false) {
            Column {
                for (thawed in listOf(true, false)) {
                    val turkey = PantryRow("turkey", "turkey", if (thawed) "Pierś z indyka" else "Pierś z kurczaka", "meat", 215.0, "g", LocalDate.now().plusDays(1), thawed = thawed)
                    var opened by remember { mutableStateOf(false) }
                    RowItem(turkey, number = null, waiting = false, added = false, enabled = true, onOpen = { opened = true }, onRemove = {})
                    if (opened) {
                        PantryRowSheet(turkey, number = null, added = false, enabled = true, onChange = {}, onRemove = {}, onFreeze = {}, onClosed = { opened = false })
                    }
                }
            }
        }
        compose.onNodeWithText("rozmrożone").assertExists()
        compose.keepScreenshot("pantry-thawed-pl")

        // What is fresh goes into the freezer from what its row opens.
        compose.onNode(opening("zmienić: Pierś z kurczaka")).performClick()
        compose.onNode(hasText("Zamroź") and hasClickAction()).assertExists()
        compose.onNode(hasText("Usuń") and hasClickAction()).performClick()
        compose.waitUntil(10_000) { compose.onAllNodes(isDialog()).fetchSemanticsNodes().isEmpty() }

        compose.onNode(opening("zmienić: Pierś z indyka")).performClick()
        compose.keepScreenshot("pantry-thawed-opened-pl")
        compose.onNode(hasText("Usuń") and hasClickAction()).assertExists()
        compose.onNode(hasText("Zamroź") and hasClickAction()).assertDoesNotExist()
    }
}
