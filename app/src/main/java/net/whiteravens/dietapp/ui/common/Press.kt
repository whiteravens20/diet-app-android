// Copyright (C) 2026 White Ravens. AGPL-3.0-only with an additional term; see LICENSE and NOTICE.

package net.whiteravens.dietapp.ui.common

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withTimeoutOrNull

/**
 * The press under way. A button that moves between the finger's going down and up is not pressed: a finger never holds
 * quite still, and as it moves it is beside the button by then, so that to whoever pressed it nothing happens. What comes
 * by itself and may move the screen therefore waits for the press to be [over] first.
 */
object Press {
    /** How long a press is waited for, in milliseconds: a finger held down longer presses no button. */
    const val LONGEST_MILLIS = 1_000L

    private val underWay = MutableStateFlow(false)

    fun began() {
        underWay.value = true
    }

    fun ended() {
        underWay.value = false
    }

    /** Comes back once nothing is pressed: at once where nothing is, and after [LONGEST_MILLIS] at the most. */
    suspend fun over() {
        withTimeoutOrNull(LONGEST_MILLIS) { underWay.first { pressed -> !pressed } }
    }
}

/**
 * Has [Press] hear of the finger on what this stands on: the whole of a window, for each window hears of its own touches
 * alone. A finger that has gone far enough to scroll presses nothing any more.
 */
fun Modifier.hearsPresses(): Modifier = pointerInput(Unit) {
    awaitEachGesture {
        val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
        Press.began()
        try {
            do {
                val finger = awaitPointerEvent(PointerEventPass.Initial).changes.firstOrNull { it.id == down.id }
                val still = finger != null && (finger.position - down.position).getDistance() <= viewConfiguration.touchSlop
            } while (still && finger.pressed)
        } finally {
            Press.ended()
        }
    }
}
