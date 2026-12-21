package com.dwyanelin.run.core.data.local

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.dwyanelin.run.core.domain.model.Distance
import com.dwyanelin.run.core.domain.model.SegmentType
import com.dwyanelin.run.core.domain.model.WorkoutSegment
import com.dwyanelin.run.core.domain.model.WorkoutSession
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class PureRunDatabaseMigrationTest {
    private val dbName = "purerun-migration-test.db"

    @After
    fun tearDown() {
        ApplicationProvider.getApplicationContext<Context>().deleteDatabase(dbName)
    }

    @Test
    fun migratesV1SchemaToV2PreservingExistingWorkoutsAndSupportingStepCount() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        context.deleteDatabase(dbName)
        seedV1Database(context)

        val migratedDb = Room.databaseBuilder(context, PureRunDatabase::class.java, dbName)
            .addMigrations(PureRunDatabase.MIGRATION_1_2)
            .allowMainThreadQueries()
            .build()

        try {
            val repo = RoomWorkoutRepository(migratedDb.workoutDao())
            val legacy = repo.getSessionById("v1-session")
            assertNotNull(legacy)
            assertEquals(250.0, legacy!!.totalDistance.meters, 0.01)
            assertEquals(0, legacy.totalSteps)

            val v2Session = WorkoutSession(
                id = "v2-session",
                startTimeMillis = 100_000L,
                endTimeMillis = 160_000L,
                segments = listOf(
                    WorkoutSegment(
                        id = "v2-seg",
                        orderIndex = 0,
                        type = SegmentType.RUNNING,
                        sequenceNumberForType = 1,
                        startTimeMillis = 100_000L,
                        endTimeMillis = 160_000L,
                        points = emptyList(),
                        distance = Distance.ofMeters(300.0),
                        stepCount = 176
                    )
                )
            )
            repo.upsertSession(v2Session)
            assertEquals(176, repo.getSessionById("v2-session")?.totalSteps)
        } finally {
            migratedDb.close()
        }
    }

    private fun seedV1Database(context: Context) {
        val v1Helper = object : SQLiteOpenHelper(context, dbName, null, 1) {
            override fun onCreate(db: SQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `workout_sessions` (
                        `id` TEXT NOT NULL,
                        `startTimeMillis` INTEGER NOT NULL,
                        `endTimeMillis` INTEGER,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_workout_sessions_endTimeMillis` " +
                        "ON `workout_sessions` (`endTimeMillis`)"
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_workout_sessions_startTimeMillis` " +
                        "ON `workout_sessions` (`startTimeMillis`)"
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `workout_segments` (
                        `id` TEXT NOT NULL,
                        `sessionId` TEXT NOT NULL,
                        `orderIndex` INTEGER NOT NULL,
                        `type` TEXT NOT NULL,
                        `sequenceNumberForType` INTEGER NOT NULL,
                        `startTimeMillis` INTEGER NOT NULL,
                        `endTimeMillis` INTEGER,
                        `distanceMeters` REAL NOT NULL,
                        PRIMARY KEY(`id`),
                        FOREIGN KEY(`sessionId`) REFERENCES `workout_sessions`(`id`)
                            ON UPDATE NO ACTION ON DELETE CASCADE
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_workout_segments_sessionId` " +
                        "ON `workout_segments` (`sessionId`)"
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `track_points` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `segmentId` TEXT NOT NULL,
                        `pointOrder` INTEGER NOT NULL,
                        `latitude` REAL NOT NULL,
                        `longitude` REAL NOT NULL,
                        `accuracyMeters` REAL NOT NULL,
                        `speedMps` REAL,
                        `timestampMillis` INTEGER NOT NULL,
                        FOREIGN KEY(`segmentId`) REFERENCES `workout_segments`(`id`)
                            ON UPDATE NO ACTION ON DELETE CASCADE
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_track_points_segmentId` " +
                        "ON `track_points` (`segmentId`)"
                )
                db.execSQL(
                    "INSERT INTO workout_sessions (id, startTimeMillis, endTimeMillis) " +
                        "VALUES ('v1-session', 1000, 61000)"
                )
                db.execSQL(
                    "INSERT INTO workout_segments " +
                        "(id, sessionId, orderIndex, type, sequenceNumberForType, " +
                        "startTimeMillis, endTimeMillis, distanceMeters) " +
                        "VALUES ('v1-seg', 'v1-session', 0, 'RUNNING', 1, 1000, 61000, 250.0)"
                )
            }

            override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit
        }
        v1Helper.writableDatabase.close()
        v1Helper.close()
    }
}
