package com.dwyanelin.run.feature.run

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.dwyanelin.run.core.domain.model.ActiveRunSnapshot
import com.dwyanelin.run.core.domain.model.DurationFormatter
import com.dwyanelin.run.core.domain.model.Pace
import com.dwyanelin.run.core.domain.model.PowerSaveLocationImpact
import com.dwyanelin.run.core.domain.model.SegmentType
import com.dwyanelin.run.core.domain.model.StepCountFormatter
import com.dwyanelin.run.core.domain.model.WorkoutSegment
import com.dwyanelin.run.core.domain.port.ActiveRunController
import com.dwyanelin.run.core.domain.port.Clock
import com.dwyanelin.run.core.domain.port.PowerSaveMonitor
import com.dwyanelin.run.core.domain.service.ActivityStateMachine
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

@HiltViewModel
public class RunViewModel @Inject constructor(
    private val activeRunController: ActiveRunController,
    private val powerSaveMonitor: PowerSaveMonitor,
    private val clock: Clock
) : ViewModel() {
    private data class LocalViewFlags(
        val showPermissionRationale: Boolean = false,
        val isSegmentSheetExpanded: Boolean = false,
        val isAutoFollowingUser: Boolean = true,
        val isNextSegmentOnCooldown: Boolean = false,
        val completedSessionIdToNavigate: String? = null
    )

    private val localFlags = MutableStateFlow(LocalViewFlags())
    private var nextSegmentCooldownJob: Job? = null

    public val uiState: StateFlow<RunUiState> = combine(
        activeRunController.snapshot,
        powerSaveMonitor.locationImpact,
        localFlags
    ) { snapshot, powerSaveImpact, flags ->
        mapToUiState(snapshot, powerSaveImpact, flags)
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
        initialValue = mapToUiState(
            snapshot = activeRunController.snapshot.value,
            powerSaveImpact = powerSaveMonitor.locationImpact.value,
            flags = localFlags.value
        )
    )

    init {
        viewModelScope.launch {
            activeRunController.recoverActiveSessionIfAny()
        }
    }

    public fun onIntent(intent: RunUiIntent) {
        when (intent) {
            is RunUiIntent.OnPermissionsEvaluated -> {
                activeRunController.onPermissionsChanged(intent.locationGranted)
                powerSaveMonitor.refresh()
            }

            is RunUiIntent.OnStartRunClicked -> handleStartClicked(intent.locationGranted)

            is RunUiIntent.OnPermissionRequestResult ->
                handlePermissionResult(intent.locationGranted, intent.startAfterGrant)

            RunUiIntent.OnDismissPermissionRationale ->
                localFlags.update { it.copy(showPermissionRationale = false) }

            RunUiIntent.OnToggleSegmentSheet ->
                localFlags.update {
                    it.copy(isSegmentSheetExpanded = !it.isSegmentSheetExpanded)
                }

            RunUiIntent.OnMapPannedByGesture ->
                localFlags.update { it.copy(isAutoFollowingUser = false) }

            RunUiIntent.OnRecenterMapClicked ->
                localFlags.update { it.copy(isAutoFollowingUser = true) }

            RunUiIntent.OnNextSegmentClicked -> triggerManualNextSegment()

            RunUiIntent.OnLongPressStopConfirmed -> stopActiveRun()

            RunUiIntent.OnSummaryNavigationConsumed ->
                localFlags.update { it.copy(completedSessionIdToNavigate = null) }
        }
    }

    private fun triggerManualNextSegment() {
        viewModelScope.launch {
            val splitOccurred = activeRunController.manualNextSegment()
            if (splitOccurred) {
                nextSegmentCooldownJob?.cancel()
                localFlags.update { it.copy(isNextSegmentOnCooldown = true) }
                nextSegmentCooldownJob = launch {
                    delay(ActivityStateMachine.MANUAL_SPLIT_COOLDOWN_MILLIS)
                    localFlags.update { it.copy(isNextSegmentOnCooldown = false) }
                }
            }
        }
    }

    private fun handleStartClicked(locationGranted: Boolean) {
        if (!locationGranted) {
            localFlags.update { it.copy(showPermissionRationale = true) }
            return
        }
        nextSegmentCooldownJob?.cancel()
        localFlags.update {
            it.copy(
                showPermissionRationale = false,
                isAutoFollowingUser = true,
                isSegmentSheetExpanded = false,
                isNextSegmentOnCooldown = false
            )
        }
        viewModelScope.launch {
            activeRunController.startRun()
        }
    }

    private fun handlePermissionResult(locationGranted: Boolean, startAfterGrant: Boolean) {
        activeRunController.onPermissionsChanged(locationGranted)
        if (locationGranted) {
            localFlags.update { it.copy(showPermissionRationale = false) }
            if (startAfterGrant) {
                handleStartClicked(locationGranted = true)
            }
        } else {
            localFlags.update { it.copy(showPermissionRationale = true) }
        }
    }

    private fun stopActiveRun() {
        nextSegmentCooldownJob?.cancel()
        viewModelScope.launch {
            val completedId = activeRunController.stopRun()
            localFlags.update {
                it.copy(
                    isSegmentSheetExpanded = false,
                    isNextSegmentOnCooldown = false,
                    completedSessionIdToNavigate = completedId
                )
            }
        }
    }

    private fun mapToUiState(
        snapshot: ActiveRunSnapshot,
        powerSaveImpact: PowerSaveLocationImpact,
        flags: LocalViewFlags
    ): RunUiState {
        val activeSession = snapshot.activeSession
        val metrics = snapshot.liveMetrics
        val currentCoord = snapshot.latestLocation?.let {
            LatLngCoordinate(latitude = it.latitude, longitude = it.longitude)
        }
        val showBatterySaverWarning = powerSaveImpact.requiresWarning

        if (activeSession == null || metrics == null) {
            return RunUiState(
                gpsReadiness = snapshot.gpsReadiness,
                currentLocation = currentCoord,
                isWorkoutActive = false,
                showPermissionRationale = flags.showPermissionRationale,
                showBatterySaverWarning = showBatterySaverWarning,
                isAutoFollowingUser = flags.isAutoFollowingUser,
                completedSessionIdToNavigate = flags.completedSessionIdToNavigate
            )
        }

        val nowMillis = clock.currentTimeMillis()
        val polylines = activeSession.segments
            .filter { it.points.size >= 2 }
            .map { seg ->
                SegmentPolylineUiModel(
                    id = seg.id,
                    type = seg.type,
                    coordinates = seg.points.map { pt ->
                        LatLngCoordinate(pt.latitude, pt.longitude)
                    }
                )
            }
        val segmentItems = activeSession.segments.map { seg ->
            mapSegmentToUi(seg, nowMillis)
        }

        return RunUiState(
            gpsReadiness = snapshot.gpsReadiness,
            currentLocation = currentCoord,
            isWorkoutActive = true,
            currentMode = metrics.currentMode,
            currentSegmentNumber = metrics.currentSegmentLabelNumber,
            primaryPaceDisplay = metrics.primaryRunningPace?.format() ?: Pace.PLACEHOLDER,
            isPrimaryPaceFrozenForWalking = metrics.currentMode == SegmentType.WALKING,
            instantRollingPaceDisplay = metrics.instantRollingPace?.formatWithUnit()
                ?: Pace.PLACEHOLDER_WITH_UNIT,
            totalDistanceKilometersDisplay = metrics.totalDistance.formatKilometers(),
            totalElapsedDisplay = DurationFormatter.formatElapsed(metrics.totalElapsedMillis),
            totalStepsDisplay = metrics.totalSteps?.let(StepCountFormatter::format),
            isNextSegmentOnCooldown = flags.isNextSegmentOnCooldown,
            polylines = polylines,
            segments = segmentItems,
            showPermissionRationale = flags.showPermissionRationale,
            showBatterySaverWarning = showBatterySaverWarning,
            isSegmentSheetExpanded = flags.isSegmentSheetExpanded,
            isAutoFollowingUser = flags.isAutoFollowingUser,
            completedSessionIdToNavigate = flags.completedSessionIdToNavigate
        )
    }

    private fun mapSegmentToUi(segment: WorkoutSegment, nowMillis: Long): SegmentItemUiModel =
        SegmentItemUiModel(
            id = segment.id,
            type = segment.type,
            sequenceNumber = segment.sequenceNumberForType,
            paceText = segment.averagePace(nowMillis)?.formatWithUnit()
                ?: Pace.PLACEHOLDER_WITH_UNIT,
            distanceText = "${segment.distance.formatKilometers()} km",
            durationText = DurationFormatter.formatElapsed(segment.durationMillis(nowMillis)),
            isActive = segment.isActive
        )

    private companion object {
        private const val STOP_TIMEOUT_MILLIS: Long = 5_000L
    }
}
