package com.dwyanelin.run.core.domain.model

public enum class GpsReadiness {
    PERMISSION_REQUIRED,
    SEARCHING,
    READY
}

public class LiveRunMetrics(
    public val currentMode: SegmentType,
    public val currentSegmentLabelNumber: Int,
    public val primaryRunningPace: Pace?,
    public val instantRollingPace: Pace?,
    public val totalDistance: Distance,
    public val totalElapsedMillis: Long
) {
    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is LiveRunMetrics) return false
        return currentMode == other.currentMode &&
            currentSegmentLabelNumber == other.currentSegmentLabelNumber &&
            primaryRunningPace == other.primaryRunningPace &&
            instantRollingPace == other.instantRollingPace &&
            totalDistance == other.totalDistance &&
            totalElapsedMillis == other.totalElapsedMillis
    }

    override fun hashCode(): Int {
        var result = currentMode.hashCode()
        result = HASH_MULTIPLIER * result + currentSegmentLabelNumber
        result = HASH_MULTIPLIER * result + (primaryRunningPace?.hashCode() ?: 0)
        result = HASH_MULTIPLIER * result + (instantRollingPace?.hashCode() ?: 0)
        result = HASH_MULTIPLIER * result + totalDistance.hashCode()
        result = HASH_MULTIPLIER * result + totalElapsedMillis.hashCode()
        return result
    }

    private companion object {
        private const val HASH_MULTIPLIER: Int = 31
    }
}

public class ActiveRunSnapshot(
    public val gpsReadiness: GpsReadiness,
    public val latestLocation: GeoPoint?,
    public val activeSession: WorkoutSession?,
    public val liveMetrics: LiveRunMetrics?
) {
    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is ActiveRunSnapshot) return false
        return gpsReadiness == other.gpsReadiness &&
            latestLocation == other.latestLocation &&
            activeSession == other.activeSession &&
            liveMetrics == other.liveMetrics
    }

    override fun hashCode(): Int {
        var result = gpsReadiness.hashCode()
        result = HASH_MULTIPLIER * result + (latestLocation?.hashCode() ?: 0)
        result = HASH_MULTIPLIER * result + (activeSession?.hashCode() ?: 0)
        result = HASH_MULTIPLIER * result + (liveMetrics?.hashCode() ?: 0)
        return result
    }

    public companion object {
        private const val HASH_MULTIPLIER: Int = 31

        public fun idle(gpsReadiness: GpsReadiness, latestLocation: GeoPoint?): ActiveRunSnapshot =
            ActiveRunSnapshot(
                gpsReadiness = gpsReadiness,
                latestLocation = latestLocation,
                activeSession = null,
                liveMetrics = null
            )
    }
}
