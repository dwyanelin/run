package com.dwyanelin.run.core.data.local

import com.dwyanelin.run.core.domain.model.WorkoutBackupExportResult
import com.dwyanelin.run.core.domain.model.WorkoutBackupImportResult
import com.dwyanelin.run.core.domain.model.WorkoutBackupPayload
import com.dwyanelin.run.core.domain.port.Clock
import com.dwyanelin.run.core.domain.port.WorkoutBackupRepository
import com.dwyanelin.run.core.domain.service.WorkoutBackupMerger
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
public class RoomWorkoutBackupRepository @Inject constructor(
    private val workoutDao: WorkoutDao,
    private val clock: Clock
) : WorkoutBackupRepository {
    @Suppress("TooGenericExceptionCaught")
    // Unavoidable: wrap SQLite/JSON serialization errors into structured domain export result.
    override suspend fun exportCompletedWorkouts(): WorkoutBackupExportResult = try {
        val workouts = workoutDao.getCompletedSessionsFull()
            .filter { it.segments.isNotEmpty() }
            .map(WorkoutMapper::toDomainFull)
        if (workouts.isEmpty()) {
            WorkoutBackupExportResult.Empty
        } else {
            val nowMillis = clock.currentTimeMillis()
            val json = WorkoutBackupJsonCodec.encode(
                workouts = workouts,
                exportedAtMillis = nowMillis
            )
            WorkoutBackupExportResult.Ready(
                WorkoutBackupPayload(
                    jsonContent = json,
                    workoutCount = workouts.size,
                    suggestedFileName = buildBackupFileName(nowMillis)
                )
            )
        }
    } catch (e: Exception) {
        WorkoutBackupExportResult.Failed(e.message ?: "Failed to export workout backup")
    }

    @Suppress("TooGenericExceptionCaught")
    // Unavoidable: user-selected backup files may contain malformed JSON or invalid fields.
    override suspend fun importWorkoutsFromJson(rawJson: String): WorkoutBackupImportResult = try {
        val decodedWorkouts = WorkoutBackupJsonCodec.decode(rawJson)
        val existingIds = workoutDao.getAllSessionIds().toSet()
        val plan = WorkoutBackupMerger.planMerge(
            existingSessionIds = existingIds,
            incomingWorkouts = decodedWorkouts
        )
        for (workout in plan.workoutsToInsert) {
            val flattened = WorkoutMapper.toEntities(workout)
            workoutDao.upsertFullSession(
                session = flattened.session,
                segments = flattened.segments,
                points = flattened.points
            )
        }
        WorkoutBackupImportResult.Success(
            importedCount = plan.workoutsToInsert.size,
            skippedCount = plan.skippedCount
        )
    } catch (e: Exception) {
        WorkoutBackupImportResult.Failed(e.message ?: "Failed to import workout backup")
    }

    internal companion object {
        private val FILE_DATE_FORMATTER: DateTimeFormatter =
            DateTimeFormatter.ofPattern("yyyy-MM-dd")

        internal fun buildBackupFileName(timestampMillis: Long): String {
            val date = Instant.ofEpochMilli(timestampMillis)
                .atZone(ZoneId.systemDefault())
                .toLocalDate()
            return "purerun-backup-${FILE_DATE_FORMATTER.format(date)}.json"
        }
    }
}
