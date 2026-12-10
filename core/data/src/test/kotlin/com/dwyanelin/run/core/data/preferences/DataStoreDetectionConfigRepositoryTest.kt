package com.dwyanelin.run.core.data.preferences

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.doublePreferencesKey
import androidx.datastore.preferences.core.edit
import com.dwyanelin.run.core.domain.model.DetectionConfig
import java.io.File
import java.nio.file.Files
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

@OptIn(ExperimentalCoroutinesApi::class)
class DataStoreDetectionConfigRepositoryTest {
    @Test
    fun `persists custom detection config falls back on corrupted values and resets`() = runTest {
        val tempDir = Files.createTempDirectory("purerun-datastore-test").toFile()
        val dsScope = CoroutineScope(SupervisorJob() + UnconfinedTestDispatcher(testScheduler))
        try {
            val dataStore = PreferenceDataStoreFactory.create(
                scope = dsScope,
                produceFile = { File(tempDir, "test_settings.preferences_pb") }
            )
            val repository = DataStoreDetectionConfigRepository(dataStore)

            assertEquals(DetectionConfig.default(), repository.getConfig())

            val custom = DetectionConfig(
                runToWalkThresholdKmh = 6.5,
                walkToRunThresholdKmh = 7.8,
                debounceSeconds = 8
            )
            repository.updateConfig(custom)
            assertEquals(custom, repository.getConfig())

            // Corrupt hysteresis invariant in raw DataStore and verify safe fallback
            dataStore.edit { prefs ->
                prefs[doublePreferencesKey("run_to_walk_threshold_kmh")] = 9.0
                prefs[doublePreferencesKey("walk_to_run_threshold_kmh")] = 8.0
            }
            assertEquals(DetectionConfig.default(), repository.getConfig())

            repository.updateConfig(custom)
            repository.resetToDefault()
            assertEquals(DetectionConfig.default(), repository.getConfig())
        } finally {
            dsScope.cancel()
            tempDir.deleteRecursively()
        }
    }
}
