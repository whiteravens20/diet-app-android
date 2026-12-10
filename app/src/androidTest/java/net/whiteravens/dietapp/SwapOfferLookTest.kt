// Copyright (C) 2026 White Ravens. AGPL-3.0-only with an additional term; see LICENSE and NOTICE.

package net.whiteravens.dietapp

import androidx.annotation.PluralsRes
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextReplacement
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import net.whiteravens.dietapp.testing.Instance
import net.whiteravens.dietapp.testing.awaitTheKeyboard
import net.whiteravens.dietapp.testing.keepScreenshot
import net.whiteravens.dietapp.testing.openTab
import net.whiteravens.dietapp.testing.scrollTo
import net.whiteravens.dietapp.testing.scrollToText
import net.whiteravens.dietapp.testing.shownAddress
import net.whiteravens.dietapp.testing.signIn
import net.whiteravens.dietapp.testing.text
import net.whiteravens.dietapp.testing.waitForEnabled
import net.whiteravens.dietapp.testing.waitForText
import net.whiteravens.dietapp.ui.common.formatDate
import okhttp3.MediaType.Companion.toMediaTypeOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.mockwebserver.Dispatcher
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import okhttp3.mockwebserver.RecordedRequest
import okio.Buffer
import org.junit.After
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalDate
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit

/**
 * A swap's offer as it looks: what taking it does to the packs of the plan, and the wait of another
 * offer and of taking it, a ring in the button pressed once it lasts. The app reaches the instance through a proxy in the
 * test, which holds back for a while the answers of the routes [held] names: an answer of the instance comes quicker
 * than a wait is said.
 */
@RunWith(AndroidJUnit4::class)
class SwapOfferLookTest {
    @get:Rule
    val screen = createAndroidComposeRule<MainActivity>()

    private val proxy = MockWebServer()

    /** The paths whose answers the proxy holds back. */
    private val held: MutableSet<String> = ConcurrentHashMap.newKeySet()

    private val client = OkHttpClient.Builder().readTimeout(60, TimeUnit.SECONDS).build()

    @After
    fun stop() {
        runCatching { proxy.shutdown() }
    }

    /** The instance's answers, through the proxy, those of [held] held back for [HOLD_MS]. */
    private fun startProxy() {
        val instance = BuildConfig.API_BASE_URL.removeSuffix("/").removeSuffix("/api")
        proxy.dispatcher = object : Dispatcher() {
            override fun dispatch(request: RecordedRequest): MockResponse {
                val path = request.path ?: "/"
                if (path.substringBefore('?') in held) Thread.sleep(HOLD_MS)
                val method = request.method ?: "GET"
                val body = request.body.readByteArray()
                val forwarded = Request.Builder().url(instance + path).apply {
                    request.headers.forEach { (name, value) -> if (name.lowercase() !in HOP) header(name, value) }
                    method(
                        method,
                        if (method == "GET" || method == "HEAD") null else body.toRequestBody(request.getHeader("Content-Type")?.toMediaTypeOrNull()),
                    )
                }.build()
                client.newCall(forwarded).execute().use { answer ->
                    val response = MockResponse().setResponseCode(answer.code)
                    answer.headers.forEach { (name, value) -> if (name.lowercase() !in HOP) response.addHeader(name, value) }
                    return response.setBody(Buffer().write(answer.body?.bytes() ?: ByteArray(0)))
                }
            }
        }
        proxy.start()
    }

    /** Points the app at the proxy with the sign-in screen's server dialog, as a person would. */
    private fun useProxy() {
        val button = text(R.string.server_label, shownAddress)
        screen.waitForText(button)
        screen.onNodeWithText(button).performClick()
        screen.onNode(hasSetTextAction() and hasText(shownAddress)).performTextReplacement(proxy.url("/api/").toString())
        screen.awaitTheKeyboard()
        screen.onNodeWithText(text(R.string.common_save)).performClick()
    }

    /** Waits until a button says [label] in place of its words, as a screen reader reads it out. */
    private fun waitForWait(label: String) =
        screen.waitUntil(HOLD_MS) { screen.onAllNodesWithContentDescription(label).fetchSemanticsNodes().isNotEmpty() }

    @Test
    fun anOfferSaysWhatItDoesToThePacksAndHowLongItTakes() {
        val account = Instance.newAccount()
        val profileId = Instance.newProfile(account)
        val planId = Instance.newPlan(account, profileId, days = 3)
        startProxy()
        useProxy()
        screen.signIn(account)

        screen.openTab(text(R.string.tab_meal_plans))
        val card = formatDate(LocalDate.now().toString())
        screen.scrollToText(card, substring = true)
        screen.onNodeWithText(card, substring = true).performClick()
        val title = Instance.uneatenMeal(account, planId).first
        val change = text(R.string.plans_action_for, text(R.string.plans_change_meal), title)
        screen.scrollTo(hasContentDescription(change))
        screen.onAllNodesWithContentDescription(change)[0].performScrollTo().performClick()
        screen.onNodeWithText(text(R.string.plans_swap)).performClick()
        screen.waitForEnabled(text(R.string.plans_offer_take))

        // An offer that says what it does to the packs, of those asked one after another.
        val lines = listOf(R.plurals.plans_offer_packs_closes, R.plurals.plans_offer_packs_opens).map(::opening)
        val said = { lines.any { screen.onAllNodesWithText(it, substring = true).fetchSemanticsNodes().isNotEmpty() } }
        var asked = 0
        while (!said() && asked < 8) {
            screen.onNodeWithText(text(R.string.plans_offer_another)).performClick()
            screen.waitForEnabled(text(R.string.plans_offer_take))
            asked += 1
        }
        screen.keepScreenshot("swap-offer-packs")

        // Another offer, held back: the button pressed says the wait.
        held += "/api/meal-plans/swap-meal/preview"
        screen.onNodeWithText(text(R.string.plans_offer_another)).performClick()
        waitForWait(text(R.string.plans_offer_waiting))
        screen.keepScreenshot("swap-offer-waiting-another")
        screen.waitForEnabled(text(R.string.plans_offer_take), timeoutMillis = 20_000)
        held.clear()

        // Taking it, held back.
        held += "/api/meal-plans/swap-meal"
        screen.onNodeWithText(text(R.string.plans_offer_take)).performClick()
        waitForWait(text(R.string.plans_take_waiting))
        screen.keepScreenshot("swap-offer-waiting-take")
        screen.waitUntil(20_000) { screen.onAllNodesWithText(text(R.string.plans_offer_title)).fetchSemanticsNodes().isEmpty() }
        held.clear()
    }

    private companion object {
        /** How long the proxy holds an answer back: long enough for the wait to be said and its picture taken. */
        const val HOLD_MS = 3_000L

        /** The headers of one connection, which the proxy's own connections set for themselves. */
        val HOP = setOf("host", "content-length", "connection", "transfer-encoding", "content-encoding", "accept-encoding")

        /** What a line of the packs says before its foods, whatever their number, in the language the device runs in. */
        fun opening(@PluralsRes id: Int): String {
            val resources = InstrumentationRegistry.getInstrumentation().targetContext.resources
            return resources.getQuantityString(id, 1, "").commonPrefixWith(resources.getQuantityString(id, 5, ""))
        }
    }
}
