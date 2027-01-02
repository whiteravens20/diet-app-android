// Copyright (C) 2026 White Ravens. AGPL-3.0-only with an additional term; see LICENSE and NOTICE.

package net.whiteravens.dietapp.data.remote

import okhttp3.Interceptor
import okhttp3.Request
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import okio.Buffer
import java.io.IOException
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import javax.inject.Inject
import javax.inject.Singleton

/** The header a change is sent with a key of its own in, by which the API knows it when it comes again. */
const val CHANGE_KEY = "Idempotency-Key"

/**
 * Puts a key on every change, so that the API makes it once however many times it comes. OkHttp sends a request again by
 * itself, a POST as well, when a connection it had used before breaks without an answer, and the same key goes with it;
 * and whoever is told that nothing answered presses again, though the change may have been made.
 *
 * So a change that nothing answered keeps its key for the same one asked for again. Not for long, and not once another
 * change was answered: the screen shows by then how things stand, and the same asked for again is another change. A change
 * of the queue has the key it was made with, and a refresh the key of its token
 * ([net.whiteravens.dietapp.data.auth.TokenStore.refreshKey]).
 */
@Singleton
class ChangeKeys internal constructor(private val now: () -> Long) : Interceptor {
    @Inject
    constructor() : this(System::currentTimeMillis)

    private class Unanswered(val key: String, val until: Long)

    /** The changes nothing answered, by what they asked. */
    private val unanswered = ConcurrentHashMap<String, Unanswered>()

    override fun intercept(chain: Interceptor.Chain): Response {
        val request = chain.request()
        if (request.method == "GET") return chain.proceed(request)
        val asked = request.asked()
        val own = request.header(CHANGE_KEY)
        val key = own ?: unanswered[asked]?.takeIf { it.until > now() }?.key ?: UUID.randomUUID().toString()
        val answer = try {
            chain.proceed(request.newBuilder().header(CHANGE_KEY, key).build()).readWhole()
        } catch (e: IOException) {
            keep(asked, key)
            throw e
        }
        // A proxy that waited no longer answers with a page of its own, while the API may be at work still.
        if (answer.isSuccessful || answer.body.contentType()?.subtype == "json") unanswered.clear() else keep(asked, key)
        return answer
    }

    private fun keep(asked: String, key: String) {
        unanswered[asked] = Unanswered(key, now() + SAME_CHANGE_MILLIS)
    }

    /** What a request asks, as a hash: the same request makes the same one. */
    private fun Request.asked(): String {
        val whole = Buffer().writeUtf8("$method $url\n")
        body?.writeTo(whole)
        return whole.sha256().hex()
    }

    /** The answer with all of its body here: one that breaks off on the way is none. */
    private fun Response.readWhole(): Response {
        val type = body.contentType()
        return newBuilder().body(body.bytes().toResponseBody(type)).build()
    }

    private companion object {
        /** For how long a change that nothing answered is taken for the same one when it is asked for again. */
        const val SAME_CHANGE_MILLIS = 120_000L
    }
}
