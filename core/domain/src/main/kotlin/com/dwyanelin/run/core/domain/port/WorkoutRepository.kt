package com.dwyanelin.run.core.domain.port

import com.dwyanelin.run.core.domain.model.WorkoutSession
import kotlinx.coroutines.flow.Flow

public interface WorkoutRepository {
    public fun observeCompletedSessions(): Flow<List<WorkoutSession>>

    public fun observeActiveSession(): Flow<WorkoutSession?>

    public suspend fun getActiveSession(): WorkoutSession?

    public suspend fun getSessionById(sessionId: String): WorkoutSession?

    public suspend fun upsertSession(session: WorkoutSession)

    public suspend fun deleteSession(sessionId: String)
}
