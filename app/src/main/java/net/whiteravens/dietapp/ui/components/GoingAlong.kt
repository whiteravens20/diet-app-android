// Copyright (C) 2026 White Ravens. AGPL-3.0-only with an additional term; see LICENSE and NOTICE.

package net.whiteravens.dietapp.ui.components

import androidx.compose.foundation.gestures.ScrollableState
import androidx.compose.foundation.gestures.animateScrollBy
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.node.LayoutAwareModifierNode
import androidx.compose.ui.node.ModifierNodeElement
import androidx.compose.ui.node.TraversableNode
import androidx.compose.ui.node.findNearestAncestor
import androidx.compose.ui.node.requireDensity
import androidx.compose.ui.platform.InspectorInfo
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import net.whiteravens.dietapp.ui.theme.Motion

/**
 * What scrolls goes along with a fold that a press opens in it ([folds], [FoldBody]): the screen moves on, while the fold
 * opens, by as much as all the fold holds needs to be seen, and no further than until the fold's own line stands at the
 * top. Where some of what the fold holds is still being read as it opens, the screen goes along as that comes, too. A fold
 * that fits where it is moves nothing, and neither does one that closes, nor one the screen opens by itself, as for a field
 * to fix, which it then goes to. A finger that scrolls has the screen to itself.
 *
 * It stands before the scrolling, whose [scroll] it moves, so that it is as large as what is seen.
 */
internal fun Modifier.goesAlong(scroll: ScrollableState): Modifier = this then GoesAlong(scroll)

private data class GoesAlong(private val scroll: ScrollableState) : ModifierNodeElement<GoesAlongNode>() {
    override fun create() = GoesAlongNode(scroll)

    override fun update(node: GoesAlongNode) {
        node.scroll = scroll
    }

    override fun InspectorInfo.inspectableProperties() {
        name = "goesAlong"
    }
}

private object GoesAlongKey

private class GoesAlongNode(var scroll: ScrollableState) : PlacedNode(), TraversableNode {
    override val traverseKey: Any get() = GoesAlongKey

    /** The line a press opens a fold by, until the fold takes it. */
    var pressed: FoldLineNode? = null

    /**
     * How far the screen moves for a [fold] that comes to hold [height] under its [line]: as far as its end will stand past
     * the end of what is seen and a little further, so that it is seen to end, but no more than its line has to the top.
     */
    fun wayFor(fold: LayoutCoordinates, height: Int, line: FoldLineNode): Float {
        val seen = placed ?: return 0f
        val head = line.placed ?: return 0f
        val past = seen.localPositionOf(fold, Offset.Zero).y + height - seen.size.height
        if (past <= 0f) return 0f
        return minOf(past + with(requireDensity()) { UNDER_THE_FOLD.toPx() }, seen.localPositionOf(head, Offset.Zero).y)
    }

    private companion object {
        /** What is seen under the end of a fold the screen went along with: as much as a screen has at its own end. */
        val UNDER_THE_FOLD = 16.dp
    }
}

/** The line of a fold, which tells what scrolls around it that a press opens it ([pressedOpen]). */
internal class FoldLine : ModifierNodeElement<FoldLineNode>() {
    private var node: FoldLineNode? = null

    fun pressedOpen() {
        node?.pressedOpen()
    }

    override fun create() = FoldLineNode().also { node = it }

    override fun update(node: FoldLineNode) {
        this.node = node
    }

    override fun InspectorInfo.inspectableProperties() {
        name = "foldLine"
    }

    override fun equals(other: Any?) = this === other

    override fun hashCode() = System.identityHashCode(this)
}

internal class FoldLineNode : PlacedNode() {
    /** The fold this line stands in, if in any. */
    val within: TraversableNode? get() = findNearestAncestor(UnfoldsKey)

    fun pressedOpen() {
        (findNearestAncestor(GoesAlongKey) as? GoesAlongNode)?.pressed = this
    }
}

/** What a fold opens and closes, which has what scrolls around it go along once a press [open]s it. */
internal data class Unfolds(private val open: Boolean) : ModifierNodeElement<UnfoldsNode>() {
    override fun create() = UnfoldsNode(open)

    override fun update(node: UnfoldsNode) = node.turn(open)

    override fun InspectorInfo.inspectableProperties() {
        name = "unfolds"
        properties["open"] = open
    }
}

private object UnfoldsKey

internal class UnfoldsNode(private var open: Boolean) : PlacedNode(), TraversableNode {
    override val traverseKey: Any get() = UnfoldsKey

    /** The height of all it holds ([FoldHeld]), which it has from its first frame on, however little of it shows yet. */
    var held = 0
    private var going: Job? = null

    /** What a closed fold holds is not on the screen at all, and comes as it opens. */
    override fun onAttach() {
        if (open) follow()
    }

    fun turn(open: Boolean) {
        if (open == this.open) return
        this.open = open
        going?.cancel()
        if (open) follow()
    }

    /**
     * Has the screen go along, where it is this fold that a press opens: the line pressed stands where the fold does, in the
     * same fold around both or in none. One that stands open in what the fold holds comes with it, and no press opened it.
     */
    private fun follow() {
        val around = findNearestAncestor(GoesAlongKey) as? GoesAlongNode ?: return
        val line = around.pressed ?: return
        if (line.within !== findNearestAncestor(UnfoldsKey)) return
        around.pressed = null
        going = coroutineScope.launch { goAlong(around, line) }
    }

    private suspend fun goAlong(around: GoesAlongNode, line: FoldLineNode) {
        val opened = withFrameNanos { it }
        var now = opened
        // What scrolls grows with the fold, and the fold with what is still being read for it: what one motion leaves, the
        // next one goes. Whatever else scrolls it meanwhile ends that.
        while (now - opened < GROWS_FOR && !around.scroll.isScrollInProgress) {
            val way = placed?.takeIf { held > 0 }?.let { around.wayFor(it, held, line) } ?: 0f
            if (way >= 1f) around.scroll.animateScrollBy(way, Motion.screen())
            now = withFrameNanos { it }
        }
    }

    private companion object {
        /** For how long after the press, in nanoseconds, the screen goes along with what comes to the fold: a second. */
        const val GROWS_FOR = 1_000_000_000L
    }
}

/** All that a fold holds, laid out at its whole height while the fold shows as much of it as it is open. */
internal data object FoldHeld : ModifierNodeElement<FoldHeldNode>() {
    override fun create() = FoldHeldNode()

    override fun update(node: FoldHeldNode) = Unit

    override fun InspectorInfo.inspectableProperties() {
        name = "foldHeld"
    }
}

internal class FoldHeldNode : Modifier.Node(), LayoutAwareModifierNode {
    override fun onRemeasured(size: IntSize) {
        (findNearestAncestor(UnfoldsKey) as? UnfoldsNode)?.held = size.height
    }
}

/** A node that knows where it stands on the screen. */
internal abstract class PlacedNode : Modifier.Node(), LayoutAwareModifierNode {
    private var coordinates: LayoutCoordinates? = null

    /** Where it stands now; null before it is laid out and once it is gone. */
    val placed: LayoutCoordinates? get() = coordinates?.takeIf { it.isAttached }

    override fun onPlaced(coordinates: LayoutCoordinates) {
        this.coordinates = coordinates
    }

    override fun onDetach() {
        coordinates = null
    }
}
