// Copyright (C) 2026 White Ravens. AGPL-3.0-only with an additional term; see LICENSE and NOTICE.

package net.whiteravens.dietapp

import androidx.compose.foundation.layout.Column
import androidx.compose.material3.Surface
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.test.ext.junit.runners.AndroidJUnit4
import net.whiteravens.dietapp.domain.Nutrition
import net.whiteravens.dietapp.testing.asRead
import net.whiteravens.dietapp.ui.components.ChoiceChip
import net.whiteravens.dietapp.ui.components.MacroLegend
import net.whiteravens.dietapp.ui.components.MacroRing
import net.whiteravens.dietapp.ui.components.NamedButton
import net.whiteravens.dietapp.ui.components.Text
import net.whiteravens.dietapp.ui.theme.DietAppTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** What a screen reader is told of the parts every screen is made of, which nobody who sees the screen would miss. */
@RunWith(AndroidJUnit4::class)
class SaidTest {
    @get:Rule
    val screen = createComposeRule()

    private fun isA(role: Role) = SemanticsMatcher.expectValue(SemanticsProperties.Role, role)

    @Test
    fun aRowsButtonIsSaidOnceAndInFull() {
        screen.setContent { DietAppTheme { Surface { NamedButton("Change", "Change: Tomato soup", onClick = {}) } } }
        // Its short word beside the full one would be said after it: "Change: Tomato soup. Change."
        assertNull(screen.onNodeWithContentDescription("Change: Tomato soup").fetchSemanticsNode().config.getOrNull(SemanticsProperties.Text))
    }

    @Test
    fun oneOfAFewToChooseAmongIsAnOptionAndNotABoxToTick() {
        screen.setContent {
            DietAppTheme {
                Surface {
                    Column {
                        ChoiceChip(selected = true, onClick = {}, label = { Text("Ala") })
                        ChoiceChip(selected = false, onClick = {}, label = { Text("Ola") })
                    }
                }
            }
        }
        screen.onNodeWithText("Ala").assert(isA(Role.RadioButton)).assertIsSelected()
        screen.onNodeWithText("Ola").assert(isA(Role.RadioButton)).assertIsNotSelected()
    }

    @Test
    fun aFigureIsSaidWithItsNameInOneGo() {
        screen.setContent {
            DietAppTheme {
                Surface {
                    Column {
                        MacroRing(Nutrition(calories = 441.0, protein = 25.0, fat = 35.0, carbs = 12.0), centerLabel = "kcal")
                        MacroLegend(listOf("Protein", "Fat", "Carbs"), listOf(25.0, 35.0, 12.0))
                    }
                }
            }
        }
        // Each a stop of its own, a screen reader would say "Protein", then "25 g", and leave it to be guessed whose that is.
        val said = screen.onAllNodes(SemanticsMatcher.keyIsDefined(SemanticsProperties.Text)).fetchSemanticsNodes()
            .map { stop -> stop.config[SemanticsProperties.Text].joinToString(", ") { asRead(it.text) } }
        assertEquals(listOf("441, kcal", "Protein, 25 g · 22%", "Fat, 35 g · 68%", "Carbs, 12 g · 10%"), said)
    }
}
