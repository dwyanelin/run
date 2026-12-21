package com.dwyanelin.run.core.data.preferences

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import com.dwyanelin.run.core.domain.model.AudioCueConfig
import com.dwyanelin.run.core.domain.model.AutoLapOption
import com.dwyanelin.run.core.domain.model.RunAssistConfig
import java.io.File
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir

class DataStoreRunAssistConfigRepositoryTest {
    @TempDir
    lateinit var tempDir: File

    @Test
    fun `returns default config initially and persists updates cleanly`() = runTest {
        val dataStore = PreferenceDataStoreFactory.create(
            scope = backgroundScope,
            produceFile = { File(tempDir, "run_assist_settings.preferences_pb") }
        )
        val repo = DataStoreRunAssistConfigRepository(dataStore)

        assertEquals(RunAssistConfig.default(), repo.getConfig())

        val updated = RunAssistConfig(
            autoLapOption = AutoLapOption.KM_1,
            audioCueConfig = AudioCueConfig(
                enabled = true,
                headsetOnly = false,
                announceModeTransitions = false
            )
        )
        repo.updateConfig(updated)

        assertEquals(updated, repo.getConfig())
        assertEquals(updated, repo.observeConfig().first())
    }
}
