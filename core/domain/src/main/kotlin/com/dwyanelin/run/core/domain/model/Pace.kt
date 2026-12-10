package com.dwyanelin.run.core.domain.model

import kotlin.math.roundToInt

public class Pace(
    public val secondsPerKilometer: Int
) {
    init {
        require(secondsPerKilometer in MIN_SECONDS_PER_KM..MAX_SECONDS_PER_KM) {
            "Pace secondsPerKilometer must be between $MIN_SECONDS_PER_KM and $MAX_SECONDS_PER_KM."
        }
    }

    public fun format(): String {
        val minutes = secondsPerKilometer / SECONDS_PER_MINUTE
        val seconds = secondsPerKilometer % SECONDS_PER_MINUTE
        val paddedSeconds = seconds.toString().padStart(PAD_WIDTH, '0')
        return "$minutes'$paddedSeconds\""
    }

    public fun formatWithUnit(): String = "${format()}/km"

    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is Pace) return false
        return secondsPerKilometer == other.secondsPerKilometer
    }

    override fun hashCode(): Int = secondsPerKilometer

    override fun toString(): String = formatWithUnit()

    public companion object {
        public const val MIN_SECONDS_PER_KM: Int = 1
        public const val MAX_SECONDS_PER_KM: Int = 3599
        public const val PLACEHOLDER: String = "--'--\""
        public const val PLACEHOLDER_WITH_UNIT: String = "--'--\"/km"

        private const val SECONDS_PER_MINUTE: Int = 60
        private const val PAD_WIDTH: Int = 2
        private const val MILLIS_PER_SECOND: Double = 1000.0

        public fun fromDistanceAndDuration(
            distance: Distance,
            durationMillis: Long,
            minDistanceMeters: Double,
            minDurationMillis: Long
        ): Pace? {
            if (distance.meters < minDistanceMeters || durationMillis < minDurationMillis) {
                return null
            }
            val rawSecondsPerKm =
                ((durationMillis / MILLIS_PER_SECOND) / distance.kilometers).roundToInt()
            return if (rawSecondsPerKm in MIN_SECONDS_PER_KM..MAX_SECONDS_PER_KM) {
                Pace(rawSecondsPerKm)
            } else {
                null
            }
        }
    }
}
