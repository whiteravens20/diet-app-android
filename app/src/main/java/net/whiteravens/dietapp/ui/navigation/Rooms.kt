// Copyright (C) 2026 White Ravens. AGPL-3.0-only with an additional term; see LICENSE and NOTICE.

package net.whiteravens.dietapp.ui.navigation

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.util.lerp
import net.whiteravens.dietapp.ui.components.ScreenShown

/**
 * How much of the window something of the app takes, told as the system tells it of its bars: in pixels, [atStart] from
 * the window's start and [atBottom] from its bottom. It is what the thing took when it was last laid out, and stays that
 * once the thing has gone.
 */
@Stable
internal class Taken : WindowInsets {
    var atStart by mutableIntStateOf(0)
    var atBottom by mutableIntStateOf(0)

    override fun getLeft(density: Density, layoutDirection: LayoutDirection): Int = if (layoutDirection == LayoutDirection.Ltr) atStart else 0

    override fun getTop(density: Density): Int = 0

    override fun getRight(density: Density, layoutDirection: LayoutDirection): Int = if (layoutDirection == LayoutDirection.Rtl) atStart else 0

    override fun getBottom(density: Density): Int = atBottom
}

/**
 * What a notice keeps clear of as the tabs go and come: of what it does [without] them where none of them is seen, of what
 * it does [beside] them where all are, and in between as far as the [share] seen. So it goes in step with the tabs.
 */
internal data class BesideWhatIsSeen(private val without: WindowInsets, private val beside: WindowInsets, private val share: () -> Float) : WindowInsets {
    override fun getLeft(density: Density, layoutDirection: LayoutDirection): Int =
        lerp(without.getLeft(density, layoutDirection), beside.getLeft(density, layoutDirection), share())

    override fun getTop(density: Density): Int = lerp(without.getTop(density), beside.getTop(density), share())

    override fun getRight(density: Density, layoutDirection: LayoutDirection): Int =
        lerp(without.getRight(density, layoutDirection), beside.getRight(density, layoutDirection), share())

    override fun getBottom(density: Density): Int = lerp(without.getBottom(density), beside.getBottom(density), share())
}

/** The screens in sight: one at rest, and two while the one changes into the other or the back gesture holds them. */
@Stable
internal class ScreensInSight {
    private val ofTabs = mutableStateListOf<Int>()
    private val others = mutableStateListOf<ScreenShown>()

    /** The tab whose screen is in sight; null where none's is. */
    val tab: Int? get() = ofTabs.lastOrNull()

    /** How much of the tabs is seen: as much as is not there, yet or any more, of a screen no tab opens. */
    val shareOfTheTabs: Float get() = (1 - others.fold(0f) { there, other -> there + other.share }).coerceIn(0f, 1f)

    /** Whether one is there that did not grow out of a card: it stays in its room, tabs and all, until it has gone. */
    val isOneFromTheSide: Boolean get() = others.any { it.grown == null }

    /** The screen [shown], of a [tab] or, where that is null, any other, comes into sight. */
    fun add(shown: ScreenShown, tab: Int?) {
        if (tab != null) ofTabs += tab else others += shown
    }

    fun remove(shown: ScreenShown, tab: Int?) {
        if (tab != null) ofTabs -= tab else others -= shown
    }
}

/** What the screens [ofTheTabs] keep clear of in the window, what [others] do, and those [inSight]. */
@Stable
internal data class Rooms(val ofTheTabs: WindowInsets, val others: WindowInsets, val inSight: ScreensInSight)

/** The rooms of the screens in the window as it is. */
internal val LocalRooms = compositionLocalOf { Rooms(WindowInsets(), WindowInsets(), ScreensInSight()) }

/**
 * The [screen] of a [tab] or, where that is null, any other, in its own room, the same from its first moment to its last.
 * The tabs go as another screen opens over theirs and come as it closes, and both screens are in sight until the change is
 * over: laid out by what stands beside it at the moment, a list would move under the card that grows out of it. An open
 * keyboard shortens every screen, so that what is being typed stays above it.
 */
@Composable
internal fun InItsRoom(tab: Int?, shown: ScreenShown, screen: @Composable () -> Unit) {
    val rooms = LocalRooms.current
    DisposableEffect(rooms.inSight, shown, tab) {
        rooms.inSight.add(shown, tab)
        onDispose { rooms.inSight.remove(shown, tab) }
    }
    // One that goes back into its card is in reach where it is seen, and what it uncovers beside it: the list, and the tabs.
    val reach = if (shown.stays || shown.grown != null) Modifier else OutOfReach
    Box(Modifier.windowInsetsPadding(if (tab != null) rooms.ofTheTabs else rooms.others).imePadding().then(reach), propagateMinConstraints = true) { screen() }
}

/** For a screen another one opens over, and for one that is closed: what is still in sight of it answers no finger. */
private val OutOfReach = Modifier.pointerInput(Unit) {
    awaitPointerEventScope {
        while (true) awaitPointerEvent(PointerEventPass.Initial).changes.forEach { it.consume() }
    }
}

/**
 * The window: the [tabs], at its start where it is [wide] and at its bottom elsewhere, the [notice] at its bottom, and the
 * [screens], which have all of it. The screens are laid out last, as each keeps clear of the other two. A keyboard goes
 * through the four in the order they are placed, which is the one they are read in: the rail, the screens, the notice, the bar.
 */
@Composable
internal fun Shell(wide: Boolean, tabs: @Composable () -> Unit, notice: @Composable () -> Unit, screens: @Composable () -> Unit) {
    Layout(listOf(tabs, notice, screens), Modifier.fillMaxSize()) { (tabs, notice, screens), window ->
        val free = window.copy(minWidth = 0, minHeight = 0)
        val beside = tabs.map { it.measure(free) }
        val said = notice.map { it.measure(free) }
        val shown = screens.map { it.measure(window) }
        layout(window.maxWidth, window.maxHeight) {
            if (wide) beside.forEach { it.placeRelative(0, 0) }
            shown.forEach { it.place(0, 0) }
            said.forEach { it.place((window.maxWidth - it.width) / 2, window.maxHeight - it.height) }
            if (!wide) beside.forEach { it.place(0, window.maxHeight - it.height) }
        }
    }
}
