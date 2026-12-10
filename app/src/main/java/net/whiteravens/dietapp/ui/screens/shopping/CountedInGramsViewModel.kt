// Copyright (C) 2026 White Ravens. AGPL-3.0-only with an additional term; see LICENSE and NOTICE.

package net.whiteravens.dietapp.ui.screens.shopping

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import net.whiteravens.dietapp.data.config.CountedInGramsStore
import javax.inject.Inject

/** Whether the rows of the shopping lists counted in pieces that have a weight are typed in grams, and the way to choose. */
@HiltViewModel
class CountedInGramsViewModel @Inject constructor(private val store: CountedInGramsStore) : ViewModel() {
    val inGrams: StateFlow<Boolean> = store.inGrams.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), false)

    fun choose(inGrams: Boolean) {
        viewModelScope.launch { store.choose(inGrams) }
    }
}
