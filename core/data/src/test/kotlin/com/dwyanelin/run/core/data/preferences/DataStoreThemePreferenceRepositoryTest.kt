package com.dwyanelin.run.core.data.preferences

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.edit
import com.dwyanelin.run.core.domain.model.AppThemeMode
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
    fun `returns SYSTEM initially and persists all theme mode updates`() = runTest {
        val dataStore = PreferenceDataStoreFactory.create(
            scope = backgroundScope,
            produceFile = { File(tempDir, "theme_mode_settings.preferences_pb") }
        )
        val repo = DataStoreThemePreferenceRepository(dataStore)

        assertEquals(AppThemeMode.SYSTEM, repo.getThemeMode())
        assertEquals(AppThemeMode.SYSTEM, repo.observeThemeMode().first())

        repo.setThemeMode(AppThemeMode.LIGHT)
        assertEquals(AppThemeMode.LIGHT, repo.getThemeMode())
        assertEquals(AppThemeMode.LIGHT, repo.observeThemeMode().first())

        repo.setThemeMode(AppThemeMode.DARK)
        assertEquals(AppThemeMode.DARK, repo.getThemeMode())

        repo.setThemeMode(AppThemeMode.SYSTEM)
        assertEquals(AppThemeMode.SYSTEM, repo.getThemeMode())
    }

    @Test
    fun `falls back to SYSTEM when stored theme value is unrecognized`() = runTest {
        val dataStore = PreferenceDataStoreFactory.create(
            scope = backgroundScope,
            produceFile = { File(tempDir, "theme_mode_invalid.preferences_pb") }
        )
        dataStore.edit { prefs ->
            prefs[DataStoreThemePreferenceRepository.KEY_APP_THEME_MODE] = "LEGACY_UNKNOWN"
        }
        val repo = DataStoreThemePreferenceRepository(dataStore)

        assertEquals(AppThemeMode.SYSTEM, repo.getThemeMode())
    }
}
