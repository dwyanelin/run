package com.dwyanelin.run.core.domain.port

import com.dwyanelin.run.core.domain.model.WorkoutBackupExportResult
import com.dwyanelin.run.core.domain.model.WorkoutBackupImportResult

public interface WorkoutBackupRepository {
    public suspend fun exportCompletedWorkouts(): WorkoutBackupExportResult

    public suspend fun importWorkoutsFromJson(rawJson: String): WorkoutBackupImportResult
}
