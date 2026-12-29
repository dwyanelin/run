package com.dwyanelin.run.feature.settings

import app.cash.turbine.test
import com.dwyanelin.run.core.domain.model.AppThemeMode
import com.dwyanelin.run.core.domain.model.AudioCueConfig
import com.dwyanelin.run.core.domain.model.AudioCueEvent
import com.dwyanelin.run.core.domain.model.AutoLapOption
import com.dwyanelin.run.core.domain.model.DetectionConfig
import com.dwyanelin.run.core.domain.model.RunAssistConfig
import com.dwyanelin.run.core.domain.model.ThemeConfig
import com.dwyanelin.run.core.domain.model.WorkoutBackupExportResult
import com.dwyanelin.run.core.domain.model.WorkoutBackupImportResult
import com.dwyanelin.run.core.domain.model.WorkoutBackupPayload
import com.dwyanelin.run.core.domain.port.AudioCueSpeaker
import com.dwyanelin.run.core.domain.port.DetectionConfigRepository
import com.dwyanelin.run.core.domain.port.RunAssistConfigRepository
import com.dwyanelin.run.core.domain.port.ThemePreferenceRepository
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

    private class FakeRunAssistConfigRepository : RunAssistConfigRepository {
        val state = MutableStateFlow(RunAssistConfig.default())

        override fun observeConfig(): Flow<RunAssistConfig> = state

        override suspend fun getConfig(): RunAssistConfig = state.value

        override suspend fun updateConfig(config: RunAssistConfig) {
            state.value = config
        }
    }

    private class FakeThemePreferenceRepository : ThemePreferenceRepository {
        val state = MutableStateFlow(ThemeConfig.default())

        override fun observeThemeConfig(): Flow<ThemeConfig> = state

        override suspend fun getThemeConfig(): ThemeConfig = state.value

        override suspend fun updateThemeConfig(config: ThemeConfig) {
            state.value = config
        }
    }

    private class FakeAudioCueSpeaker : AudioCueSpeaker {
        val samplePlayingFlow = MutableStateFlow(false)
        override val isSamplePlaying: Flow<Boolean> = samplePlayingFlow
        var sampleSpeakCount: Int = 0
        var lastSampleConfig: AudioCueConfig? = null

        override fun speak(event: AudioCueEvent, config: AudioCueConfig) = Unit

        override fun speakSample(config: AudioCueConfig) {
            sampleSpeakCount += 1
            lastSampleConfig = config
            samplePlayingFlow.value = true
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
        val viewModel = SettingsViewModel(
            repo,
            FakeRunAssistConfigRepository(),
            FakeThemePreferenceRepository(),
            FakeAudioCueSpeaker(),
            FakeWorkoutBackupRepository()
        )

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
        val viewModel = SettingsViewModel(
            FakeDetectionConfigRepository(),
            FakeRunAssistConfigRepository(),
            FakeThemePreferenceRepository(),
            FakeAudioCueSpeaker(),
            backupRepo
        )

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

    @Test
    fun `updates auto-lap audio cue config and triggers sample playback`() = runTest {
        val assistRepo = FakeRunAssistConfigRepository()
        val speaker = FakeAudioCueSpeaker()
        val viewModel = SettingsViewModel(
            FakeDetectionConfigRepository(),
            assistRepo,
            FakeThemePreferenceRepository(),
            speaker,
            FakeWorkoutBackupRepository()
        )

        viewModel.uiState.test {
            val initial = awaitItem()
            assertEquals(AutoLapOption.OFF, initial.autoLapOption)
            assertFalse(initial.audioCueConfig.enabled)
            assertTrue(initial.audioCueConfig.headsetOnly)
            assertTrue(initial.audioCueConfig.announceModeTransitions)

            viewModel.onIntent(SettingsUiIntent.OnAutoLapOptionSelected(AutoLapOption.KM_1))
            runCurrent()
            assertEquals(AutoLapOption.KM_1, expectMostRecentItem().autoLapOption)

            viewModel.onIntent(SettingsUiIntent.OnAudioCueEnabledChanged(true))
            runCurrent()
            assertTrue(expectMostRecentItem().audioCueConfig.enabled)

            viewModel.onIntent(SettingsUiIntent.OnAudioCueHeadsetOnlyChanged(false))
            runCurrent()
            assertFalse(expectMostRecentItem().audioCueConfig.headsetOnly)

            viewModel.onIntent(SettingsUiIntent.OnAudioCueModeTransitionsChanged(false))
            runCurrent()
            assertFalse(expectMostRecentItem().audioCueConfig.announceModeTransitions)

            viewModel.onIntent(SettingsUiIntent.OnTestAudioCueClicked)
            runCurrent()
            assertEquals(1, speaker.sampleSpeakCount)
            assertTrue(expectMostRecentItem().isSampleAudioPlaying)
            assertEquals(
                AudioCueConfig(
                    enabled = true,
                    headsetOnly = false,
                    announceModeTransitions = false
                ),
                speaker.lastSampleConfig
            )

            // Tapping again while sample is still playing is a strict no-op
            viewModel.onIntent(SettingsUiIntent.OnTestAudioCueClicked)
            viewModel.onIntent(SettingsUiIntent.OnTestAudioCueClicked)
            runCurrent()
            assertEquals(1, speaker.sampleSpeakCount)

            // Once sample playback completes, tapping triggers sample playback again
            speaker.samplePlayingFlow.value = false
            runCurrent()
            assertFalse(expectMostRecentItem().isSampleAudioPlaying)

            viewModel.onIntent(SettingsUiIntent.OnTestAudioCueClicked)
            runCurrent()
            assertEquals(2, speaker.sampleSpeakCount)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `observes and updates theme mode and dynamic color selection`() = runTest {
        val themeRepo = FakeThemePreferenceRepository()
        val viewModel = SettingsViewModel(
            FakeDetectionConfigRepository(),
            FakeRunAssistConfigRepository(),
            themeRepo,
            FakeAudioCueSpeaker(),
            FakeWorkoutBackupRepository()
        )

        viewModel.uiState.test {
            val initial = awaitItem()
            assertEquals(AppThemeMode.SYSTEM, initial.themeMode)
            assertFalse(initial.dynamicColorEnabled)

            viewModel.onIntent(SettingsUiIntent.OnThemeModeSelected(AppThemeMode.LIGHT))
            runCurrent()
            val afterLight = expectMostRecentItem()
            assertEquals(AppThemeMode.LIGHT, afterLight.themeMode)
            assertFalse(afterLight.dynamicColorEnabled)
            assertEquals(ThemeConfig(AppThemeMode.LIGHT, false), themeRepo.state.value)

            viewModel.onIntent(SettingsUiIntent.OnDynamicColorEnabledChanged(true))
            runCurrent()
            val afterDynamic = expectMostRecentItem()
            assertEquals(AppThemeMode.LIGHT, afterDynamic.themeMode)
            assertTrue(afterDynamic.dynamicColorEnabled)
            assertEquals(ThemeConfig(AppThemeMode.LIGHT, true), themeRepo.state.value)

            viewModel.onIntent(SettingsUiIntent.OnThemeModeSelected(AppThemeMode.DARK))
            runCurrent()
            val afterDark = expectMostRecentItem()
            assertEquals(AppThemeMode.DARK, afterDark.themeMode)
            assertTrue(afterDark.dynamicColorEnabled)
            assertEquals(ThemeConfig(AppThemeMode.DARK, true), themeRepo.state.value)

            viewModel.onIntent(SettingsUiIntent.OnDynamicColorEnabledChanged(false))
            runCurrent()
            assertFalse(expectMostRecentItem().dynamicColorEnabled)
            assertEquals(ThemeConfig(AppThemeMode.DARK, false), themeRepo.state.value)
            cancelAndIgnoreRemainingEvents()
        }
    }
}
