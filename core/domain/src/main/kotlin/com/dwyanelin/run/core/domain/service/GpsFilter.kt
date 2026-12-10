package com.dwyanelin.run.core.domain.service

import com.dwyanelin.run.core.domain.model.GeoPoint
import com.dwyanelin.run.core.domain.model.Speed
import com.dwyanelin.run.core.domain.model.WorkoutSegment

public enum class GpsRejectionReason {
    POOR_ACCURACY,
    NON_MONOTONIC_TIMESTAMP,
    TELEPORT_SPIKE
}

public sealed interface GpsFilterDecision {
    public class Accepted(
        public val point: GeoPoint
    ) : GpsFilterDecision

    public class Rejected(
        public val reason: GpsRejectionReason
    ) : GpsFilterDecision
}

public class GpsFilter(
    public val maxHorizontalAccuracyMeters: Float,
    public val maxImpliedSpeedMps: Double,
    public val smoothingWindowMillis: Long
) {
    public constructor() : this(
        maxHorizontalAccuracyMeters = DEFAULT_MAX_HORIZONTAL_ACCURACY_METERS,
        maxImpliedSpeedMps = DEFAULT_MAX_IMPLIED_SPEED_MPS,
        smoothingWindowMillis = DEFAULT_SMOOTHING_WINDOW_MILLIS
    )

    init {
        require(maxHorizontalAccuracyMeters > 0f) {
            "maxHorizontalAccuracyMeters must be positive."
        }
        require(maxImpliedSpeedMps > 0.0) {
            "maxImpliedSpeedMps must be positive."
        }
        require(smoothingWindowMillis > 0L) {
            "smoothingWindowMillis must be positive."
        }
    }

    public fun evaluate(sample: GeoPoint, lastAcceptedPoint: GeoPoint?): GpsFilterDecision {
        val reportedSpeed = sample.speedMps
        return when {
            sample.accuracyMeters > maxHorizontalAccuracyMeters ->
                GpsFilterDecision.Rejected(GpsRejectionReason.POOR_ACCURACY)

            reportedSpeed != null && reportedSpeed > maxImpliedSpeedMps ->
                GpsFilterDecision.Rejected(GpsRejectionReason.TELEPORT_SPIKE)

            lastAcceptedPoint == null ->
                GpsFilterDecision.Accepted(sample)

            else -> evaluateAgainstPrevious(sample, lastAcceptedPoint)
        }
    }

    private fun evaluateAgainstPrevious(
        sample: GeoPoint,
        lastAcceptedPoint: GeoPoint
    ): GpsFilterDecision {
        val deltaMillis = sample.timestampMillis - lastAcceptedPoint.timestampMillis
        if (deltaMillis <= 0L) {
            return GpsFilterDecision.Rejected(GpsRejectionReason.NON_MONOTONIC_TIMESTAMP)
        }
        val impliedSpeedMps =
            lastAcceptedPoint.distanceTo(sample).meters / (deltaMillis / MILLIS_PER_SECOND)
        return if (impliedSpeedMps > maxImpliedSpeedMps) {
            GpsFilterDecision.Rejected(GpsRejectionReason.TELEPORT_SPIKE)
        } else {
            GpsFilterDecision.Accepted(sample)
        }
    }

    public fun computeSmoothedSpeed(windowPoints: List<GeoPoint>): Speed =
        when (windowPoints.size) {
            0 -> Speed.ZERO
            1 -> Speed.ofMetersPerSecond(windowPoints.first().speedMps?.toDouble() ?: 0.0)
            else -> computeMultiPointSpeed(windowPoints)
        }

    private fun computeMultiPointSpeed(windowPoints: List<GeoPoint>): Speed {
        val durationSeconds =
            (windowPoints.last().timestampMillis - windowPoints.first().timestampMillis) /
                MILLIS_PER_SECOND
        return if (durationSeconds <= 0.0) {
            Speed.ZERO
        } else {
            val distance = WorkoutSegment.calculatePolylineDistance(windowPoints)
            Speed.ofMetersPerSecond(distance.meters / durationSeconds)
        }
    }

    public companion object {
        public const val DEFAULT_MAX_HORIZONTAL_ACCURACY_METERS: Float = 25.0f
        public const val DEFAULT_MAX_IMPLIED_SPEED_MPS: Double = 12.0
        public const val DEFAULT_SMOOTHING_WINDOW_MILLIS: Long = 5_000L
        private const val MILLIS_PER_SECOND: Double = 1000.0
    }
}
