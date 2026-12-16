// Copyright (C) 2026 White Ravens. AGPL-3.0-only with an additional term; see LICENSE and NOTICE.

package net.whiteravens.dietapp.ui.screens.account

import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import net.whiteravens.dietapp.data.remote.ApiException
import net.whiteravens.dietapp.data.repository.AuthRepository
import net.whiteravens.dietapp.data.repository.UserRepository
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class AccountDeletionViewModelTest {
    @After
    fun reset() = Dispatchers.resetMain()

    @Test
    fun `the address typed again counts as the web application counts it`() {
        assertTrue(confirms("  Ala@Example.test ", "ala@example.test"))
        assertFalse(confirms("ala@example.tes", "ala@example.test"))
        assertFalse(confirms("", "ala@example.test"))
    }

    @Test
    fun `nothing is sent until the address is typed again and a password given, then the account goes and the phone leaves it`() = runTest {
        Dispatchers.setMain(UnconfinedTestDispatcher(testScheduler))
        val users = mockk<UserRepository>()
        coEvery { users.deleteAccount(any()) } returns Unit
        val auth = mockk<AuthRepository>()
        coEvery { auth.leave() } returns Unit
        val model = AccountDeletionViewModel(users, auth, CoroutineScope(UnconfinedTestDispatcher(testScheduler)))

        model.delete("ola@example.test", "ala@example.test", "secret")
        model.delete("ala@example.test", "ala@example.test", "")
        coVerify(exactly = 0) { users.deleteAccount(any()) }

        model.delete(" ALA@example.test", "ala@example.test", "secret")
        coVerify(exactly = 1) { users.deleteAccount("secret") }
        coVerify(exactly = 1) { auth.leave() }
        assertTrue(model.state.value.deleting)
    }

    @Test
    fun `a refused deletion is said, the session stays and it can be tried again`() = runTest {
        Dispatchers.setMain(UnconfinedTestDispatcher(testScheduler))
        val refusal = ApiException(401, "INVALID_PASSWORD", "The password is wrong.")
        val users = mockk<UserRepository>()
        coEvery { users.deleteAccount(any()) } throws refusal
        val auth = mockk<AuthRepository>()
        val model = AccountDeletionViewModel(users, auth, CoroutineScope(UnconfinedTestDispatcher(testScheduler)))

        model.delete("ala@example.test", "ala@example.test", "wrong")
        assertEquals(refusal, model.state.value.error)
        assertFalse(model.state.value.deleting)
        coVerify(exactly = 0) { auth.leave() }

        coEvery { users.deleteAccount(any()) } returns Unit
        coEvery { auth.leave() } returns Unit
        model.delete("ala@example.test", "ala@example.test", "right")
        assertNull(model.state.value.error)
        coVerify(exactly = 1) { auth.leave() }
    }

    @Test
    fun `with two-step sign-in on nothing is sent without a code, and the code goes with the password`() = runTest {
        Dispatchers.setMain(UnconfinedTestDispatcher(testScheduler))
        val users = mockk<UserRepository>()
        coEvery { users.deleteAccount(any(), any()) } returns Unit
        val auth = mockk<AuthRepository>()
        coEvery { auth.leave() } returns Unit
        val model = AccountDeletionViewModel(users, auth, CoroutineScope(UnconfinedTestDispatcher(testScheduler)))

        model.delete("ala@example.test", "ala@example.test", "secret", code = "")
        coVerify(exactly = 0) { users.deleteAccount(any(), any()) }

        model.delete("ala@example.test", "ala@example.test", "secret", code = "123456")
        coVerify(exactly = 1) { users.deleteAccount("secret", "123456") }
        coVerify(exactly = 1) { auth.leave() }
    }

    @Test
    fun `a refusal for want of a code asks for one from then on, and the next try sends it`() = runTest {
        Dispatchers.setMain(UnconfinedTestDispatcher(testScheduler))
        val users = mockk<UserRepository>()
        coEvery { users.deleteAccount("wrong", null) } throws ApiException(401, "INVALID_PASSWORD", "The password is wrong.")
        coEvery { users.deleteAccount("secret", null) } throws
            ApiException(401, "SECOND_FACTOR_CODE_REQUIRED", "A code is required as well.")
        coEvery { users.deleteAccount("secret", "000000") } throws
            ApiException(401, "INVALID_SECOND_FACTOR_CODE", "The code is wrong.")
        coEvery { users.deleteAccount("secret", "123456") } returns Unit
        val auth = mockk<AuthRepository>()
        coEvery { auth.leave() } returns Unit
        val model = AccountDeletionViewModel(users, auth, CoroutineScope(UnconfinedTestDispatcher(testScheduler)))

        model.delete("ala@example.test", "ala@example.test", "wrong")
        assertFalse(model.state.value.codeAsked)

        model.delete("ala@example.test", "ala@example.test", "secret")
        assertTrue(model.state.value.codeAsked)

        model.delete("ala@example.test", "ala@example.test", "secret", code = "000000")
        assertTrue(model.state.value.codeAsked)

        model.delete("ala@example.test", "ala@example.test", "secret", code = "123456")
        coVerify(exactly = 1) { users.deleteAccount("secret", "123456") }
        coVerify(exactly = 1) { auth.leave() }
    }
}
