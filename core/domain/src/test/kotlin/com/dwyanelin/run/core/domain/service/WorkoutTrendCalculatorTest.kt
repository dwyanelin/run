package com.dwyanelin.run.core.domain.service

import com.dwyanelin.run.core.domain.model.Distance
import com.dwyanelin.run.core.domain.model.Pace
import com.dwyanelin.run.core.domain.model.SegmentType
import com.dwyanelin.run.core.domain.model.TrendGranularity
import com.dwyanelin.run.core.domain.model.WorkoutSegment
import com.dwyanelin.run.core.domain.model.WorkoutSession
import java.time.LocalDate
import java.time.ZoneOffset
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test

class WorkoutTrendCalculatorTest {
    private val calculator = WorkoutTrendCalculator()
    private val taipeiOffsetMinutes = 480
    private val taipeiOffset = ZoneOffset.ofHours(8)

    private fun epochMillis(year: Int, month: Int, day: Int, hour: Int = 7): Long =
        LocalDate.of(year, month, day)
            .atTime(hour, 0)
            .toInstant(taipeiOffset)
            .toEpochMilli()

    private fun completedSession(
        id: String,
        startMillis: Long,
        runMeters: Double,
        runDurationMillis: Long,
        walkMeters: Double = 500.0,
        walkDurationMillis: Long = 300_000L
    ): WorkoutSession {
        val runEnd = startMillis + runDurationMillis
        val walkEnd = runEnd + walkDurationMillis
        return WorkoutSession(
            id = id,
            startTimeMillis = startMillis,
            endTimeMillis = walkEnd,
            segments = listOf(
                WorkoutSegment(
                    id = "$id-run",
                    orderIndex = 0,
                    type = SegmentType.RUNNING,
                    sequenceNumberForType = 1,
                    startTimeMillis = startMillis,
                    endTimeMillis = runEnd,
                    points = emptyList(),
                    distance = Distance.ofMeters(runMeters)
                ),
                WorkoutSegment(
                    id = "$id-walk",
                    orderIndex = 1,
                    type = SegmentType.WALKING,
                    sequenceNumberForType = 1,
                    startTimeMillis = runEnd,
                    endTimeMillis = walkEnd,
                    points = emptyList(),
                    distance = Distance.ofMeters(walkMeters)
                )
            )
        )
    }

    @Test
    fun `aggregates last 8 ISO weeks excluding walking active and out-of-window runs`() {
        // Anchor: Monday 2026-12-21 18:00 +08:00
        val nowMillis = epochMillis(2026, 12, 21, 18)
        val thisWeekRun = completedSession("w0", epochMillis(2026, 12, 21, 7), 4_000.0, 1_200_000L)
        val lastWeekRunA = completedSession("w1a", epochMillis(2026, 12, 15, 7), 2_000.0, 600_000L)
        val lastWeekRunB =
            completedSession("w1b", epochMillis(2026, 12, 18, 7), 3_000.0, 1_050_000L)
        val tooOldRun = completedSession("old", epochMillis(2026, 9, 1, 7), 10_000.0, 3_000_000L)
        val activeRun = WorkoutSession(
            id = "active",
            startTimeMillis = epochMillis(2026, 12, 21, 17),
            endTimeMillis = null,
            segments = listOf(
                WorkoutSegment(
                    id = "active-s1",
                    orderIndex = 0,
                    type = SegmentType.RUNNING,
                    sequenceNumberForType = 1,
                    startTimeMillis = epochMillis(2026, 12, 21, 17),
                    endTimeMillis = null,
                    points = emptyList(),
                    distance = Distance.ofMeters(3_000.0)
                )
            )
        )

        val summary = calculator.calculate(
            sessions = listOf(thisWeekRun, lastWeekRunA, lastWeekRunB, tooOldRun, activeRun),
            granularity = TrendGranularity.WEEKLY,
            nowMillis = nowMillis,
            zoneOffsetMinutes = taipeiOffsetMinutes
        )

        assertEquals(TrendGranularity.WEEKLY, summary.granularity)
        assertEquals(8, summary.buckets.size)
        // Oldest bucket is 7 weeks before 2026-12-21 = 2026-11-02 (Monday)
        assertEquals(2026, summary.buckets.first().year)
        assertEquals(11, summary.buckets.first().month)
        assertEquals(2, summary.buckets.first().dayOfMonth)
        assertNull(summary.buckets.first().averageRunningPace)

        // Last week bucket (index 6, Monday 2026-12-14): 5km in 1650s = 330 s/km (5'30")
        val lastWeek = summary.buckets[6]
        assertEquals(12, lastWeek.month)
        assertEquals(14, lastWeek.dayOfMonth)
        assertEquals(2, lastWeek.workoutCount)
        assertEquals(5_000.0, lastWeek.runningDistance.meters, 0.01)
        assertEquals(Pace(330), lastWeek.averageRunningPace)

        // Current week bucket (index 7, Monday 2026-12-21): 4km in 1200s = 300 s/km (5'00")
        val currentWeek = summary.buckets[7]
        assertEquals(12, currentWeek.month)
        assertEquals(21, currentWeek.dayOfMonth)
        assertEquals(1, currentWeek.workoutCount)
        assertEquals(4_000.0, currentWeek.runningDistance.meters, 0.01)
        assertEquals(Pace(300), currentWeek.averageRunningPace)

        // Totals: 9km in 2850s = 317 s/km
        assertEquals(3, summary.totalWorkouts)
        assertEquals(9_000.0, summary.totalRunningDistance.meters, 0.01)
        assertEquals(Pace(317), summary.overallAverageRunningPace)
    }

    @Test
    fun `aggregates last 6 calendar months and returns null pace when no completed runs exist`() {
        val nowMillis = epochMillis(2026, 12, 21, 18)
        val emptySummary = calculator.calculate(
            sessions = emptyList(),
            granularity = TrendGranularity.MONTHLY,
            nowMillis = nowMillis,
            zoneOffsetMinutes = taipeiOffsetMinutes
        )
        assertEquals(6, emptySummary.buckets.size)
        assertEquals(7, emptySummary.buckets.first().month)
        assertEquals(12, emptySummary.buckets.last().month)
        assertEquals(0, emptySummary.totalWorkouts)
        assertNull(emptySummary.overallAverageRunningPace)

        val novRun = completedSession("m-nov", epochMillis(2026, 11, 10, 7), 10_000.0, 3_000_000L)
        val decRun = completedSession("m-dec", epochMillis(2026, 12, 5, 7), 5_000.0, 1_500_000L)
        val monthly = calculator.calculate(
            sessions = listOf(novRun, decRun),
            granularity = TrendGranularity.MONTHLY,
            nowMillis = nowMillis,
            zoneOffsetMinutes = taipeiOffsetMinutes
        )

        assertEquals(2, monthly.totalWorkouts)
        assertEquals(15_000.0, monthly.totalRunningDistance.meters, 0.01)
        assertEquals(Pace(300), monthly.overallAverageRunningPace)
        assertEquals(10_000.0, monthly.buckets[4].runningDistance.meters, 0.01)
        assertEquals(5_000.0, monthly.buckets[5].runningDistance.meters, 0.01)
    }
}
