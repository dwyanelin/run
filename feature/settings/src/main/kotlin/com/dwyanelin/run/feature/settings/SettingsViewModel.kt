package com.dwyanelin.run.feature.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.dwyanelin.run.core.domain.model.AppThemeMode
import com.dwyanelin.run.core.domain.model.AudioCueConfig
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
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlin.math.roundToInt
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

@HiltViewModel
public class SettingsViewModel @Inject constructor(
    private val configRepository: DetectionConfigRepository,
    private val runAssistConfigRepository: RunAssistConfigRepository,
    private val themePreferenceRepository: ThemePreferenceRepository,
    private val audioCueSpeaker: AudioCueSpeaker,
    private val backupRepository: WorkoutBackupRepository
) : ViewModel() {
    private data class BackupUiSlice(
        val status: BackupStatus = BackupStatus.Idle,
        val pendingExportPayload: WorkoutBackupPayload? = null
    )

    private val backupSlice = MutableStateFlow(BackupUiSlice())

    public val uiState: StateFlow<SettingsUiState> = combine(
        configRepository.observeConfig(),
        runAssistConfigRepository.observeConfig(),
        themePreferenceRepository.observeThemeConfig(),
        audioCueSpeaker.isSamplePlaying,
        backupSlice
    ) { config, assistConfig, themeConfig, isSamplePlaying, backup ->
        mapToUiState(config, assistConfig, themeConfig, isSamplePlaying, backup)
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
        initialValue = mapToUiState(
            DetectionConfig.default(),
            RunAssistConfig.default(),
            ThemeConfig.default(),
            isSamplePlaying = false,
            backup = BackupUiSlice()
        )
    )

    public fun onIntent(intent: SettingsUiIntent) {
        when (intent) {
            is SettingsUiIntent.OnRunToWalkChanged -> updateRunToWalk(intent.kmh)
            is SettingsUiIntent.OnWalkToRunChanged -> updateWalkToRun(intent.kmh)
            is SettingsUiIntent.OnDebounceSecondsChanged -> updateDebounce(intent.seconds)
            SettingsUiIntent.OnResetToDefault -> resetToDefault()
            is SettingsUiIntent.OnThemeModeSelected -> updateThemeMode(intent.mode)
            is SettingsUiIntent.OnDynamicColorEnabledChanged ->
                updateDynamicColorEnabled(intent.enabled)
            is SettingsUiIntent.OnAutoLapOptionSelected,
            is SettingsUiIntent.OnAudioCueEnabledChanged,
            is SettingsUiIntent.OnAudioCueHeadsetOnlyChanged,
            is SettingsUiIntent.OnAudioCueModeTransitionsChanged,
            SettingsUiIntent.OnTestAudioCueClicked -> handleAssistIntent(intent)

            else -> handleBackupIntent(intent)
        }
    }

    private fun handleAssistIntent(intent: SettingsUiIntent) {
        val current = uiState.value.audioCueConfig
        when (intent) {
            is SettingsUiIntent.OnAutoLapOptionSelected -> updateAutoLapOption(intent.option)
            is SettingsUiIntent.OnAudioCueEnabledChanged -> updateAudioCueConfig(
                AudioCueConfig(
                    enabled = intent.enabled,
                    headsetOnly = current.headsetOnly,
                    announceModeTransitions = current.announceModeTransitions
                )
            )

            is SettingsUiIntent.OnAudioCueHeadsetOnlyChanged -> updateAudioCueConfig(
                AudioCueConfig(
                    enabled = current.enabled,
                    headsetOnly = intent.headsetOnly,
                    announceModeTransitions = current.announceModeTransitions
                )
            )

            is SettingsUiIntent.OnAudioCueModeTransitionsChanged -> updateAudioCueConfig(
                AudioCueConfig(
                    enabled = current.enabled,
                    headsetOnly = current.headsetOnly,
                    announceModeTransitions = intent.announce
                )
            )

            SettingsUiIntent.OnTestAudioCueClicked -> {
                if (!uiState.value.isSampleAudioPlaying) {
                    audioCueSpeaker.speakSample(current)
                }
            }
            else -> Unit
        }
    }

    private fun handleBackupIntent(intent: SettingsUiIntent) {
        when (intent) {
            SettingsUiIntent.OnExportBackupClicked -> prepareExport()
            SettingsUiIntent.OnExportPickerLaunched -> clearPendingPayload()
            SettingsUiIntent.OnExportPickerCancelled -> resetBackupIfBusy()
            is SettingsUiIntent.OnExportFileWritten -> handleExportWritten(
                success = intent.success,
                workoutCount = intent.workoutCount
            )

            is SettingsUiIntent.OnImportJsonLoaded -> importBackup(intent.rawJson)
            SettingsUiIntent.OnImportReadFailed -> setBackupFailed()
            else -> Unit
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

    private fun updateThemeMode(mode: AppThemeMode) {
        val current = uiState.value
        viewModelScope.launch {
            themePreferenceRepository.updateThemeConfig(
                ThemeConfig(
                    themeMode = mode,
                    dynamicColorEnabled = current.dynamicColorEnabled
                )
            )
        }
    }

    private fun updateDynamicColorEnabled(enabled: Boolean) {
        val current = uiState.value
        viewModelScope.launch {
            themePreferenceRepository.updateThemeConfig(
                ThemeConfig(
                    themeMode = current.themeMode,
                    dynamicColorEnabled = enabled
                )
            )
        }
    }

    private fun updateAutoLapOption(option: AutoLapOption) {
        val current = uiState.value
        viewModelScope.launch {
            runAssistConfigRepository.updateConfig(
                RunAssistConfig(
                    autoLapOption = option,
                    audioCueConfig = current.audioCueConfig
                )
            )
        }
    }

    private fun updateAudioCueConfig(updatedAudio: AudioCueConfig) {
        val current = uiState.value
        viewModelScope.launch {
            runAssistConfigRepository.updateConfig(
                RunAssistConfig(
                    autoLapOption = current.autoLapOption,
                    audioCueConfig = updatedAudio
                )
            )
        }
    }

    private fun prepareExport() {
        if (backupSlice.value.status == BackupStatus.InProgress) {
            return
        }
        backupSlice.update { it.copy(status = BackupStatus.InProgress) }
        viewModelScope.launch {
            when (val result = backupRepository.exportCompletedWorkouts()) {
                WorkoutBackupExportResult.Empty -> backupSlice.update {
                    it.copy(
                        status = BackupStatus.ExportEmpty,
                        pendingExportPayload = null
                    )
                }

                is WorkoutBackupExportResult.Ready -> backupSlice.update {
                    it.copy(
                        status = BackupStatus.InProgress,
                        pendingExportPayload = result.payload
                    )
                }

                is WorkoutBackupExportResult.Failed -> backupSlice.update {
                    it.copy(
                        status = BackupStatus.Failed,
                        pendingExportPayload = null
                    )
                }
            }
        }
    }

    private fun clearPendingPayload() {
        backupSlice.update { it.copy(pendingExportPayload = null) }
    }

    private fun resetBackupIfBusy() {
        backupSlice.update { state ->
            state.copy(
                status = if (state.status == BackupStatus.InProgress) {
                    BackupStatus.Idle
                } else {
                    state.status
                },
                pendingExportPayload = null
            )
        }
    }

    private fun handleExportWritten(success: Boolean, workoutCount: Int) {
        backupSlice.update {
            it.copy(
                status = if (success) BackupStatus.Exported(workoutCount) else BackupStatus.Failed,
                pendingExportPayload = null
            )
        }
    }

    private fun importBackup(rawJson: String) {
        backupSlice.update { it.copy(status = BackupStatus.InProgress) }
        viewModelScope.launch {
            when (val result = backupRepository.importWorkoutsFromJson(rawJson)) {
                is WorkoutBackupImportResult.Success -> backupSlice.update {
                    it.copy(
                        status = BackupStatus.Imported(
                            importedCount = result.importedCount,
                            skippedCount = result.skippedCount
                        )
                    )
                }

                is WorkoutBackupImportResult.Failed -> setBackupFailed()
            }
        }
    }

    private fun setBackupFailed() {
        backupSlice.update {
            it.copy(
                status = BackupStatus.Failed,
                pendingExportPayload = null
            )
        }
    }

    private fun mapToUiState(
        config: DetectionConfig,
        assistConfig: RunAssistConfig,
        themeConfig: ThemeConfig,
        isSamplePlaying: Boolean,
        backup: BackupUiSlice
    ): SettingsUiState = SettingsUiState(
        runToWalkThresholdKmh = config.runToWalkThresholdKmh,
        walkToRunThresholdKmh = config.walkToRunThresholdKmh,
        runToWalkPacePreview = config.runToWalkPacePreview().formatWithUnit(),
        walkToRunPacePreview = config.walkToRunPacePreview().formatWithUnit(),
        debounceSeconds = config.debounceSeconds,
        isDefault = config == DetectionConfig.default(),
        autoLapOption = assistConfig.autoLapOption,
        audioCueConfig = assistConfig.audioCueConfig,
        isSampleAudioPlaying = isSamplePlaying,
        themeMode = themeConfig.themeMode,
        dynamicColorEnabled = themeConfig.dynamicColorEnabled,
        backupStatus = backup.status,
        pendingExportPayload = backup.pendingExportPayload
    )

    private fun snapToHalfStep(value: Double): Double =
        (value * HALF_STEP_MULTIPLIER).roundToInt() / HALF_STEP_MULTIPLIER

    private companion object {
        private const val STOP_TIMEOUT_MILLIS: Long = 5_000L
        private const val HALF_STEP_MULTIPLIER: Double = 2.0
    }
}
