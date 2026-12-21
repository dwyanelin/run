package com.dwyanelin.run.core.data.local

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.dwyanelin.run.core.domain.model.Distance
import com.dwyanelin.run.core.domain.model.GeoPoint
import com.dwyanelin.run.core.domain.model.SegmentType
import com.dwyanelin.run.core.domain.model.WorkoutSegment
import com.dwyanelin.run.core.domain.model.WorkoutSession
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class RoomWorkoutRepositoryTest {
    private lateinit var database: PureRunDatabase
    private lateinit var repository: RoomWorkoutRepository

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        database = Room.inMemoryDatabaseBuilder(context, PureRunDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        repository = RoomWorkoutRepository(database.workoutDao())
    }

    @After
    fun tearDown() {
        database.close()
    }

    private fun point(northMeters: Double, timeMillis: Long): GeoPoint =
        GeoPoint(25.0 + (northMeters / 111_195.0), 121.5, 4.0f, 2.5f, timeMillis)

    @Test
    fun persistsActiveCheckpointsAndRetroactiveSplitOverwrites() = runTest {
        val p0 = point(0.0, 1_000L)
        val p1 = point(25.0, 11_000L)
        val p2 = point(35.0, 17_000L)
        val initialPoints = listOf(p0, p1, p2)

        val activeRun1 = WorkoutSegment(
            id = "seg-run-1",
            orderIndex = 0,
            type = SegmentType.RUNNING,
            sequenceNumberForType = 1,
            startTimeMillis = 1_000L,
            endTimeMillis = null,
            points = initialPoints,
            distance = WorkoutSegment.calculatePolylineDistance(initialPoints),
            stepCount = 42
        )
        val activeSession = WorkoutSession(
            id = "session-1",
            startTimeMillis = 1_000L,
            endTimeMillis = null,
            segments = listOf(activeRun1)
        )

        repository.upsertSession(activeSession)
        assertTrue(repository.observeCompletedSessions().first().isEmpty())

        val loadedActive = repository.getActiveSession()
        assertNotNull(loadedActive)
        assertEquals(3, loadedActive!!.currentSegment.points.size)
        assertEquals(42, loadedActive.totalSteps)

        val retainedPoints = listOf(p0, p1)
        val movedPoints = listOf(p1, p2)
        val finalizedRun1 = activeRun1.finalizeWithPoints(retainedPoints, 11_000L, 30)
        val activeWalk1 = WorkoutSegment(
            id = "seg-walk-1",
            orderIndex = 1,
            type = SegmentType.WALKING,
            sequenceNumberForType = 1,
            startTimeMillis = 11_000L,
            endTimeMillis = null,
            points = movedPoints,
            distance = WorkoutSegment.calculatePolylineDistance(movedPoints),
            stepCount = 12
        )
        val splitSession = WorkoutSession(
            id = "session-1",
            startTimeMillis = 1_000L,
            endTimeMillis = null,
            segments = listOf(finalizedRun1, activeWalk1)
        )
        repository.upsertSession(splitSession)

        val reloadedSplit = repository.observeActiveSession().first()!!
        assertEquals(2, reloadedSplit.segments.size)
        assertEquals(retainedPoints, reloadedSplit.segments[0].points)
        assertEquals(30, reloadedSplit.segments[0].stepCount)
        assertEquals(movedPoints, reloadedSplit.segments[1].points)
        assertEquals(12, reloadedSplit.segments[1].stepCount)
    }

    @Test
    fun sortsCompletedWorkoutsReverseChronologicallyAndCascadesDelete() = runTest {
        val segOlder = WorkoutSegment(
            id = "seg-older",
            orderIndex = 0,
            type = SegmentType.RUNNING,
            sequenceNumberForType = 1,
            startTimeMillis = 1_000L,
            endTimeMillis = 20_000L,
            points = listOf(point(0.0, 1_000L), point(50.0, 20_000L)),
            distance = Distance.ofMeters(50.0)
        )
        val completed1 = WorkoutSession("session-1", 1_000L, 20_000L, listOf(segOlder))
        repository.upsertSession(completed1)
        assertNull(repository.getActiveSession())

        val segNewer = WorkoutSegment(
            id = "seg-newer",
            orderIndex = 0,
            type = SegmentType.RUNNING,
            sequenceNumberForType = 1,
            startTimeMillis = 50_000L,
            endTimeMillis = 80_000L,
            points = emptyList(),
            distance = Distance.ofMeters(150.0)
        )
        val completed2 = WorkoutSession("session-2", 50_000L, 80_000L, listOf(segNewer))
        repository.upsertSession(completed2)

        val history = repository.observeCompletedSessions().first()
        assertEquals(listOf("session-2", "session-1"), history.map { it.id })

        val detail1 = repository.getSessionById("session-1")
        assertNotNull(detail1)
        assertEquals(2, detail1!!.segments[0].points.size)

        repository.deleteSession("session-1")
        assertNull(repository.getSessionById("session-1"))
        val remainingIds = repository.observeCompletedSessions().first().map { it.id }
        assertEquals(listOf("session-2"), remainingIds)
    }
}
