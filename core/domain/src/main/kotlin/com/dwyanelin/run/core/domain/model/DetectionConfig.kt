package com.dwyanelin.run.core.domain.model

import kotlin.math.roundToInt

public class DetectionConfig(
    public val runToWalkThresholdKmh: Double,
    public val walkToRunThresholdKmh: Double,
    public val debounceSeconds: Int
) {
    init {
        require(runToWalkThresholdKmh in MIN_RUN_TO_WALK_KMH..MAX_RUN_TO_WALK_KMH) {
            "runToWalkThresholdKmh must be within $MIN_RUN_TO_WALK_KMH..$MAX_RUN_TO_WALK_KMH."
        }
        require(walkToRunThresholdKmh in MIN_WALK_TO_RUN_KMH..MAX_WALK_TO_RUN_KMH) {
            "walkToRunThresholdKmh must be within $MIN_WALK_TO_RUN_KMH..$MAX_WALK_TO_RUN_KMH."
        }
        require(walkToRunThresholdKmh - runToWalkThresholdKmh >= MIN_HYSTERESIS_GAP_KMH - EPSILON) {
            "walkToRunThresholdKmh must exceed runToWalkThresholdKmh by at least " +
                "$MIN_HYSTERESIS_GAP_KMH km/h."
        }
        require(debounceSeconds in MIN_DEBOUNCE_SECONDS..MAX_DEBOUNCE_SECONDS) {
            "debounceSeconds must be within $MIN_DEBOUNCE_SECONDS..$MAX_DEBOUNCE_SECONDS."
        }
    }

    public val debounceMillis: Long
        get() = debounceSeconds * MILLIS_PER_SECOND

    public fun runToWalkPacePreview(): Pace =
        Pace((SECONDS_PER_HOUR / runToWalkThresholdKmh).roundToInt())

    public fun walkToRunPacePreview(): Pace =
        Pace((SECONDS_PER_HOUR / walkToRunThresholdKmh).roundToInt())

    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is DetectionConfig) return false
        return runToWalkThresholdKmh.compareTo(other.runToWalkThresholdKmh) == 0 &&
            walkToRunThresholdKmh.compareTo(other.walkToRunThresholdKmh) == 0 &&
            debounceSeconds == other.debounceSeconds
    }

    override fun hashCode(): Int {
        var result = runToWalkThresholdKmh.hashCode()
        result = HASH_MULTIPLIER * result + walkToRunThresholdKmh.hashCode()
        result = HASH_MULTIPLIER * result + debounceSeconds
        return result
    }

    override fun toString(): String = "DetectionConfig(runToWalk=$runToWalkThresholdKmh, " +
        "walkToRun=$walkToRunThresholdKmh, debounce=${debounceSeconds}s)"

    public companion object {
        public const val DEFAULT_RUN_TO_WALK_KMH: Double = 7.0
        public const val DEFAULT_WALK_TO_RUN_KMH: Double = 8.0
        public const val DEFAULT_DEBOUNCE_SECONDS: Int = 5

        public const val MIN_RUN_TO_WALK_KMH: Double = 2.0
        public const val MAX_RUN_TO_WALK_KMH: Double = 20.0
        public const val MIN_WALK_TO_RUN_KMH: Double = 2.5
        public const val MAX_WALK_TO_RUN_KMH: Double = 25.0
        public const val MIN_HYSTERESIS_GAP_KMH: Double = 0.5
        public const val MIN_DEBOUNCE_SECONDS: Int = 3
        public const val MAX_DEBOUNCE_SECONDS: Int = 15

        private const val EPSILON: Double = 1e-6
        private const val MILLIS_PER_SECOND: Long = 1000L
        private const val SECONDS_PER_HOUR: Double = 3600.0
        private const val HASH_MULTIPLIER: Int = 31

        public fun default(): DetectionConfig = DetectionConfig(
            runToWalkThresholdKmh = DEFAULT_RUN_TO_WALK_KMH,
            walkToRunThresholdKmh = DEFAULT_WALK_TO_RUN_KMH,
            debounceSeconds = DEFAULT_DEBOUNCE_SECONDS
        )
    }
}
