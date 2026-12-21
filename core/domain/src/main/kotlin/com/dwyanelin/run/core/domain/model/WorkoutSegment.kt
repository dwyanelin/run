package com.dwyanelin.run.core.domain.model

import kotlin.math.max

public class WorkoutSegment(
    public val id: String,
    public val orderIndex: Int,
    public val type: SegmentType,
    public val sequenceNumberForType: Int,
    public val startTimeMillis: Long,
    public val endTimeMillis: Long?,
    points: List<GeoPoint>,
    public val distance: Distance,
    public val stepCount: Int = 0
) {
    public val points: List<GeoPoint> = points.toList()

    init {
        require(id.isNotBlank()) { "Segment id must not be blank." }
        require(orderIndex >= 0) { "Segment orderIndex must be non-negative." }
        require(sequenceNumberForType >= 1) { "sequenceNumberForType must be at least 1." }
        require(startTimeMillis > 0L) { "Segment startTimeMillis must be positive." }
        require(endTimeMillis == null || endTimeMillis >= startTimeMillis) {
            "Segment endTimeMillis must be null or >= startTimeMillis."
        }
        require(stepCount >= 0) { "Segment stepCount must be non-negative." }
    }

    public val isActive: Boolean
        get() = endTimeMillis == null

    public fun durationMillis(currentTimeMillis: Long): Long {
        val effectiveEnd = endTimeMillis ?: currentTimeMillis
        return max(0L, effectiveEnd - startTimeMillis)
    }

    public fun averagePace(currentTimeMillis: Long): Pace? {
        val minDist =
            if (isActive) STABILIZATION_MIN_DISTANCE_METERS else FINALIZED_MIN_DISTANCE_METERS
        val minDur =
            if (isActive) STABILIZATION_MIN_DURATION_MILLIS else FINALIZED_MIN_DURATION_MILLIS
        return Pace.fromDistanceAndDuration(
            distance = distance,
            durationMillis = durationMillis(currentTimeMillis),
            minDistanceMeters = minDist,
            minDurationMillis = minDur
        )
    }

    public fun appendPoint(point: GeoPoint): WorkoutSegment {
        val stepDistance = if (points.isEmpty()) Distance.ZERO else points.last().distanceTo(point)
        return WorkoutSegment(
            id = id,
            orderIndex = orderIndex,
            type = type,
            sequenceNumberForType = sequenceNumberForType,
            startTimeMillis = startTimeMillis,
            endTimeMillis = endTimeMillis,
            points = points + point,
            distance = distance + stepDistance,
            stepCount = stepCount
        )
    }

    public fun addSteps(deltaSteps: Int): WorkoutSegment {
        require(deltaSteps >= 0) { "deltaSteps must be non-negative." }
        return WorkoutSegment(
            id = id,
            orderIndex = orderIndex,
            type = type,
            sequenceNumberForType = sequenceNumberForType,
            startTimeMillis = startTimeMillis,
            endTimeMillis = endTimeMillis,
            points = points,
            distance = distance,
            stepCount = stepCount + deltaSteps
        )
    }

    public fun finalizeWithPoints(
        retainedPoints: List<GeoPoint>,
        finalizedEndTimeMillis: Long
    ): WorkoutSegment = finalizeWithPoints(
        retainedPoints = retainedPoints,
        finalizedEndTimeMillis = finalizedEndTimeMillis,
        finalizedStepCount = stepCount
    )

    public fun finalizeWithPoints(
        retainedPoints: List<GeoPoint>,
        finalizedEndTimeMillis: Long,
        finalizedStepCount: Int
    ): WorkoutSegment = WorkoutSegment(
        id = id,
        orderIndex = orderIndex,
        type = type,
        sequenceNumberForType = sequenceNumberForType,
        startTimeMillis = startTimeMillis,
        endTimeMillis = max(startTimeMillis, finalizedEndTimeMillis),
        points = retainedPoints,
        distance = calculatePolylineDistance(retainedPoints),
        stepCount = finalizedStepCount
    )

    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is WorkoutSegment) return false
        return id == other.id &&
            orderIndex == other.orderIndex &&
            type == other.type &&
            sequenceNumberForType == other.sequenceNumberForType &&
            startTimeMillis == other.startTimeMillis &&
            endTimeMillis == other.endTimeMillis &&
            points == other.points &&
            distance == other.distance &&
            stepCount == other.stepCount
    }

    override fun hashCode(): Int {
        var result = id.hashCode()
        result = HASH_MULTIPLIER * result + orderIndex
        result = HASH_MULTIPLIER * result + type.hashCode()
        result = HASH_MULTIPLIER * result + sequenceNumberForType
        result = HASH_MULTIPLIER * result + startTimeMillis.hashCode()
        result = HASH_MULTIPLIER * result + (endTimeMillis?.hashCode() ?: 0)
        result = HASH_MULTIPLIER * result + points.hashCode()
        result = HASH_MULTIPLIER * result + distance.hashCode()
        result = HASH_MULTIPLIER * result + stepCount
        return result
    }

    public companion object {
        public const val STABILIZATION_MIN_DISTANCE_METERS: Double = 20.0
        public const val STABILIZATION_MIN_DURATION_MILLIS: Long = 5_000L
        public const val FINALIZED_MIN_DISTANCE_METERS: Double = 1.0
        public const val FINALIZED_MIN_DURATION_MILLIS: Long = 1_000L
        private const val HASH_MULTIPLIER: Int = 31

        public fun calculatePolylineDistance(points: List<GeoPoint>): Distance {
            if (points.size < 2) {
                return Distance.ZERO
            }
            var totalMeters = 0.0
            for (index in 1 until points.size) {
                totalMeters += points[index - 1].distanceTo(points[index]).meters
            }
            return Distance.ofMeters(totalMeters)
        }
    }
}
