// Copyright (C) 2026 White Ravens. AGPL-3.0-only with an additional term; see LICENSE and NOTICE.

package net.whiteravens.dietapp.data.update

import android.content.Intent
import kotlinx.coroutines.flow.StateFlow

/** Why getting a newer build stopped. */
enum class UpdateFailure {
    /** The version file names a file outside the channel's addresses: nothing was fetched. */
    NOT_FROM_CHANNEL,

    /** The download failed or was cut short. */
    DOWNLOAD,

    /** The file downloaded is not the one the version file describes. */
    CHECKSUM,

    /** The file is another application, or this one signed with another key. */
    NOT_OURS,

    /** The system's installer refused it. */
    INSTALL,

    /** The user said no to the system's question. */
    CANCELLED,

    /** Samsung's check of where it comes from stopped it, as its Auto Blocker does with all but what the stores install. */
    AUTO_BLOCKER,

    /** The phone's check of applications, such as Google Play Protect, stopped it. */
    PROTECTION,
}

/** Where getting a newer build stands. */
sealed interface UpdateStep {
    data object Idle : UpdateStep

    data class Downloading(val done: Long, val of: Long) : UpdateStep

    data object Checking : UpdateStep

    /** The file is with the system's installer, which asks the user. */
    data object Handed : UpdateStep

    data class Failed(val why: UpdateFailure, val detail: String? = null) : UpdateStep
}

/**
 * Gets a newer build the channel named and hands it to the system's installer, which always asks the user before it
 * installs. Every build handed out outside Google Play has one, `UpdateInstaller` (src/selfUpdate); the Play build
 * (`-Pplay`) has `NoInstaller` (src/play), for Google Play updates an application itself and allows no other way.
 */
interface Installer {
    val step: StateFlow<UpdateStep>

    /** The question the system's installer asks the user, until the application's screen in front starts it. */
    val question: StateFlow<Intent?>

    /** Whether the phone lets this application install applications. */
    fun allowed(): Boolean

    /** The system's page where this application is allowed to install applications. */
    fun allowance(): Intent

    /**
     * The page of Samsung's Auto Blocker, or null on a phone without one. While it is on, an update of this
     * application is stopped; whether it is on, Samsung lets no application read.
     */
    fun autoBlocker(): Intent?

    /** Downloads the build [version] names, checks it and hands it to the system's installer. */
    suspend fun get(version: VersionFile)

    /** The screen in front started the system's question: it is not asked again. */
    fun asked()

    /** Back to the start, with no file, no session and no question left behind. */
    fun reset()
}
