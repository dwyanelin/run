package com.dwyanelin.run.core.domain.model

import kotlin.math.max

public class WorkoutSession(
    public val id: String,
    public val startTimeMillis: Long,
    public val endTimeMillis: Long?,
    segments: List<WorkoutSegment>
) {
    public val segments: List<WorkoutSegment> = segments.toList()

    init {
        require(id.isNotBlank()) { "Session id must not be blank." }
        require(startTimeMillis > 0L) { "Session startTimeMillis must be positive." }
        require(endTimeMillis == null || endTimeMillis >= startTimeMillis) {
            "Session endTimeMillis must be null or >= startTimeMillis."
        }
        require(this.segments.isNotEmpty()) { "Session must contain at least one segment." }
    }

    public val isActive: Boolean
        get() = endTimeMillis == null

    public val currentSegment: WorkoutSegment
        get() = segments.last()

    public val totalDistance: Distance
        get() = Distance.ofMeters(segments.sumOf { it.distance.meters })

    public val totalRunningDistance: Distance
        get() = Distance.ofMeters(
            segments.filter { it.type == SegmentType.RUNNING }.sumOf { it.distance.meters }
        )

    public val totalWalkingDistance: Distance
        get() = Distance.ofMeters(
            segments.filter { it.type == SegmentType.WALKING }.sumOf { it.distance.meters }
        )

    public val totalSteps: Int
        get() = segments.sumOf { it.stepCount }

    public val totalRunningSteps: Int
        get() = segments.filter { it.type == SegmentType.RUNNING }.sumOf { it.stepCount }

    public val supportsRunningSegmentFilter: Boolean
        get() = segments.any { it.type == SegmentType.RUNNING } &&
            segments.any { it.type == SegmentType.WALKING }

    public fun segmentsFor(filter: SegmentFilter): List<WorkoutSegment> = when (filter) {
        SegmentFilter.ALL -> segments
        SegmentFilter.RUNNING_ONLY -> segments.filter { it.type == SegmentType.RUNNING }
    }

    public fun totalDurationMillis(currentTimeMillis: Long): Long {
        val effectiveEnd = endTimeMillis ?: currentTimeMillis
        return max(0L, effectiveEnd - startTimeMillis)
    }

    public fun totalRunningDurationMillis(currentTimeMillis: Long): Long = segments
        .filter { it.type == SegmentType.RUNNING }
        .sumOf { it.durationMillis(currentTimeMillis) }

    public fun totalWalkingDurationMillis(currentTimeMillis: Long): Long = segments
        .filter { it.type == SegmentType.WALKING }
        .sumOf { it.durationMillis(currentTimeMillis) }

    public fun overallRunningAveragePace(currentTimeMillis: Long): Pace? =
        Pace.fromDistanceAndDuration(
            distance = totalRunningDistance,
            durationMillis = totalRunningDurationMillis(currentTimeMillis),
            minDistanceMeters = WorkoutSegment.FINALIZED_MIN_DISTANCE_METERS,
            minDurationMillis = WorkoutSegment.FINALIZED_MIN_DURATION_MILLIS
        )

    public fun overallRunningCadence(currentTimeMillis: Long): Cadence? =
        Cadence.fromStepsAndDuration(
            steps = totalRunningSteps,
            durationMillis = totalRunningDurationMillis(currentTimeMillis),
            minDurationMillis = Cadence.DEFAULT_MIN_DURATION_MILLIS
        )

    public fun finalizeSession(finalEndTimeMillis: Long): WorkoutSession {
        val clampedEnd = max(startTimeMillis, finalEndTimeMillis)
        val updatedSegments = segments.mapIndexed { index, segment ->
            if (index == segments.lastIndex && segment.isActive) {
                segment.finalizeWithPoints(
                    retainedPoints = segment.points,
                    finalizedEndTimeMillis = max(segment.startTimeMillis, clampedEnd)
                )
            } else {
                segment
            }
        }
        return WorkoutSession(
            id = id,
            startTimeMillis = startTimeMillis,
            endTimeMillis = clampedEnd,
            segments = updatedSegments
        )
    }

    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is WorkoutSession) return false
        return id == other.id &&
            startTimeMillis == other.startTimeMillis &&
            endTimeMillis == other.endTimeMillis &&
            segments == other.segments
    }

    override fun hashCode(): Int {
        var result = id.hashCode()
        result = HASH_MULTIPLIER * result + startTimeMillis.hashCode()
        result = HASH_MULTIPLIER * result + (endTimeMillis?.hashCode() ?: 0)
        result = HASH_MULTIPLIER * result + segments.hashCode()
        return result
    }

    private companion object {
        private const val HASH_MULTIPLIER: Int = 31
    }
}
