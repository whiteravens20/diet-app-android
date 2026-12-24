// Copyright (C) 2026 White Ravens. AGPL-3.0-only with an additional term; see LICENSE and NOTICE.

package net.whiteravens.dietapp.data.update

import android.content.Intent
import android.provider.Settings
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import javax.inject.Inject
import javax.inject.Singleton

/**
 * The stores' build has this one: the store updates the application, which downloads and installs nothing itself. The
 * build asks no channel, so nothing offers a build to get, and none of this is ever asked.
 */
@Singleton
class NoInstaller @Inject constructor() : Installer {
    override val step: StateFlow<UpdateStep> = MutableStateFlow<UpdateStep>(UpdateStep.Idle).asStateFlow()

    override val question: StateFlow<Intent?> = MutableStateFlow<Intent?>(null).asStateFlow()

    override fun allowed(): Boolean = false

    override fun allowance(): Intent = Intent(Settings.ACTION_APPLICATION_SETTINGS)

    override fun autoBlocker(): Intent? = null

    override suspend fun get(version: VersionFile) = Unit

    override fun asked() = Unit

    override fun reset() = Unit
}

/** The stores' build gets no builds of its own. */
@Module
@InstallIn(SingletonComponent::class)
abstract class InstallerModule {
    @Binds
    abstract fun installer(installer: NoInstaller): Installer
}
