// Copyright (C) 2026 White Ravens. AGPL-3.0-only with an additional term; see LICENSE and NOTICE.

package net.whiteravens.dietapp.ui.components

import android.os.Build
import android.view.MotionEvent
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.motionEventSpy
import androidx.compose.ui.input.pointer.pointerInteropFilter
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import net.whiteravens.dietapp.R

/**
 * The card of a form that signs somebody in or removes an account: no press reaches it while a window of another
 * application lies over the place pressed, and the card says why nothing happens. Under a picture of its own such an
 * application could have the form filled in or sent by somebody who believes to be doing something else. From Android 12
 * on the system refuses such a press itself; before ([sdk]), the application has to. What a screen reader does is no
 * touch, and goes through.
 */
@OptIn(ExperimentalComposeUiApi::class)
@Composable
fun GuardedCard(modifier: Modifier = Modifier, sdk: Int = Build.VERSION.SDK_INT, content: @Composable ColumnScope.() -> Unit) {
    if (sdk >= Build.VERSION_CODES.S) {
        AppCard(modifier, content = content)
        return
    }
    var covered by rememberSaveable { mutableStateOf(false) }
    AppCard(
        modifier
            // Said until a press that nothing covered is over: gone as the finger came down, it would take the form from
            // under the finger.
            .motionEventSpy { press -> if (press.obscured) covered = true else if (press.actionMasked == MotionEvent.ACTION_UP) covered = false }
            .pointerInteropFilter { press -> press.obscured },
    ) {
        if (covered) ErrorBanner(stringResource(R.string.covered_by_another), Modifier.padding(bottom = 12.dp))
        content()
    }
}

/** Whether another application's window lies over the place pressed, as the system says of the press. */
private val MotionEvent.obscured: Boolean get() = (flags and MotionEvent.FLAG_WINDOW_IS_OBSCURED) != 0
