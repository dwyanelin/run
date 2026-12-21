package com.dwyanelin.run.core.domain.service

import com.dwyanelin.run.core.domain.model.Distance
import com.dwyanelin.run.core.domain.model.Pace
import com.dwyanelin.run.core.domain.model.TrendBucket
import com.dwyanelin.run.core.domain.model.TrendGranularity
import com.dwyanelin.run.core.domain.model.WorkoutSegment
import com.dwyanelin.run.core.domain.model.WorkoutSession
import com.dwyanelin.run.core.domain.model.WorkoutTrendSummary
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import java.time.temporal.TemporalAdjusters

public class WorkoutTrendCalculator {
    private class MutableBucketAccumulator(val startDate: LocalDate) {
        var runningDistanceMeters: Double = 0.0
        var runningDurationMillis: Long = 0L
        var workoutCount: Int = 0
    }

    public fun calculate(
        sessions: List<WorkoutSession>,
        granularity: TrendGranularity,
        nowMillis: Long,
        zoneOffsetMinutes: Int
    ): WorkoutTrendSummary {
        val zoneOffset = ZoneOffset.ofTotalSeconds(zoneOffsetMinutes * SECONDS_PER_MINUTE)
        val anchorDate = Instant.ofEpochMilli(nowMillis).atOffset(zoneOffset).toLocalDate()
        val bucketDates = buildBucketStartDates(anchorDate, granularity)
        val accumulators = bucketDates.associateWith { MutableBucketAccumulator(it) }

        for (session in sessions) {
            val endMillis = session.endTimeMillis
            if (endMillis != null) {
                val sessionDate = Instant.ofEpochMilli(session.startTimeMillis)
                    .atOffset(zoneOffset)
                    .toLocalDate()
                val bucketKey = toBucketKey(sessionDate, granularity)
                val accumulator = accumulators[bucketKey]
                if (accumulator != null) {
                    accumulator.runningDistanceMeters += session.totalRunningDistance.meters
                    accumulator.runningDurationMillis +=
                        session.totalRunningDurationMillis(endMillis)
                    accumulator.workoutCount += 1
                }
            }
        }

        val buckets = bucketDates.map { startDate ->
            val acc = accumulators.getValue(startDate)
            val distance = Distance.ofMeters(acc.runningDistanceMeters)
            TrendBucket(
                year = startDate.year,
                month = startDate.monthValue,
                dayOfMonth = startDate.dayOfMonth,
                runningDistance = distance,
                runningDurationMillis = acc.runningDurationMillis,
                averageRunningPace = Pace.fromDistanceAndDuration(
                    distance = distance,
                    durationMillis = acc.runningDurationMillis,
                    minDistanceMeters = WorkoutSegment.FINALIZED_MIN_DISTANCE_METERS,
                    minDurationMillis = WorkoutSegment.FINALIZED_MIN_DURATION_MILLIS
                ),
                workoutCount = acc.workoutCount
            )
        }

        val totalDistance = Distance.ofMeters(buckets.sumOf { it.runningDistance.meters })
        val totalDurationMillis = buckets.sumOf { it.runningDurationMillis }
        val totalWorkouts = buckets.sumOf { it.workoutCount }
        val overallPace = Pace.fromDistanceAndDuration(
            distance = totalDistance,
            durationMillis = totalDurationMillis,
            minDistanceMeters = WorkoutSegment.FINALIZED_MIN_DISTANCE_METERS,
            minDurationMillis = WorkoutSegment.FINALIZED_MIN_DURATION_MILLIS
        )

        return WorkoutTrendSummary(
            granularity = granularity,
            buckets = buckets,
            totalRunningDistance = totalDistance,
            overallAverageRunningPace = overallPace,
            totalWorkouts = totalWorkouts
        )
    }

    private fun buildBucketStartDates(
        anchorDate: LocalDate,
        granularity: TrendGranularity
    ): List<LocalDate> = when (granularity) {
        TrendGranularity.WEEKLY -> {
            val currentMonday = anchorDate.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
            (WEEKLY_BUCKET_COUNT - 1 downTo 0).map { weeksAgo ->
                currentMonday.minusWeeks(weeksAgo.toLong())
            }
        }

        TrendGranularity.MONTHLY -> {
            val currentFirst = anchorDate.withDayOfMonth(1)
            (MONTHLY_BUCKET_COUNT - 1 downTo 0).map { monthsAgo ->
                currentFirst.minusMonths(monthsAgo.toLong())
            }
        }
    }

    private fun toBucketKey(date: LocalDate, granularity: TrendGranularity): LocalDate =
        when (granularity) {
            TrendGranularity.WEEKLY -> date.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
            TrendGranularity.MONTHLY -> date.withDayOfMonth(1)
        }

    public companion object {
        public const val WEEKLY_BUCKET_COUNT: Int = 8
        public const val MONTHLY_BUCKET_COUNT: Int = 6
        private const val SECONDS_PER_MINUTE: Int = 60
    }
}
