package com.dwyanelin.run.core.data.audio

import com.dwyanelin.run.core.domain.model.AudioCueConfig
import com.dwyanelin.run.core.domain.model.AudioCueEvent
import com.dwyanelin.run.core.domain.model.Pace
import com.dwyanelin.run.core.domain.model.SegmentType

internal object AudioCueSpeechFormatter {
    private const val SECONDS_PER_MINUTE: Int = 60

    fun formatUtterance(event: AudioCueEvent, config: AudioCueConfig): String? {
        if (!config.enabled) {
            return null
        }
        return when (event) {
            is AudioCueEvent.SegmentCompleted -> formatSegmentCompleted(event)
            is AudioCueEvent.ModeTransition -> if (config.announceModeTransitions) {
                formatModeTransition(event)
            } else {
                null
            }
        }
    }

    const val SAMPLE_UTTERANCE: String = "PureRun 語音播報測試，純跑步配速 5 分 30 秒，距離 1 公里"

    private fun formatSegmentCompleted(event: AudioCueEvent.SegmentCompleted): String {
        val distanceKm = event.distance.formatKilometers()
        val pacePhrase = event.pace?.let(::formatPaceSpeech)
        return if (pacePhrase != null) {
            "跑步第 ${event.runningSegmentNumber} 段完成，配速 $pacePhrase，距離 $distanceKm 公里"
        } else {
            "跑步第 ${event.runningSegmentNumber} 段完成，距離 $distanceKm 公里"
        }
    }

    private fun formatModeTransition(event: AudioCueEvent.ModeTransition): String =
        when (event.newMode) {
            SegmentType.RUNNING -> "進入跑步第 ${event.segmentNumber} 段"
            SegmentType.WALKING -> "進入走路恢復"
        }

    private fun formatPaceSpeech(pace: Pace): String {
        val minutes = pace.secondsPerKilometer / SECONDS_PER_MINUTE
        val seconds = pace.secondsPerKilometer % SECONDS_PER_MINUTE
        return if (seconds == 0) {
            "$minutes 分整"
        } else {
            "$minutes 分 $seconds 秒"
        }
    }
}
