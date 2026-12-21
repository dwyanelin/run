package com.dwyanelin.run.core.domain.service

import com.dwyanelin.run.core.domain.model.GeoPoint
import com.dwyanelin.run.core.domain.model.LiveRunMetrics
import com.dwyanelin.run.core.domain.model.Pace
import com.dwyanelin.run.core.domain.model.SegmentType
import com.dwyanelin.run.core.domain.model.WorkoutSegment
import com.dwyanelin.run.core.domain.model.WorkoutSession

public class PaceCalculator {
    public fun computeLiveMetrics(
        session: WorkoutSession,
        recentPoints: List<GeoPoint>,
        currentTimeMillis: Long
    ): LiveRunMetrics = computeLiveMetrics(
        session = session,
        recentPoints = recentPoints,
        currentTimeMillis = currentTimeMillis,
        isStepTrackingAvailable = false
    )

    public fun computeLiveMetrics(
        session: WorkoutSession,
        recentPoints: List<GeoPoint>,
        currentTimeMillis: Long,
        isStepTrackingAvailable: Boolean
    ): LiveRunMetrics {
        val currentSegment = session.currentSegment
        val primaryRunningPace = when (currentSegment.type) {
            SegmentType.RUNNING -> currentSegment.averagePace(currentTimeMillis)
            SegmentType.WALKING ->
                session.segments
                    .lastOrNull { it.type == SegmentType.RUNNING }
                    ?.averagePace(currentTimeMillis)
        }
        val instantPace = computeRollingInstantPace(
            recentPoints = recentPoints,
            currentTimeMillis = currentTimeMillis
        )
        return LiveRunMetrics(
            currentMode = currentSegment.type,
            currentSegmentLabelNumber = currentSegment.sequenceNumberForType,
            primaryRunningPace = primaryRunningPace,
            instantRollingPace = instantPace,
            totalDistance = session.totalDistance,
            totalElapsedMillis = session.totalDurationMillis(currentTimeMillis),
            totalSteps = if (isStepTrackingAvailable) session.totalSteps else null
        )
    }

    public fun computeRollingInstantPace(
        recentPoints: List<GeoPoint>,
        currentTimeMillis: Long
    ): Pace? {
        val windowStart = currentTimeMillis - ROLLING_WINDOW_MILLIS
        val window = recentPoints.filter { it.timestampMillis in windowStart..currentTimeMillis }
        if (window.size < 2) {
            return null
        }
        val durationMillis = window.last().timestampMillis - window.first().timestampMillis
        val distance = WorkoutSegment.calculatePolylineDistance(window)
        return Pace.fromDistanceAndDuration(
            distance = distance,
            durationMillis = durationMillis,
            minDistanceMeters = MIN_ROLLING_DISTANCE_METERS,
            minDurationMillis = MIN_ROLLING_DURATION_MILLIS
        )
    }

    public companion object {
        public const val ROLLING_WINDOW_MILLIS: Long = 10_000L
        public const val MIN_ROLLING_DISTANCE_METERS: Double = 3.0
        public const val MIN_ROLLING_DURATION_MILLIS: Long = 2_000L
    }
}
