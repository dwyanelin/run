package com.dwyanelin.run.core.domain.service

import com.dwyanelin.run.core.domain.model.DetectionConfig
import com.dwyanelin.run.core.domain.model.Distance
import com.dwyanelin.run.core.domain.model.GeoPoint
import com.dwyanelin.run.core.domain.model.SegmentType
import com.dwyanelin.run.core.domain.model.StepDelta
import com.dwyanelin.run.core.domain.model.WorkoutSegment
import com.dwyanelin.run.core.domain.model.WorkoutSession
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class ActivityStateMachineTest {
    private class FakeClock(var nowMillis: Long) : com.dwyanelin.run.core.domain.port.Clock {
        override fun currentTimeMillis(): Long = nowMillis
    }

    private class SequentialIdGenerator : com.dwyanelin.run.core.domain.port.IdGenerator {
        private var counter = 0

        override fun nextId(): String {
            counter += 1
            return "id-$counter"
        }
    }

    private fun pointAt(
        northMeters: Double,
        timestampMillis: Long,
        accuracyMeters: Float = 4.0f
    ): GeoPoint {
        val lat = 25.0 + (northMeters / 111_195.0)
        return GeoPoint(lat, 121.5, accuracyMeters, null, timestampMillis)
    }

    private fun createEngine(clock: FakeClock): ActivityStateMachine = ActivityStateMachine(
        clock = clock,
        idGenerator = SequentialIdGenerator(),
        gpsFilter = GpsFilter(),
        paceCalculator = PaceCalculator(),
        initialConfig = DetectionConfig.default()
    )

    @Test
    fun `handles pre-start and post-finish calls safely and updates config`() {
        val clock = FakeClock(1_000L)
        val engine = createEngine(clock)

        assertNull(engine.currentSession)
        assertNull(engine.onLocationSample(pointAt(0.0, 1_000L)))
        assertNull(engine.currentLiveMetrics())
        assertNull(engine.finishSession())

        val customConfig = DetectionConfig(6.5, 7.8, 6)
        engine.updateConfig(customConfig)
        assertEquals(customConfig, engine.config)

        val started = engine.startSession()
        assertTrue(started.isActive)
        assertEquals(1, started.segments.size)
        assertEquals(SegmentType.RUNNING, started.currentSegment.type)

        clock.nowMillis = 10_000L
        val finished = engine.finishSession()
        assertNotNull(finished)
        assertFalse(finished!!.isActive)

        val afterFinish = engine.onLocationSample(pointAt(10.0, 11_000L))
        assertEquals(finished, afterFinish)
    }

    @Test
    fun `splits run to walk and back to run retroactively without polluting running pace`() {
        val clock = FakeClock(1_000L)
        val engine = createEngine(clock)
        engine.startSession()

        var distanceMeters = 0.0
        var timeMillis = 1_000L
        engine.onLocationSample(pointAt(distanceMeters, timeMillis))

        // 1. Run for 60s at 6'30"/km (2.5641 m/s = 9.23 km/h)
        val runStep630 = 1000.0 / 390.0
        repeat(60) {
            timeMillis += 1_000L
            distanceMeters += runStep630
            clock.nowMillis = timeMillis
            engine.onLocationSample(pointAt(distanceMeters, timeMillis))
        }

        val midRunSession = engine.currentSession!!
        assertEquals(1, midRunSession.segments.size)
        assertEquals(SegmentType.RUNNING, midRunSession.currentSegment.type)

        // 2. Slow down to 10'00"/km (1.6667 m/s = 6.0 km/h) for 15s (> 5s smoothing + 5s debounce)
        val walkStep1000 = 1000.0 / 600.0
        repeat(15) {
            timeMillis += 1_000L
            distanceMeters += walkStep1000
            clock.nowMillis = timeMillis
            engine.onLocationSample(pointAt(distanceMeters, timeMillis))
        }

        val afterWalkSplit = engine.currentSession!!
        assertEquals(2, afterWalkSplit.segments.size)
        val run1 = afterWalkSplit.segments[0]
        val walk1 = afterWalkSplit.segments[1]

        assertEquals(SegmentType.RUNNING, run1.type)
        assertEquals(1, run1.sequenceNumberForType)
        assertFalse(run1.isActive)
        val run1Pace = run1.averagePace(timeMillis)!!
        assertTrue(run1Pace.secondsPerKilometer in 388..398)

        assertEquals(SegmentType.WALKING, walk1.type)
        assertEquals(1, walk1.sequenceNumberForType)
        assertTrue(walk1.isActive)
        assertEquals(run1.points.last(), walk1.points.first())

        // 3. Accelerate back to 6'00"/km (2.7778 m/s = 10.0 km/h) for 15s
        val runStep600 = 1000.0 / 360.0
        repeat(15) {
            timeMillis += 1_000L
            distanceMeters += runStep600
            clock.nowMillis = timeMillis
            engine.onLocationSample(pointAt(distanceMeters, timeMillis))
        }

        val afterRun2Split = engine.currentSession!!
        assertEquals(3, afterRun2Split.segments.size)
        assertEquals(run1, afterRun2Split.segments[0])

        val finalizedWalk1 = afterRun2Split.segments[1]
        assertFalse(finalizedWalk1.isActive)
        assertEquals(SegmentType.WALKING, finalizedWalk1.type)
        assertEquals(1, finalizedWalk1.sequenceNumberForType)

        val run2 = afterRun2Split.segments[2]
        assertEquals(SegmentType.RUNNING, run2.type)
        assertEquals(2, run2.sequenceNumberForType)
        assertTrue(run2.isActive)
        val run2Pace = run2.averagePace(timeMillis)!!
        assertTrue(run2Pace.secondsPerKilometer in 356..375)

        val liveMetrics = engine.currentLiveMetrics()!!
        assertEquals(SegmentType.RUNNING, liveMetrics.currentMode)
        assertEquals(2, liveMetrics.currentSegmentLabelNumber)
        assertEquals(run2Pace, liveMetrics.primaryRunningPace)
    }

    @Test
    fun `cancels pending transition on brief 2s GPS dip and prevents hysteresis oscillation`() {
        val clock = FakeClock(1_000L)
        val engine = createEngine(clock)
        engine.startSession()

        var dist = 0.0
        var time = 1_000L
        engine.onLocationSample(pointAt(dist, time))

        // Steady running at 9.5 km/h (2.64 m/s) for 20s
        repeat(20) {
            time += 1_000L
            dist += 2.64
            clock.nowMillis = time
            engine.onLocationSample(pointAt(dist, time))
        }

        // Brief 2-second slow dip (0.5 m/s) + rejected poor-accuracy spike
        engine.onLocationSample(pointAt(dist + 500.0, time + 500L, accuracyMeters = 45.0f))
        repeat(4) {
            time += 1_000L
            dist += 1.0
            clock.nowMillis = time
            engine.onLocationSample(pointAt(dist, time))
        }

        // Immediately resume 9.5 km/h before 5s debounce completes
        repeat(10) {
            time += 1_000L
            dist += 2.64
            clock.nowMillis = time
            engine.onLocationSample(pointAt(dist, time))
        }

        // Hysteresis zone check: cruise at 7.5 km/h (2.083 m/s, between 7.0 and 8.0) for 15s
        repeat(15) {
            time += 1_000L
            dist += 2.083
            clock.nowMillis = time
            engine.onLocationSample(pointAt(dist, time))
        }

        val session = engine.currentSession!!
        assertEquals(1, session.segments.size)
        assertEquals(SegmentType.RUNNING, session.currentSegment.type)
    }

    @Test
    fun `restores persisted active session after process death`() {
        val clock = FakeClock(1_000L)
        val engine1 = createEngine(clock)
        engine1.startSession()

        var dist = 0.0
        var time = 1_000L
        engine1.onLocationSample(pointAt(dist, time))
        repeat(25) {
            time += 1_000L
            dist += 2.6
            clock.nowMillis = time
            engine1.onLocationSample(pointAt(dist, time))
        }
        repeat(12) {
            time += 1_000L
            dist += 1.5
            clock.nowMillis = time
            engine1.onLocationSample(pointAt(dist, time))
        }
        val checkpoint = engine1.currentSession!!
        assertEquals(2, checkpoint.segments.size)

        val recoveredEngine = createEngine(clock)
        recoveredEngine.restoreSession(checkpoint, DetectionConfig.default())

        repeat(8) {
            time += 1_000L
            dist += 2.08
            clock.nowMillis = time
            recoveredEngine.onLocationSample(pointAt(dist, time))
        }
        assertEquals(2, recoveredEngine.currentSession!!.segments.size)
        assertEquals(SegmentType.WALKING, recoveredEngine.currentSession!!.currentSegment.type)
    }

    @Test
    fun `restores empty and zero-index tail segments cleanly`() {
        val clock = FakeClock(1_000L)
        val recoveredEngine = createEngine(clock)

        val emptySeg = WorkoutSegment(
            id = "empty-seg",
            orderIndex = 0,
            type = SegmentType.RUNNING,
            sequenceNumberForType = 1,
            startTimeMillis = 1_000L,
            endTimeMillis = null,
            points = emptyList(),
            distance = Distance.ZERO
        )
        recoveredEngine.restoreSession(
            WorkoutSession("empty-w", 1_000L, null, listOf(emptySeg)),
            DetectionConfig.default()
        )
        assertNotNull(recoveredEngine.currentSession)

        val prevPoint = pointAt(0.0, 50_000L)
        val prevSeg = WorkoutSegment(
            id = "prev-run",
            orderIndex = 0,
            type = SegmentType.RUNNING,
            sequenceNumberForType = 1,
            startTimeMillis = 40_000L,
            endTimeMillis = 50_000L,
            points = listOf(prevPoint),
            distance = Distance.ZERO
        )
        val tailRunEmpty = WorkoutSegment(
            id = "tail-run",
            orderIndex = 1,
            type = SegmentType.RUNNING,
            sequenceNumberForType = 2,
            startTimeMillis = 50_000L,
            endTimeMillis = null,
            points = emptyList(),
            distance = Distance.ZERO
        )
        recoveredEngine.restoreSession(
            WorkoutSession("edge-w", 40_000L, null, listOf(prevSeg, tailRunEmpty)),
            DetectionConfig.default()
        )
        var tEdge = 50_000L
        var dEdge = 0.0
        repeat(7) {
            tEdge += 1_000L
            dEdge += 1.0
            clock.nowMillis = tEdge
            recoveredEngine.onLocationSample(pointAt(dEdge, tEdge))
        }
        val splitFromZeroIndex = recoveredEngine.currentSession!!
        assertEquals(3, splitFromZeroIndex.segments.size)
        assertEquals(SegmentType.WALKING, splitFromZeroIndex.currentSegment.type)
    }

    @Test
    fun `tracks steps per segment and retroactively moves post-threshold steps on split`() {
        val clock = FakeClock(1_000L)
        val engine = createEngine(clock)

        assertNull(engine.onStepDelta(StepDelta(5, 1_000L)))

        engine.startSession()
        // Zero delta is a safe no-op
        assertEquals(0, engine.onStepDelta(StepDelta(0, 1_500L))!!.totalSteps)

        var dist = 0.0
        var time = 1_000L
        engine.onLocationSample(pointAt(dist, time))

        // Run steadily for 20s with 3 steps/sec (60 steps)
        repeat(20) {
            time += 1_000L
            dist += 2.6
            clock.nowMillis = time
            engine.onLocationSample(pointAt(dist, time))
            engine.onStepDelta(StepDelta(3, time))
        }
        assertEquals(60, engine.currentSession!!.totalSteps)
        assertEquals(60, engine.currentLiveMetrics(isStepTrackingAvailable = true)!!.totalSteps)
        assertNull(engine.currentLiveMetrics(isStepTrackingAvailable = false)!!.totalSteps)

        // Slow down to walking for 12s with 2 steps/sec (24 steps total during deceleration/walk)
        repeat(12) {
            time += 1_000L
            dist += 1.5
            clock.nowMillis = time
            engine.onLocationSample(pointAt(dist, time))
            engine.onStepDelta(StepDelta(2, time))
        }

        val session = engine.currentSession!!
        assertEquals(2, session.segments.size)
        val run1 = session.segments[0]
        val walk1 = session.segments[1]
        assertEquals(84, session.totalSteps)
        assertTrue(run1.stepCount > 0)
        assertTrue(walk1.stepCount > 0)
        assertEquals(84, run1.stepCount + walk1.stepCount)

        // Post-finish step deltas are ignored
        val finished = engine.finishSession()!!
        assertEquals(finished, engine.onStepDelta(StepDelta(10, time + 1_000L)))
    }

    @Test
    fun `manual next segment enforces cooldown works from running or walking and resets buffers`() {
        val clock = FakeClock(1_000L)
        val engine = createEngine(clock)

        assertNull(engine.manualSplitToNextRunningSegment())

        engine.startSession()
        // Within 2s cooldown after start -> no-op
        clock.nowMillis = 2_500L
        assertEquals(1, engine.manualSplitToNextRunningSegment()!!.segments.size)

        // Manual split with zero GPS points still creates clean RUNNING #2
        clock.nowMillis = 3_500L
        val splitNoPoints = engine.manualSplitToNextRunningSegment()!!
        assertEquals(2, splitNoPoints.segments.size)
        assertEquals(SegmentType.RUNNING, splitNoPoints.segments[1].type)
        assertEquals(2, splitNoPoints.segments[1].sequenceNumberForType)
        assertTrue(splitNoPoints.segments[1].points.isEmpty())

        // Double-tap within 2s cooldown -> ignored
        clock.nowMillis = 4_500L
        assertEquals(2, engine.manualSplitToNextRunningSegment()!!.segments.size)

        // Accumulate points and steps in RUNNING #2, then manually split to RUNNING #3
        var dist = 0.0
        var time = 5_000L
        clock.nowMillis = time
        engine.onLocationSample(pointAt(dist, time))
        repeat(10) {
            time += 1_000L
            dist += 2.8
            clock.nowMillis = time
            engine.onLocationSample(pointAt(dist, time))
            engine.onStepDelta(StepDelta(3, time))
        }
        clock.nowMillis = time + 500L
        val splitRun3 = engine.manualSplitToNextRunningSegment()!!
        assertEquals(3, splitRun3.segments.size)
        val run2Frozen = splitRun3.segments[1]
        val run3Active = splitRun3.segments[2]
        assertFalse(run2Frozen.isActive)
        assertEquals(30, run2Frozen.stepCount)
        assertEquals(SegmentType.RUNNING, run3Active.type)
        assertEquals(3, run3Active.sequenceNumberForType)
        assertEquals(Distance.ZERO, run3Active.distance)
        assertEquals(0, run3Active.stepCount)
        assertEquals(run2Frozen.points.last(), run3Active.points.first())

        // Slow down into auto-detected WALKING #1
        repeat(12) {
            time += 1_000L
            dist += 1.4
            clock.nowMillis = time
            engine.onLocationSample(pointAt(dist, time))
        }
        assertEquals(SegmentType.WALKING, engine.currentSession!!.currentSegment.type)
        assertEquals(4, engine.currentSession!!.segments.size)

        // Tap manual next segment during WALKING #1 -> immediately starts RUNNING #4
        clock.nowMillis = time + 1_000L
        val intervalRun4 = engine.manualSplitToNextRunningSegment()!!
        assertEquals(5, intervalRun4.segments.size)
        assertFalse(intervalRun4.segments[3].isActive)
        assertEquals(SegmentType.WALKING, intervalRun4.segments[3].type)
        assertEquals(SegmentType.RUNNING, intervalRun4.currentSegment.type)
        assertEquals(4, intervalRun4.currentSegment.sequenceNumberForType)

        // Post-finish manual split is a safe no-op
        val finished = engine.finishSession()!!
        clock.nowMillis = time + 10_000L
        assertEquals(finished, engine.manualSplitToNextRunningSegment())
    }
}
