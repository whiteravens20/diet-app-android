// Copyright (C) 2026 White Ravens. AGPL-3.0-only with an additional term; see LICENSE and NOTICE.

package net.whiteravens.dietapp.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButtonColors
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

// Options show what is chosen on whatever they lie on, a card or the ground: the chosen one in a tint of the primary
// colour, the others in no colour of their own. Material's default for the others, the surface, is the ground's tone,
// which on a card would set them off as if they were the chosen one.

/** The colour of a row to choose from: a tint of the primary colour where [chosen], else that of what it lies on. */
@Composable
fun choiceColor(chosen: Boolean): Color = if (chosen) MaterialTheme.colorScheme.primary.copy(alpha = 0.05f) else Color.Transparent

/** The edge of a row to choose from: in the primary colour where [chosen], else the quiet edge. */
@Composable
fun choiceBorder(chosen: Boolean): BorderStroke =
    BorderStroke(1.dp, if (chosen) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant)

/** The colours of a segmented choice: Material's, with the segments not chosen in the colour of what they lie on. */
@Composable
fun segmentColors(): SegmentedButtonColors = SegmentedButtonDefaults.colors(inactiveContainerColor = Color.Transparent)
