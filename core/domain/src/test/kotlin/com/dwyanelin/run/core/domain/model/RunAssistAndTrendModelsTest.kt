package com.dwyanelin.run.core.domain.model

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNotEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class RunAssistAndTrendModelsTest {
    @Test
    fun `AutoLapOption exposes expected meter distances`() {
        assertNull(AutoLapOption.OFF.distanceMeters)
        assertEquals(400.0, AutoLapOption.METERS_400.distanceMeters)
        assertEquals(1_000.0, AutoLapOption.KM_1.distanceMeters)
        assertEquals(2_000.0, AutoLapOption.KM_2.distanceMeters)
    }

    @Test
    fun `AudioCueConfig and RunAssistConfig defaults equality and hashCode`() {
        val defaultAudio = AudioCueConfig.default()
        assertFalse(defaultAudio.enabled)
        assertTrue(defaultAudio.headsetOnly)
        assertTrue(defaultAudio.announceModeTransitions)
        assertEquals(defaultAudio, defaultAudio)
        assertEquals(defaultAudio, AudioCueConfig(false, true, true))
        assertEquals(defaultAudio.hashCode(), AudioCueConfig(false, true, true).hashCode())
        assertNotEquals(defaultAudio, "other")
        assertNotEquals(defaultAudio, AudioCueConfig(true, true, true))
        assertNotEquals(defaultAudio, AudioCueConfig(false, false, true))
        assertNotEquals(defaultAudio, AudioCueConfig(false, true, false))

        val defaultAssist = RunAssistConfig.default()
        assertEquals(AutoLapOption.OFF, defaultAssist.autoLapOption)
        assertEquals(defaultAudio, defaultAssist.audioCueConfig)
        assertEquals(defaultAssist, defaultAssist)
        assertEquals(defaultAssist, RunAssistConfig(AutoLapOption.OFF, defaultAudio))
        assertEquals(
            defaultAssist.hashCode(),
            RunAssistConfig(AutoLapOption.OFF, defaultAudio).hashCode()
        )
        assertNotEquals(defaultAssist, "other")
        assertNotEquals(defaultAssist, RunAssistConfig(AutoLapOption.KM_1, defaultAudio))
        assertNotEquals(
            defaultAssist,
            RunAssistConfig(AutoLapOption.OFF, AudioCueConfig(true, true, true))
        )
    }

    @Test
    fun `AudioCueEvent validates invariants equality and hashCode`() {
        assertThrows(IllegalArgumentException::class.java) {
            AudioCueEvent.SegmentCompleted(0, Pace(300), Distance.ofMeters(1000.0), 300_000L)
        }
        assertThrows(IllegalArgumentException::class.java) {
            AudioCueEvent.SegmentCompleted(1, Pace(300), Distance.ofMeters(1000.0), -1L)
        }
        assertThrows(IllegalArgumentException::class.java) {
            AudioCueEvent.ModeTransition(SegmentType.RUNNING, 0)
        }

        val withPace = AudioCueEvent.SegmentCompleted(
            1,
            Pace(300),
            Distance.ofMeters(1000.0),
            300_000L
        )
        val sameWithPace =
            AudioCueEvent.SegmentCompleted(1, Pace(300), Distance.ofMeters(1000.0), 300_000L)
        val noPace = AudioCueEvent.SegmentCompleted(1, null, Distance.ofMeters(10.0), 2_000L)
        assertEquals(1, withPace.runningSegmentNumber)
        assertEquals(Pace(300), withPace.pace)
        assertEquals(Distance.ofMeters(1000.0), withPace.distance)
        assertEquals(300_000L, withPace.durationMillis)
        assertEquals(withPace, withPace)
        assertEquals(withPace, sameWithPace)
        assertEquals(withPace.hashCode(), sameWithPace.hashCode())
        assertEquals(
            noPace.hashCode(),
            AudioCueEvent.SegmentCompleted(1, null, Distance.ofMeters(10.0), 2_000L).hashCode()
        )
        assertNotEquals(withPace, "other")
        assertNotEquals(
            withPace,
            AudioCueEvent.SegmentCompleted(2, Pace(300), Distance.ofMeters(1000.0), 300_000L)
        )
        assertNotEquals(
            withPace,
            AudioCueEvent.SegmentCompleted(1, Pace(310), Distance.ofMeters(1000.0), 300_000L)
        )
        assertNotEquals(
            withPace,
            AudioCueEvent.SegmentCompleted(1, Pace(300), Distance.ofMeters(500.0), 300_000L)
        )
        assertNotEquals(
            withPace,
            AudioCueEvent.SegmentCompleted(1, Pace(300), Distance.ofMeters(1000.0), 250_000L)
        )

        val transition = AudioCueEvent.ModeTransition(SegmentType.WALKING, 2)
        assertEquals(SegmentType.WALKING, transition.newMode)
        assertEquals(2, transition.segmentNumber)
        assertEquals(transition, transition)
        assertEquals(transition, AudioCueEvent.ModeTransition(SegmentType.WALKING, 2))
        assertEquals(
            transition.hashCode(),
            AudioCueEvent.ModeTransition(SegmentType.WALKING, 2).hashCode()
        )
        assertNotEquals(transition, "other")
        assertNotEquals(transition, AudioCueEvent.ModeTransition(SegmentType.RUNNING, 2))
        assertNotEquals(transition, AudioCueEvent.ModeTransition(SegmentType.WALKING, 3))
    }

    @Test
    fun `TrendBucket validates bounds equality and hashCode`() {
        assertThrows(IllegalArgumentException::class.java) {
            TrendBucket(2026, 0, 1, Distance.ZERO, 0L, null, 0)
        }
        assertThrows(IllegalArgumentException::class.java) {
            TrendBucket(2026, 13, 1, Distance.ZERO, 0L, null, 0)
        }
        assertThrows(IllegalArgumentException::class.java) {
            TrendBucket(2026, 12, 0, Distance.ZERO, 0L, null, 0)
        }
        assertThrows(IllegalArgumentException::class.java) {
            TrendBucket(2026, 12, 32, Distance.ZERO, 0L, null, 0)
        }
        assertThrows(IllegalArgumentException::class.java) {
            TrendBucket(2026, 12, 1, Distance.ZERO, -1L, null, 0)
        }
        assertThrows(IllegalArgumentException::class.java) {
            TrendBucket(2026, 12, 1, Distance.ZERO, 0L, null, -1)
        }

        val bucket = TrendBucket(2026, 12, 14, Distance.ofMeters(5000.0), 1_500_000L, Pace(300), 2)
        val sameBucket =
            TrendBucket(2026, 12, 14, Distance.ofMeters(5000.0), 1_500_000L, Pace(300), 2)
        val emptyBucket = TrendBucket(2026, 12, 7, Distance.ZERO, 0L, null, 0)
        assertEquals(2026, bucket.year)
        assertEquals(12, bucket.month)
        assertEquals(14, bucket.dayOfMonth)
        assertEquals(Distance.ofMeters(5000.0), bucket.runningDistance)
        assertEquals(1_500_000L, bucket.runningDurationMillis)
        assertEquals(Pace(300), bucket.averageRunningPace)
        assertEquals(2, bucket.workoutCount)
        assertEquals(bucket, bucket)
        assertEquals(bucket, sameBucket)
        assertEquals(bucket.hashCode(), sameBucket.hashCode())
        assertEquals(
            emptyBucket.hashCode(),
            TrendBucket(2026, 12, 7, Distance.ZERO, 0L, null, 0).hashCode()
        )
        assertNotEquals(bucket, "other")
        assertNotEquals(
            bucket,
            TrendBucket(2025, 12, 14, Distance.ofMeters(5000.0), 1_500_000L, Pace(300), 2)
        )
        assertNotEquals(
            bucket,
            TrendBucket(2026, 11, 14, Distance.ofMeters(5000.0), 1_500_000L, Pace(300), 2)
        )
        assertNotEquals(
            bucket,
            TrendBucket(2026, 12, 15, Distance.ofMeters(5000.0), 1_500_000L, Pace(300), 2)
        )
        assertNotEquals(
            bucket,
            TrendBucket(2026, 12, 14, Distance.ofMeters(4000.0), 1_500_000L, Pace(300), 2)
        )
        assertNotEquals(
            bucket,
            TrendBucket(2026, 12, 14, Distance.ofMeters(5000.0), 1_400_000L, Pace(300), 2)
        )
        assertNotEquals(
            bucket,
            TrendBucket(2026, 12, 14, Distance.ofMeters(5000.0), 1_500_000L, Pace(310), 2)
        )
        assertNotEquals(
            bucket,
            TrendBucket(2026, 12, 14, Distance.ofMeters(5000.0), 1_500_000L, Pace(300), 3)
        )
    }

    @Test
    fun `WorkoutTrendSummary validates bounds equality and hashCode`() {
        assertThrows(IllegalArgumentException::class.java) {
            WorkoutTrendSummary(TrendGranularity.WEEKLY, emptyList(), Distance.ZERO, null, -1)
        }
        val d5k = Distance.ofMeters(5000.0)
        val p300 = Pace(300)
        val list = listOf(TrendBucket(2026, 12, 14, d5k, 1_500_000L, p300, 2))
        val w = TrendGranularity.WEEKLY
        val m = TrendGranularity.MONTHLY
        val summary = WorkoutTrendSummary(w, list, d5k, p300, 2)
        val same = WorkoutTrendSummary(w, list, d5k, p300, 2)
        val empty = WorkoutTrendSummary(m, emptyList(), Distance.ZERO, null, 0)
        assertEquals(w, summary.granularity)
        assertEquals(list, summary.buckets)
        assertEquals(d5k, summary.totalRunningDistance)
        assertEquals(p300, summary.overallAverageRunningPace)
        assertEquals(2, summary.totalWorkouts)
        assertEquals(summary, summary)
        assertEquals(summary, same)
        assertEquals(summary.hashCode(), same.hashCode())
        assertEquals(
            empty.hashCode(),
            WorkoutTrendSummary(m, emptyList(), Distance.ZERO, null, 0).hashCode()
        )
        assertNotEquals(summary, "other")
        assertNotEquals(summary, WorkoutTrendSummary(m, list, d5k, p300, 2))
        assertNotEquals(summary, WorkoutTrendSummary(w, emptyList(), d5k, p300, 2))
        assertNotEquals(summary, WorkoutTrendSummary(w, list, Distance.ofMeters(1000.0), p300, 2))
        assertNotEquals(summary, WorkoutTrendSummary(w, list, d5k, Pace(320), 2))
        assertNotEquals(summary, WorkoutTrendSummary(w, list, d5k, p300, 1))
    }
}
