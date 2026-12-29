package com.dwyanelin.run.core.data.preferences

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.stringPreferencesKey
import com.dwyanelin.run.core.domain.model.AppThemeMode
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
    override fun observeThemeMode(): Flow<AppThemeMode> = dataStore.data
        .catch { exception ->
            if (exception is IOException) {
                emit(emptyPreferences())
            } else {
                throw exception
            }
        }
        .map(::mapPreferencesToThemeMode)

    override suspend fun getThemeMode(): AppThemeMode = observeThemeMode().first()

    override suspend fun setThemeMode(mode: AppThemeMode) {
        dataStore.edit { prefs ->
            prefs[KEY_APP_THEME_MODE] = mode.name
        }
    }

    private fun mapPreferencesToThemeMode(prefs: Preferences): AppThemeMode {
        val rawName = prefs[KEY_APP_THEME_MODE] ?: return AppThemeMode.default()
        return runCatching { AppThemeMode.valueOf(rawName) }
            .getOrDefault(AppThemeMode.default())
    }

    internal companion object {
        internal val KEY_APP_THEME_MODE: Preferences.Key<String> =
            stringPreferencesKey("app_theme_mode")
    }
}
