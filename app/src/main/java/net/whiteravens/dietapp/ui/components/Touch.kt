// Copyright (C) 2026 White Ravens. AGPL-3.0-only with an additional term; see LICENSE and NOTICE.

package net.whiteravens.dietapp.ui.components

import androidx.compose.ui.hapticfeedback.HapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType

// A short touch of the phone where something is ticked, saved or taken back, and nowhere else: not on scrolling, not
// on opening a screen. The phone's own setting for touch feedback decides whether it is felt.

/** A tick set ([on]) or cleared: a row of the shopping list, a meal marked as eaten. */
fun HapticFeedback.toggled(on: Boolean) = performHapticFeedback(if (on) HapticFeedbackType.ToggleOn else HapticFeedbackType.ToggleOff)

/** Something saved or taken back: water added, an entry or a change undone. */
fun HapticFeedback.confirmed() = performHapticFeedback(HapticFeedbackType.Confirm)
