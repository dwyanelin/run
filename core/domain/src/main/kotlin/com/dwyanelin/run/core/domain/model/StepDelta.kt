package com.dwyanelin.run.core.domain.model

public class StepDelta(
    public val deltaSteps: Int,
    public val timestampMillis: Long
) {
    init {
        require(deltaSteps >= 0) { "StepDelta deltaSteps must be non-negative." }
        require(timestampMillis > 0L) { "StepDelta timestampMillis must be positive." }
    }

    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is StepDelta) return false
        return deltaSteps == other.deltaSteps && timestampMillis == other.timestampMillis
    }

    override fun hashCode(): Int = HASH_MULTIPLIER * deltaSteps + timestampMillis.hashCode()

    override fun toString(): String =
        "StepDelta(deltaSteps=$deltaSteps, timestampMillis=$timestampMillis)"

    private companion object {
        private const val HASH_MULTIPLIER: Int = 31
    }
}
