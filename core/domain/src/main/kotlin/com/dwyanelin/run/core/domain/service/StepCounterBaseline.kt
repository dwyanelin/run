package com.dwyanelin.run.core.domain.service

import com.dwyanelin.run.core.domain.model.StepDelta

public class StepCounterBaseline {
    private var lastCumulativeSteps: Long? = null

    public fun reset() {
        lastCumulativeSteps = null
    }

    public fun onCumulativeReading(cumulativeSteps: Long, timestampMillis: Long): StepDelta? {
        require(cumulativeSteps >= 0L) { "cumulativeSteps must be non-negative." }
        require(timestampMillis > 0L) { "timestampMillis must be positive." }

        val previous = lastCumulativeSteps
        lastCumulativeSteps = cumulativeSteps

        if (previous == null || cumulativeSteps <= previous) {
            return null
        }

        val delta = (cumulativeSteps - previous)
            .coerceAtMost(Int.MAX_VALUE.toLong())
            .toInt()
        return StepDelta(deltaSteps = delta, timestampMillis = timestampMillis)
    }
}
