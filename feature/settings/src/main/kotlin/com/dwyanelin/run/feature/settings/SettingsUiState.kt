package com.dwyanelin.run.feature.settings

import com.dwyanelin.run.core.domain.model.AppThemeMode
import com.dwyanelin.run.core.domain.model.AudioCueConfig
import com.dwyanelin.run.core.domain.model.AutoLapOption
import com.dwyanelin.run.core.domain.model.DetectionConfig
import com.dwyanelin.run.core.domain.model.WorkoutBackupPayload

public sealed interface BackupStatus {
    public object Idle : BackupStatus

    public object InProgress : BackupStatus

    public object ExportEmpty : BackupStatus

    public data class Exported(val workoutCount: Int) : BackupStatus

    public data class Imported(val importedCount: Int, val skippedCount: Int) : BackupStatus

    public object Failed : BackupStatus
}

public data class SettingsUiState(
    val runToWalkThresholdKmh: Double = DetectionConfig.DEFAULT_RUN_TO_WALK_KMH,
    val walkToRunThresholdKmh: Double = DetectionConfig.DEFAULT_WALK_TO_RUN_KMH,
    val runToWalkPacePreview: String =
        DetectionConfig.default().runToWalkPacePreview().formatWithUnit(),
    val walkToRunPacePreview: String =
        DetectionConfig.default().walkToRunPacePreview().formatWithUnit(),
    val debounceSeconds: Int = DetectionConfig.DEFAULT_DEBOUNCE_SECONDS,
    val isDefault: Boolean = true,
    val autoLapOption: AutoLapOption = AutoLapOption.OFF,
    val audioCueConfig: AudioCueConfig = AudioCueConfig.default(),
    val isSampleAudioPlaying: Boolean = false,
    val themeMode: AppThemeMode = AppThemeMode.default(),
    val dynamicColorEnabled: Boolean = false,
    val backupStatus: BackupStatus = BackupStatus.Idle,
    val pendingExportPayload: WorkoutBackupPayload? = null
)

public sealed interface SettingsUiIntent {
    public data class OnRunToWalkChanged(val kmh: Double) : SettingsUiIntent

    public data class OnWalkToRunChanged(val kmh: Double) : SettingsUiIntent

    public data class OnDebounceSecondsChanged(val seconds: Int) : SettingsUiIntent

    public object OnResetToDefault : SettingsUiIntent

    public data class OnAutoLapOptionSelected(val option: AutoLapOption) : SettingsUiIntent

    public data class OnAudioCueEnabledChanged(val enabled: Boolean) : SettingsUiIntent

    public data class OnAudioCueHeadsetOnlyChanged(val headsetOnly: Boolean) : SettingsUiIntent

    public data class OnAudioCueModeTransitionsChanged(val announce: Boolean) : SettingsUiIntent

    public object OnTestAudioCueClicked : SettingsUiIntent

    public data class OnThemeModeSelected(val mode: AppThemeMode) : SettingsUiIntent

    public data class OnDynamicColorEnabledChanged(val enabled: Boolean) : SettingsUiIntent

    public object OnExportBackupClicked : SettingsUiIntent

    public object OnExportPickerLaunched : SettingsUiIntent

    public object OnExportPickerCancelled : SettingsUiIntent

    public data class OnExportFileWritten(val success: Boolean, val workoutCount: Int) :
        SettingsUiIntent

    public data class OnImportJsonLoaded(val rawJson: String) : SettingsUiIntent

    public object OnImportReadFailed : SettingsUiIntent
}
