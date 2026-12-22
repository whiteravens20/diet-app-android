// Copyright (C) 2026 White Ravens. AGPL-3.0-only with an additional term; see LICENSE and NOTICE.

package net.whiteravens.dietapp.ui.screens.profiles

import android.content.Context
import dagger.hilt.android.qualifiers.ApplicationContext
import net.whiteravens.dietapp.data.config.phoneLocale
import java.util.Locale
import javax.inject.Inject
import javax.inject.Singleton

/** The unit weights are shown and typed in on this phone, whose region ([phone]) decides where the account names none. */
@Singleton
class WeightUnits(private val phone: () -> Locale) {
    @Inject
    constructor(@ApplicationContext context: Context) : this({ context.phoneLocale() })

    /** The unit [account] names, or that of where the phone is. */
    fun of(account: String?): WeightUnit = WeightUnit.of(account, phone())
}
