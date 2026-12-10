package com.dwyanelin.run.core.data.di

import com.dwyanelin.run.core.domain.port.Clock
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
public object ClockModule {
    @Provides
    @Singleton
    public fun provideSystemClock(): Clock = Clock { System.currentTimeMillis() }
}
