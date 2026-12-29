package com.dwyanelin.run.core.data.preferences

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.edit
import com.dwyanelin.run.core.domain.model.AppThemeMode
import com.dwyanelin.run.core.domain.model.ThemeConfig
import java.io.File
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir

class DataStoreThemePreferenceRepositoryTest {
    @TempDir
    lateinit var tempDir: File

    @Test
    fun `returns SYSTEM without dynamic color initially and persists updates`() = runTest {
        val dataStore = PreferenceDataStoreFactory.create(
            scope = backgroundScope,
            produceFile = { File(tempDir, "theme_mode_settings.preferences_pb") }
        )
        val repo = DataStoreThemePreferenceRepository(dataStore)

        assertEquals(ThemeConfig.default(), repo.getThemeConfig())
        assertEquals(ThemeConfig.default(), repo.observeThemeConfig().first())

        val lightDynamic = ThemeConfig(AppThemeMode.LIGHT, dynamicColorEnabled = true)
        repo.updateThemeConfig(lightDynamic)
        assertEquals(lightDynamic, repo.getThemeConfig())
        assertEquals(lightDynamic, repo.observeThemeConfig().first())

        val darkBrand = ThemeConfig(AppThemeMode.DARK, dynamicColorEnabled = false)
        repo.updateThemeConfig(darkBrand)
        assertEquals(darkBrand, repo.getThemeConfig())

        val systemDynamic = ThemeConfig(AppThemeMode.SYSTEM, dynamicColorEnabled = true)
        repo.updateThemeConfig(systemDynamic)
        assertEquals(systemDynamic, repo.getThemeConfig())
    }

    @Test
    fun `falls back gracefully on legacy or unrecognized persisted preferences`() = runTest {
        val dataStore = PreferenceDataStoreFactory.create(
            scope = backgroundScope,
            produceFile = { File(tempDir, "theme_mode_invalid.preferences_pb") }
        )
        dataStore.edit { prefs ->
            prefs[DataStoreThemePreferenceRepository.KEY_APP_THEME_MODE] = "LEGACY_UNKNOWN"
        }
        val repo = DataStoreThemePreferenceRepository(dataStore)

        assertEquals(ThemeConfig.default(), repo.getThemeConfig())
    }
}
