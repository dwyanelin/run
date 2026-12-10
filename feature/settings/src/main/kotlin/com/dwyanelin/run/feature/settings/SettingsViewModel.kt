package com.dwyanelin.run.feature.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.dwyanelin.run.core.domain.model.DetectionConfig
import com.dwyanelin.run.core.domain.port.DetectionConfigRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlin.math.roundToInt
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

@HiltViewModel
public class SettingsViewModel @Inject constructor(
    private val configRepository: DetectionConfigRepository
) : ViewModel() {
    public val uiState: StateFlow<SettingsUiState> = configRepository.observeConfig()
        .map(::mapConfigToUiState)
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = mapConfigToUiState(DetectionConfig.default())
        )

    public fun onIntent(intent: SettingsUiIntent) {
        when (intent) {
            is SettingsUiIntent.OnRunToWalkChanged -> updateRunToWalk(intent.kmh)
            is SettingsUiIntent.OnWalkToRunChanged -> updateWalkToRun(intent.kmh)
            is SettingsUiIntent.OnDebounceSecondsChanged -> updateDebounce(intent.seconds)
            SettingsUiIntent.OnResetToDefault -> resetToDefault()
        }
    }

    private fun updateRunToWalk(rawKmh: Double) {
        val current = uiState.value
        val snapped = snapToHalfStep(rawKmh).coerceIn(
            DetectionConfig.MIN_RUN_TO_WALK_KMH,
            DetectionConfig.MAX_RUN_TO_WALK_KMH
        )
        val minAllowedWalkToRun =
            snapToHalfStep(snapped + DetectionConfig.MIN_HYSTERESIS_GAP_KMH)
        val adjustedWalkToRun = current.walkToRunThresholdKmh
            .coerceAtLeast(minAllowedWalkToRun)
            .coerceAtMost(DetectionConfig.MAX_WALK_TO_RUN_KMH)
        persistConfig(
            DetectionConfig(
                runToWalkThresholdKmh = snapped,
                walkToRunThresholdKmh = adjustedWalkToRun,
                debounceSeconds = current.debounceSeconds
            )
        )
    }

    private fun updateWalkToRun(rawKmh: Double) {
        val current = uiState.value
        val snapped = snapToHalfStep(rawKmh).coerceIn(
            DetectionConfig.MIN_WALK_TO_RUN_KMH,
            DetectionConfig.MAX_WALK_TO_RUN_KMH
        )
        val maxAllowedRunToWalk =
            snapToHalfStep(snapped - DetectionConfig.MIN_HYSTERESIS_GAP_KMH)
        val adjustedRunToWalk = current.runToWalkThresholdKmh
            .coerceAtMost(maxAllowedRunToWalk)
            .coerceAtLeast(DetectionConfig.MIN_RUN_TO_WALK_KMH)
        persistConfig(
            DetectionConfig(
                runToWalkThresholdKmh = adjustedRunToWalk,
                walkToRunThresholdKmh = snapped,
                debounceSeconds = current.debounceSeconds
            )
        )
    }

    private fun updateDebounce(seconds: Int) {
        val current = uiState.value
        val clamped = seconds.coerceIn(
            DetectionConfig.MIN_DEBOUNCE_SECONDS,
            DetectionConfig.MAX_DEBOUNCE_SECONDS
        )
        persistConfig(
            DetectionConfig(
                runToWalkThresholdKmh = current.runToWalkThresholdKmh,
                walkToRunThresholdKmh = current.walkToRunThresholdKmh,
                debounceSeconds = clamped
            )
        )
    }

    private fun resetToDefault() {
        viewModelScope.launch {
            configRepository.resetToDefault()
        }
    }

    private fun persistConfig(config: DetectionConfig) {
        viewModelScope.launch {
            configRepository.updateConfig(config)
        }
    }

    private fun mapConfigToUiState(config: DetectionConfig): SettingsUiState = SettingsUiState(
        runToWalkThresholdKmh = config.runToWalkThresholdKmh,
        walkToRunThresholdKmh = config.walkToRunThresholdKmh,
        runToWalkPacePreview = config.runToWalkPacePreview().formatWithUnit(),
        walkToRunPacePreview = config.walkToRunPacePreview().formatWithUnit(),
        debounceSeconds = config.debounceSeconds,
        isDefault = config == DetectionConfig.default()
    )

    private fun snapToHalfStep(value: Double): Double =
        (value * HALF_STEP_MULTIPLIER).roundToInt() / HALF_STEP_MULTIPLIER

    private companion object {
        private const val STOP_TIMEOUT_MILLIS: Long = 5_000L
        private const val HALF_STEP_MULTIPLIER: Double = 2.0
    }
}
