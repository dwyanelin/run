package com.dwyanelin.run.core.data.preferences

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.doublePreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.intPreferencesKey
import com.dwyanelin.run.core.domain.model.DetectionConfig
import com.dwyanelin.run.core.domain.port.DetectionConfigRepository
import java.io.IOException
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

@Singleton
public class DataStoreDetectionConfigRepository @Inject constructor(
    private val dataStore: DataStore<Preferences>
) : DetectionConfigRepository {
    override fun observeConfig(): Flow<DetectionConfig> = dataStore.data
        .catch { exception ->
            if (exception is IOException) {
                emit(emptyPreferences())
            } else {
                throw exception
            }
        }
        .map(::mapPreferencesToConfig)

    override suspend fun getConfig(): DetectionConfig = observeConfig().first()

    override suspend fun updateConfig(config: DetectionConfig) {
        dataStore.edit { prefs ->
            prefs[KEY_RUN_TO_WALK_KMH] = config.runToWalkThresholdKmh
            prefs[KEY_WALK_TO_RUN_KMH] = config.walkToRunThresholdKmh
            prefs[KEY_DEBOUNCE_SECONDS] = config.debounceSeconds
        }
    }

    override suspend fun resetToDefault() {
        dataStore.edit { prefs ->
            prefs.remove(KEY_RUN_TO_WALK_KMH)
            prefs.remove(KEY_WALK_TO_RUN_KMH)
            prefs.remove(KEY_DEBOUNCE_SECONDS)
        }
    }

    private fun mapPreferencesToConfig(prefs: Preferences): DetectionConfig {
        val runToWalk =
            prefs[KEY_RUN_TO_WALK_KMH] ?: DetectionConfig.DEFAULT_RUN_TO_WALK_KMH
        val walkToRun =
            prefs[KEY_WALK_TO_RUN_KMH] ?: DetectionConfig.DEFAULT_WALK_TO_RUN_KMH
        val debounce =
            prefs[KEY_DEBOUNCE_SECONDS] ?: DetectionConfig.DEFAULT_DEBOUNCE_SECONDS
        return runCatching {
            DetectionConfig(
                runToWalkThresholdKmh = runToWalk,
                walkToRunThresholdKmh = walkToRun,
                debounceSeconds = debounce
            )
        }.getOrElse { DetectionConfig.default() }
    }

    private companion object {
        private val KEY_RUN_TO_WALK_KMH = doublePreferencesKey("run_to_walk_threshold_kmh")
        private val KEY_WALK_TO_RUN_KMH = doublePreferencesKey("walk_to_run_threshold_kmh")
        private val KEY_DEBOUNCE_SECONDS = intPreferencesKey("debounce_seconds")
    }
}
