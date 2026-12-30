// Copyright (C) 2026 White Ravens. AGPL-3.0-only with an additional term; see LICENSE and NOTICE.

package net.whiteravens.dietapp.ui.components

import android.annotation.SuppressLint
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.annotation.StringRes
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.coerceIn
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.DialogProperties
import kotlinx.serialization.json.JsonPrimitive
import net.whiteravens.dietapp.R
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull

/** Why the check gave no answer, and what is said of it. */
enum class CheckFailure(@StringRes val said: Int) {
    NOT_SOLVED(R.string.error_code_turnstile_failed),

    /** Cloudflare's script did not come, or came empty: no network, a blocker of ads, a filter of names. */
    NOT_LOADED(R.string.auth_check_not_loaded),
}

/**
 * Cloudflare Turnstile, the anti-abuse check the server asks of a sign-up or a sign-in, solved in
 * a WebView as on the web application's pages, with the server's site key. Cloudflare gives no
 * check of its own for an app. The page is given the server's own address ([serverUrl]'s origin),
 * which the site key is issued for, and loads nothing but the check; its answer goes to [onToken].
 */
@Composable
fun AntiAbuseCheckDialog(
    siteKey: String,
    serverUrl: String,
    onToken: (String) -> Unit,
    onFailed: (CheckFailure) -> Unit,
    onDismiss: () -> Unit,
) {
    val token by rememberUpdatedState(onToken)
    val failed by rememberUpdatedState(onFailed)
    AlertDialog(
        onDismissRequest = onDismiss,
        // As wide as the screen but for a margin: the platform's width of a dialog leaves the check
        // less than the 300 dp of Cloudflare's widget on a phone.
        modifier = Modifier.padding(horizontal = 16.dp),
        properties = DialogProperties(usePlatformDefaultWidth = false),
        title = { Text(stringResource(R.string.auth_check_title)) },
        text = {
            BoxWithConstraints(Modifier.fillMaxWidth()) {
                val size = checkSizeFor(maxWidth)
                key(size) {
                    // As high as the widget is drawn: a larger font makes its words larger, and the widget higher.
                    var height by remember { mutableStateOf(size.height) }
                    AndroidView(
                        modifier = Modifier.fillMaxWidth().height(height),
                        factory = { context ->
                            val view = WebView(context)
                            showCheck(view, checkPage(siteKey, size), origin(serverUrl), { token(it) }, { failed(it) }) { drawn ->
                                height = checkHeight(size, drawn)
                            }
                            view
                        },
                    )
                }
            }
        },
        confirmButton = {},
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.common_cancel)) } },
    )
}

/**
 * The sizes of Cloudflare's widget, a CSS pixel of the check's page being a dp: as wide as its
 * place, 300 at least, and 65 high; or the compact one, 150 by 140, for a narrower place.
 */
internal enum class CheckSize(val turnstile: String, val height: Dp, val below: Dp) {
    FLEXIBLE("flexible", 72.dp, 7.dp),
    COMPACT("compact", 148.dp, 8.dp),
}

/** The widget that fits a place [width] wide. */
internal fun checkSizeFor(width: Dp): CheckSize = if (width >= 300.dp) CheckSize.FLEXIBLE else CheckSize.COMPACT

/**
 * The height of the check's view for a widget of [size] drawn [drawn] high: the widget with the room the size keeps
 * below it, never lower than the size, and never higher than [CHECK_HIGHEST], whatever a page might say.
 */
internal fun checkHeight(size: CheckSize, drawn: Dp): Dp =
    (drawn + size.below).coerceIn(size.height, maxOf(size.height, CHECK_HIGHEST))

/** The highest the check's view grows, a widget's words at the largest font. */
internal val CHECK_HIGHEST = 320.dp

/** The page that runs the check with [siteKey], its widget of [size]. */
internal fun checkPage(siteKey: String, size: CheckSize): String {
    val key = JsonPrimitive(siteKey).toString()
    val widget = JsonPrimitive(size.turnstile).toString()
    return """
        <!doctype html>
        <html><head><meta name="viewport" content="width=device-width,initial-scale=1">
        <script>
          function shown() {
            turnstile.render('#check', {
              sitekey: $key,
              size: $widget,
              callback: function (token) { location.href = '$ANSWER_SCHEME://solved#' + encodeURIComponent(token); },
              'error-callback': function () { location.href = '$ANSWER_SCHEME://failed'; }
            });
            var check = document.getElementById('check');
            new ResizeObserver(function () {
              location.href = '$ANSWER_SCHEME://height#' + Math.ceil(check.getBoundingClientRect().height);
            }).observe(check);
          }
          function unread() { location.href = '$ANSWER_SCHEME://unread'; }
        </script>
        <script src="https://challenges.cloudflare.com/turnstile/v0/api.js?onload=shown" async defer
          onerror="unread()" onload="window.turnstile || unread()"></script>
        </head><body style="margin:0"><div id="check"></div></body></html>
    """.trimIndent()
}

/** `https://diet.example.org/api/` → `https://diet.example.org/`. */
private fun origin(serverUrl: String): String {
    val url = serverUrl.toHttpUrlOrNull() ?: return "about:blank"
    return url.newBuilder().encodedPath("/").query(null).build().toString()
}

/** Sets [view] up for the check and loads the check's [page] into it. */
@SuppressLint("SetJavaScriptEnabled")
private fun showCheck(
    view: WebView,
    page: String,
    origin: String,
    onToken: (String) -> Unit,
    onFailed: (CheckFailure) -> Unit,
    onDrawn: (Dp) -> Unit,
) {
    // The check runs Cloudflare's script, which reaches no file and no content of the phone.
    val settings = view.settings
    settings.javaScriptEnabled = true
    settings.domStorageEnabled = true
    settings.allowFileAccess = false
    settings.allowContentAccess = false
    // Cloudflare's widget is drawn at the sizes it is made for: a larger font of the phone, which a WebView applies to
    // every frame, makes its words overflow a frame of a fixed height and covers its box. The window's own words still
    // follow the phone's font.
    settings.textZoom = 100
    // Its answer comes back as a navigation to an address of the app's own scheme, which goes
    // nowhere, so no object of the app is open to the page's scripts. Any other navigation, a link
    // the check might show, is not followed.
    view.webViewClient = object : WebViewClient() {
        override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean {
            val answer = request.url.takeIf { request.isForMainFrame && it.scheme == ANSWER_SCHEME }
            when (answer?.host) {
                "solved" -> answer?.fragment?.takeIf { it.isNotEmpty() }?.let(onToken) ?: onFailed(CheckFailure.NOT_SOLVED)
                "failed" -> onFailed(CheckFailure.NOT_SOLVED)
                "unread" -> onFailed(CheckFailure.NOT_LOADED)
                // How high the widget is drawn, in the page's pixels, which are dp.
                "height" -> answer?.fragment?.toIntOrNull()?.takeIf { it > 0 }?.let { onDrawn(it.dp) }
            }
            return true
        }
    }
    view.loadDataWithBaseURL(origin, page, "text/html", "utf-8", null)
}

/** The scheme of the address the check's answer comes back to: it names no place. */
private const val ANSWER_SCHEME = "dietapp-check"
