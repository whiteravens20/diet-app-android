// Copyright (C) 2026 White Ravens. AGPL-3.0-only with an additional term; see LICENSE and NOTICE.

package net.whiteravens.dietapp.ui.theme

import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.tween

/**
 * The app's motion: short, on Material's standard curve, with no spring and no bounce. What opens or closes takes a
 * fifth of a second, a row of a list a quarter, a screen and the day's bar three tenths. Compose scales all of it by
 * the system's animation scale, so a phone with animations turned off shows none of it.
 */
object Motion {
    /** Material's standard curve: a quick start that settles. */
    val Standard = CubicBezierEasing(0.2f, 0f, 0f, 1f)

    /** A fold opening or closing, and its arrow turning. */
    fun <T> fold(): FiniteAnimationSpec<T> = tween(200, easing = Standard)

    /** A row of a list coming, going or moving to its place. */
    fun <T> row(): FiniteAnimationSpec<T> = tween(250, easing = Standard)

    /** A screen coming in or going, and the day's bar moving to its value. */
    fun <T> screen(): FiniteAnimationSpec<T> = tween(300, easing = Standard)
}
