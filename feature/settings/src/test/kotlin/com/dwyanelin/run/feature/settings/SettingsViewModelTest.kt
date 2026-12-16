package com.dwyanelin.run.feature.settings

import app.cash.turbine.test
import com.dwyanelin.run.core.domain.model.DetectionConfig
import com.dwyanelin.run.core.domain.model.WorkoutBackupExportResult
import com.dwyanelin.run.core.domain.model.WorkoutBackupImportResult
import com.dwyanelin.run.core.domain.model.WorkoutBackupPayload
import com.dwyanelin.run.core.domain.port.DetectionConfigRepository
import com.dwyanelin.run.core.domain.port.WorkoutBackupRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test

@OptIn(ExperimentalCoroutinesApi::class)
class SettingsViewModelTest {
    private val testDispatcher = StandardTestDispatcher()

    private class FakeDetectionConfigRepository : DetectionConfigRepository {
        val state = MutableStateFlow(DetectionConfig.default())

        override fun observeConfig(): Flow<DetectionConfig> = state

        override suspend fun getConfig(): DetectionConfig = state.value

        override suspend fun updateConfig(config: DetectionConfig) {
            state.value = config
        }

        override suspend fun resetToDefault() {
            state.value = DetectionConfig.default()
        }
    }

    private class FakeWorkoutBackupRepository : WorkoutBackupRepository {
        var nextExportResult: WorkoutBackupExportResult = WorkoutBackupExportResult.Empty
        var nextImportResult: WorkoutBackupImportResult = WorkoutBackupImportResult.Success(0, 0)
        var lastImportedJson: String? = null

        override suspend fun exportCompletedWorkouts(): WorkoutBackupExportResult = nextExportResult

        override suspend fun importWorkoutsFromJson(rawJson: String): WorkoutBackupImportResult {
            lastImportedJson = rawJson
            return nextImportResult
        }
    }

    @BeforeEach
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
    }

    @AfterEach
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun `enforces hysteresis gap updates live pace previews debounce and resets`() = runTest {
        val repo = FakeDetectionConfigRepository()
        val viewModel = SettingsViewModel(repo, FakeWorkoutBackupRepository())

        viewModel.uiState.test {
            val initial = awaitItem()
            assertTrue(initial.isDefault)
            assertEquals("8'34\"/km", initial.runToWalkPacePreview)
            assertEquals("7'30\"/km", initial.walkToRunPacePreview)
            assertEquals(5, initial.debounceSeconds)

            viewModel.onIntent(SettingsUiIntent.OnRunToWalkChanged(8.0))
            runCurrent()
            val afterRunRaise = awaitItem()
            assertEquals(8.0, afterRunRaise.runToWalkThresholdKmh)
            assertEquals(8.5, afterRunRaise.walkToRunThresholdKmh)
            assertEquals("7'30\"/km", afterRunRaise.runToWalkPacePreview)
            assertFalse(afterRunRaise.isDefault)

            viewModel.onIntent(SettingsUiIntent.OnWalkToRunChanged(7.0))
            runCurrent()
            val afterWalkLower = awaitItem()
            assertEquals(6.5, afterWalkLower.runToWalkThresholdKmh)
            assertEquals(7.0, afterWalkLower.walkToRunThresholdKmh)

            viewModel.onIntent(SettingsUiIntent.OnDebounceSecondsChanged(12))
            runCurrent()
            assertEquals(12, awaitItem().debounceSeconds)

            viewModel.onIntent(SettingsUiIntent.OnResetToDefault)
            runCurrent()
            val resetState = awaitItem()
            assertTrue(resetState.isDefault)
            assertEquals(7.0, resetState.runToWalkThresholdKmh)
            assertEquals(8.0, resetState.walkToRunThresholdKmh)
            assertEquals(5, resetState.debounceSeconds)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `handles local backup export and import lifecycle cleanly`() = runTest {
        val backupRepo = FakeWorkoutBackupRepository()
        val viewModel = SettingsViewModel(FakeDetectionConfigRepository(), backupRepo)

        viewModel.uiState.test {
            assertEquals(BackupStatus.Idle, awaitItem().backupStatus)

            backupRepo.nextExportResult = WorkoutBackupExportResult.Empty
            viewModel.onIntent(SettingsUiIntent.OnExportBackupClicked)
            runCurrent()
            assertEquals(BackupStatus.ExportEmpty, expectMostRecentItem().backupStatus)

            val payload = WorkoutBackupPayload(
                jsonContent = """{"schemaVersion":1,"workouts":[]}""",
                workoutCount = 2,
                suggestedFileName = "purerun-backup-2026-12-16.json"
            )
            backupRepo.nextExportResult = WorkoutBackupExportResult.Ready(payload)
            viewModel.onIntent(SettingsUiIntent.OnExportBackupClicked)
            runCurrent()
            val readyState = expectMostRecentItem()
            assertEquals(payload, readyState.pendingExportPayload)

            viewModel.onIntent(SettingsUiIntent.OnExportPickerLaunched)
            runCurrent()
            assertNull(expectMostRecentItem().pendingExportPayload)

            viewModel.onIntent(
                SettingsUiIntent.OnExportFileWritten(success = true, workoutCount = 2)
            )
            runCurrent()
            assertEquals(BackupStatus.Exported(2), expectMostRecentItem().backupStatus)

            backupRepo.nextImportResult = WorkoutBackupImportResult.Success(2, 1)
            viewModel.onIntent(SettingsUiIntent.OnImportJsonLoaded(payload.jsonContent))
            runCurrent()
            assertEquals(payload.jsonContent, backupRepo.lastImportedJson)
            assertEquals(BackupStatus.Imported(2, 1), expectMostRecentItem().backupStatus)

            backupRepo.nextImportResult = WorkoutBackupImportResult.Failed("bad")
            viewModel.onIntent(SettingsUiIntent.OnImportJsonLoaded("bad"))
            runCurrent()
            assertEquals(BackupStatus.Failed, expectMostRecentItem().backupStatus)

            viewModel.onIntent(SettingsUiIntent.OnImportReadFailed)
            runCurrent()
            assertEquals(BackupStatus.Failed, viewModel.uiState.value.backupStatus)
            cancelAndIgnoreRemainingEvents()
        }
    }
}
