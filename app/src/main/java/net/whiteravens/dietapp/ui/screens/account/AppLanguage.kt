// Copyright (C) 2026 White Ravens. AGPL-3.0-only with an additional term; see LICENSE and NOTICE.

package net.whiteravens.dietapp.ui.screens.account

import android.content.Context
import android.content.Intent
import android.os.Build
import android.provider.Settings
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.core.net.toUri
import androidx.lifecycle.compose.LifecycleResumeEffect
import net.whiteravens.dietapp.R
import net.whiteravens.dietapp.data.config.hasOwnLanguage
import java.util.Locale

/**
 * The page of the phone's settings where a language is chosen for the application alone, which the phone keeps; null
 * where the phone has none, as before Android 13.
 */
internal fun Context.appLanguagePage(): Intent? {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return null
    return Intent(Settings.ACTION_APP_LOCALE_SETTINGS, "package:$packageName".toUri()).takeIf { it.resolveActivity(packageManager) != null }
}

/**
 * The language of the application's texts, named in itself: as the phone's, or as the application's own where one was
 * chosen for it. Read again whenever the screen comes back: the phone's language chosen again in place of the same one of
 * the application's own changes no text, and Android does not make the screen anew for it.
 */
@Composable
internal fun appLanguageSaid(): String {
    val context = LocalContext.current
    var own by remember(context) { mutableStateOf(context.hasOwnLanguage()) }
    LifecycleResumeEffect(context) {
        own = context.hasOwnLanguage()
        onPauseOrDispose {}
    }
    val language = Locale.forLanguageTag(stringResource(R.string.api_language))
    val name = language.getDisplayLanguage(language)
    return if (own) name.replaceFirstChar { it.titlecase(language) } else stringResource(R.string.app_language_phone, name)
}
