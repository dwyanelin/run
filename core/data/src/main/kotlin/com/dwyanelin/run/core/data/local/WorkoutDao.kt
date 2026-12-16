package com.dwyanelin.run.core.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

@Dao
public interface WorkoutDao {
    @Transaction
    @Query(
        "SELECT * FROM workout_sessions " +
            "WHERE endTimeMillis IS NOT NULL " +
            "ORDER BY startTimeMillis DESC"
    )
    public fun observeCompletedSessions(): Flow<List<SessionWithSegments>>

    @Transaction
    @Query(
        "SELECT * FROM workout_sessions " +
            "WHERE endTimeMillis IS NULL " +
            "ORDER BY startTimeMillis DESC LIMIT 1"
    )
    public fun observeActiveSession(): Flow<SessionWithSegmentsAndPoints?>

    @Transaction
    @Query(
        "SELECT * FROM workout_sessions " +
            "WHERE endTimeMillis IS NULL " +
            "ORDER BY startTimeMillis DESC LIMIT 1"
    )
    public suspend fun getActiveSession(): SessionWithSegmentsAndPoints?

    @Transaction
    @Query("SELECT * FROM workout_sessions WHERE id = :sessionId LIMIT 1")
    public suspend fun getSessionById(sessionId: String): SessionWithSegmentsAndPoints?

    @Transaction
    @Query(
        "SELECT * FROM workout_sessions " +
            "WHERE endTimeMillis IS NOT NULL " +
            "ORDER BY startTimeMillis DESC"
    )
    public suspend fun getCompletedSessionsFull(): List<SessionWithSegmentsAndPoints>

    @Query("SELECT id FROM workout_sessions")
    public suspend fun getAllSessionIds(): List<String>

    @Upsert
    public suspend fun upsertSessionEntity(session: WorkoutSessionEntity)

    @Query("DELETE FROM workout_segments WHERE sessionId = :sessionId")
    public suspend fun deleteSegmentsBySessionId(sessionId: String)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    public suspend fun insertSegments(segments: List<WorkoutSegmentEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    public suspend fun insertTrackPoints(points: List<TrackPointEntity>)

    @Transaction
    public suspend fun upsertFullSession(
        session: WorkoutSessionEntity,
        segments: List<WorkoutSegmentEntity>,
        points: List<TrackPointEntity>
    ) {
        upsertSessionEntity(session)
        deleteSegmentsBySessionId(session.id)
        insertSegments(segments)
        if (points.isNotEmpty()) {
            insertTrackPoints(points)
        }
    }

    @Query("DELETE FROM workout_sessions WHERE id = :sessionId")
    public suspend fun deleteSessionById(sessionId: String)
}
