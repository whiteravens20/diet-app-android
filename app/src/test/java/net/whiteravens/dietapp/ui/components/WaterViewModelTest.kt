// Copyright (C) 2026 White Ravens. AGPL-3.0-only with an additional term; see LICENSE and NOTICE.

package net.whiteravens.dietapp.ui.components

import io.mockk.coEvery
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import net.whiteravens.dietapp.data.config.WaterNoteStore
import net.whiteravens.dietapp.data.remote.ApiException
import net.whiteravens.dietapp.data.repository.WaterRepository
import net.whiteravens.dietapp.data.sync.QueuedChange
import net.whiteravens.dietapp.data.sync.Submitted
import net.whiteravens.dietapp.domain.WaterDay
import net.whiteravens.dietapp.domain.WaterEntry
import net.whiteravens.dietapp.testing.changeQueue
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import java.io.IOException
import java.time.Instant
import java.time.LocalDate

/** The water of a day as its card changes it: each change the server has is counted, for the weeks in sum beside the card. */
@OptIn(ExperimentalCoroutinesApi::class)
class WaterViewModelTest {
    @Before
    fun main() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @After
    fun reset() = Dispatchers.resetMain()

    private val today = LocalDate.parse("2026-11-07")
    private fun day(ml: Int) = WaterDay(today, ml, 2000, if (ml == 0) 0 else 1, WaterEntry("entry", ml, Instant.parse("2026-11-07T13:05:00Z")).takeIf { ml > 0 }, emptyList())
    private val notes = mockk<WaterNoteStore>().also { every { it.closed } returns flowOf(true) }

    @Test
    fun `an amount added and one taken back are each counted once the server has them, one that waits once it is sent, and one refused is not`() {
        val queue = changeQueue()
        val water = mockk<WaterRepository>()
        coEvery { water.day("ada", today) } returns day(0)
        coEvery { water.add("ada", today, 250) } returns Submitted.Sent(day(250))
        coEvery { water.delete("ada", today, any()) } returns Submitted.Sent(day(0))
        val model = WaterViewModel(water, queue, notes)
        model.open("ada", today)
        assertEquals(0, model.state.value.changes)

        model.add(250)
        assertEquals(1, model.state.value.changes)
        model.removeLast()
        assertEquals(2, model.state.value.changes)

        coEvery { water.add("ada", today, 250) } throws ApiException(400, "VALIDATION_FAILED", "No.")
        model.add(250)
        assertEquals(2, model.state.value.changes)

        coEvery { water.add("ada", today, 330) } coAnswers {
            queue.submit(QueuedChange.WaterAdded("ada", today.toString(), 330, "key")) { throw IOException("no network") }
        }
        model.add(330)
        assertEquals(2, model.state.value.changes)
        runBlocking { queue.drain { } }
        assertEquals(3, model.state.value.changes)
    }
}
