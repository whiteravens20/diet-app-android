// Copyright (C) 2026 White Ravens. AGPL-3.0-only with an additional term; see LICENSE and NOTICE.

package net.whiteravens.dietapp.ui.screens.recipes

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.key
import androidx.compose.ui.res.stringResource
import androidx.core.os.bundleOf
import androidx.lifecycle.viewmodel.compose.LocalViewModelStoreOwner
import androidx.lifecycle.viewmodel.compose.rememberViewModelStoreOwner
import net.whiteravens.dietapp.R
import net.whiteravens.dietapp.ui.components.NothingOpen
import net.whiteravens.dietapp.ui.navigation.RecipeDetailRoute

/**
 * The recipe [id] open beside the list of the recipes in a wide window, or, where none is, a word on what opens there.
 * What the recipe keeps of itself lasts while it stays open, through a turn of the tablet, and goes when another opens
 * in its place; deleted, it goes [onClose].
 */
@Composable
fun RecipeBesideTheList(id: String?, onClose: () -> Unit, onEdit: (String) -> Unit) {
    if (id == null) {
        NothingOpen(stringResource(R.string.recipes_pick))
        return
    }
    key(id) {
        // The recipe's own view model, given its id as the recipe's screen of its own is.
        val owner = rememberViewModelStoreOwner(defaultArgs = bundleOf(RecipeDetailRoute::recipeId.name to id))
        CompositionLocalProvider(LocalViewModelStoreOwner provides owner) {
            RecipeDetailScreen(onBack = onClose, onEdit = onEdit, inAPane = true)
        }
    }
}
