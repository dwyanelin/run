package com.dwyanelin.run.core.data.location

import com.dwyanelin.run.core.domain.model.DetectionConfig
import com.dwyanelin.run.core.domain.model.GeoPoint
import com.dwyanelin.run.core.domain.model.GpsReadiness
import com.dwyanelin.run.core.domain.model.SegmentType
import com.dwyanelin.run.core.domain.model.WorkoutSession
import com.dwyanelin.run.core.domain.port.Clock
import com.dwyanelin.run.core.domain.port.DetectionConfigRepository
import com.dwyanelin.run.core.domain.port.IdGenerator
import com.dwyanelin.run.core.domain.port.LocationStream
import com.dwyanelin.run.core.domain.port.WorkoutRepository
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

@OptIn(ExperimentalCoroutinesApi::class)
class RunSessionCoordinatorTest {
    private class FakeLocationStream : LocationStream {
        var permissionGranted: Boolean = false
        var lastKnown: GeoPoint? = null
        val locations = MutableSharedFlow<GeoPoint>(extraBufferCapacity = 32)

        override fun hasLocationPermission(): Boolean = permissionGranted

        override suspend fun getLastKnownLocation(): GeoPoint? = lastKnown

        override fun observeLocations(): Flow<GeoPoint> = locations
    }

    private class FakeWorkoutRepository : WorkoutRepository {
        val sessions = MutableStateFlow<Map<String, WorkoutSession>>(emptyMap())
        var upsertCount: Int = 0

        override fun observeCompletedSessions(): Flow<List<WorkoutSession>> =
            sessions.map { map -> map.values.filter { !it.isActive } }

        override fun observeActiveSession(): Flow<WorkoutSession?> =
            sessions.map { map -> map.values.firstOrNull { it.isActive } }

        override suspend fun getActiveSession(): WorkoutSession? =
            sessions.value.values.firstOrNull { it.isActive }

        override suspend fun getSessionById(sessionId: String): WorkoutSession? =
            sessions.value[sessionId]

        override suspend fun upsertSession(session: WorkoutSession) {
            upsertCount += 1
            sessions.value = sessions.value + (session.id to session)
        }

        override suspend fun deleteSession(sessionId: String) {
            sessions.value = sessions.value - sessionId
        }
    }

    private class FakeConfigRepository : DetectionConfigRepository {
        private val state = MutableStateFlow(DetectionConfig.default())

        override fun observeConfig(): Flow<DetectionConfig> = state

        override suspend fun getConfig(): DetectionConfig = state.value

        override suspend fun updateConfig(config: DetectionConfig) {
            state.value = config
        }

        override suspend fun resetToDefault() {
            state.value = DetectionConfig.default()
        }
    }

    private class FakeServiceBridge : ForegroundServiceBridge {
        var startCount: Int = 0
        var stopCount: Int = 0

        override fun startForegroundTracking() {
            startCount += 1
        }

        override fun stopForegroundTracking() {
            stopCount += 1
        }
    }

    private fun point(northMeters: Double, timeMillis: Long): GeoPoint =
        GeoPoint(25.0 + (northMeters / 111_195.0), 121.5, 4.0f, null, timeMillis)

    @Test
    fun `manages permissions active workout checkpoints and process recovery`() = runTest {
        val dispatcher = StandardTestDispatcher(testScheduler)
        val appScope = TestScope(dispatcher)
        var nowMillis = 1_000L
        val clock = Clock { nowMillis }
        var idSeq = 0
        val idGen = IdGenerator {
            idSeq += 1
            "id-$idSeq"
        }

        val locationStream = FakeLocationStream()
        val workoutRepo = FakeWorkoutRepository()
        val configRepo = FakeConfigRepository()
        val bridge = FakeServiceBridge()

        val coordinator = RunSessionCoordinator(
            locationStream = locationStream,
            workoutRepository = workoutRepo,
            detectionConfigRepository = configRepo,
            serviceBridge = bridge,
            clock = clock,
            idGenerator = idGen,
            appScope = appScope
        )

        assertEquals(GpsReadiness.PERMISSION_REQUIRED, coordinator.snapshot.value.gpsReadiness)

        locationStream.permissionGranted = true
        locationStream.lastKnown = point(0.0, 1_000L)
        coordinator.onPermissionsChanged(true)
        appScope.runCurrent()
        assertEquals(GpsReadiness.READY, coordinator.snapshot.value.gpsReadiness)

        coordinator.startRun()
        appScope.runCurrent()
        assertEquals(1, bridge.startCount)
        assertNotNull(coordinator.snapshot.value.activeSession)

        // Emit 8s of running samples to trigger >= 5s checkpoint
        var dist = 0.0
        repeat(8) {
            nowMillis += 1_000L
            dist += 2.6
            locationStream.locations.emit(point(dist, nowMillis))
            appScope.advanceTimeBy(1_000L)
            appScope.runCurrent()
        }
        assertTrue(workoutRepo.upsertCount >= 2)
        assertEquals(
            SegmentType.RUNNING,
            coordinator.snapshot.value.liveMetrics?.currentMode
        )

        // Simulate crash recovery into a second coordinator before stopping
        val recoveredCoordinator = RunSessionCoordinator(
            locationStream = locationStream,
            workoutRepository = workoutRepo,
            detectionConfigRepository = configRepo,
            serviceBridge = bridge,
            clock = clock,
            idGenerator = idGen,
            appScope = appScope
        )
        recoveredCoordinator.recoverActiveSessionIfAny()
        appScope.runCurrent()
        assertNotNull(recoveredCoordinator.snapshot.value.activeSession)
        assertEquals(2, bridge.startCount)

        nowMillis += 1_000L
        val completedId = recoveredCoordinator.stopRun()
        assertNotNull(completedId)
        assertNull(recoveredCoordinator.snapshot.value.activeSession)
        assertEquals(1, bridge.stopCount)
        val savedCompleted = workoutRepo.getSessionById(completedId!!)
        assertNotNull(savedCompleted)
        assertTrue(!savedCompleted!!.isActive)

        // Stop active jobs on first coordinator cleanly as well
        coordinator.stopRun()
    }
}
