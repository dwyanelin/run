package com.dwyanelin.run.core.data.local

import com.dwyanelin.run.core.domain.model.WorkoutSession
import com.dwyanelin.run.core.domain.port.WorkoutRepository
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

@Singleton
public class RoomWorkoutRepository @Inject constructor(
    private val workoutDao: WorkoutDao
) : WorkoutRepository {
    override fun observeCompletedSessions(): Flow<List<WorkoutSession>> =
        workoutDao.observeCompletedSessions().map { list ->
            list.filter { it.segments.isNotEmpty() }.map(WorkoutMapper::toDomainSummary)
        }

    override fun observeActiveSession(): Flow<WorkoutSession?> =
        workoutDao.observeActiveSession().map { relation ->
            relation?.takeIf { it.segments.isNotEmpty() }?.let(WorkoutMapper::toDomainFull)
        }

    override suspend fun getActiveSession(): WorkoutSession? = workoutDao.getActiveSession()
        ?.takeIf { it.segments.isNotEmpty() }
        ?.let(WorkoutMapper::toDomainFull)

    override suspend fun getSessionById(sessionId: String): WorkoutSession? =
        workoutDao.getSessionById(sessionId)
            ?.takeIf { it.segments.isNotEmpty() }
            ?.let(WorkoutMapper::toDomainFull)

    override suspend fun upsertSession(session: WorkoutSession) {
        val flattened = WorkoutMapper.toEntities(session)
        workoutDao.upsertFullSession(
            session = flattened.session,
            segments = flattened.segments,
            points = flattened.points
        )
    }

    override suspend fun deleteSession(sessionId: String) {
        workoutDao.deleteSessionById(sessionId)
    }
}
