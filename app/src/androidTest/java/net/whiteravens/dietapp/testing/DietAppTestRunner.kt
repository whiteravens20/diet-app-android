// Copyright (C) 2026 White Ravens. AGPL-3.0-only with an additional term; see LICENSE and NOTICE.

package net.whiteravens.dietapp.testing

import android.os.Build
import android.os.Bundle
import androidx.test.runner.AndroidJUnitRunner
import net.whiteravens.dietapp.data.config.LOCAL_NETWORK_PERMISSION
import net.whiteravens.dietapp.data.config.LOCAL_NETWORK_PERMISSION_SINCE

/**
 * The runner of the screens' tests. On Android 17 and later it gives the app the permission to
 * reach the local network, where the test instance is (the emulator's host), as a person with a
 * server at home gives it at the first start. Each test runs in an instrumentation of its own,
 * after the app's data and permissions were cleared, so each is given it again. It also has every
 * thread's stack written to the log when Compose's layout meets a pass of another thread
 * ([MeasureRace]).
 */
class DietAppTestRunner : AndroidJUnitRunner() {
    override fun onCreate(arguments: Bundle) {
        // A pass of Compose's layout that meets another on its way names the thread of the other ([MeasureRace]).
        val listeners = listOfNotNull(arguments.getString("listener"), MeasureRaceListener::class.java.name)
        arguments.putString("listener", listeners.joinToString(","))
        super.onCreate(arguments)
        MeasureRace.watchTheMainThread()
    }

    override fun onStart() {
        if (Build.VERSION.SDK_INT >= LOCAL_NETWORK_PERMISSION_SINCE) {
            uiAutomation.grantRuntimePermission(targetContext.packageName, LOCAL_NETWORK_PERMISSION)
        }
        super.onStart()
    }
}
