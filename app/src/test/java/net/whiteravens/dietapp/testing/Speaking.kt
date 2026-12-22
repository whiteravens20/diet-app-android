// Copyright (C) 2026 White Ravens. AGPL-3.0-only with an additional term; see LICENSE and NOTICE.

package net.whiteravens.dietapp.testing

import java.util.Locale

/** Runs [block] with the application speaking [language], as it does once the phone's settings choose that for it; the one before comes back after. */
inline fun <T> speaking(language: String, block: () -> T): T {
    val before = Locale.getDefault()
    Locale.setDefault(Locale.forLanguageTag(language))
    try {
        return block()
    } finally {
        Locale.setDefault(before)
    }
}
