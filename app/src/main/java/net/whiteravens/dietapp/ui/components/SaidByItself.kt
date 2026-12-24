// Copyright (C) 2026 White Ravens. AGPL-3.0-only with an additional term; see LICENSE and NOTICE.

package net.whiteravens.dietapp.ui.components

import androidx.compose.ui.Modifier
import androidx.compose.ui.node.ModifierNodeElement
import androidx.compose.ui.node.SemanticsModifierNode
import androidx.compose.ui.node.invalidateSemantics
import androidx.compose.ui.platform.InspectorInfo
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.SemanticsPropertyKey
import androidx.compose.ui.semantics.SemanticsPropertyReceiver
import androidx.compose.ui.semantics.liveRegion
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * How long after a region came, or its words changed, a screen reader is told of it. Compose compares what stands on
 * the screen every tenth of a second, and has to have seen the region once before a change of it counts as one.
 */
internal const val TOLD_AFTER_MS = 300L

/**
 * Has a screen reader say what this holds as it comes, and again whenever [words], what it says or depends on, change:
 * an error, what was removed and can be taken back, what a press came to. A person who sees the screen notices it; a
 * screen reader stays where it was, and says nothing.
 *
 * Marking a region as live (`liveRegion`) is not enough. A screen reader says one where the region itself has changed,
 * and Compose tells it nothing of a region that comes together with its words, nor that a text in one was replaced,
 * which it reports of the text alone. So the region changes by a count of its own ([TIMES_TOLD]) a moment after either.
 */
fun Modifier.saidByItself(words: Any? = Unit): Modifier = this then SaidByItself(words, asItComes = true)

/** The same for what stands on the screen from its start, as the sum a form comes to: said only once [words] change. */
fun Modifier.saidAsItChanges(words: Any?): Modifier = this then SaidByItself(words, asItComes = false)

/** How many times a region was told of: for the sake of its change alone. */
internal val TIMES_TOLD = SemanticsPropertyKey<Int>("TimesTold")

private data class SaidByItself(private val words: Any?, private val asItComes: Boolean) : ModifierNodeElement<SaidByItselfNode>() {
    override fun create() = SaidByItselfNode(words, asItComes)

    override fun update(node: SaidByItselfNode) = node.say(words)

    override fun InspectorInfo.inspectableProperties() {
        name = if (asItComes) "saidByItself" else "saidAsItChanges"
        properties["words"] = words
    }
}

private class SaidByItselfNode(private var words: Any?, private val asItComes: Boolean) : Modifier.Node(), SemanticsModifierNode {
    private var times = 0
    private var telling: Job? = null

    override fun SemanticsPropertyReceiver.applySemantics() {
        // What stood there from the start is live from its first change on: before it, a region that is laid out again, as
        // a screen is while it opens, would be said as one that changed.
        if (asItComes || times > 0) liveRegion = LiveRegionMode.Polite
        this[TIMES_TOLD] = times
    }

    override fun onAttach() {
        if (asItComes) tell()
    }

    fun say(changed: Any?) {
        if (changed == words) return
        words = changed
        tell()
    }

    /** Words that change again before they were told of, as a number does while it is typed, are told of once. */
    private fun tell() {
        telling?.cancel()
        telling = coroutineScope.launch {
            delay(TOLD_AFTER_MS)
            times++
            invalidateSemantics()
        }
    }
}
