// Copyright (C) 2026 White Ravens. AGPL-3.0-only with an additional term; see LICENSE and NOTICE.

package net.whiteravens.dietapp.data.update

import android.content.pm.PackageInstaller
import org.junit.Assert.assertEquals
import org.junit.Test

class InstallAnswerTest {
    /** What a session the system calls aborted means, with the system's words of it. */
    private fun aborted(message: String?) = installAnswer(PackageInstaller.STATUS_FAILURE_ABORTED, message, 7, emptySet())

    @Test
    fun aQuestionIsShownOnlyForASessionTheApplicationIsWaitingOn() {
        assertEquals(InstallAnswer.ASK, installAnswer(PackageInstaller.STATUS_PENDING_USER_ACTION, null, 7, setOf(3, 7)))
        // What another application sends as the installer's question names a session that is not the application's.
        assertEquals(InstallAnswer.NOT_OURS, installAnswer(PackageInstaller.STATUS_PENDING_USER_ACTION, null, 9, setOf(3, 7)))
        assertEquals(InstallAnswer.NOT_OURS, installAnswer(PackageInstaller.STATUS_PENDING_USER_ACTION, null, -1, emptySet()))
    }

    @Test
    fun theEndOfASessionIsTakenAsTheSystemSaysIt() {
        assertEquals(InstallAnswer.DONE, installAnswer(PackageInstaller.STATUS_SUCCESS, "INSTALL_SUCCEEDED", 7, emptySet()))
        assertEquals(
            InstallAnswer.FAILED,
            installAnswer(PackageInstaller.STATUS_FAILURE_INVALID, "INSTALL_FAILED_INVALID_APK", 7, setOf(7)),
        )
    }

    @Test
    fun theUsersNoIsCalledCancelled() {
        assertEquals(InstallAnswer.CANCELLED, aborted("INSTALL_FAILED_ABORTED: User rejected permissions"))
        // Nothing said beside it: what the system's own description of the status names first.
        assertEquals(InstallAnswer.CANCELLED, aborted(null))
    }

    @Test
    fun aSessionTheApplicationDroppedItselfSaysNothing() {
        assertEquals(InstallAnswer.NOT_OURS, aborted("INSTALL_FAILED_ABORTED: Session was abandoned"))
    }

    @Test
    fun whatThePhoneStoppedAfterTheUserAgreedIsNotCalledCancelled() {
        // Samsung's Auto Blocker, of an application that updates itself, and its check's window once closed.
        assertEquals(InstallAnswer.AUTO_BLOCKER, aborted("INSTALL_FAILED_ABORTED: Self update is blocked by unknown source package"))
        assertEquals(InstallAnswer.AUTO_BLOCKER, aborted("INSTALL_FAILED_ABORTED: User rejected installing unknown source package"))
        // Google Play Protect, and any other check the system calls its verification.
        assertEquals(InstallAnswer.PROTECTION, aborted("INSTALL_FAILED_VERIFICATION_FAILURE"))
        assertEquals(InstallAnswer.PROTECTION, aborted("INSTALL_FAILED_VERIFICATION_TIMEOUT: Verification timed out"))
        // What no one here knows is said in the system's words.
        assertEquals(InstallAnswer.FAILED, aborted("INSTALL_FAILED_ABORTED: Refused by the maker's own rule"))
    }
}
