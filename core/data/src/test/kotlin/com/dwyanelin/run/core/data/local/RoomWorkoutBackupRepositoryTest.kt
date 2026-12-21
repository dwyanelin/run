package com.dwyanelin.run.core.data.local

import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.dwyanelin.run.core.domain.model.Distance
import com.dwyanelin.run.core.domain.model.GeoPoint
import com.dwyanelin.run.core.domain.model.SegmentType
import com.dwyanelin.run.core.domain.model.WorkoutBackupExportResult
import com.dwyanelin.run.core.domain.model.WorkoutBackupImportResult
import com.dwyanelin.run.core.domain.model.WorkoutSegment
import com.dwyanelin.run.core.domain.model.WorkoutSession
import com.dwyanelin.run.core.domain.port.Clock
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class RoomWorkoutBackupRepositoryTest {
    private lateinit var database: PureRunDatabase
    private lateinit var workoutRepo: RoomWorkoutRepository
    private lateinit var backupRepo: RoomWorkoutBackupRepository

    @Before
    fun setUp() {
        database = Room.inMemoryDatabaseBuilder(
            ApplicationProvider.getApplicationContext(),
            PureRunDatabase::class.java
        ).allowMainThreadQueries().build()
        workoutRepo = RoomWorkoutRepository(database.workoutDao())
        backupRepo = RoomWorkoutBackupRepository(
            workoutDao = database.workoutDao(),
            clock = Clock { 1_765_884_950_000L }
        )
    }

    @After
    fun tearDown() {
        database.close()
    }

    private fun sampleWorkout(): WorkoutSession = WorkoutSession(
        id = "session-lossless-1",
        startTimeMillis = 1_765_000_000_000L,
        endTimeMillis = 1_765_001_200_000L,
        segments = listOf(
            WorkoutSegment(
                id = "seg-run-1",
                orderIndex = 0,
                type = SegmentType.RUNNING,
                sequenceNumberForType = 1,
                startTimeMillis = 1_765_000_000_000L,
                endTimeMillis = 1_765_000_600_000L,
                points = listOf(
                    GeoPoint(25.033001, 121.565401, 3.5f, 3.1f, 1_765_000_000_000L),
                    GeoPoint(25.034200, 121.565401, 4.0f, null, 1_765_000_600_000L)
                ),
                distance = Distance.ofMeters(133.42),
                stepCount = 1_800
            ),
            WorkoutSegment(
                id = "seg-walk-1",
                orderIndex = 1,
                type = SegmentType.WALKING,
                sequenceNumberForType = 1,
                startTimeMillis = 1_765_000_600_000L,
                endTimeMillis = 1_765_001_200_000L,
                points = listOf(
                    GeoPoint(25.034200, 121.565401, 4.5f, 1.4f, 1_765_000_600_000L),
                    GeoPoint(25.034700, 121.565900, 5.0f, 1.3f, 1_765_001_200_000L)
                ),
                distance = Distance.ofMeters(74.88),
                stepCount = 650
            )
        )
    )

    @Test
    fun exportAndImportRoundTripPreservesAllSegmentsPointsAndDeduplicates() = runTest {
        assertEquals(WorkoutBackupExportResult.Empty, backupRepo.exportCompletedWorkouts())

        val original = sampleWorkout()
        workoutRepo.upsertSession(original)

        val exportResult = backupRepo.exportCompletedWorkouts()
        assertTrue(exportResult is WorkoutBackupExportResult.Ready)
        val payload = (exportResult as WorkoutBackupExportResult.Ready).payload
        assertEquals(1, payload.workoutCount)
        assertTrue(payload.suggestedFileName.startsWith("purerun-backup-"))
        assertTrue(payload.suggestedFileName.endsWith(".json"))

        // Simulate uninstall + fresh Google Play install on an empty database
        workoutRepo.deleteSession(original.id)
        assertEquals(null, workoutRepo.getSessionById(original.id))

        val firstImport = backupRepo.importWorkoutsFromJson(payload.jsonContent)
        assertEquals(WorkoutBackupImportResult.Success(1, 0), firstImport)

        val restored = workoutRepo.getSessionById(original.id)
        assertEquals(original, restored)

        // Re-importing the same backup safely skips already-present workouts
        val secondImport = backupRepo.importWorkoutsFromJson(payload.jsonContent)
        assertEquals(WorkoutBackupImportResult.Success(0, 1), secondImport)
    }

    @Test
    fun rejectsMalformedJsonAndUnsupportedSchemaVersion() = runTest {
        val malformed = backupRepo.importWorkoutsFromJson("not-json")
        assertTrue(malformed is WorkoutBackupImportResult.Failed)

        val unsupportedSchema = backupRepo.importWorkoutsFromJson(
            """{"schemaVersion":99,"workouts":[]}"""
        )
        assertTrue(unsupportedSchema is WorkoutBackupImportResult.Failed)
    }

    @Test
    fun importsLegacyV1BackupWithoutStepCountFieldAsZeroSteps() = runTest {
        val legacyV1Json = """
            {
              "app": "PureRun",
              "schemaVersion": 1,
              "exportedAtMillis": 1765884950000,
              "workouts": [
                {
                  "id": "legacy-v1-workout",
                  "startTimeMillis": 1765000000000,
                  "endTimeMillis": 1765000600000,
                  "segments": [
                    {
                      "id": "legacy-seg-1",
                      "orderIndex": 0,
                      "type": "RUNNING",
                      "sequenceNumberForType": 1,
                      "startTimeMillis": 1765000000000,
                      "endTimeMillis": 1765000600000,
                      "distanceMeters": 1000.0,
                      "points": []
                    }
                  ]
                }
              ]
            }
        """.trimIndent()

        val result = backupRepo.importWorkoutsFromJson(legacyV1Json)
        assertEquals(WorkoutBackupImportResult.Success(1, 0), result)

        val restored = workoutRepo.getSessionById("legacy-v1-workout")
        assertEquals(0, restored?.totalSteps)
    }
}
