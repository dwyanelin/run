package com.dwyanelin.run.core.data.audio

import com.dwyanelin.run.core.domain.model.AudioCueConfig
import com.dwyanelin.run.core.domain.model.AudioCueEvent
import com.dwyanelin.run.core.domain.model.Distance
import com.dwyanelin.run.core.domain.model.Pace
import com.dwyanelin.run.core.domain.model.SegmentType
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class AudioCueSpeechFormatterTest {
    private val enabledConfig = AudioCueConfig(
        enabled = true,
        headsetOnly = true,
        announceModeTransitions = true
    )

    @Test
    fun `returns null when audio cues are disabled`() {
        val disabled = AudioCueConfig.default()
        val event = AudioCueEvent.SegmentCompleted(
            1,
            Pace(330),
            Distance.ofMeters(1000.0),
            330_000L
        )
        assertNull(AudioCueSpeechFormatter.formatUtterance(event, disabled))
    }

    @Test
    fun `formats completed running segment with exact minutes seconds and whole minutes`() {
        val withSeconds = AudioCueEvent.SegmentCompleted(
            runningSegmentNumber = 1,
            pace = Pace(338),
            distance = Distance.ofMeters(1000.0),
            durationMillis = 338_000L
        )
        assertEquals(
            "跑步第 1 段完成，配速 5 分 38 秒，距離 1.00 公里",
            AudioCueSpeechFormatter.formatUtterance(withSeconds, enabledConfig)
        )

        val wholeMinutes = AudioCueEvent.SegmentCompleted(
            runningSegmentNumber = 2,
            pace = Pace(300),
            distance = Distance.ofMeters(400.0),
            durationMillis = 120_000L
        )
        assertEquals(
            "跑步第 2 段完成，配速 5 分整，距離 0.40 公里",
            AudioCueSpeechFormatter.formatUtterance(wholeMinutes, enabledConfig)
        )

        val noPace = AudioCueEvent.SegmentCompleted(
            runningSegmentNumber = 3,
            pace = null,
            distance = Distance.ofMeters(10.0),
            durationMillis = 2_000L
        )
        assertEquals(
            "跑步第 3 段完成，距離 0.01 公里",
            AudioCueSpeechFormatter.formatUtterance(noPace, enabledConfig)
        )
    }

    @Test
    fun `formats or suppresses mode transitions according to config`() {
        val runEvent = AudioCueEvent.ModeTransition(SegmentType.RUNNING, 2)
        val walkEvent = AudioCueEvent.ModeTransition(SegmentType.WALKING, 1)
        assertEquals(
            "進入跑步第 2 段",
            AudioCueSpeechFormatter.formatUtterance(runEvent, enabledConfig)
        )
        assertEquals(
            "進入走路恢復",
            AudioCueSpeechFormatter.formatUtterance(walkEvent, enabledConfig)
        )

        val noModeConfig = AudioCueConfig(
            enabled = true,
            headsetOnly = true,
            announceModeTransitions = false
        )
        assertNull(AudioCueSpeechFormatter.formatUtterance(runEvent, noModeConfig))
        assertTrue(AudioCueSpeechFormatter.SAMPLE_UTTERANCE.contains("PureRun"))
    }
}
