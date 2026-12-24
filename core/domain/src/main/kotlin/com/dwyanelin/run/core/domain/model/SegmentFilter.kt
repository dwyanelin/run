package com.dwyanelin.run.core.domain.model

/**
 * Filter applied to workout segment breakdown lists in Workout Summary.
 */
public enum class SegmentFilter {
    ALL,
    RUNNING_ONLY;

    public fun toggle(): SegmentFilter = when (this) {
        ALL -> RUNNING_ONLY
        RUNNING_ONLY -> ALL
    }
}
