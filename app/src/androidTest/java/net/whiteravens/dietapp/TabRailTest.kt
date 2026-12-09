// Copyright (C) 2026 White Ravens. AGPL-3.0-only with an additional term; see LICENSE and NOTICE.

package net.whiteravens.dietapp

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Home
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.TextUnit
import androidx.test.ext.junit.runners.AndroidJUnit4
import net.whiteravens.dietapp.ui.navigation.Tab
import net.whiteravens.dietapp.ui.navigation.TabRail
import net.whiteravens.dietapp.ui.theme.DietAppTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * The tabs in a rail, with their five Polish labels: each whole on one line at the size the font setting asks for, a
 * large font included, the rail as wide as its longest label needs.
 */
@RunWith(AndroidJUnit4::class)
class TabRailTest {
    @get:Rule
    val compose = createComposeRule()

    private val labels = listOf("Pulpit", "Plany", "Przepisy", "Zakupy", "Więcej")

    /** The size of the rail's labels at the phone's own setting, read from the theme. */
    private var asked: TextUnit = TextUnit.Unspecified

    private fun shown(fontScale: Float) {
        compose.setContent {
            CompositionLocalProvider(LocalDensity provides Density(LocalDensity.current.density, fontScale)) {
                DietAppTheme {
                    asked = MaterialTheme.typography.labelMedium.fontSize
                    TabRail(labels.map { Tab(Icons.Default.Home, it) }, selected = 4, onPick = {})
                }
            }
        }
    }

    private fun layoutOf(label: String): TextLayoutResult {
        val layouts = mutableListOf<TextLayoutResult>()
        val node = compose.onNodeWithText(label, useUnmergedTree = true).fetchSemanticsNode()
        node.config.getOrNull(SemanticsActions.GetTextLayoutResult)?.action?.invoke(layouts)
        return layouts.single()
    }

    private fun everyLabelIsWholeOnOneLineAtTheSizeAsked() {
        labels.forEach { label ->
            val layout = layoutOf(label)
            // Its one line holds all of it: a label too long for its tab would go on to a second line, not shown.
            assertEquals("$label on its line", layout.layoutInput.text.length, layout.getLineEnd(0))
            assertEquals(label, asked, layout.layoutInput.style.fontSize)
        }
    }

    @Test
    fun theLabelsAreWholeOnOneLineAtThePhonesDefaultFont() {
        shown(1f)
        everyLabelIsWholeOnOneLineAtTheSizeAsked()
    }

    @Test
    fun atALargeFontTheRailWidensAndEveryLabelIsWholeOnOneLine() {
        shown(2f)
        everyLabelIsWholeOnOneLineAtTheSizeAsked()
    }
}
