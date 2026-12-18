// Copyright (C) 2026 White Ravens. AGPL-3.0-only with an additional term; see LICENSE and NOTICE.

package net.whiteravens.dietapp.testing

import android.os.Looper
import android.util.Log
import org.junit.runner.notification.Failure
import org.junit.runner.notification.RunListener

/**
 * Compose throws "performMeasureAndLayout called during measure layout" when a pass of its layout begins while another
 * is going on for the same window. A journey met it now and then: on the main thread, with no other pass on that
 * thread's stack, so another thread was in one. When it comes, every thread's stack goes to the log under [TAG], to
 * name that thread: at once where it ends the app, and as soon as the test fails where Espresso carried it there.
 */
internal object MeasureRace {
    const val TAG = "MeasureRace"
    private const val SIGN = "performMeasureAndLayout called during measure layout"

    /** Whether [thrown], or what caused it, is that exception. */
    fun isRace(thrown: Throwable?): Boolean = generateSequence(thrown) { it.cause }.any { it.message?.contains(SIGN) == true }

    /** Writes every thread's stack to the log, a thread to an entry, with [why] before them. */
    fun dump(why: String) {
        Log.e(TAG, "== $why: the stack of every thread")
        Thread.getAllStackTraces().forEach { (thread, stack) ->
            // An entry of the log holds some 4000 characters: a long stack is written in parts.
            stack.toList().chunked(40).forEachIndexed { part, frames ->
                Log.e(TAG, "-- ${thread.name} (${thread.state}, part ${part + 1})\n" + frames.joinToString("\n") { "    at $it" })
            }
        }
    }

    /**
     * Has the main thread write the stacks before it ends the app, then hands the exception on as before: to the handler
     * the process has when it comes, which reports the crash.
     */
    fun watchTheMainThread() {
        Looper.getMainLooper().thread.uncaughtExceptionHandler = Thread.UncaughtExceptionHandler { thread, thrown ->
            if (isRace(thrown)) dump("the app ends on ${thread.name}")
            Thread.getDefaultUncaughtExceptionHandler()?.uncaughtException(thread, thrown)
        }
    }
}

/** Writes the stacks when a test fails with that exception, as Espresso hands it on from the main thread. */
class MeasureRaceListener : RunListener() {
    override fun testFailure(failure: Failure) {
        if (MeasureRace.isRace(failure.exception)) MeasureRace.dump("${failure.description} failed")
    }
}
