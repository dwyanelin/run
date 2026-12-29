package com.dwyanelin.run.core.data.di

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.preferencesDataStoreFile
import androidx.room.Room
import com.dwyanelin.run.core.data.audio.AndroidAudioCueSpeaker
import com.dwyanelin.run.core.data.local.PureRunDatabase
import com.dwyanelin.run.core.data.local.RoomWorkoutBackupRepository
import com.dwyanelin.run.core.data.local.RoomWorkoutRepository
import com.dwyanelin.run.core.data.local.WorkoutDao
import com.dwyanelin.run.core.data.location.AndroidForegroundServiceBridge
import com.dwyanelin.run.core.data.location.AndroidStepStream
import com.dwyanelin.run.core.data.location.ForegroundServiceBridge
import com.dwyanelin.run.core.data.location.FusedLocationStream
import com.dwyanelin.run.core.data.location.RunSessionCoordinator
import com.dwyanelin.run.core.data.power.AndroidPowerSaveMonitor
import com.dwyanelin.run.core.data.preferences.DataStoreDetectionConfigRepository
import com.dwyanelin.run.core.data.preferences.DataStoreRunAssistConfigRepository
import com.dwyanelin.run.core.data.preferences.DataStoreThemePreferenceRepository
import com.dwyanelin.run.core.data.updater.GooglePlayAppUpdateClient
import com.dwyanelin.run.core.data.updater.PlayAppUpdateClient
import com.dwyanelin.run.core.data.updater.PlayAppUpdateRepository
import com.dwyanelin.run.core.data.updater.PlayUpdateFlowLauncher
import com.dwyanelin.run.core.domain.port.ActiveRunController
import com.dwyanelin.run.core.domain.port.AppUpdateRepository
import com.dwyanelin.run.core.domain.port.AudioCueSpeaker
import com.dwyanelin.run.core.domain.port.DetectionConfigRepository
import com.dwyanelin.run.core.domain.port.LocationStream
import com.dwyanelin.run.core.domain.port.PowerSaveMonitor
import com.dwyanelin.run.core.domain.port.RunAssistConfigRepository
import com.dwyanelin.run.core.domain.port.StepStream
import com.dwyanelin.run.core.domain.port.ThemePreferenceRepository
import com.dwyanelin.run.core.domain.port.WorkoutBackupRepository
import com.dwyanelin.run.core.domain.port.WorkoutRepository
import com.google.android.gms.location.FusedLocationProviderClient
import com.google.android.gms.location.LocationServices
import com.google.android.play.core.appupdate.AppUpdateManager
import com.google.android.play.core.appupdate.AppUpdateManagerFactory
import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
public abstract class DataBindsModule {
    @Binds
    @Singleton
    public abstract fun bindWorkoutRepository(impl: RoomWorkoutRepository): WorkoutRepository

    @Binds
    @Singleton
    public abstract fun bindWorkoutBackupRepo(
        impl: RoomWorkoutBackupRepository
    ): WorkoutBackupRepository

    @Binds
    @Singleton
    public abstract fun bindDetectionConfigRepository(
        impl: DataStoreDetectionConfigRepository
    ): DetectionConfigRepository

    @Binds
    @Singleton
    public abstract fun bindRunAssistConfigRepository(
        impl: DataStoreRunAssistConfigRepository
    ): RunAssistConfigRepository

    @Binds
    @Singleton
    public abstract fun bindThemePreferenceRepository(
        impl: DataStoreThemePreferenceRepository
    ): ThemePreferenceRepository

    @Binds
    @Singleton
    public abstract fun bindAudioCueSpeaker(impl: AndroidAudioCueSpeaker): AudioCueSpeaker

    @Binds
    @Singleton
    public abstract fun bindLocationStream(impl: FusedLocationStream): LocationStream

    @Binds
    @Singleton
    public abstract fun bindStepStream(impl: AndroidStepStream): StepStream

    @Binds
    @Singleton
    public abstract fun bindPowerSaveMonitor(impl: AndroidPowerSaveMonitor): PowerSaveMonitor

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
    public abstract fun bindPlayUpdateClient(impl: GooglePlayAppUpdateClient): PlayAppUpdateClient

    @Binds
    @Singleton
    public abstract fun bindAppUpdateRepository(impl: PlayAppUpdateRepository): AppUpdateRepository

    @Binds
    @Singleton
    public abstract fun bindPlayFlowLauncher(impl: PlayAppUpdateRepository): PlayUpdateFlowLauncher
}

@Module
@InstallIn(SingletonComponent::class)
public object DataProvidesModule {
    private const val PREFERENCES_NAME: String = "purerun_detection_settings"

    @Provides
    @Singleton
    public fun provideDatabase(@ApplicationContext context: Context): PureRunDatabase =
        Room.databaseBuilder(
            context,
            PureRunDatabase::class.java,
            PureRunDatabase.DATABASE_NAME
        ).addMigrations(PureRunDatabase.MIGRATION_1_2).build()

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
    public fun provideAppUpdateManager(@ApplicationContext context: Context): AppUpdateManager =
        AppUpdateManagerFactory.create(context)
}
