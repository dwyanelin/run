package com.dwyanelin.run.core.domain.service

import com.dwyanelin.run.core.domain.model.WorkoutBackupMergePlan
import com.dwyanelin.run.core.domain.model.WorkoutSession

public object WorkoutBackupMerger {
    public const val CURRENT_SCHEMA_VERSION: Int = 1

    public fun planMerge(
        existingSessionIds: Set<String>,
        incomingWorkouts: List<WorkoutSession>
    ): WorkoutBackupMergePlan {
        val seenIds = existingSessionIds.toMutableSet()
        val toInsert = mutableListOf<WorkoutSession>()
        var skipped = 0

        for (workout in incomingWorkouts) {
            if (workout.isActive || !seenIds.add(workout.id)) {
                skipped++
            } else {
                toInsert.add(workout)
            }
        }

        return WorkoutBackupMergePlan(
            workoutsToInsert = toInsert,
            skippedCount = skipped
        )
    }
}
