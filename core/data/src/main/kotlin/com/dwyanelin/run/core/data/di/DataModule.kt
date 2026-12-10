package com.dwyanelin.run.core.data.di

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.preferencesDataStoreFile
import androidx.room.Room
import com.dwyanelin.run.core.data.local.PureRunDatabase
import com.dwyanelin.run.core.data.local.RoomWorkoutRepository
import com.dwyanelin.run.core.data.local.WorkoutDao
import com.dwyanelin.run.core.data.location.AndroidForegroundServiceBridge
import com.dwyanelin.run.core.data.location.ForegroundServiceBridge
import com.dwyanelin.run.core.data.location.FusedLocationStream
import com.dwyanelin.run.core.data.location.RunSessionCoordinator
import com.dwyanelin.run.core.data.preferences.DataStoreDetectionConfigRepository
import com.dwyanelin.run.core.data.updater.AndroidFileProviderUriProvider
import com.dwyanelin.run.core.data.updater.GitHubAppUpdateRepository
import com.dwyanelin.run.core.data.updater.HttpsUrlConnectionClient
import com.dwyanelin.run.core.data.updater.UpdateHttpClient
import com.dwyanelin.run.core.data.updater.UpdateUriProvider
import com.dwyanelin.run.core.domain.port.ActiveRunController
import com.dwyanelin.run.core.domain.port.AppUpdateRepository
import com.dwyanelin.run.core.domain.port.DetectionConfigRepository
import com.dwyanelin.run.core.domain.port.LocationStream
import com.dwyanelin.run.core.domain.port.WorkoutRepository
import com.google.android.gms.location.FusedLocationProviderClient
import com.google.android.gms.location.LocationServices
import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import java.io.File
import javax.inject.Qualifier
import javax.inject.Singleton

@Qualifier
@Retention(AnnotationRetention.BINARY)
public annotation class UpdatesCacheDir

@Module
@InstallIn(SingletonComponent::class)
public abstract class DataBindsModule {
    @Binds
    @Singleton
    public abstract fun bindWorkoutRepository(impl: RoomWorkoutRepository): WorkoutRepository

    @Binds
    @Singleton
    public abstract fun bindDetectionConfigRepository(
        impl: DataStoreDetectionConfigRepository
    ): DetectionConfigRepository

    @Binds
    @Singleton
    public abstract fun bindLocationStream(impl: FusedLocationStream): LocationStream

    @Binds
    @Singleton
    public abstract fun bindForegroundServiceBridge(
        impl: AndroidForegroundServiceBridge
    ): ForegroundServiceBridge

    @Binds
    @Singleton
    public abstract fun bindActiveRunController(impl: RunSessionCoordinator): ActiveRunController

    @Binds
    @Singleton
    public abstract fun bindUpdateHttpClient(impl: HttpsUrlConnectionClient): UpdateHttpClient

    @Binds
    @Singleton
    public abstract fun bindUpdateUriProvider(
        impl: AndroidFileProviderUriProvider
    ): UpdateUriProvider

    @Binds
    @Singleton
    public abstract fun bindAppUpdateRepository(
        impl: GitHubAppUpdateRepository
    ): AppUpdateRepository
}

@Module
@InstallIn(SingletonComponent::class)
public object DataProvidesModule {
    private const val PREFERENCES_NAME: String = "purerun_detection_settings"
    private const val UPDATES_SUBDIR: String = "updates"

    @Provides
    @Singleton
    public fun provideDatabase(@ApplicationContext context: Context): PureRunDatabase =
        Room.databaseBuilder(
            context,
            PureRunDatabase::class.java,
            PureRunDatabase.DATABASE_NAME
        ).fallbackToDestructiveMigration().build()

    @Provides
    public fun provideWorkoutDao(database: PureRunDatabase): WorkoutDao = database.workoutDao()

    @Provides
    @Singleton
    public fun providePreferencesDataStore(
        @ApplicationContext context: Context
    ): DataStore<Preferences> = PreferenceDataStoreFactory.create(
        produceFile = { context.preferencesDataStoreFile(PREFERENCES_NAME) }
    )

    @Provides
    @Singleton
    public fun provideFusedLocationClient(
        @ApplicationContext context: Context
    ): FusedLocationProviderClient = LocationServices.getFusedLocationProviderClient(context)

    @Provides
    @Singleton
    @UpdatesCacheDir
    public fun provideUpdatesCacheDir(@ApplicationContext context: Context): File =
        File(context.cacheDir, UPDATES_SUBDIR)
}
