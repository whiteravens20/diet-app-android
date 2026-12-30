// Copyright (C) 2026 White Ravens. AGPL-3.0-only with an additional term; see LICENSE and NOTICE.

package net.whiteravens.dietapp.data.remote

import kotlinx.coroutines.runBlocking
import okhttp3.Interceptor
import okhttp3.Request
import okhttp3.Response

/**
 * Hands over what was read once no press is under way ([pressOver]): what a read brings may move the screen, and a button
 * that moves under the finger is not pressed. Every read goes through here, the previews that are asked for by POST too.
 * The answer to a change is handed over at once: a button switched off while its change is on its way would come on
 * later, and a quick second press would send it twice.
 */
class AnswersAfterPress(private val pressOver: suspend () -> Unit) : Interceptor {
    override fun intercept(chain: Interceptor.Chain): Response =
        try {
            chain.proceed(chain.request())
        } finally {
            // That there is no answer is said on the screen as well, and moves it as an answer does.
            if (chain.request().reads) runBlocking { pressOver() }
        }

    private val Request.reads: Boolean
        get() = method == "GET" || READ_BY_POST.any(url.encodedPath::endsWith)

    private companion object {
        /** How the paths of the reads end that are asked for by POST: what they ask with is a form. */
        val READ_BY_POST = listOf("/preview", "/profiles/calories", "/variations")
    }
}
