package com.dwyanelin.run.core.data.preferences

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.stringPreferencesKey
import com.dwyanelin.run.core.domain.model.AudioCueConfig
import com.dwyanelin.run.core.domain.model.AutoLapOption
import com.dwyanelin.run.core.domain.model.RunAssistConfig
import com.dwyanelin.run.core.domain.port.RunAssistConfigRepository
import java.io.IOException
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

@Singleton
public class DataStoreRunAssistConfigRepository @Inject constructor(
    private val dataStore: DataStore<Preferences>
) : RunAssistConfigRepository {
    override fun observeConfig(): Flow<RunAssistConfig> = dataStore.data
        .catch { exception ->
            if (exception is IOException) {
                emit(emptyPreferences())
            } else {
                throw exception
            }
        }
        .map(::mapPreferencesToConfig)

    override suspend fun getConfig(): RunAssistConfig = observeConfig().first()

    override suspend fun updateConfig(config: RunAssistConfig) {
        dataStore.edit { prefs ->
            prefs[KEY_AUTO_LAP_OPTION] = config.autoLapOption.name
            prefs[KEY_AUDIO_CUE_ENABLED] = config.audioCueConfig.enabled
            prefs[KEY_AUDIO_CUE_HEADSET_ONLY] = config.audioCueConfig.headsetOnly
            prefs[KEY_AUDIO_CUE_MODE_TRANSITIONS] = config.audioCueConfig.announceModeTransitions
        }
    }

    private fun mapPreferencesToConfig(prefs: Preferences): RunAssistConfig {
        val defaultConfig = RunAssistConfig.default()
        val autoLapName = prefs[KEY_AUTO_LAP_OPTION]
        val autoLap = if (autoLapName != null) {
            runCatching { AutoLapOption.valueOf(autoLapName) }
                .getOrDefault(defaultConfig.autoLapOption)
        } else {
            defaultConfig.autoLapOption
        }
        val audioCue = AudioCueConfig(
            enabled = prefs[KEY_AUDIO_CUE_ENABLED] ?: defaultConfig.audioCueConfig.enabled,
            headsetOnly = prefs[KEY_AUDIO_CUE_HEADSET_ONLY]
                ?: defaultConfig.audioCueConfig.headsetOnly,
            announceModeTransitions = prefs[KEY_AUDIO_CUE_MODE_TRANSITIONS]
                ?: defaultConfig.audioCueConfig.announceModeTransitions
        )
        return RunAssistConfig(
            autoLapOption = autoLap,
            audioCueConfig = audioCue
        )
    }

    private companion object {
        private val KEY_AUTO_LAP_OPTION = stringPreferencesKey("auto_lap_option")
        private val KEY_AUDIO_CUE_ENABLED = booleanPreferencesKey("audio_cue_enabled")
        private val KEY_AUDIO_CUE_HEADSET_ONLY = booleanPreferencesKey("audio_cue_headset_only")
        private val KEY_AUDIO_CUE_MODE_TRANSITIONS =
            booleanPreferencesKey("audio_cue_announce_mode_transitions")
    }
}
