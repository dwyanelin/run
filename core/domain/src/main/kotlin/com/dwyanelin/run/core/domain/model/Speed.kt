package com.dwyanelin.run.core.domain.model

import kotlin.math.roundToInt

public class Speed(
    public val metersPerSecond: Double
) {
    init {
        require(metersPerSecond.isFinite() && metersPerSecond >= 0.0) {
            "Speed metersPerSecond must be finite and non-negative."
        }
    }

    public val kilometersPerHour: Double
        get() = metersPerSecond * KMH_PER_MPS

    public fun toPaceOrNull(): Pace? {
        if (metersPerSecond <= 0.0) {
            return null
        }
        val secondsPerKm = (Distance.METERS_PER_KILOMETER / metersPerSecond).roundToInt()
        return if (secondsPerKm in Pace.MIN_SECONDS_PER_KM..Pace.MAX_SECONDS_PER_KM) {
            Pace(secondsPerKm)
        } else {
            null
        }
    }

    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is Speed) return false
        return metersPerSecond.compareTo(other.metersPerSecond) == 0
    }

    override fun hashCode(): Int = metersPerSecond.hashCode()

    override fun toString(): String = "$kilometersPerHour km/h"

    public companion object {
        private const val KMH_PER_MPS: Double = 3.6

        public val ZERO: Speed = Speed(0.0)

        public fun ofMetersPerSecond(metersPerSecond: Double): Speed = Speed(metersPerSecond)

        public fun ofKilometersPerHour(kilometersPerHour: Double): Speed =
            Speed(kilometersPerHour / KMH_PER_MPS)
    }
}
