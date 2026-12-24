// Copyright (C) 2026 White Ravens. AGPL-3.0-only with an additional term; see LICENSE and NOTICE.

package net.whiteravens.dietapp

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Surface
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import net.whiteravens.dietapp.ui.components.Text
import net.whiteravens.dietapp.ui.components.calledWhereCut
import net.whiteravens.dietapp.ui.theme.DietAppTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** A row read as one that an edge of the screen cuts: a screen reader is told its name, for its words are out of sight. */
@RunWith(AndroidJUnit4::class)
class CalledWhereCutTest {
    @get:Rule
    val screen = createComposeRule()

    /** Rows of 40 dp in a list two and a half of them high, so that its lower edge cuts the third. */
    private fun list(listens: Boolean, alone: Boolean = true) = screen.setContent {
        DietAppTheme {
            Surface {
                Column(Modifier.height(100.dp).verticalScroll(rememberScrollState())) {
                    for (food in listOf("Potato", "Carrot", "Onion", "Spinach")) {
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .height(40.dp)
                                .testTag(food)
                                .toggleable(value = false, onValueChange = {})
                                .calledWhereCut("$food, 5 pieces", alone, listens),
                        ) { Text(food) }
                    }
                }
            }
        }
    }

    /** What a screen reader is told of the row of [food]: its name given it, and the words in it. */
    private fun told(food: String): List<String> {
        val row = screen.onNodeWithTag(food).fetchSemanticsNode().config
        return row.getOrNull(SemanticsProperties.ContentDescription).orEmpty() + row.getOrNull(SemanticsProperties.Text).orEmpty().map { it.text }
    }

    @Test
    fun aRowTheEdgeCutsIsCalledByItsNameAndOneInSightReadsItsWords() {
        list(listens = true)
        assertEquals(listOf("Potato"), told("Potato"))
        assertEquals(listOf("Onion, 5 pieces"), told("Onion"))

        // Brought into sight it reads its own words, and the edge above cuts the first one instead.
        screen.onNodeWithTag("Onion").performScrollTo()
        assertEquals(listOf("Onion"), told("Onion"))
        assertEquals(listOf("Potato, 5 pieces"), told("Potato"))
    }

    @Test
    fun whatIsPressedApartInACutRowStaysWithItsName() {
        list(listens = true, alone = false)
        assertEquals(listOf("Onion, 5 pieces", "Onion"), told("Onion"))
    }

    @Test
    fun nothingChangesWhereNoScreenReaderListens() {
        list(listens = false)
        assertEquals(listOf("Onion"), told("Onion"))
    }
}
