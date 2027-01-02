// Copyright (C) 2026 White Ravens. AGPL-3.0-only with an additional term; see LICENSE and NOTICE.

package net.whiteravens.dietapp.data.remote

import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import okhttp3.mockwebserver.SocketPolicy
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Before
import org.junit.Test
import java.io.IOException
import java.util.UUID

/**
 * Which key a change goes out with: another for each, and the same one again where nothing answered and the change is
 * asked for once more. The server is a local one that answers what it is told to, or breaks the connection.
 */
class ChangeKeysTest {
    private lateinit var server: MockWebServer
    private var now = 1_000_000L

    // OkHttp's own second try is out of the way: here each call is one request.
    private val client = OkHttpClient.Builder().retryOnConnectionFailure(false).addInterceptor(ChangeKeys { now }).build()

    @Before
    fun start() {
        server = MockWebServer()
        server.start()
    }

    @After
    fun stop() = server.shutdown()

    private fun done(body: String = "{}") = MockResponse().setHeader("Content-Type", "application/json; charset=utf-8").setBody(body)

    private fun refused() = done("""{"statusCode":409,"error":"PANTRY_FULL","message":"Full."}""").setResponseCode(409)

    private fun nothing() = MockResponse().setSocketPolicy(SocketPolicy.DISCONNECT_AFTER_REQUEST)

    /** Asks for a change as a screen does, and hands over the key it went out with. */
    private fun keyOf(
        answer: MockResponse,
        body: String = """{"ml":250}""",
        path: String = "/api/water",
        method: String = "POST",
        own: String? = null,
    ): String? {
        server.enqueue(answer)
        val request = Request.Builder().url(server.url(path))
            .method(method, if (method == "GET") null else body.toRequestBody("application/json".toMediaType()))
            .apply { if (own != null) header(CHANGE_KEY, own) }
            .build()
        runCatching { client.newCall(request).execute().close() }
        return server.takeRequest().getHeader(CHANGE_KEY)
    }

    @Test
    fun `each change has a key of its own, and what is only read has none`() {
        val keys = List(3) { keyOf(done()) }

        keys.forEach { UUID.fromString(it) }
        assertEquals(3, keys.toSet().size)
        assertNull(keyOf(done(), method = "GET"))
    }

    @Test
    fun `the same change asked for again where nothing answered goes out with the same key`() {
        val first = keyOf(nothing())

        assertEquals(first, keyOf(nothing()))
        assertEquals(first, keyOf(done()))
        // It was answered now: the next glass is another one.
        assertNotEquals(first, keyOf(done()))
    }

    @Test
    fun `another amount, another thing and another way of asking are other changes`() {
        val first = keyOf(nothing())

        assertNotEquals(first, keyOf(nothing(), body = """{"ml":330}"""))
        assertNotEquals(first, keyOf(nothing(), path = "/api/weights"))
        assertNotEquals(first, keyOf(nothing(), method = "PUT"))
    }

    @Test
    fun `a refusal is an answer, and a proxy's page is none`() {
        val first = keyOf(MockResponse().setResponseCode(504).setHeader("Content-Type", "text/html").setBody("<html></html>"))

        assertEquals(first, keyOf(refused()))
        assertNotEquals(first, keyOf(done()))
    }

    @Test
    fun `an answer that breaks off on the way is none`() {
        val first = keyOf(done("x".repeat(20_000)).setSocketPolicy(SocketPolicy.DISCONNECT_DURING_RESPONSE_BODY))

        assertEquals(first, keyOf(done()))

        server.enqueue(done("x".repeat(20_000)).setSocketPolicy(SocketPolicy.DISCONNECT_DURING_RESPONSE_BODY))
        val call = client.newCall(Request.Builder().url(server.url("/api/plans")).post("{}".toRequestBody()).build())
        assertThrows(IOException::class.java) { call.execute() }
    }

    @Test
    fun `two minutes later the same change is a new one`() {
        val first = keyOf(nothing())
        now += 119_000
        assertEquals(first, keyOf(nothing()))

        now += 121_000

        assertNotEquals(first, keyOf(done()))
    }

    @Test
    fun `once another change was answered, the same one is a new one`() {
        val set = keyOf(nothing(), body = """{"checked":true}""")
        keyOf(done(), body = """{"checked":false}""")

        assertNotEquals(set, keyOf(done(), body = """{"checked":true}"""))
    }

    @Test
    fun `a change that has its key keeps it, and its answer is another change's as well`() {
        val first = keyOf(nothing())

        assertEquals("of-the-queue", keyOf(done(), body = """{"kg":80}""", own = "of-the-queue"))

        assertNotEquals(first, keyOf(done()))
    }

    @Test
    fun `the answer is handed over whole`() {
        server.enqueue(done("""{"ml":250}"""))
        val request = Request.Builder().url(server.url("/api/water")).post("{}".toRequestBody()).build()

        client.newCall(request).execute().use { answer ->
            assertEquals("application/json; charset=utf-8", answer.body.contentType().toString())
            assertEquals("""{"ml":250}""", answer.body.string())
        }
    }
}
