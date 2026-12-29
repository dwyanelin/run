package com.dwyanelin.run.core.data.preferences

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.stringPreferencesKey
import com.dwyanelin.run.core.domain.model.AppThemeMode
import com.dwyanelin.run.core.domain.model.ThemeConfig
import com.dwyanelin.run.core.domain.port.ThemePreferenceRepository
import java.io.IOException
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

@Singleton
public class DataStoreThemePreferenceRepository @Inject constructor(
    private val dataStore: DataStore<Preferences>
) : ThemePreferenceRepository {
    override fun observeThemeConfig(): Flow<ThemeConfig> = dataStore.data
        .catch { exception ->
            if (exception is IOException) {
                emit(emptyPreferences())
            } else {
                throw exception
            }
        }
        .map(::mapPreferencesToThemeConfig)

    override suspend fun getThemeConfig(): ThemeConfig = observeThemeConfig().first()

    override suspend fun updateThemeConfig(config: ThemeConfig) {
        dataStore.edit { prefs ->
            prefs[KEY_APP_THEME_MODE] = config.themeMode.name
            prefs[KEY_DYNAMIC_COLOR_ENABLED] = config.dynamicColorEnabled
        }
    }

    private fun mapPreferencesToThemeConfig(prefs: Preferences): ThemeConfig {
        val defaultConfig = ThemeConfig.default()
        val rawName = prefs[KEY_APP_THEME_MODE]
        val themeMode = if (rawName != null) {
            runCatching { AppThemeMode.valueOf(rawName) }
                .getOrDefault(defaultConfig.themeMode)
        } else {
            defaultConfig.themeMode
        }
        val dynamicColorEnabled = prefs[KEY_DYNAMIC_COLOR_ENABLED]
            ?: defaultConfig.dynamicColorEnabled
        return ThemeConfig(
            themeMode = themeMode,
            dynamicColorEnabled = dynamicColorEnabled
        )
    }

    internal companion object {
        internal val KEY_APP_THEME_MODE: Preferences.Key<String> =
            stringPreferencesKey("app_theme_mode")
        internal val KEY_DYNAMIC_COLOR_ENABLED: Preferences.Key<Boolean> =
            booleanPreferencesKey("dynamic_color_enabled")
    }
}
