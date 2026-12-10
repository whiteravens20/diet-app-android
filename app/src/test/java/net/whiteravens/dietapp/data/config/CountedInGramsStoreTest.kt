// Copyright (C) 2026 White Ravens. AGPL-3.0-only with an additional term; see LICENSE and NOTICE.

package net.whiteravens.dietapp.data.config

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

/** The unit the counted rows of a shopping list are typed in: pieces until grams are chosen on the phone. */
class CountedInGramsStoreTest {
    @get:Rule
    val folder = TemporaryFolder()

    private val scopes = mutableListOf<CoroutineScope>()

    @After
    fun stop() = scopes.forEach { it.cancel() }

    /** A store over the phone's one file, as the app opens it again after a restart. */
    private fun store(): CountedInGramsStore {
        val scope = CoroutineScope(Dispatchers.IO + SupervisorJob()).also { scopes += it }
        return CountedInGramsStore(PreferenceDataStoreFactory.create(scope = scope, produceFile = { File(folder.root, "counted_in_grams.preferences_pb") }))
    }

    @Test
    fun `pieces are typed in pieces until grams are chosen, which stay chosen when the app opens again`() = runBlocking {
        val first = store()
        assertFalse(first.inGrams.first())

        first.choose(true)
        assertTrue(first.inGrams.first())
        // DataStore lets one store at a time have a file: the first ends before the second opens it.
        scopes.single().coroutineContext[Job]!!.cancelAndJoin()
        val again = store()
        assertTrue(again.inGrams.first())

        again.choose(false)
        assertFalse(again.inGrams.first())
    }

    @Test
    fun `pieces are typed in pieces again once the session that chose grams has ended`() = runBlocking {
        val store = store()
        store.choose(true)

        store.forget()

        assertFalse(store.inGrams.first())
    }
}
