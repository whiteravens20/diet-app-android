// Copyright (C) 2026 White Ravens. AGPL-3.0-only with an additional term; see LICENSE and NOTICE.

package net.whiteravens.dietapp.data.remote

import kotlinx.coroutines.CompletableDeferred
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Before
import org.junit.Test
import java.util.concurrent.CompletableFuture
import java.util.concurrent.TimeUnit
import java.util.concurrent.TimeoutException

/** Which answers wait for the press under way: what was read, and no answer to a change. */
class AnswersAfterPressTest {
    private lateinit var server: MockWebServer
    private val lifted = CompletableDeferred<Unit>()
    private val client = OkHttpClient.Builder().addInterceptor(AnswersAfterPress { lifted.await() }).build()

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

    /** What comes of a request of [path], asked in the background. */
    private fun asked(method: String, path: String): CompletableFuture<Int> {
        server.enqueue(MockResponse().setBody("{}"))
        val body = if (method == "GET") null else "{}".toRequestBody()
        val request = Request.Builder().url(server.url("/api/$path")).method(method, body).build()
        return CompletableFuture.supplyAsync { client.newCall(request).execute().use { it.code } }
    }

    private fun waits(method: String, path: String) {
        val answer = asked(method, path)
        assertThrows("$method $path did not wait", TimeoutException::class.java) { answer.get(300, TimeUnit.MILLISECONDS) }
        lifted.complete(Unit)
        assertEquals(200, answer.get(5, TimeUnit.SECONDS))
    }

    @Test
    fun `what is read by GET waits`() = waits("GET", "diary/day?date=2026-03-01")

    @Test
    fun `what a form comes to waits, though it is asked by POST`() = waits("POST", "profiles/calories")

    @Test
    fun `a preview waits, though it is asked by POST`() = waits("POST", "meal-plans/6f1c/regenerate/preview")

    @Test
    fun `the answer to a change does not wait`() {
        assertEquals(200, asked("POST", "diary").get(5, TimeUnit.SECONDS))
        assertEquals(200, asked("PATCH", "profiles/6f1c").get(5, TimeUnit.SECONDS))
        assertEquals(200, asked("POST", "meal-plans/6f1c/days/7a52/variations/take").get(5, TimeUnit.SECONDS))
    }
}
