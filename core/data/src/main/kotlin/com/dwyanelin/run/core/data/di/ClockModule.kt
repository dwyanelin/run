package com.dwyanelin.run.core.data.di

import com.dwyanelin.run.core.domain.port.Clock
import com.dwyanelin.run.core.domain.port.IdGenerator
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import java.util.UUID
import javax.inject.Qualifier
import javax.inject.Singleton
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob

@Qualifier
@Retention(AnnotationRetention.BINARY)
public annotation class ApplicationScope

@Module
@InstallIn(SingletonComponent::class)
public object ClockModule {
    @Provides
    @Singleton
    public fun provideSystemClock(): Clock = Clock { System.currentTimeMillis() }

    @Provides
    @Singleton
    public fun provideIdGenerator(): IdGenerator = IdGenerator { UUID.randomUUID().toString() }

    @Provides
    @Singleton
    @ApplicationScope
    public fun provideApplicationScope(): CoroutineScope =
        CoroutineScope(SupervisorJob() + Dispatchers.Default)
}
