package com.dwyanelin.run.feature.settings

import app.cash.turbine.test
import com.dwyanelin.run.core.domain.model.DetectionConfig
import com.dwyanelin.run.core.domain.port.DetectionConfigRepository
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
        val viewModel = SettingsViewModel(repo)

        viewModel.uiState.test {
            val initial = awaitItem()
            assertTrue(initial.isDefault)
            assertEquals("8'34\"/km", initial.runToWalkPacePreview)
            assertEquals("7'30\"/km", initial.walkToRunPacePreview)
            assertEquals(5, initial.debounceSeconds)

            // Raising runToWalk to 8.0 pushes walkToRun to 8.5 to preserve >= 0.5 km/h gap
            viewModel.onIntent(SettingsUiIntent.OnRunToWalkChanged(8.0))
            runCurrent()
            val afterRunRaise = awaitItem()
            assertEquals(8.0, afterRunRaise.runToWalkThresholdKmh)
            assertEquals(8.5, afterRunRaise.walkToRunThresholdKmh)
            assertEquals("7'30\"/km", afterRunRaise.runToWalkPacePreview)
            assertFalse(afterRunRaise.isDefault)

            // Lowering walkToRun to 7.0 pulls runToWalk down to 6.5 to preserve >= 0.5 km/h gap
            viewModel.onIntent(SettingsUiIntent.OnWalkToRunChanged(7.0))
            runCurrent()
            val afterWalkLower = awaitItem()
            assertEquals(6.5, afterWalkLower.runToWalkThresholdKmh)
            assertEquals(7.0, afterWalkLower.walkToRunThresholdKmh)

            // Updating debounce clamps to [3, 15]
            viewModel.onIntent(SettingsUiIntent.OnDebounceSecondsChanged(12))
            runCurrent()
            assertEquals(12, awaitItem().debounceSeconds)

            // Reset restores defaults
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
}
