package com.dwyanelin.run.core.domain.model

import com.dwyanelin.run.core.domain.port.IdGenerator
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNotEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertSame
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class WorkoutAggregateAndModelsTest {
    private fun pointAt(northMeters: Double, timestampMillis: Long): GeoPoint {
        val lat = 25.0 + (northMeters / 111_195.0)
        return GeoPoint(lat, 121.5, 4.0f, null, timestampMillis)
    }

    @Test
    fun `workout segment validates invariants stabilizes active pace and finalizes`() {
        assertThrows(IllegalArgumentException::class.java) {
            WorkoutSegment(" ", 0, SegmentType.RUNNING, 1, 1000L, null, emptyList(), Distance.ZERO)
        }
        assertThrows(IllegalArgumentException::class.java) {
            WorkoutSegment(
                "s1",
                -1,
                SegmentType.RUNNING,
                1,
                1000L,
                null,
                emptyList(),
                Distance.ZERO
            )
        }
        assertThrows(IllegalArgumentException::class.java) {
            WorkoutSegment("s1", 0, SegmentType.RUNNING, 0, 1000L, null, emptyList(), Distance.ZERO)
        }
        assertThrows(IllegalArgumentException::class.java) {
            WorkoutSegment("s1", 0, SegmentType.RUNNING, 1, 0L, null, emptyList(), Distance.ZERO)
        }
        assertThrows(IllegalArgumentException::class.java) {
            WorkoutSegment(
                "s1",
                0,
                SegmentType.RUNNING,
                1,
                2000L,
                1000L,
                emptyList(),
                Distance.ZERO
            )
        }
        assertThrows(IllegalArgumentException::class.java) {
            WorkoutSegment(
                "s1",
                0,
                SegmentType.RUNNING,
                1,
                1000L,
                null,
                emptyList(),
                Distance.ZERO,
                -1
            )
        }

        assertEquals(Distance.ZERO, WorkoutSegment.calculatePolylineDistance(emptyList()))
        assertEquals(
            Distance.ZERO,
            WorkoutSegment.calculatePolylineDistance(listOf(pointAt(0.0, 1000L)))
        )

        val seg0 = WorkoutSegment(
            id = "seg-1",
            orderIndex = 0,
            type = SegmentType.RUNNING,
            sequenceNumberForType = 1,
            startTimeMillis = 1_000L,
            endTimeMillis = null,
            points = emptyList(),
            distance = Distance.ZERO
        )
        assertTrue(seg0.isActive)
        assertEquals(0L, seg0.durationMillis(500L))
        assertNull(seg0.averagePace(3_000L))
        assertThrows(IllegalArgumentException::class.java) { seg0.addSteps(-1) }

        val seg1 = seg0
            .appendPoint(pointAt(0.0, 1_000L))
            .appendPoint(pointAt(25.0, 11_000L))
            .addSteps(30)
        assertEquals(30, seg1.stepCount)
        assertEquals(Pace(400), seg1.averagePace(11_000L))

        val finalized = seg1.finalizeWithPoints(seg1.points, 11_000L)
        assertFalse(finalized.isActive)
        assertEquals(30, finalized.stepCount)
        assertEquals(10_000L, finalized.durationMillis(99_000L))
        assertEquals(Pace(400), finalized.averagePace(99_000L))
    }

    @Test
    fun `workout segment equality compares every structural property`() {
        val pts = listOf(pointAt(0.0, 1_000L), pointAt(25.0, 11_000L))
        val dist = WorkoutSegment.calculatePolylineDistance(pts)
        val segActive = WorkoutSegment("seg-1", 0, SegmentType.RUNNING, 1, 1000L, null, pts, dist)
        val finalized = segActive.finalizeWithPoints(pts, 11_000L)
        val finalizedCopy = segActive.finalizeWithPoints(pts, 11_000L)

        assertEquals(finalized, finalized)
        assertEquals(finalized, finalizedCopy)
        assertNotEquals(finalized, segActive)
        assertNotEquals(
            finalized,
            WorkoutSegment("other", 0, SegmentType.RUNNING, 1, 1000L, 11000L, pts, dist)
        )
        assertNotEquals(
            finalized,
            WorkoutSegment("seg-1", 1, SegmentType.RUNNING, 1, 1000L, 11000L, pts, dist)
        )
        assertNotEquals(
            finalized,
            WorkoutSegment("seg-1", 0, SegmentType.WALKING, 1, 1000L, 11000L, pts, dist)
        )
        assertNotEquals(
            finalized,
            WorkoutSegment("seg-1", 0, SegmentType.RUNNING, 2, 1000L, 11000L, pts, dist)
        )
        assertNotEquals(
            finalized,
            WorkoutSegment("seg-1", 0, SegmentType.RUNNING, 1, 2000L, 11000L, pts, dist)
        )
        assertNotEquals(
            finalized,
            WorkoutSegment("seg-1", 0, SegmentType.RUNNING, 1, 1000L, 11000L, emptyList(), dist)
        )
        assertNotEquals(
            finalized,
            WorkoutSegment("seg-1", 0, SegmentType.RUNNING, 1, 1000L, 11000L, pts, Distance.ZERO)
        )
        assertNotEquals(
            finalized,
            WorkoutSegment("seg-1", 0, SegmentType.RUNNING, 1, 1000L, 11000L, pts, dist, 50)
        )
        assertFalse(finalized.equals("segment"))
        assertEquals(finalized.hashCode(), finalizedCopy.hashCode())
        assertNotEquals(finalized.hashCode(), segActive.hashCode())
    }

    @Test
    fun `workout session excludes walking segments from overall running average pace`() {
        val runPoints = listOf(pointAt(0.0, 1_000L), pointAt(1000.0, 391_000L))
        val walkPoints = listOf(pointAt(1000.0, 391_000L), pointAt(1500.0, 691_000L))
        val runSeg = WorkoutSegment(
            id = "run-1",
            orderIndex = 0,
            type = SegmentType.RUNNING,
            sequenceNumberForType = 1,
            startTimeMillis = 1_000L,
            endTimeMillis = 391_000L,
            points = runPoints,
            distance = WorkoutSegment.calculatePolylineDistance(runPoints),
            stepCount = 1_170
        )
        val walkSeg = WorkoutSegment(
            id = "walk-1",
            orderIndex = 1,
            type = SegmentType.WALKING,
            sequenceNumberForType = 1,
            startTimeMillis = 391_000L,
            endTimeMillis = null,
            points = walkPoints,
            distance = WorkoutSegment.calculatePolylineDistance(walkPoints),
            stepCount = 500
        )

        assertThrows(IllegalArgumentException::class.java) {
            WorkoutSession("", 1_000L, null, listOf(runSeg))
        }
        assertThrows(IllegalArgumentException::class.java) {
            WorkoutSession("w1", 0L, null, listOf(runSeg))
        }
        assertThrows(IllegalArgumentException::class.java) {
            WorkoutSession("w1", 2_000L, 1_000L, listOf(runSeg))
        }
        assertThrows(IllegalArgumentException::class.java) {
            WorkoutSession("w1", 1_000L, null, emptyList())
        }

        val activeSession = WorkoutSession("w1", 1_000L, null, listOf(runSeg, walkSeg))
        assertTrue(activeSession.isActive)
        assertEquals(walkSeg, activeSession.currentSegment)
        assertEquals(1500.0, activeSession.totalDistance.meters, 2.0)
        assertEquals(1000.0, activeSession.totalRunningDistance.meters, 2.0)
        assertEquals(500.0, activeSession.totalWalkingDistance.meters, 2.0)
        assertEquals(1_670, activeSession.totalSteps)
        assertEquals(1_170, activeSession.totalRunningSteps)
        assertEquals(Cadence(180), activeSession.overallRunningCadence(691_000L))
        assertEquals(690_000L, activeSession.totalDurationMillis(691_000L))
        assertEquals(390_000L, activeSession.totalRunningDurationMillis(691_000L))
        assertEquals(300_000L, activeSession.totalWalkingDurationMillis(691_000L))
        assertEquals(Pace(390), activeSession.overallRunningAveragePace(691_000L))

        val finished = activeSession.finalizeSession(691_000L)
        assertFalse(finished.isActive)
        assertFalse(finished.currentSegment.isActive)
        assertEquals(690_000L, finished.totalDurationMillis(999_000L))
        val reFinalized = finished.finalizeSession(700_000L)
        assertEquals(691_000L, reFinalized.currentSegment.endTimeMillis)

        assertEquals(activeSession, activeSession)
        assertEquals(activeSession, WorkoutSession("w1", 1_000L, null, listOf(runSeg, walkSeg)))
        assertNotEquals(activeSession, finished)
        assertNotEquals(activeSession, WorkoutSession("w2", 1_000L, null, listOf(runSeg, walkSeg)))
        assertNotEquals(activeSession, WorkoutSession("w1", 500L, null, listOf(runSeg, walkSeg)))
        assertNotEquals(activeSession, WorkoutSession("w1", 1_000L, null, listOf(runSeg)))
        assertFalse(activeSession.equals("session"))
        assertNotEquals(activeSession.hashCode(), finished.hashCode())
    }

    @Test
    fun `live run metrics preserves equality across fields`() {
        val d500 = Distance.ofMeters(500.0)
        val p390 = Pace(390)
        val p385 = Pace(385)
        val m1 = LiveRunMetrics(SegmentType.RUNNING, 1, p390, p385, d500, 195_000L, 420)
        val mNulls = LiveRunMetrics(SegmentType.WALKING, 2, null, null, Distance.ZERO, 5_000L)

        assertEquals(m1, m1)
        assertEquals(m1, LiveRunMetrics(SegmentType.RUNNING, 1, p390, p385, d500, 195_000L, 420))
        assertNotEquals(m1, mNulls)
        assertNotEquals(
            m1,
            LiveRunMetrics(SegmentType.RUNNING, 2, p390, p385, d500, 195_000L, 420)
        )
        assertNotEquals(
            m1,
            LiveRunMetrics(SegmentType.RUNNING, 1, null, p385, d500, 195_000L, 420)
        )
        assertNotEquals(
            m1,
            LiveRunMetrics(SegmentType.RUNNING, 1, p390, null, d500, 195_000L, 420)
        )
        assertNotEquals(
            m1,
            LiveRunMetrics(SegmentType.RUNNING, 1, p390, p385, Distance.ZERO, 195_000L, 420)
        )
        assertNotEquals(m1, LiveRunMetrics(SegmentType.RUNNING, 1, p390, p385, d500, 1L, 420))
        assertNotEquals(m1, LiveRunMetrics(SegmentType.RUNNING, 1, p390, p385, d500, 195_000L))
        assertFalse(m1.equals("metrics"))
        assertNotEquals(m1.hashCode(), mNulls.hashCode())
    }

    @Test
    fun `active run snapshot preserves equality across fields`() {
        val m1 = LiveRunMetrics(
            currentMode = SegmentType.RUNNING,
            currentSegmentLabelNumber = 1,
            primaryRunningPace = Pace(390),
            instantRollingPace = Pace(385),
            totalDistance = Distance.ofMeters(500.0),
            totalElapsedMillis = 195_000L
        )
        val pt = pointAt(0.0, 1_000L)
        val seg = WorkoutSegment(
            "s",
            0,
            SegmentType.RUNNING,
            1,
            1000L,
            null,
            listOf(pt),
            Distance.ZERO
        )
        val sess = WorkoutSession("w", 1000L, null, listOf(seg))
        val idle = ActiveRunSnapshot.idle(GpsReadiness.PERMISSION_REQUIRED, null)
        val activeSnap = ActiveRunSnapshot(GpsReadiness.READY, pt, sess, m1)
        assertEquals(idle, idle)
        assertEquals(idle, ActiveRunSnapshot.idle(GpsReadiness.PERMISSION_REQUIRED, null))
        assertNotEquals(idle, activeSnap)
        assertNotEquals(activeSnap, ActiveRunSnapshot(GpsReadiness.SEARCHING, pt, sess, m1))
        assertNotEquals(activeSnap, ActiveRunSnapshot(GpsReadiness.READY, null, sess, m1))
        assertNotEquals(activeSnap, ActiveRunSnapshot(GpsReadiness.READY, pt, null, m1))
        assertNotEquals(activeSnap, ActiveRunSnapshot(GpsReadiness.READY, pt, sess, null))
        assertFalse(activeSnap.equals("snap"))
        assertNotEquals(idle.hashCode(), activeSnap.hashCode())
    }

    @Test
    fun `update models and id generator preserve contracts`() {
        val generator = IdGenerator { "id-1" }
        assertEquals("id-1", generator.nextId())

        assertEquals(5, AppUpdateInstallState.entries.size)
        assertEquals(AppUpdateInstallState.IDLE, AppUpdateInstallState.valueOf("IDLE"))

        assertThrows(IllegalArgumentException::class.java) {
            UpdateCheckResult.UpdateAvailable(0)
        }
        assertThrows(IllegalArgumentException::class.java) {
            UpdateCheckResult.UpdateAvailable(-1)
        }
        val available = UpdateCheckResult.UpdateAvailable(108)
        val availableSame = UpdateCheckResult.UpdateAvailable(108)
        val availableOther = UpdateCheckResult.UpdateAvailable(109)
        assertEquals(available, available)
        assertEquals(available, availableSame)
        assertEquals(108, available.availableVersionCode)
        assertEquals(available.hashCode(), availableSame.hashCode())
        assertNotEquals(available, availableOther)
        assertFalse(available.equals("108"))

        val failed = UpdateCheckResult.Failed("offline")
        val failedSame = UpdateCheckResult.Failed("offline")
        val failedOther = UpdateCheckResult.Failed("timeout")
        assertEquals(failed, failed)
        assertEquals(failed, failedSame)
        assertEquals("offline", failed.reason)
        assertEquals(failed.hashCode(), failedSame.hashCode())
        assertNotEquals(failed, failedOther)
        assertFalse(failed.equals("offline"))

        assertSame(UpdateCheckResult.UpToDate, UpdateCheckResult.UpToDate)
        assertSame(
            UpdateCheckResult.DownloadedReadyToInstall,
            UpdateCheckResult.DownloadedReadyToInstall
        )
        assertSame(
            UpdateCheckResult.UnavailableOutsidePlay,
            UpdateCheckResult.UnavailableOutsidePlay
        )
    }

    @Test
    fun `segment filter toggles and filters mixed running-only and walking-only sessions`() {
        assertEquals(SegmentFilter.RUNNING_ONLY, SegmentFilter.ALL.toggle())
        assertEquals(SegmentFilter.ALL, SegmentFilter.RUNNING_ONLY.toggle())
        assertEquals(2, SegmentFilter.entries.size)
        assertEquals(SegmentFilter.ALL, SegmentFilter.valueOf("ALL"))

        val run1 = WorkoutSegment(
            id = "run-1",
            orderIndex = 0,
            type = SegmentType.RUNNING,
            sequenceNumberForType = 1,
            startTimeMillis = 1_000L,
            endTimeMillis = 61_000L,
            points = listOf(pointAt(0.0, 1_000L), pointAt(200.0, 61_000L)),
            distance = Distance.ofMeters(200.0)
        )
        val walk1 = WorkoutSegment(
            id = "walk-1",
            orderIndex = 1,
            type = SegmentType.WALKING,
            sequenceNumberForType = 1,
            startTimeMillis = 61_000L,
            endTimeMillis = 121_000L,
            points = listOf(pointAt(200.0, 61_000L), pointAt(260.0, 121_000L)),
            distance = Distance.ofMeters(60.0)
        )
        val run2 = WorkoutSegment(
            id = "run-2",
            orderIndex = 2,
            type = SegmentType.RUNNING,
            sequenceNumberForType = 2,
            startTimeMillis = 121_000L,
            endTimeMillis = 181_000L,
            points = listOf(pointAt(260.0, 121_000L), pointAt(460.0, 181_000L)),
            distance = Distance.ofMeters(200.0)
        )

        val mixedSession = WorkoutSession("mixed", 1_000L, 181_000L, listOf(run1, walk1, run2))
        assertTrue(mixedSession.supportsRunningSegmentFilter)
        assertEquals(listOf(run1, walk1, run2), mixedSession.segmentsFor(SegmentFilter.ALL))
        assertEquals(listOf(run1, run2), mixedSession.segmentsFor(SegmentFilter.RUNNING_ONLY))

        val runningOnlySession = WorkoutSession("run-only", 1_000L, 61_000L, listOf(run1))
        assertFalse(runningOnlySession.supportsRunningSegmentFilter)
        assertEquals(listOf(run1), runningOnlySession.segmentsFor(SegmentFilter.RUNNING_ONLY))

        val walkingOnlySession = WorkoutSession("walk-only", 61_000L, 121_000L, listOf(walk1))
        assertFalse(walkingOnlySession.supportsRunningSegmentFilter)
        assertEquals(listOf(walk1), walkingOnlySession.segmentsFor(SegmentFilter.ALL))
        assertTrue(walkingOnlySession.segmentsFor(SegmentFilter.RUNNING_ONLY).isEmpty())
    }
}
