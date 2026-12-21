package com.dwyanelin.run.core.domain.model

import kotlin.math.roundToInt

public class Cadence(
    public val stepsPerMinute: Int
) {
    init {
        require(stepsPerMinute in MIN_SPM..MAX_SPM) {
            "Cadence stepsPerMinute must be between $MIN_SPM and $MAX_SPM."
        }
    }

    public fun format(): String = "$stepsPerMinute spm"

    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is Cadence) return false
        return stepsPerMinute == other.stepsPerMinute
    }

    override fun hashCode(): Int = stepsPerMinute

    override fun toString(): String = format()

    public companion object {
        public const val MIN_SPM: Int = 1
        public const val MAX_SPM: Int = 400
        public const val PLACEHOLDER: String = "--"
        public const val DEFAULT_MIN_DURATION_MILLIS: Long = 5_000L

        private const val MILLIS_PER_MINUTE: Double = 60_000.0

        public fun fromStepsAndDuration(
            steps: Int,
            durationMillis: Long,
            minDurationMillis: Long
        ): Cadence? {
            if (steps <= 0 || durationMillis < minDurationMillis) {
                return null
            }
            val rawSpm = (steps * MILLIS_PER_MINUTE / durationMillis).roundToInt()
            return if (rawSpm in MIN_SPM..MAX_SPM) {
                Cadence(rawSpm)
            } else {
                null
            }
        }
    }
}
