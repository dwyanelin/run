package com.dwyanelin.run.feature.run

import com.dwyanelin.run.core.domain.model.GpsReadiness
import com.dwyanelin.run.core.domain.model.Pace
import com.dwyanelin.run.core.domain.model.SegmentType

public data class LatLngCoordinate(val latitude: Double, val longitude: Double)

public data class SegmentPolylineUiModel(
    val id: String,
    val type: SegmentType,
    val coordinates: List<LatLngCoordinate>
)

public data class SegmentItemUiModel(
    val id: String,
    val type: SegmentType,
    val sequenceNumber: Int,
    val paceText: String,
    val distanceText: String,
    val durationText: String,
    val isActive: Boolean
)

public data class RunUiState(
    val gpsReadiness: GpsReadiness = GpsReadiness.PERMISSION_REQUIRED,
    val currentLocation: LatLngCoordinate? = null,
    val isWorkoutActive: Boolean = false,
    val currentMode: SegmentType = SegmentType.RUNNING,
    val currentSegmentNumber: Int = 1,
    val primaryPaceDisplay: String = Pace.PLACEHOLDER,
    val isPrimaryPaceFrozenForWalking: Boolean = false,
    val instantRollingPaceDisplay: String = Pace.PLACEHOLDER_WITH_UNIT,
    val totalDistanceKilometersDisplay: String = "0.00",
    val totalElapsedDisplay: String = "00:00",
    val totalStepsDisplay: String? = null,
    val isNextSegmentOnCooldown: Boolean = false,
    val polylines: List<SegmentPolylineUiModel> = emptyList(),
    val segments: List<SegmentItemUiModel> = emptyList(),
    val showPermissionRationale: Boolean = false,
    val showBatterySaverWarning: Boolean = false,
    val isSegmentSheetExpanded: Boolean = false,
    val isAutoFollowingUser: Boolean = true,
    val completedSessionIdToNavigate: String? = null
)

public sealed interface RunUiIntent {
    public data class OnPermissionsEvaluated(val locationGranted: Boolean) : RunUiIntent

    public data class OnStartRunClicked(val locationGranted: Boolean) : RunUiIntent

    public data class OnPermissionRequestResult(
        val locationGranted: Boolean,
        val startAfterGrant: Boolean
    ) : RunUiIntent

    public object OnDismissPermissionRationale : RunUiIntent

    public object OnToggleSegmentSheet : RunUiIntent

    public object OnMapPannedByGesture : RunUiIntent

    public object OnRecenterMapClicked : RunUiIntent

    public object OnNextSegmentClicked : RunUiIntent

    public object OnLongPressStopConfirmed : RunUiIntent

    public object OnSummaryNavigationConsumed : RunUiIntent
}
