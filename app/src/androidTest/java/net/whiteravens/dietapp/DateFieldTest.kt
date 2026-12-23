// Copyright (C) 2026 White Ravens. AGPL-3.0-only with an additional term; see LICENSE and NOTICE.

package net.whiteravens.dietapp

import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.Surface
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertContentDescriptionEquals
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import net.whiteravens.dietapp.testing.opening
import net.whiteravens.dietapp.testing.text
import net.whiteravens.dietapp.ui.common.formatDate
import net.whiteravens.dietapp.ui.components.DAY_AND_CLEAR
import net.whiteravens.dietapp.ui.components.DateField
import net.whiteravens.dietapp.ui.theme.DietAppTheme
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalDate

/**
 * A field of a day as a screen reader has it. The button over the field is all it finds there, so the button says what
 * the field shows, its name and its day, and what a press does. What stands under the field is read after it.
 */
@RunWith(AndroidJUnit4::class)
class DateFieldTest {
    @get:Rule
    val compose = createComposeRule()

    /** The day the field holds, as a screen keeps it. */
    private var day by mutableStateOf<LocalDate?>(null)

    private fun show(first: LocalDate?, hint: String? = null, widest: Dp = Dp.Unspecified) {
        day = first
        compose.setContent {
            DietAppTheme {
                Surface {
                    DateField("Best before", day, onPick = { day = it }, Modifier.widthIn(max = widest), hint = hint, onClear = { day = null })
                }
            }
        }
    }

    private val mayStayEmpty = SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, text(R.string.common_optional))

    @Test
    fun itsButtonSaysItsNameAndItsDayAndOpensTheCalendar() {
        show(LocalDate.of(2026, 11, 28), hint = "As the packet has it.")

        compose.onNode(opening(text(R.string.common_choose_day)))
            .assertContentDescriptionEquals("Best before, ${formatDate("2026-11-28")}")
            .assert(mayStayEmpty)
            .performClick()

        compose.onNode(isDialog()).assertExists()
        compose.onNodeWithText("As the packet has it.").assertExists()
    }

    @Test
    fun theButtonBesideTheDayTakesItAwayAndIsGoneWithIt() {
        show(LocalDate.of(2026, 11, 28))

        compose.onNodeWithText(text(R.string.common_clear)).performClick()

        // With no day the field says its name alone, and opens no calendar by itself.
        compose.onNode(opening(text(R.string.common_choose_day))).assertContentDescriptionEquals("Best before").assert(mayStayEmpty)
        compose.onNodeWithText(text(R.string.common_clear)).assertDoesNotExist()
        compose.onNode(isDialog()).assertDoesNotExist()
        assertNull(day)
    }

    @Test
    fun whereTheButtonHasNoRoomBesideTheDayItStandsUnderWhatIsSaidOfTheDay() {
        show(LocalDate.of(2026, 11, 28), hint = "As the packet has it.", widest = DAY_AND_CLEAR.need - 1.dp)

        val (field, hint, button) = listOf(formatDate("2026-11-28"), "As the packet has it.", text(R.string.common_clear))
            .map { compose.onNodeWithText(it).fetchSemanticsNode().boundsInRoot }
        assertTrue("the hint stands right under the field: $field, $hint", hint.top >= field.bottom)
        assertTrue("the button stands under both: $hint, $button", button.top >= hint.bottom)
    }
}
