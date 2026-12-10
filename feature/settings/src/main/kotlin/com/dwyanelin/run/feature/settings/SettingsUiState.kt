package com.dwyanelin.run.feature.settings

import com.dwyanelin.run.core.domain.model.DetectionConfig

public data class SettingsUiState(
    val runToWalkThresholdKmh: Double = DetectionConfig.DEFAULT_RUN_TO_WALK_KMH,
    val walkToRunThresholdKmh: Double = DetectionConfig.DEFAULT_WALK_TO_RUN_KMH,
    val runToWalkPacePreview: String =
        DetectionConfig.default().runToWalkPacePreview().formatWithUnit(),
    val walkToRunPacePreview: String =
        DetectionConfig.default().walkToRunPacePreview().formatWithUnit(),
    val debounceSeconds: Int = DetectionConfig.DEFAULT_DEBOUNCE_SECONDS,
    val isDefault: Boolean = true
)

public sealed interface SettingsUiIntent {
    public data class OnRunToWalkChanged(val kmh: Double) : SettingsUiIntent

    public data class OnWalkToRunChanged(val kmh: Double) : SettingsUiIntent

    public data class OnDebounceSecondsChanged(val seconds: Int) : SettingsUiIntent

    public object OnResetToDefault : SettingsUiIntent
}
