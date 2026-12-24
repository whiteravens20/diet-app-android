// Copyright (C) 2026 White Ravens. AGPL-3.0-only with an additional term; see LICENSE and NOTICE.

package net.whiteravens.dietapp.ui.components

import android.view.accessibility.AccessibilityManager
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.node.CompositionLocalConsumerModifierNode
import androidx.compose.ui.node.GlobalPositionAwareModifierNode
import androidx.compose.ui.node.ModifierNodeElement
import androidx.compose.ui.node.SemanticsModifierNode
import androidx.compose.ui.node.currentValueOf
import androidx.compose.ui.node.invalidateSemantics
import androidx.compose.ui.platform.InspectorInfo
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.SemanticsPropertyReceiver
import androidx.compose.ui.semantics.contentDescription

/**
 * Has a screen reader call a row that is read as one by its [name] while an edge of the screen cuts it. A reader says of
 * a row what is in sight of it, and going down a list it comes upon the next one cut again and again: a box to tick, a
 * button, and not of what. Wholly in sight, the row is read by its own words. After what makes it one, as a press does.
 *
 * Its name stands in the place of what is in sight of its words. Where it holds something pressed apart from it, a box or
 * a button, it is not [alone]: those stay where a reader finds them, and the name stands beside them.
 */
fun Modifier.calledWhereCut(name: String, alone: Boolean = true): Modifier = this then CalledWhereCut(name, alone, null)

/** The same, with whether a screen reader [listens] given rather than read from the phone. */
internal fun Modifier.calledWhereCut(name: String, alone: Boolean, listens: Boolean): Modifier = this then CalledWhereCut(name, alone, listens)

private data class CalledWhereCut(private val name: String, private val alone: Boolean, private val listens: Boolean?) :
    ModifierNodeElement<CalledWhereCutNode>() {
    override fun create() = CalledWhereCutNode(name, alone, listens)

    override fun update(node: CalledWhereCutNode) = node.call(name)

    override fun InspectorInfo.inspectableProperties() {
        this.name = "calledWhereCut"
        properties["name"] = this@CalledWhereCut.name
    }
}

private class CalledWhereCutNode(private var name: String, private val alone: Boolean, private val listens: Boolean?) :
    Modifier.Node(), SemanticsModifierNode, GlobalPositionAwareModifierNode, CompositionLocalConsumerModifierNode {
    private var cut = false

    override val shouldClearDescendantSemantics: Boolean get() = cut && alone

    override fun SemanticsPropertyReceiver.applySemantics() {
        if (cut) contentDescription = name
    }

    override fun onGloballyPositioned(coordinates: LayoutCoordinates) {
        val now = aReaderListens() && coordinates.boundsInWindow().height < coordinates.size.height - 1
        if (now == cut) return
        cut = now
        invalidateSemantics()
    }

    fun call(changed: String) {
        if (changed == name) return
        name = changed
        if (cut) invalidateSemantics()
    }

    private fun aReaderListens(): Boolean =
        listens ?: currentValueOf(LocalContext).getSystemService(AccessibilityManager::class.java).isTouchExplorationEnabled
}
