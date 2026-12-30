// Copyright (C) 2026 White Ravens. AGPL-3.0-only with an additional term; see LICENSE and NOTICE.

package net.whiteravens.dietapp.data.remote

import kotlinx.coroutines.CompletableDeferred
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import okhttp3.mockwebserver.SocketPolicy
import org.junit.After
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.io.IOException
import java.util.concurrent.CompletableFuture
import java.util.concurrent.TimeUnit
import java.util.concurrent.TimeoutException

/** That something could not be read is said on the screen as well, and moves it as what was read does. */
class FailuresAfterPressTest {
    private lateinit var server: MockWebServer
    private val lifted = CompletableDeferred<Unit>()
    private val client = OkHttpClient.Builder().retryOnConnectionFailure(false).addInterceptor(AnswersAfterPress { lifted.await() }).build()

    @Before
    fun start() {
        server = MockWebServer()
        server.start()
    }

    @After
    fun stop() {
        lifted.complete(Unit)
        server.shutdown()
    }

    @Test
    fun `a read that gets no answer says so once no press is under way`() {
        server.enqueue(MockResponse().setSocketPolicy(SocketPolicy.DISCONNECT_AT_START))
        val request = Request.Builder().url(server.url("/api/diary/day?date=2026-03-01")).build()
        val failure = CompletableFuture.supplyAsync { runCatching { client.newCall(request).execute().close() }.exceptionOrNull() }

        assertThrows("the failure came under the finger", TimeoutException::class.java) { failure.get(300, TimeUnit.MILLISECONDS) }
        lifted.complete(Unit)
        assertTrue(failure.get(5, TimeUnit.SECONDS) is IOException)
    }
}
