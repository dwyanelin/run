package com.dwyanelin.run.core.domain.model

public enum class TrendGranularity {
    WEEKLY,
    MONTHLY
}

public class TrendBucket(
    public val year: Int,
    public val month: Int,
    public val dayOfMonth: Int,
    public val runningDistance: Distance,
    public val runningDurationMillis: Long,
    public val averageRunningPace: Pace?,
    public val workoutCount: Int
) {
    init {
        require(month in MIN_MONTH..MAX_MONTH) { "month must be in 1..12." }
        require(dayOfMonth in MIN_DAY..MAX_DAY) { "dayOfMonth must be in 1..31." }
        require(runningDurationMillis >= 0L) { "runningDurationMillis must be non-negative." }
        require(workoutCount >= 0) { "workoutCount must be non-negative." }
    }

    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is TrendBucket) return false
        return year == other.year &&
            month == other.month &&
            dayOfMonth == other.dayOfMonth &&
            runningDistance == other.runningDistance &&
            runningDurationMillis == other.runningDurationMillis &&
            averageRunningPace == other.averageRunningPace &&
            workoutCount == other.workoutCount
    }

    override fun hashCode(): Int {
        var result = year
        result = HASH_MULTIPLIER * result + month
        result = HASH_MULTIPLIER * result + dayOfMonth
        result = HASH_MULTIPLIER * result + runningDistance.hashCode()
        result = HASH_MULTIPLIER * result + runningDurationMillis.hashCode()
        result = HASH_MULTIPLIER * result + (averageRunningPace?.hashCode() ?: 0)
        result = HASH_MULTIPLIER * result + workoutCount
        return result
    }

    private companion object {
        private const val MIN_MONTH: Int = 1
        private const val MAX_MONTH: Int = 12
        private const val MIN_DAY: Int = 1
        private const val MAX_DAY: Int = 31
        private const val HASH_MULTIPLIER: Int = 31
    }
}

public class WorkoutTrendSummary(
    public val granularity: TrendGranularity,
    buckets: List<TrendBucket>,
    public val totalRunningDistance: Distance,
    public val overallAverageRunningPace: Pace?,
    public val totalWorkouts: Int
) {
    public val buckets: List<TrendBucket> = buckets.toList()

    init {
        require(totalWorkouts >= 0) { "totalWorkouts must be non-negative." }
    }

    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is WorkoutTrendSummary) return false
        return granularity == other.granularity &&
            buckets == other.buckets &&
            totalRunningDistance == other.totalRunningDistance &&
            overallAverageRunningPace == other.overallAverageRunningPace &&
            totalWorkouts == other.totalWorkouts
    }

    override fun hashCode(): Int {
        var result = granularity.hashCode()
        result = HASH_MULTIPLIER * result + buckets.hashCode()
        result = HASH_MULTIPLIER * result + totalRunningDistance.hashCode()
        result = HASH_MULTIPLIER * result + (overallAverageRunningPace?.hashCode() ?: 0)
        result = HASH_MULTIPLIER * result + totalWorkouts
        return result
    }

    private companion object {
        private const val HASH_MULTIPLIER: Int = 31
    }
}
