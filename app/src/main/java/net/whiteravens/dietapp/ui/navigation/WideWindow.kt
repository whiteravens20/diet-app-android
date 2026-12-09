// Copyright (C) 2026 White Ravens. AGPL-3.0-only with an additional term; see LICENSE and NOTICE.

package net.whiteravens.dietapp.ui.navigation

import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/** From this width a window is wide: Material's expanded width, where the tabs stand in a rail at the window's side. */
internal val WIDE_FROM = 840.dp

/** A window lower than this is a phone held sideways, which keeps the phone's layout however wide it is. */
internal val LOW_BELOW = 480.dp

/** Whether a window of [width] by [height] is wide: [WIDE_FROM] across at least, and not as low as a phone held sideways. */
internal fun isWide(width: Dp, height: Dp): Boolean = width >= WIDE_FROM && height >= LOW_BELOW

/** Whether the app's window is wide, as [isWide] says, read again whenever the window changes its size. */
@Composable
internal fun wideWindow(): Boolean {
    val size = LocalWindowInfo.current.containerSize
    return with(LocalDensity.current) { isWide(size.width.toDp(), size.height.toDp()) }
}
