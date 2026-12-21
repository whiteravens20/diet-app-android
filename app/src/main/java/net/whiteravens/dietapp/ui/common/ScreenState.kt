// Copyright (C) 2026 White Ravens. AGPL-3.0-only with an additional term; see LICENSE and NOTICE.

package net.whiteravens.dietapp.ui.common

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn

/**
 * A state of the app's data as a screen reads it: taken over in [scope], a view model's, so that each new value comes to
 * the screen on the main thread, whatever thread the data was written on. A composition that reads a flow written on
 * another thread may be woken there, as Compose's tests wake it, and a composition or a layout off the main thread
 * fails.
 */
fun <T> StateFlow<T>.asScreenState(scope: CoroutineScope): StateFlow<T> = stateIn(scope, SharingStarted.Eagerly, value)
