package com.dwyanelin.run.di

import com.dwyanelin.run.BuildConfig
import com.dwyanelin.run.core.data.updater.UpdateRuntimeConfig
import com.dwyanelin.run.core.domain.model.AppVersion
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
public object AppConfigModule {
    @Provides
    @Singleton
    public fun provideUpdateRuntimeConfig(): UpdateRuntimeConfig = UpdateRuntimeConfig(
        installedVersion = AppVersion(
            code = BuildConfig.VERSION_CODE,
            name = BuildConfig.VERSION_NAME
        ),
        githubRepository = BuildConfig.GITHUB_REPOSITORY
    )
}
