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
import kotlin.time.TimeMark
import kotlin.time.TimeSource

/**
 * The press under way. A button that moves between the finger's going down and up is not pressed: a finger never holds
 * quite still, and as it moves it is beside the button by then, so that to whoever pressed it nothing happens. What comes
 * by itself and may move the screen therefore waits for the press to be [over] first.
 */
object Press {
    /** How long a press is waited for from its beginning, in milliseconds: a finger held down longer presses no button. */
    const val LONGEST_MILLIS = 1_000L

    /** When the finger went down; null while nothing is pressed. */
    private val since = MutableStateFlow<TimeMark?>(null)

    fun began() {
        since.value = TimeSource.Monotonic.markNow()
    }

    fun ended() {
        since.value = null
    }

    /**
     * Comes back once nothing is pressed: at once where nothing is, and [LONGEST_MILLIS] after the finger went down at the
     * most. A thumb that rests on the screen holds back nothing that comes later.
     */
    suspend fun over() {
        val down = since.value ?: return
        withTimeoutOrNull(LONGEST_MILLIS - down.elapsedNow().inWholeMilliseconds) { since.first { it == null } }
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
