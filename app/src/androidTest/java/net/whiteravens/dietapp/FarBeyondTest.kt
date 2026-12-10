// Copyright (C) 2026 White Ravens. AGPL-3.0-only with an additional term; see LICENSE and NOTICE.

package net.whiteravens.dietapp

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import net.whiteravens.dietapp.domain.RowChange
import net.whiteravens.dietapp.domain.RowPacks
import net.whiteravens.dietapp.domain.ShoppingItem
import net.whiteravens.dietapp.testing.keepScreenshot
import net.whiteravens.dietapp.testing.plural
import net.whiteravens.dietapp.testing.text
import net.whiteravens.dietapp.testing.waitForText
import net.whiteravens.dietapp.ui.screens.shopping.ShoppingItemRow
import net.whiteravens.dietapp.ui.theme.DietAppTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.text.NumberFormat
import java.util.Locale

/**
 * An amount of a shopping list's row typed in handfuls by somebody who thinks in grams: the field says what it weighs,
 * and the row asks before it sends one more than three times over what its packs give, as the web's row does. "Change
 * it" goes back to the field and sends nothing; "Save" sends it as typed.
 */
@RunWith(AndroidJUnit4::class)
class FarBeyondTest {
    @get:Rule
    val compose = createComposeRule()

    /** Spinach by the handful of 30 g: the list needs 7 handfuls, and the two bags of 200 g it takes give 13⅓. */
    private val spinach = ShoppingItem(
        id = "spinach",
        name = "Spinach",
        totalQuantity = 7.0,
        toBuyQuantity = 7.0,
        unit = "piece",
        displayUnit = "handful",
        atHome = 0.0,
        purchasedQuantity = null,
        pantryBestBefore = null,
        estimatedCalories = 48.0,
        packs = RowPacks(count = 2, size = 200.0, sizeUnit = "g", quantity = 400.0 / 30.0),
        checked = false,
        gramsPerPiece = 30.0,
    )

    private val bought: SemanticsMatcher = hasText(text(R.string.shopping_bought)) and hasSetTextAction()

    /** The row's own button of [label], or the question's, which stands in a window of its own. */
    private fun button(label: Int, inTheQuestion: Boolean): SemanticsMatcher =
        hasText(text(label)) and hasClickAction() and (if (inTheQuestion) hasAnyAncestor(isDialog()) else !hasAnyAncestor(isDialog()))

    @Test
    fun handfulsTypedAsGramsSayWhatTheyWeighAndAreSentOnlyOnceSaidSo() {
        val sent = mutableListOf<RowChange>()
        compose.setContent {
            DietAppTheme { ShoppingItemRow(spinach, busy = false, readOnly = false, waiting = false, onChange = { sent += it }) }
        }
        compose.onNodeWithContentDescription(text(R.string.shopping_amounts_of, "Spinach")).performClick()

        compose.onNode(bought).performTextInput("250")
        // Beside the field, with its unit: what 250 handfuls weigh.
        val beside = text(R.string.amount_with_grams, text(R.string.unit_name_handful), text(R.string.amount_g, "7500"))
        compose.waitForText(beside, substring = true)
        compose.keepScreenshot("far-beyond-the-weight-beside-the-field")

        compose.onNode(button(R.string.common_save, inTheQuestion = false)).performClick()
        // The question says what was typed and what the list needs, with what each weighs.
        compose.waitForText(text(R.string.far_beyond_title))
        compose.waitForText(plural(R.plurals.amount_handful, 250, "250"), substring = true)
        compose.waitForText(
            text(R.string.amount_with_grams, plural(R.plurals.amount_handful, 7, "7"), text(R.string.amount_g, "210")),
            substring = true,
        )
        compose.keepScreenshot("far-beyond-the-question")
        assertTrue(sent.isEmpty())

        compose.onNode(button(R.string.far_beyond_change, inTheQuestion = true)).performClick()
        compose.waitForIdle()
        compose.onNode(bought).assertIsFocused()
        assertTrue(sent.isEmpty())

        compose.onNode(button(R.string.common_save, inTheQuestion = false)).performClick()
        compose.waitForText(text(R.string.far_beyond_title))
        compose.onNode(button(R.string.far_beyond_save, inTheQuestion = true)).performClick()
        compose.waitForIdle()
        assertEquals(listOf(RowChange(have = 250.0)), sent)
    }

    @Test
    fun whatThePacksCouldGiveIsSentWithoutAQuestion() {
        val sent = mutableListOf<RowChange>()
        compose.setContent {
            DietAppTheme { ShoppingItemRow(spinach, busy = false, readOnly = false, waiting = false, onChange = { sent += it }) }
        }
        compose.onNodeWithContentDescription(text(R.string.shopping_amounts_of, "Spinach")).performClick()

        compose.onNode(bought).performTextInput("13")
        compose.onNode(button(R.string.common_save, inTheQuestion = false)).performClick()
        compose.waitForIdle()

        assertEquals(listOf(RowChange(have = 13.0)), sent)
    }

    @Test
    fun gramsChosenForTheRowAreSentAsItsPiecesAndTheFieldSaysHowManyPiecesTheyAre() {
        val sent = mutableListOf<RowChange>()
        var inGrams by mutableStateOf(false)
        compose.setContent {
            DietAppTheme {
                ShoppingItemRow(spinach, busy = false, readOnly = false, waiting = false, onChange = { sent += it }, inGrams = inGrams, onInGrams = { inGrams = it })
            }
        }
        compose.onNodeWithContentDescription(text(R.string.shopping_amounts_of, "Spinach")).performClick()

        // The unit's button: grams are "g" in every language, as the app writes them beside a number.
        val gramsButton = hasText("g") and hasClickAction() and !hasSetTextAction()
        compose.onNode(gramsButton).performClick()
        compose.waitForIdle()
        compose.onNode(gramsButton).assertIsSelected()
        compose.onNode(bought).performTextInput("250")
        // Beside the field in grams: how many handfuls they come to.
        // The whole suffix, so that a form of the noun cannot pass for another that begins as it does.
        val pieces = NumberFormat.getNumberInstance(Locale.getDefault()).format(8.3)
        compose.waitForText(text(R.string.amount_with_grams, "g", "≈ ${text(R.string.amount_part_handful, pieces)}"))
        compose.keepScreenshot("far-beyond-typed-in-grams")
        compose.onNode(button(R.string.common_save, inTheQuestion = false)).performClick()
        compose.waitForIdle()

        assertEquals(listOf(RowChange(have = 8.33)), sent)
    }

    @Test
    fun aNumberTypedBeforeTheUnitChangesStaysAsTypedWhileWhatTheServerHasIsShownInTheNewUnit() {
        val sent = mutableListOf<RowChange>()
        var inGrams by mutableStateOf(false)
        // Seven handfuls at home already, nothing bought.
        val atHome = spinach.copy(atHome = 7.0, toBuyQuantity = 0.0)
        compose.setContent {
            DietAppTheme {
                ShoppingItemRow(atHome, busy = false, readOnly = false, waiting = false, onChange = { sent += it }, inGrams = inGrams, onInGrams = { inGrams = it })
            }
        }
        compose.onNodeWithContentDescription(text(R.string.shopping_amounts_of, "Spinach")).performClick()
        compose.onNode(bought).performTextInput("250")

        compose.onNode(hasText("g") and hasClickAction() and !hasSetTextAction()).performClick()
        compose.waitForIdle()

        // At home, from the server: 210 g; bought, typed: 250, now grams.
        val home = hasText(text(R.string.shopping_at_home)) and hasSetTextAction()
        compose.onNode(home).assert(SemanticsMatcher.expectValue(SemanticsProperties.EditableText, AnnotatedString("210")))
        compose.onNode(bought).assert(SemanticsMatcher.expectValue(SemanticsProperties.EditableText, AnnotatedString("250")))
        compose.onNode(button(R.string.common_save, inTheQuestion = false)).performClick()
        compose.waitForIdle()

        assertEquals(listOf(RowChange(have = 7.0 + 8.33)), sent)
    }
}
