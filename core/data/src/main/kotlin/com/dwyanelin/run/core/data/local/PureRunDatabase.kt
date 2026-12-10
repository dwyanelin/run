package com.dwyanelin.run.core.data.local

import androidx.room.Database
import androidx.room.RoomDatabase

@Database(
    entities = [
        WorkoutSessionEntity::class,
        WorkoutSegmentEntity::class,
        TrackPointEntity::class
    ],
    version = 1,
    exportSchema = false
)
public abstract class PureRunDatabase : RoomDatabase() {
    public abstract fun workoutDao(): WorkoutDao

    public companion object {
        public const val DATABASE_NAME: String = "purerun.db"
    }
}
