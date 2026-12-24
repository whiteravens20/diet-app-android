// Copyright (C) 2026 White Ravens. AGPL-3.0-only with an additional term; see LICENSE and NOTICE.

package net.whiteravens.dietapp.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import net.whiteravens.dietapp.R
import net.whiteravens.dietapp.domain.BreakfastChoice
import net.whiteravens.dietapp.domain.InstanceRules
import net.whiteravens.dietapp.domain.meatFreeDiet

/**
 * What the breakfasts are held to, a profile's preference or the setting of a plan the form makes, which starts from it:
 * none ticked, any; without meat or fish; or sweet, which have neither.
 *
 * So where the [diet], or its sweet breakfasts, hold no meat or fish already, the first box is shown ticked and cannot
 * be changed, and what is kept of it stays as it was. A box is off, cannot be changed, and says how many there are on a
 * diet whose catalogue holds too few such breakfasts for a week (`InstanceRules`). One the instance offers no diet is
 * not shown: an instance from before the preference refuses a change of it, and a plan asked with it is made without
 * it, unsaid.
 */
@Composable
fun BreakfastChoices(
    diet: String,
    held: BreakfastChoice,
    /** What each box does where it is: the profile's preference or one plan's setting. */
    meatlessHint: String,
    sweetHint: String,
    rules: InstanceRules?,
    enabled: Boolean = true,
    /**
     * Whether every plan the first box holds for has sweet breakfasts where this one does. Of two plans made together it
     * may be one of them alone, and the box still says something of the other.
     */
    sweetForAll: Boolean = true,
    onMeatless: (Boolean) -> Unit,
    onSweet: (Boolean) -> Unit,
) {
    val fewSweet = rules?.sweetBreakfasts?.tooFew(diet)
    val sweet = held.sweet && rules?.sweetBreakfasts != null && fewSweet == null
    rules?.meatlessBreakfasts?.let { offer ->
        val without = when {
            meatFreeDiet(diet) -> stringResource(R.string.meatless_already)
            sweet && sweetForAll -> stringResource(R.string.meatless_sweet_already)
            else -> null
        }
        val few = offer.tooFew(diet).takeIf { without == null }
        CheckRow(
            label = stringResource(R.string.meatless_label),
            hint = without ?: few?.let { stringResource(R.string.meatless_too_few, it, offer.least) } ?: meatlessHint,
            checked = without != null || (held.meatless && few == null),
            enabled = enabled && without == null && few == null,
            onChange = onMeatless,
        )
    }
    rules?.sweetBreakfasts?.let { offer ->
        CheckRow(
            label = stringResource(R.string.sweet_label),
            hint = fewSweet?.let { stringResource(R.string.sweet_too_few, it, offer.least) } ?: sweetHint,
            checked = sweet,
            enabled = enabled && fewSweet == null,
            onChange = onSweet,
        )
    }
}
