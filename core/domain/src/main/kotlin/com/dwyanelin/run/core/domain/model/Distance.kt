package com.dwyanelin.run.core.domain.model

import java.util.Locale
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.sin
import kotlin.math.sqrt

public class Distance(
    public val meters: Double
) {
    init {
        require(meters.isFinite() && meters >= 0.0) {
            "Distance meters must be finite and non-negative."
        }
    }

    public val kilometers: Double
        get() = meters / METERS_PER_KILOMETER

    public operator fun plus(other: Distance): Distance = Distance(meters + other.meters)

    public operator fun minus(other: Distance): Distance = Distance(max(0.0, meters - other.meters))

    public fun formatKilometers(): String = String.format(Locale.US, "%.2f", kilometers)

    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is Distance) return false
        return meters.compareTo(other.meters) == 0
    }

    override fun hashCode(): Int = meters.hashCode()

    override fun toString(): String = "${formatKilometers()} km"

    public companion object {
        public const val METERS_PER_KILOMETER: Double = 1000.0
        private const val EARTH_RADIUS_METERS: Double = 6_371_000.0
        private const val HALF_DIVISOR: Double = 2.0

        public val ZERO: Distance = Distance(0.0)

        public fun ofMeters(meters: Double): Distance = Distance(meters)

        public fun ofKilometers(kilometers: Double): Distance =
            Distance(kilometers * METERS_PER_KILOMETER)

        public fun haversineBetween(
            startLatitude: Double,
            startLongitude: Double,
            endLatitude: Double,
            endLongitude: Double
        ): Distance {
            val deltaLat = Math.toRadians(endLatitude - startLatitude)
            val deltaLon = Math.toRadians(endLongitude - startLongitude)
            val startLatRad = Math.toRadians(startLatitude)
            val endLatRad = Math.toRadians(endLatitude)

            val sinLat = sin(deltaLat / HALF_DIVISOR)
            val sinLon = sin(deltaLon / HALF_DIVISOR)
            val a = sinLat * sinLat + cos(startLatRad) * cos(endLatRad) * sinLon * sinLon
            val c = HALF_DIVISOR * atan2(sqrt(a), sqrt(max(0.0, 1.0 - a)))
            return Distance(EARTH_RADIUS_METERS * c)
        }
    }
}
