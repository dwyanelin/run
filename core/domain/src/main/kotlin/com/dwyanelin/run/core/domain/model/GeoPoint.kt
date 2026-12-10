package com.dwyanelin.run.core.domain.model

public class GeoPoint(
    public val latitude: Double,
    public val longitude: Double,
    public val accuracyMeters: Float,
    public val speedMps: Float?,
    public val timestampMillis: Long
) {
    init {
        require(latitude in MIN_LATITUDE..MAX_LATITUDE) {
            "Latitude must be between $MIN_LATITUDE and $MAX_LATITUDE."
        }
        require(longitude in MIN_LONGITUDE..MAX_LONGITUDE) {
            "Longitude must be between $MIN_LONGITUDE and $MAX_LONGITUDE."
        }
        require(accuracyMeters.isFinite() && accuracyMeters >= 0f) {
            "Accuracy meters must be finite and non-negative."
        }
        require(speedMps == null || (speedMps.isFinite() && speedMps >= 0f)) {
            "Speed m/s must be null or finite and non-negative."
        }
        require(timestampMillis > 0L) {
            "Timestamp millis must be positive."
        }
    }

    public fun distanceTo(other: GeoPoint): Distance = Distance.haversineBetween(
        startLatitude = latitude,
        startLongitude = longitude,
        endLatitude = other.latitude,
        endLongitude = other.longitude
    )

    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is GeoPoint) return false
        return latitude.compareTo(other.latitude) == 0 &&
            longitude.compareTo(other.longitude) == 0 &&
            accuracyMeters.compareTo(other.accuracyMeters) == 0 &&
            speedMps == other.speedMps &&
            timestampMillis == other.timestampMillis
    }

    override fun hashCode(): Int {
        var result = latitude.hashCode()
        result = HASH_MULTIPLIER * result + longitude.hashCode()
        result = HASH_MULTIPLIER * result + accuracyMeters.hashCode()
        result = HASH_MULTIPLIER * result + (speedMps?.hashCode() ?: 0)
        result = HASH_MULTIPLIER * result + timestampMillis.hashCode()
        return result
    }

    override fun toString(): String =
        "GeoPoint(lat=$latitude, lon=$longitude, acc=$accuracyMeters, t=$timestampMillis)"

    public companion object {
        public const val MIN_LATITUDE: Double = -90.0
        public const val MAX_LATITUDE: Double = 90.0
        public const val MIN_LONGITUDE: Double = -180.0
        public const val MAX_LONGITUDE: Double = 180.0
        private const val HASH_MULTIPLIER: Int = 31
    }
}
