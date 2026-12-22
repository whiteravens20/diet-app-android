// Copyright (C) 2026 White Ravens. AGPL-3.0-only with an additional term; see LICENSE and NOTICE.

package net.whiteravens.dietapp.data.config

import android.app.LocaleManager
import android.content.Context
import android.os.Build
import java.util.Locale

/**
 * The language the application speaks now: the one chosen for it on the phone, or the phone's own. The API names dishes
 * and foods in it, so what was read while the application spoke another one is named in that one.
 */
fun appLanguage(): String = Locale.getDefault().language

/** Whether a language was chosen for the application alone, which Android 13 and later let the user do. */
fun Context.hasOwnLanguage(): Boolean =
    Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !getSystemService(LocaleManager::class.java).applicationLocales.isEmpty

/**
 * The first of the phone's own languages, with the region the phone is in, whatever language was chosen for the
 * application: a phone in Poland whose application speaks American English is still in Poland.
 */
fun Context.phoneLocale(): Locale {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return Locale.getDefault()
    val languages = getSystemService(LocaleManager::class.java).systemLocales
    return if (languages.isEmpty) Locale.getDefault() else languages[0]
}
