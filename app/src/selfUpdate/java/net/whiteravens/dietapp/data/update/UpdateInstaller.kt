// Copyright (C) 2026 White Ravens. AGPL-3.0-only with an additional term; see LICENSE and NOTICE.

package net.whiteravens.dietapp.data.update

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInfo
import android.content.pm.PackageInstaller
import android.content.pm.PackageManager
import android.os.Build
import android.provider.Settings
import androidx.core.content.IntentCompat
import androidx.core.net.toUri
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.getAndUpdate
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.io.IOException
import java.security.MessageDigest
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import javax.inject.Singleton

internal class UpdateException(val why: UpdateFailure, message: String? = null) : Exception(message)

/** What an answer of the system's installer means for the application. */
internal enum class InstallAnswer {
    /** The system asks the user: its question is to be shown. */
    ASK,

    /** Installed: the application ends, and starts anew. */
    DONE,

    /** The user said no. */
    CANCELLED,

    /** Samsung's check of where an application comes from stopped it, as its Auto Blocker does while it is on. */
    AUTO_BLOCKER,

    /** The phone's check of applications, such as Google Play Protect, did not let it through. */
    PROTECTION,

    /** The system's installer refused the build. */
    FAILED,

    /** A session the application is not waiting on, or no longer: nothing is shown. */
    NOT_OURS,
}

/**
 * What the answer [status] about the install session [session] means, with the system's words [message] beside it and
 * [ours] the sessions the application is waiting on (`PackageInstaller.mySessions`): a question is shown only for one
 * of them.
 */
internal fun installAnswer(status: Int, message: String?, session: Int, ours: Set<Int>): InstallAnswer = when (status) {
    PackageInstaller.STATUS_PENDING_USER_ACTION -> if (session in ours) InstallAnswer.ASK else InstallAnswer.NOT_OURS
    PackageInstaller.STATUS_SUCCESS -> InstallAnswer.DONE
    PackageInstaller.STATUS_FAILURE_ABORTED -> aborted(message.orEmpty())
    else -> InstallAnswer.FAILED
}

/**
 * What ended a session the system calls aborted. It calls so the user's no, a session the application dropped itself,
 * and one the phone's protection stopped after the user agreed, and only its words tell them apart: `User rejected
 * permissions` and `Session was abandoned` are Android's, the same from 10 to 17, and so is the name of a failed
 * verification. Samsung's end with `unknown source package`: `Self update is blocked by unknown source package`, said
 * with no window of its own, where Auto Blocker stops an application that updates itself, and `User rejected
 * installing unknown source package` once the window of its check was closed.
 */
private fun aborted(message: String): InstallAnswer = when {
    message.isBlank() || "User rejected permissions" in message -> InstallAnswer.CANCELLED
    "Session was abandoned" in message -> InstallAnswer.NOT_OURS
    "unknown source package" in message -> InstallAnswer.AUTO_BLOCKER
    message.startsWith("INSTALL_FAILED_VERIFICATION") -> InstallAnswer.PROTECTION
    else -> InstallAnswer.FAILED
}

/** Downloads a build into a file, held to the size and the SHA-256 its version file gives. */
internal class ApkDownload(private val client: OkHttpClient) {
    /** Fetches [address] into [into]; a file that is not the one described is deleted, and the failure thrown. */
    fun fetch(address: String, size: Long, sha256: String, into: File, progress: (Long) -> Unit) {
        val digest = MessageDigest.getInstance("SHA-256")
        try {
            client.newCall(Request.Builder().url(address).build()).execute().use { response ->
                if (!response.isSuccessful) throw UpdateException(UpdateFailure.DOWNLOAD, "HTTP ${response.code}")
                response.body.byteStream().use { input ->
                    into.outputStream().use { output ->
                        val buffer = ByteArray(64 * 1024)
                        var total = 0L
                        while (true) {
                            val read = input.read(buffer)
                            if (read < 0) break
                            total += read
                            // More than the version file says is another file, whatever follows.
                            if (total > size) throw UpdateException(UpdateFailure.CHECKSUM)
                            digest.update(buffer, 0, read)
                            output.write(buffer, 0, read)
                            progress(total)
                        }
                        if (total < size) throw UpdateException(UpdateFailure.DOWNLOAD, "$total of $size bytes")
                    }
                }
            }
            val got = digest.digest().joinToString("") { "%02x".format(it) }
            if (!got.equals(sha256, ignoreCase = true)) throw UpdateException(UpdateFailure.CHECKSUM)
        } catch (failure: UpdateException) {
            into.delete()
            throw failure
        } catch (failure: IOException) {
            into.delete()
            throw UpdateException(UpdateFailure.DOWNLOAD, failure.message)
        }
    }
}

/** Whether a downloaded file is this application, signed with the key this one is signed with. */
internal class ApkCheck(private val context: Context) {
    fun isOurs(apk: File): Boolean {
        val packages = context.packageManager
        val archive = packages.getPackageArchiveInfo(apk.path, SIGNERS_OF_A_FILE) ?: return false
        if (archive.packageName != context.packageName) return false
        val signedAs = signers(archive)
        return signedAs.isNotEmpty() && signedAs == signers(packages.getPackageInfo(context.packageName, PackageManager.GET_SIGNING_CERTIFICATES))
    }

    private fun signers(info: PackageInfo): Set<String> =
        info.signingInfo?.apkContentsSigners.orEmpty().map { signature ->
            MessageDigest.getInstance("SHA-256").digest(signature.toByteArray()).joinToString("") { "%02x".format(it) }
        }.toSet()

    private companion object {
        /**
         * Asked for both ways: Android 10 reads the signers of a file only when asked the old way, and gives them in
         * the new field only when asked the new one. With the new one alone it names none, and every build downloaded
         * there would be taken for another application's.
         */
        @Suppress("DEPRECATION")
        const val SIGNERS_OF_A_FILE = PackageManager.GET_SIGNING_CERTIFICATES or PackageManager.GET_SIGNATURES
    }
}

/**
 * Downloads a newer build, checks it and hands it to the system's installer, which always asks the
 * user before it installs. The file is kept in the application's cache, and deleted once the system
 * has it, and when the user puts the build off.
 */
@Singleton
class UpdateInstaller @Inject constructor(@ApplicationContext private val context: Context) : Installer {
    private val download = ApkDownload(OkHttpClient.Builder().readTimeout(60, TimeUnit.SECONDS).build())
    private val check = ApkCheck(context)
    private val folder get() = File(context.cacheDir, "updates")

    private val _step = MutableStateFlow<UpdateStep>(UpdateStep.Idle)
    override val step: StateFlow<UpdateStep> = _step.asStateFlow()

    private val _question = MutableStateFlow<Intent?>(null)

    override val question: StateFlow<Intent?> = _question.asStateFlow()

    override fun allowed(): Boolean = context.packageManager.canRequestPackageInstalls()

    override fun allowance(): Intent = Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, "package:${context.packageName}".toUri())

    /** Opened by its action, as the phone's own settings open it. */
    override fun autoBlocker(): Intent? =
        Intent("com.samsung.android.rampart.action.MAIN_SETTING_ACTIVITY").setPackage("com.samsung.android.rampart")
            .takeIf { context.packageManager.resolveActivity(it, 0) != null }

    override suspend fun get(version: VersionFile) {
        val before = _step.getAndUpdate { if (it.busy) it else UpdateStep.Downloading(0, version.size) }
        if (before.busy) return
        runCatching { withContext(Dispatchers.IO) { fetchAndHand(version) } }.onFailure { failure ->
            _step.value =
                if (failure is UpdateException) UpdateStep.Failed(failure.why, failure.message) else UpdateStep.Failed(UpdateFailure.INSTALL, failure.message)
        }
    }

    /** Whether a build is being got: another one is not started beside it. */
    private val UpdateStep.busy get() = this is UpdateStep.Downloading || this == UpdateStep.Checking

    private fun fetchAndHand(version: VersionFile) {
        val channel = UpdateChannel.of(context) ?: throw UpdateException(UpdateFailure.NOT_FROM_CHANNEL)
        val address = channel.addressOf(version.apk) ?: throw UpdateException(UpdateFailure.NOT_FROM_CHANNEL)
        folder.deleteRecursively()
        folder.mkdirs()
        val apk = File(folder, "update.apk")
        download.fetch(address, version.size, version.sha256, apk) { done -> _step.value = UpdateStep.Downloading(done, version.size) }
        _step.value = UpdateStep.Checking
        if (!check.isOurs(apk)) {
            apk.delete()
            throw UpdateException(UpdateFailure.NOT_OURS)
        }
        hand(apk)
        apk.delete()
    }

    /** Writes [apk] into an install session and commits it; the system answers [UpdateStatusReceiver] with [STATUS]. */
    private fun hand(apk: File) {
        val installer = context.packageManager.packageInstaller
        abandonSessions()
        val params = PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL).apply {
            setAppPackageName(context.packageName)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) setRequireUserAction(PackageInstaller.SessionParams.USER_ACTION_REQUIRED)
        }
        val id = installer.createSession(params)
        try {
            installer.openSession(id).use { session ->
                apk.inputStream().use { input ->
                    session.openWrite("base.apk", 0, apk.length()).use { output ->
                        input.copyTo(output)
                        session.fsync(output)
                    }
                }
                val answer = Intent(context, UpdateStatusReceiver::class.java).setAction(STATUS)
                // Mutable, for the system writes the session's status into it; to a receiver nothing else can reach.
                val pending = PendingIntent.getBroadcast(context, id, answer, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_MUTABLE)
                // Said before the system has the session, so that its answer, however soon, is the last word.
                _step.value = UpdateStep.Handed
                session.commit(pending.intentSender)
            }
        } catch (failure: Exception) {
            installer.abandonSession(id)
            throw UpdateException(UpdateFailure.INSTALL, failure.message)
        }
    }

    /**
     * What the system answered of a session ([UpdateStatusReceiver]): the question it asks the user, kept for the
     * screen in front to start ([question]), or the end of it. A question is kept only for a session the application
     * is waiting on. A build installed ends the application, which starts anew.
     */
    fun received(status: Intent) {
        val ours = context.packageManager.packageInstaller.mySessions.map { session -> session.sessionId }.toSet()
        val message = status.getStringExtra(PackageInstaller.EXTRA_STATUS_MESSAGE)
        val answer = installAnswer(
            status.getIntExtra(PackageInstaller.EXTRA_STATUS, PackageInstaller.STATUS_FAILURE),
            message,
            status.getIntExtra(PackageInstaller.EXTRA_SESSION_ID, -1),
            ours,
        )
        when (answer) {
            InstallAnswer.ASK -> _question.value = IntentCompat.getParcelableExtra(status, Intent.EXTRA_INTENT, Intent::class.java)
            InstallAnswer.DONE -> _step.value = UpdateStep.Idle
            InstallAnswer.CANCELLED -> _step.value = UpdateStep.Failed(UpdateFailure.CANCELLED)
            InstallAnswer.AUTO_BLOCKER -> _step.value = UpdateStep.Failed(UpdateFailure.AUTO_BLOCKER)
            InstallAnswer.PROTECTION -> _step.value = UpdateStep.Failed(UpdateFailure.PROTECTION)
            InstallAnswer.FAILED -> _step.value = UpdateStep.Failed(UpdateFailure.INSTALL, message)
            InstallAnswer.NOT_OURS -> Unit
        }
    }

    override fun asked() {
        _question.value = null
    }

    override fun reset() {
        folder.deleteRecursively()
        abandonSessions()
        _question.value = null
        _step.value = UpdateStep.Idle
    }

    /** A session handed over before and never answered, such as one whose question was left open, goes. */
    private fun abandonSessions() {
        val installer = context.packageManager.packageInstaller
        installer.mySessions.forEach { session -> runCatching { installer.abandonSession(session.sessionId) } }
    }

    companion object {
        /** The action of the intent the system answers an install session with. */
        const val STATUS = "net.whiteravens.dietapp.UPDATE_STATUS"
    }
}
