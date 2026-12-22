// Copyright (C) 2026 White Ravens. AGPL-3.0-only with an additional term; see LICENSE and NOTICE.

package net.whiteravens.dietapp.data.local

import net.whiteravens.dietapp.data.config.appLanguage
import net.whiteravens.dietapp.domain.MealPlan
import javax.inject.Inject
import javax.inject.Singleton

/**
 * The plans the app read or changed since it was started, as a screen shows them: each is what the copy in the cache's
 * database holds of it, without the time a copy takes to be read. The ones asked for last stay, and all of them go with the
 * copies when the session ends.
 */
@Singleton
class PlansAtHand(private val language: () -> String, private val now: () -> Long) {
    @Inject
    constructor() : this(::appLanguage, System::currentTimeMillis)

    /** The language the application spoke when it last asked for a plan, and since when: from the start, or from a moment of this run of it. */
    private var spoken = language()
    private var spokenSince = 0L

    private val plans = object : LinkedHashMap<String, MealPlan>(MOST, 0.75f, true) {
        override fun removeEldestEntry(eldest: Map.Entry<String, MealPlan>): Boolean = size > MOST
    }

    @Synchronized
    operator fun get(id: String): MealPlan? {
        hear()
        return plans[id]
    }

    /** Has [plan], as the server has just answered it, in the place of what was at hand of it. */
    @Synchronized
    fun take(plan: MealPlan) {
        plans[plan.id] = plan
    }

    /** [copy], read from the database, or what is at hand of the plan already: a change was answered while the copy was read. */
    @Synchronized
    fun orNewer(copy: MealPlan): MealPlan = plans.getOrPut(copy.id) { copy }

    /** Whether [plan] was read before the application went over to the language it speaks now: its dishes are named in the one before. */
    @Synchronized
    fun inAnotherLanguage(plan: MealPlan): Boolean {
        hear()
        return plan.syncedAt?.let { it < spokenSince } == true
    }

    private fun hear() {
        if (language() == spoken) return
        spoken = language()
        spokenSince = now()
    }

    @Synchronized
    fun forget(id: String) {
        plans.remove(id)
    }

    @Synchronized
    fun forgetAll() = plans.clear()

    private companion object {
        /** As many as a page of the list has. */
        const val MOST = 20
    }
}
