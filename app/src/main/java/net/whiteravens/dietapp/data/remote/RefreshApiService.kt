// Copyright (C) 2026 White Ravens. AGPL-3.0-only with an additional term; see LICENSE and NOTICE.

package net.whiteravens.dietapp.data.remote

import retrofit2.Call
import retrofit2.http.Body
import retrofit2.http.Header
import retrofit2.http.POST

/**
 * The calls that use up the session's refresh token. The authenticator calls the refresh
 * synchronously, on a client of its own: requests waiting for a new token hold the slots of their
 * own client, and a refresh that needed one of those slots would wait for ever.
 *
 * Each goes with the key of its token (`TokenStore.refreshKey`): where the answer with the next pair was lost, the
 * token shown again would pass for a stolen one, and the key tells the server that it is the same client's.
 */
interface RefreshApiService {
    /** Rotates the token pair; the old refresh token is invalidated server-side. */
    @POST("auth/refresh")
    fun refresh(@Header(CHANGE_KEY) key: String?, @Body body: RefreshRequest): Call<AuthResponse>

    /** Rotates the token pair as [refresh] does, and gives a code that signs a browser in to the account. */
    @POST("auth/browser-code")
    fun browserCode(@Header(CHANGE_KEY) key: String?, @Body body: RefreshRequest): Call<BrowserCodeResponse>
}
