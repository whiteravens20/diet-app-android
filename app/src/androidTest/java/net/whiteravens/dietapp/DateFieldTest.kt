// Copyright (C) 2026 White Ravens. AGPL-3.0-only with an additional term; see LICENSE and NOTICE.

package net.whiteravens.dietapp

import androidx.compose.material3.Surface
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertContentDescriptionEquals
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import net.whiteravens.dietapp.testing.opening
import net.whiteravens.dietapp.testing.text
import net.whiteravens.dietapp.ui.common.formatDate
import net.whiteravens.dietapp.ui.components.DateField
import net.whiteravens.dietapp.ui.theme.DietAppTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalDate

/**
 * A field of a day as a screen reader has it. The button over the field is all it finds there, so the button says what
 * the field shows, its name and its day, and what a press does.
 */
@RunWith(AndroidJUnit4::class)
class DateFieldTest {
    @get:Rule
    val compose = createComposeRule()

    private val mayStayEmpty = SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, text(R.string.common_optional))

    @Test
    fun itsButtonSaysItsNameAndItsDayAndOpensTheCalendar() {
        compose.setContent {
            DietAppTheme { Surface { DateField("Best before", LocalDate.of(2026, 11, 28), onPick = {}, optional = true) } }
        }

        compose.onNode(opening(text(R.string.common_choose_day)))
            .assertContentDescriptionEquals("Best before, ${formatDate("2026-11-28")}")
            .assert(mayStayEmpty)
            .performClick()

        compose.onNode(isDialog()).assertExists()
    }
}
