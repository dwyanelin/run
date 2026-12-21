package com.dwyanelin.run.core.data.local

import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [
        WorkoutSessionEntity::class,
        WorkoutSegmentEntity::class,
        TrackPointEntity::class
    ],
    version = 2,
    exportSchema = false
)
public abstract class PureRunDatabase : RoomDatabase() {
    public abstract fun workoutDao(): WorkoutDao

    public companion object {
        public const val DATABASE_NAME: String = "purerun.db"

        public val MIGRATION_1_2: Migration = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "ALTER TABLE workout_segments ADD COLUMN stepCount INTEGER NOT NULL DEFAULT 0"
                )
            }
        }
    }
}
