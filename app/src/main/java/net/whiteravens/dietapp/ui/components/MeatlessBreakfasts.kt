// Copyright (C) 2026 White Ravens. AGPL-3.0-only with an additional term; see LICENSE and NOTICE.

package net.whiteravens.dietapp.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import net.whiteravens.dietapp.R
import net.whiteravens.dietapp.domain.MeatlessOffer

/**
 * Breakfasts without meat or fish: a profile's preference, or the setting of a plan the form makes, which starts from
 * it. On the vegetarian and vegan diets it is shown ticked and cannot be changed, since those diets hold neither at any
 * meal; what is kept stays as it was. On a diet whose catalogue holds too few such breakfasts for a week
 * (`InstanceRules.meatlessBreakfasts`) it is off, cannot be changed, and says how many there are. Where the instance
 * offers none ([offer] null) it is not shown: an instance from before the preference refuses a change of it, and a plan
 * asked with it is made without it, unsaid.
 */
@Composable
fun MeatlessBreakfasts(
    diet: String,
    checked: Boolean,
    /** What the box does where it is: the profile's preference or one plan's setting. */
    hint: String,
    offer: MeatlessOffer?,
    enabled: Boolean = true,
    onChange: (Boolean) -> Unit,
) {
    if (offer == null) return
    val already = MeatlessOffer.meatlessAlready(diet)
    val tooFew = offer.tooFew(diet)
    CheckRow(
        label = stringResource(R.string.meatless_label),
        hint = when {
            already -> stringResource(R.string.meatless_already)
            tooFew != null -> stringResource(R.string.meatless_too_few, tooFew, offer.least)
            else -> hint
        },
        checked = already || (checked && tooFew == null),
        enabled = enabled && !already && tooFew == null,
        onChange = onChange,
    )
}
