package app.orbit.di

import app.orbit.update.GitHubReleaseSource
import app.orbit.update.ReleaseSource
import app.orbit.update.SystemUpdateInstaller
import app.orbit.update.UpdateInstaller
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent

/** SET-19: what [app.orbit.update.AppUpdater] reads builds from and installs them with. */
@Module
@InstallIn(SingletonComponent::class)
abstract class UpdateModule {
    @Binds
    abstract fun bindReleaseSource(impl: GitHubReleaseSource): ReleaseSource

    @Binds
    abstract fun bindUpdateInstaller(impl: SystemUpdateInstaller): UpdateInstaller
}
