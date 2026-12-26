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
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import androidx.test.ext.junit.runners.AndroidJUnit4
import net.whiteravens.dietapp.domain.RowChange
import net.whiteravens.dietapp.domain.RowPacks
import net.whiteravens.dietapp.domain.ShoppingItem
import net.whiteravens.dietapp.testing.awaitTheKeyboard
import net.whiteravens.dietapp.testing.inTheWindowOf
import net.whiteravens.dietapp.testing.keepScreenshot
import net.whiteravens.dietapp.testing.plural
import net.whiteravens.dietapp.testing.putKeyboardAway
import net.whiteravens.dietapp.testing.text
import net.whiteravens.dietapp.testing.waitForText
import net.whiteravens.dietapp.ui.screens.shopping.ShoppingItemSheet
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
 * and what the row opened asks before it sends one more than three times over what its packs give, as the web's row
 * does. "Change it" goes back to the field and sends nothing; "Save" sends it as typed.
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

    private val bought: SemanticsMatcher = hasText(text(R.string.shopping_bought_field)) and hasSetTextAction()

    /** What the row opened's own button of [label], or the question's, which stands in a window of its own over it. */
    private fun button(label: Int, inTheQuestion: Boolean): SemanticsMatcher {
        val question = inTheWindowOf(text(R.string.far_beyond_title))
        return hasText(text(label)) and hasClickAction() and (if (inTheQuestion) question else !question)
    }

    /** What the row of [item] opens, given what it [sent]. */
    private fun open(item: ShoppingItem, sent: MutableList<RowChange>, inGrams: () -> Boolean = { false }, onInGrams: (Boolean) -> Unit = {}) {
        compose.setContent {
            DietAppTheme {
                ShoppingItemSheet(item, busy = false, readOnly = false, onChange = { sent += it }, onClosed = {}, inGrams = inGrams(), onInGrams = onInGrams)
            }
        }
        compose.waitForIdle()
    }

    /** Types [amount] into [field] and waits for the keyboard that calls: the row's window moves up for it, and with it what is pressed next. */
    private fun type(field: SemanticsMatcher, amount: String) {
        compose.onNode(field).performTextInput(amount)
        compose.awaitTheKeyboard()
    }

    @Test
    fun handfulsTypedAsGramsSayWhatTheyWeighAndAreSentOnlyOnceSaidSo() {
        val sent = mutableListOf<RowChange>()
        open(spinach, sent)

        type(bought, "250")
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
        open(spinach, sent)

        type(bought, "13")
        compose.onNode(button(R.string.common_save, inTheQuestion = false)).performClick()
        compose.waitForIdle()

        assertEquals(listOf(RowChange(have = 13.0)), sent)
    }

    @Test
    fun aNumberWithoutAnEndPastedIntoTheFieldIsNotTaken() {
        val sent = mutableListOf<RowChange>()
        open(spinach, sent)

        type(bought, "13")
        listOf("1e999", "Infinity", "-5", "a dozen").forEach { pasted ->
            compose.onNode(bought).performTextReplacement(pasted)
            compose.waitForIdle()
            compose.onNode(bought).assert(SemanticsMatcher.expectValue(SemanticsProperties.EditableText, AnnotatedString("13")))
        }
        compose.putKeyboardAway()
        compose.onNode(button(R.string.common_save, inTheQuestion = false)).performClick()
        compose.waitForIdle()

        assertEquals(listOf(RowChange(have = 13.0)), sent)
    }

    @Test
    fun gramsChosenForTheRowAreSentAsItsPiecesAndTheFieldSaysHowManyPiecesTheyAre() {
        val sent = mutableListOf<RowChange>()
        var inGrams by mutableStateOf(false)
        open(spinach, sent, { inGrams }) { inGrams = it }

        // The unit's button: grams are "g" in every language, as the app writes them beside a number.
        val gramsButton = hasText("g") and hasClickAction() and !hasSetTextAction()
        compose.onNode(gramsButton).performClick()
        compose.waitForIdle()
        compose.onNode(gramsButton).assertIsSelected()
        type(bought, "250")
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
        open(spinach.copy(atHome = 7.0, toBuyQuantity = 0.0), sent, { inGrams }) { inGrams = it }
        type(bought, "250")

        compose.onNode(hasText("g") and hasClickAction() and !hasSetTextAction()).performClick()
        compose.waitForIdle()

        // At home, from the server: 210 g; bought, typed: 250, now grams.
        val home = hasText(text(R.string.shopping_at_home_field)) and hasSetTextAction()
        compose.onNode(home).assert(SemanticsMatcher.expectValue(SemanticsProperties.EditableText, AnnotatedString("210")))
        compose.onNode(bought).assert(SemanticsMatcher.expectValue(SemanticsProperties.EditableText, AnnotatedString("250")))
        compose.onNode(button(R.string.common_save, inTheQuestion = false)).performClick()
        compose.waitForIdle()

        assertEquals(listOf(RowChange(have = 7.0 + 8.33)), sent)
    }
}
