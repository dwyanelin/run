package com.dwyanelin.run.core.domain.service

import com.dwyanelin.run.core.domain.model.AudioCueEvent
import com.dwyanelin.run.core.domain.model.AutoLapOption
import com.dwyanelin.run.core.domain.model.DetectionConfig
import com.dwyanelin.run.core.domain.model.GeoPoint
import com.dwyanelin.run.core.domain.model.SegmentType
import com.dwyanelin.run.core.domain.port.Clock
import com.dwyanelin.run.core.domain.port.IdGenerator
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class ActivityStateMachineAutoLapAndCueTest {
    private var nowMillis: Long = 10_000L
    private var idCounter: Int = 0

    private fun createStateMachine(): ActivityStateMachine = ActivityStateMachine(
        clock = Clock { nowMillis },
        idGenerator = IdGenerator {
            idCounter += 1
            "id-$idCounter"
        },
        gpsFilter = GpsFilter(),
        paceCalculator = PaceCalculator(),
        initialConfig = DetectionConfig.default()
    )

    private fun northPoint(northMeters: Double, timestampMillis: Long): GeoPoint = GeoPoint(
        latitude = 25.0 + (northMeters / 111_195.0),
        longitude = 121.5,
        accuracyMeters = 4.0f,
        speedMps = null,
        timestampMillis = timestampMillis
    )

    @Test
    fun `triggers distance auto-lap on pure running distance with junction continuity and cue`() {
        val sm = createStateMachine()
        sm.updateAutoLapOption(AutoLapOption.METERS_400)
        assertEquals(AutoLapOption.METERS_400, sm.autoLapOption)
        sm.startSession()

        // Run ~408m at ~3.0 m/s (10.8 km/h) in 136 steps of 3.0m every 1 second
        var dist = 0.0
        sm.onLocationSample(northPoint(0.0, nowMillis))
        for (i in 1..136) {
            nowMillis += 1_000L
            dist += 3.0
            sm.onLocationSample(northPoint(dist, nowMillis))
        }

        val session = sm.currentSession
        assertNotNull(session)
        assertEquals(2, session!!.segments.size)
        assertEquals(SegmentType.RUNNING, session.segments[0].type)
        assertEquals(1, session.segments[0].sequenceNumberForType)
        assertTrue(session.segments[0].distance.meters >= 400.0)
        assertEquals(SegmentType.RUNNING, session.segments[1].type)
        assertEquals(2, session.segments[1].sequenceNumberForType)
        assertEquals(session.segments[0].points.last(), session.segments[1].points.first())

        val cues = sm.consumeAudioCueEvents()
        assertEquals(1, cues.size)
        val lapCue = cues.first() as AudioCueEvent.SegmentCompleted
        assertEquals(1, lapCue.runningSegmentNumber)
        assertNotNull(lapCue.pace)
        assertTrue(lapCue.distance.meters >= 400.0)
        assertTrue(sm.consumeAudioCueEvents().isEmpty())
    }

    @Test
    fun `never triggers distance auto-lap while walking and emits mode transition cues`() {
        val sm = createStateMachine()
        sm.updateAutoLapOption(AutoLapOption.METERS_400)
        sm.startSession()

        // Walk ~450m slowly at 1.0 m/s (3.6 km/h) -> transitions to WALKING, never auto-laps at 400m
        var dist = 0.0
        sm.onLocationSample(northPoint(0.0, nowMillis))
        for (i in 1..450) {
            nowMillis += 1_000L
            dist += 1.0
            sm.onLocationSample(northPoint(dist, nowMillis))
        }

        val session = sm.currentSession!!
        assertEquals(2, session.segments.size)
        assertEquals(SegmentType.WALKING, session.currentSegment.type)
        assertTrue(session.currentSegment.distance.meters >= 400.0)

        val autoCues = sm.consumeAudioCueEvents()
        assertEquals(listOf(AudioCueEvent.ModeTransition(SegmentType.WALKING, 1)), autoCues)

        // Manual split from WALKING emits ModeTransition(RUNNING, 2)
        nowMillis += 3_000L
        sm.manualSplitToNextRunningSegment()
        assertEquals(
            listOf(AudioCueEvent.ModeTransition(SegmentType.RUNNING, 2)),
            sm.consumeAudioCueEvents()
        )

        // Manual split from RUNNING emits SegmentCompleted(2, ...)
        nowMillis += 5_000L
        sm.manualSplitToNextRunningSegment()
        val manualRunCues = sm.consumeAudioCueEvents()
        assertEquals(1, manualRunCues.size)
        val completed = manualRunCues.first() as AudioCueEvent.SegmentCompleted
        assertEquals(2, completed.runningSegmentNumber)

        // Running another 408m after a walking segment triggers auto-lap to RUNNING #4
        for (i in 1..136) {
            nowMillis += 1_000L
            dist += 3.0
            sm.onLocationSample(northPoint(dist, nowMillis))
        }
        assertEquals(4, sm.currentSession!!.currentSegment.sequenceNumberForType)
        assertEquals(1, sm.consumeAudioCueEvents().size)
    }
}
