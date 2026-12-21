package com.dwyanelin.run.core.domain.model

public enum class AutoLapOption(public val distanceMeters: Double?) {
    OFF(null),
    METERS_400(400.0),
    KM_1(1_000.0),
    KM_2(2_000.0)
}

public class AudioCueConfig(
    public val enabled: Boolean,
    public val headsetOnly: Boolean,
    public val announceModeTransitions: Boolean
) {
    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is AudioCueConfig) return false
        return enabled == other.enabled &&
            headsetOnly == other.headsetOnly &&
            announceModeTransitions == other.announceModeTransitions
    }

    override fun hashCode(): Int {
        var result = enabled.hashCode()
        result = HASH_MULTIPLIER * result + headsetOnly.hashCode()
        result = HASH_MULTIPLIER * result + announceModeTransitions.hashCode()
        return result
    }

    public companion object {
        private const val HASH_MULTIPLIER: Int = 31

        public fun default(): AudioCueConfig = AudioCueConfig(
            enabled = false,
            headsetOnly = true,
            announceModeTransitions = true
        )
    }
}

public class RunAssistConfig(
    public val autoLapOption: AutoLapOption,
    public val audioCueConfig: AudioCueConfig
) {
    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is RunAssistConfig) return false
        return autoLapOption == other.autoLapOption && audioCueConfig == other.audioCueConfig
    }

    override fun hashCode(): Int =
        HASH_MULTIPLIER * autoLapOption.hashCode() + audioCueConfig.hashCode()

    public companion object {
        private const val HASH_MULTIPLIER: Int = 31

        public fun default(): RunAssistConfig = RunAssistConfig(
            autoLapOption = AutoLapOption.OFF,
            audioCueConfig = AudioCueConfig.default()
        )
    }
}

public sealed interface AudioCueEvent {
    public class SegmentCompleted(
        public val runningSegmentNumber: Int,
        public val pace: Pace?,
        public val distance: Distance,
        public val durationMillis: Long
    ) : AudioCueEvent {
        init {
            require(runningSegmentNumber >= 1) {
                "runningSegmentNumber must be at least 1."
            }
            require(durationMillis >= 0L) {
                "durationMillis must be non-negative."
            }
        }

        override fun equals(other: Any?): Boolean {
            if (this === other) return true
            if (other !is SegmentCompleted) return false
            return runningSegmentNumber == other.runningSegmentNumber &&
                pace == other.pace &&
                distance == other.distance &&
                durationMillis == other.durationMillis
        }

        override fun hashCode(): Int {
            var result = runningSegmentNumber
            result = HASH_MULTIPLIER * result + (pace?.hashCode() ?: 0)
            result = HASH_MULTIPLIER * result + distance.hashCode()
            result = HASH_MULTIPLIER * result + durationMillis.hashCode()
            return result
        }

        private companion object {
            private const val HASH_MULTIPLIER: Int = 31
        }
    }

    public class ModeTransition(public val newMode: SegmentType, public val segmentNumber: Int) :
        AudioCueEvent {
        init {
            require(segmentNumber >= 1) { "segmentNumber must be at least 1." }
        }

        override fun equals(other: Any?): Boolean {
            if (this === other) return true
            if (other !is ModeTransition) return false
            return newMode == other.newMode && segmentNumber == other.segmentNumber
        }

        override fun hashCode(): Int = HASH_MULTIPLIER * newMode.hashCode() + segmentNumber

        private companion object {
            private const val HASH_MULTIPLIER: Int = 31
        }
    }
}
