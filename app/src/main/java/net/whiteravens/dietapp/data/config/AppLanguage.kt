// Copyright (C) 2026 White Ravens. AGPL-3.0-only with an additional term; see LICENSE and NOTICE.

package net.whiteravens.dietapp.data.config

import android.app.LocaleManager
import android.content.Context
import android.os.Build
import java.util.Locale

/**
 * The first of the phone's own languages, with the region the phone is in, whatever language was chosen for the
 * application: a phone in Poland whose application speaks American English is still in Poland.
 */
fun Context.phoneLocale(): Locale {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return Locale.getDefault()
    val languages = getSystemService(LocaleManager::class.java).systemLocales
    return if (languages.isEmpty) Locale.getDefault() else languages[0]
}
