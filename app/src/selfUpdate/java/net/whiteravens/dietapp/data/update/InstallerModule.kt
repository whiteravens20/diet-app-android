// Copyright (C) 2026 White Ravens. AGPL-3.0-only with an additional term; see LICENSE and NOTICE.

package net.whiteravens.dietapp.data.update

import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent

/** A build handed out outside Google Play gets its newer builds itself. */
@Module
@InstallIn(SingletonComponent::class)
abstract class InstallerModule {
    @Binds
    abstract fun installer(installer: UpdateInstaller): Installer
}
