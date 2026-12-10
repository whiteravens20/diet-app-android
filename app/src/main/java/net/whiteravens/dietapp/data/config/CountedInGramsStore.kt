// Copyright (C) 2026 White Ravens. AGPL-3.0-only with an additional term; see LICENSE and NOTICE.

package net.whiteravens.dietapp.data.config

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.preferencesDataStore
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

private val Context.countedInGramsDataStore by preferencesDataStore(name = "counted_in_grams")

/**
 * Whether the amounts of a shopping list's rows counted in pieces that have a weight are typed in grams on this
 * phone: one choice for every such row, kept until it is changed or the account's session ends here.
 */
@Singleton
class CountedInGramsStore internal constructor(private val store: DataStore<Preferences>) {
    @Inject
    constructor(@ApplicationContext context: Context) : this(context.countedInGramsDataStore)

    val inGrams: Flow<Boolean> = store.data.map { it[IN_GRAMS] == true }.distinctUntilChanged()

    suspend fun choose(inGrams: Boolean) {
        store.edit { if (inGrams) it[IN_GRAMS] = true else it.remove(IN_GRAMS) }
    }

    /** The end of the account's session on this phone: the next account types pieces in pieces again. */
    suspend fun forget() {
        store.edit { it.remove(IN_GRAMS) }
    }

    private companion object {
        val IN_GRAMS = booleanPreferencesKey("in_grams")
    }
}
