package com.dwyanelin.run.core.domain.service

import com.dwyanelin.run.core.domain.model.Distance
import com.dwyanelin.run.core.domain.model.GeoPoint
import com.dwyanelin.run.core.domain.model.Pace
import com.dwyanelin.run.core.domain.model.SegmentType
import com.dwyanelin.run.core.domain.model.Speed
import com.dwyanelin.run.core.domain.model.WorkoutSegment
import com.dwyanelin.run.core.domain.model.WorkoutSession
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class GpsFilterAndPaceCalculatorTest {
    private fun pointAt(
        northMeters: Double,
        timestampMillis: Long,
        accuracyMeters: Float = 5.0f,
        speedMps: Float? = null
    ): GeoPoint {
        val lat = 25.0 + (northMeters / 111_195.0)
        return GeoPoint(lat, 121.5, accuracyMeters, speedMps, timestampMillis)
    }

    @Test
    fun `gps filter validates parameters and rejects spikes`() {
        assertThrows(IllegalArgumentException::class.java) { GpsFilter(0f, 12.0, 5000L) }
        assertThrows(IllegalArgumentException::class.java) { GpsFilter(25f, 0.0, 5000L) }
        assertThrows(IllegalArgumentException::class.java) { GpsFilter(25f, 12.0, 0L) }

        val filter = GpsFilter()

        val inaccurate = pointAt(0.0, 1_000L, accuracyMeters = 30.0f)
        val r1 = filter.evaluate(inaccurate, null) as GpsFilterDecision.Rejected
        assertEquals(GpsRejectionReason.POOR_ACCURACY, r1.reason)

        val dopplerSpikeFirst = pointAt(0.0, 1_000L, speedMps = 13.5f)
        val r2 = filter.evaluate(dopplerSpikeFirst, null) as GpsFilterDecision.Rejected
        assertEquals(GpsRejectionReason.TELEPORT_SPIKE, r2.reason)

        val p0 = pointAt(0.0, 1_000L, speedMps = 2.5f)
        val a0 = filter.evaluate(p0, null) as GpsFilterDecision.Accepted
        assertEquals(p0, a0.point)

        val duplicateTime = pointAt(2.5, 1_000L)
        val r3 = filter.evaluate(duplicateTime, p0) as GpsFilterDecision.Rejected
        assertEquals(GpsRejectionReason.NON_MONOTONIC_TIMESTAMP, r3.reason)

        val teleportJump = pointAt(50.0, 2_000L)
        val r4 = filter.evaluate(teleportJump, p0) as GpsFilterDecision.Rejected
        assertEquals(GpsRejectionReason.TELEPORT_SPIKE, r4.reason)

        val validStep = pointAt(3.0, 2_000L)
        val a1 = filter.evaluate(validStep, p0) as GpsFilterDecision.Accepted
        assertEquals(validStep, a1.point)
    }

    @Test
    fun `gps filter computes rolling smoothed speed across empty single and multi-point windows`() {
        val filter = GpsFilter()
        assertEquals(Speed.ZERO, filter.computeSmoothedSpeed(emptyList()))

        val singleWithDoppler = pointAt(0.0, 1_000L, speedMps = 2.5f)
        assertEquals(
            2.5,
            filter.computeSmoothedSpeed(listOf(singleWithDoppler)).metersPerSecond,
            1e-4
        )

        val singleWithoutDoppler = pointAt(0.0, 1_000L, speedMps = null)
        assertEquals(Speed.ZERO, filter.computeSmoothedSpeed(listOf(singleWithoutDoppler)))

        val sameTimestampPair = listOf(pointAt(0.0, 1_000L), pointAt(5.0, 1_000L))
        assertEquals(Speed.ZERO, filter.computeSmoothedSpeed(sameTimestampPair))

        val window = listOf(
            pointAt(0.0, 1_000L),
            pointAt(5.0, 3_000L),
            pointAt(12.5, 6_000L)
        )
        assertEquals(2.5, filter.computeSmoothedSpeed(window).metersPerSecond, 0.02)
    }

    @Test
    fun `pace calculator stabilizes startup freezes running pace and computes 10s pace`() {
        val calculator = PaceCalculator()

        val earlyRunPoints = listOf(pointAt(0.0, 1_000L), pointAt(10.0, 5_000L))
        val earlyRunSeg = WorkoutSegment(
            id = "r1",
            orderIndex = 0,
            type = SegmentType.RUNNING,
            sequenceNumberForType = 1,
            startTimeMillis = 1_000L,
            endTimeMillis = null,
            points = earlyRunPoints,
            distance = WorkoutSegment.calculatePolylineDistance(earlyRunPoints)
        )
        val earlySession = WorkoutSession("w1", 1_000L, null, listOf(earlyRunSeg))
        val earlyMetrics = calculator.computeLiveMetrics(earlySession, earlyRunPoints, 5_000L)
        assertNull(earlyMetrics.primaryRunningPace)
        assertEquals(Pace(400), earlyMetrics.instantRollingPace)

        val stabilizedRunPoints = listOf(
            pointAt(0.0, 1_000L),
            pointAt(50.0, 20_500L)
        )
        val finalizedRun = WorkoutSegment(
            id = "r1",
            orderIndex = 0,
            type = SegmentType.RUNNING,
            sequenceNumberForType = 1,
            startTimeMillis = 1_000L,
            endTimeMillis = 20_500L,
            points = stabilizedRunPoints,
            distance = WorkoutSegment.calculatePolylineDistance(stabilizedRunPoints)
        )
        val walkPoints = listOf(
            pointAt(50.0, 20_500L),
            pointAt(51.0, 25_500L)
        )
        val activeWalk = WorkoutSegment(
            id = "w-seg-1",
            orderIndex = 1,
            type = SegmentType.WALKING,
            sequenceNumberForType = 1,
            startTimeMillis = 20_500L,
            endTimeMillis = null,
            points = walkPoints,
            distance = WorkoutSegment.calculatePolylineDistance(walkPoints)
        )
        val walkingSession = WorkoutSession("w1", 1_000L, null, listOf(finalizedRun, activeWalk))
        val walkingMetrics = calculator.computeLiveMetrics(walkingSession, walkPoints, 25_500L)
        assertEquals(SegmentType.WALKING, walkingMetrics.currentMode)
        assertEquals(Pace(390), walkingMetrics.primaryRunningPace)
        assertNull(walkingMetrics.instantRollingPace)

        val walkOnlySession = WorkoutSession("w2", 20_500L, null, listOf(activeWalk))
        val walkOnlyMetrics = calculator.computeLiveMetrics(walkOnlySession, emptyList(), 25_500L)
        assertNull(walkOnlyMetrics.primaryRunningPace)
        assertNull(walkOnlyMetrics.instantRollingPace)

        val recentPointsWithHistory = listOf(
            pointAt(0.0, 1_000L),
            pointAt(100.0, 10_000L),
            pointAt(125.0, 20_000L),
            pointAt(140.0, 25_000L)
        )
        val rolling = calculator.computeRollingInstantPace(recentPointsWithHistory, 20_000L)
        assertTrue(rolling != null && rolling.secondsPerKilometer in 398..402)
        assertEquals(Distance.ZERO, walkOnlySession.totalRunningDistance)
    }
}
