package com.dwyanelin.run.core.data.location

import com.dwyanelin.run.core.domain.model.AudioCueConfig
import com.dwyanelin.run.core.domain.model.AudioCueEvent
import com.dwyanelin.run.core.domain.model.AutoLapOption
import com.dwyanelin.run.core.domain.model.DetectionConfig
import com.dwyanelin.run.core.domain.model.GeoPoint
import com.dwyanelin.run.core.domain.model.GpsReadiness
import com.dwyanelin.run.core.domain.model.RunAssistConfig
import com.dwyanelin.run.core.domain.model.SegmentType
import com.dwyanelin.run.core.domain.model.StepDelta
import com.dwyanelin.run.core.domain.model.WorkoutSession
import com.dwyanelin.run.core.domain.port.AudioCueSpeaker
import com.dwyanelin.run.core.domain.port.Clock
import com.dwyanelin.run.core.domain.port.DetectionConfigRepository
import com.dwyanelin.run.core.domain.port.IdGenerator
import com.dwyanelin.run.core.domain.port.LocationStream
import com.dwyanelin.run.core.domain.port.RunAssistConfigRepository
import com.dwyanelin.run.core.domain.port.StepStream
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
import org.junit.jupiter.api.Assertions.assertFalse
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

    private class FakeStepStream : StepStream {
        var permissionGranted: Boolean = true
        var sensorAvailable: Boolean = true
        val stepDeltas = MutableSharedFlow<StepDelta>(extraBufferCapacity = 32)

        override fun hasStepPermission(): Boolean = permissionGranted

        override fun isStepSensorAvailable(): Boolean = sensorAvailable

        override fun observeStepDeltas(): Flow<StepDelta> = stepDeltas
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

    private class FakeRunAssistConfigRepository(
        initial: RunAssistConfig = RunAssistConfig.default()
    ) : RunAssistConfigRepository {
        private val state = MutableStateFlow(initial)

        override fun observeConfig(): Flow<RunAssistConfig> = state

        override suspend fun getConfig(): RunAssistConfig = state.value

        override suspend fun updateConfig(config: RunAssistConfig) {
            state.value = config
        }
    }

    private class FakeAudioCueSpeaker : AudioCueSpeaker {
        override val isSamplePlaying: Flow<Boolean> = MutableStateFlow(false)
        val spokenEvents = mutableListOf<AudioCueEvent>()
        var sampleCount: Int = 0

        override fun speak(event: AudioCueEvent, config: AudioCueConfig) {
            spokenEvents.add(event)
        }

        override fun speakSample(config: AudioCueConfig) {
            sampleCount += 1
        }
    }

    private fun defaultAssist(): RunAssistCollaborator = RunAssistCollaborator(
        configRepository = FakeRunAssistConfigRepository(),
        audioCueSpeaker = FakeAudioCueSpeaker()
    )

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
    fun `manages permissions steps manual split checkpoints and process recovery`() = runTest {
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
        val stepStream = FakeStepStream()
        val workoutRepo = FakeWorkoutRepository()
        val configRepo = FakeConfigRepository()
        val bridge = FakeServiceBridge()
        val coordinator = RunSessionCoordinator(
            locationStream,
            stepStream,
            workoutRepo,
            configRepo,
            defaultAssist(),
            bridge,
            clock,
            idGen,
            appScope
        )

        assertEquals(GpsReadiness.PERMISSION_REQUIRED, coordinator.snapshot.value.gpsReadiness)
        assertFalse(coordinator.manualNextSegment())

        locationStream.permissionGranted = true
        locationStream.lastKnown = point(0.0, 1_000L)
        coordinator.onPermissionsChanged(true)
        appScope.runCurrent()
        assertEquals(GpsReadiness.READY, coordinator.snapshot.value.gpsReadiness)

        coordinator.startRun()
        appScope.runCurrent()
        assertEquals(1, bridge.startCount)
        assertEquals(0, coordinator.snapshot.value.liveMetrics?.totalSteps)

        var dist = 0.0
        repeat(8) {
            nowMillis += 1_000L
            dist += 2.6
            locationStream.locations.emit(point(dist, nowMillis))
            stepStream.stepDeltas.emit(StepDelta(3, nowMillis))
            appScope.advanceTimeBy(1_000L)
            appScope.runCurrent()
        }
        assertTrue(workoutRepo.upsertCount >= 2)
        assertEquals(24, coordinator.snapshot.value.liveMetrics?.totalSteps)
        assertEquals(SegmentType.RUNNING, coordinator.snapshot.value.liveMetrics?.currentMode)

        val upsertsBeforeManualSplit = workoutRepo.upsertCount
        assertTrue(coordinator.manualNextSegment())
        assertEquals(upsertsBeforeManualSplit + 1, workoutRepo.upsertCount)
        assertEquals(2, coordinator.snapshot.value.activeSession?.segments?.size)
        assertEquals(2, coordinator.snapshot.value.liveMetrics?.currentSegmentLabelNumber)
        assertFalse(coordinator.manualNextSegment())

        stepStream.permissionGranted = false
        val recovered = RunSessionCoordinator(
            locationStream,
            stepStream,
            workoutRepo,
            configRepo,
            defaultAssist(),
            bridge,
            clock,
            idGen,
            appScope
        )
        recovered.recoverActiveSessionIfAny()
        appScope.runCurrent()
        assertNotNull(recovered.snapshot.value.activeSession)
        assertNull(recovered.snapshot.value.liveMetrics?.totalSteps)
        assertEquals(2, bridge.startCount)

        nowMillis += 1_000L
        val completedId = recovered.stopRun()
        assertNotNull(completedId)
        assertNull(recovered.snapshot.value.activeSession)
        assertEquals(1, bridge.stopCount)
        assertEquals(24, workoutRepo.getSessionById(completedId!!)!!.totalSteps)

        coordinator.stopRun()
    }

    @Test
    fun `starts live step tracking mid-run when activity permission is granted after start`() =
        runTest {
            val dispatcher = StandardTestDispatcher(testScheduler)
            val appScope = TestScope(dispatcher)
            var nowMillis = 1_000L
            val clock = Clock { nowMillis }
            var idSeq = 0
            val idGen = IdGenerator {
                idSeq += 1
                "id-$idSeq"
            }

            val locationStream = FakeLocationStream().apply {
                permissionGranted = true
                lastKnown = point(0.0, 1_000L)
            }
            val stepStream = FakeStepStream().apply {
                permissionGranted = false
                sensorAvailable = true
            }
            val workoutRepo = FakeWorkoutRepository()
            val coordinator = RunSessionCoordinator(
                locationStream,
                stepStream,
                workoutRepo,
                FakeConfigRepository(),
                defaultAssist(),
                FakeServiceBridge(),
                clock,
                idGen,
                appScope
            )

            coordinator.startRun()
            appScope.runCurrent()
            // Degraded mode while ACTIVITY_RECOGNITION is denied
            assertNull(coordinator.snapshot.value.liveMetrics?.totalSteps)

            // User taps degraded "--" badge and grants ACTIVITY_RECOGNITION mid-run
            stepStream.permissionGranted = true
            coordinator.onPermissionsChanged(granted = true)
            appScope.runCurrent()
            assertEquals(0, coordinator.snapshot.value.liveMetrics?.totalSteps)

            nowMillis += 1_000L
            stepStream.stepDeltas.emit(StepDelta(12, nowMillis))
            appScope.runCurrent()
            assertEquals(12, coordinator.snapshot.value.liveMetrics?.totalSteps)

            coordinator.stopRun()
        }

    @Test
    fun `prefetches last known location on init when permission is already granted`() = runTest {
        val dispatcher = StandardTestDispatcher(testScheduler)
        val appScope = TestScope(dispatcher)
        val seedPoint = point(10.0, 2_000L)
        val locationStream = FakeLocationStream().apply {
            permissionGranted = true
            lastKnown = seedPoint
        }
        val coordinator = RunSessionCoordinator(
            locationStream = locationStream,
            stepStream = FakeStepStream(),
            workoutRepository = FakeWorkoutRepository(),
            detectionConfigRepository = FakeConfigRepository(),
            runAssist = defaultAssist(),
            serviceBridge = FakeServiceBridge(),
            clock = Clock { 2_000L },
            idGenerator = IdGenerator { "id-1" },
            appScope = appScope
        )

        appScope.runCurrent()

        assertEquals(GpsReadiness.READY, coordinator.snapshot.value.gpsReadiness)
        assertEquals(seedPoint, coordinator.snapshot.value.latestLocation)
    }

    @Test
    fun `dispatches audio cue and checkpoints immediately on distance auto-lap`() = runTest {
        val dispatcher = StandardTestDispatcher(testScheduler)
        val appScope = TestScope(dispatcher)
        var nowMillis = 10_000L
        var idSeq = 0
        val locationStream = FakeLocationStream().apply {
            permissionGranted = true
            lastKnown = point(0.0, nowMillis)
        }
        val workoutRepo = FakeWorkoutRepository()
        val speaker = FakeAudioCueSpeaker()
        val assistRepo = FakeRunAssistConfigRepository(
            RunAssistConfig(
                autoLapOption = AutoLapOption.METERS_400,
                audioCueConfig = AudioCueConfig(
                    enabled = true,
                    headsetOnly = true,
                    announceModeTransitions = true
                )
            )
        )
        val coordinator = RunSessionCoordinator(
            locationStream = locationStream,
            stepStream = FakeStepStream(),
            workoutRepository = workoutRepo,
            detectionConfigRepository = FakeConfigRepository(),
            runAssist = RunAssistCollaborator(assistRepo, speaker),
            serviceBridge = FakeServiceBridge(),
            clock = Clock { nowMillis },
            idGenerator = IdGenerator {
                idSeq += 1
                "id-$idSeq"
            },
            appScope = appScope
        )

        coordinator.startRun()
        appScope.runCurrent()

        var dist = 0.0
        locationStream.locations.emit(point(0.0, nowMillis))
        appScope.runCurrent()
        repeat(136) {
            nowMillis += 1_000L
            dist += 3.0
            locationStream.locations.emit(point(dist, nowMillis))
            appScope.runCurrent()
        }

        assertEquals(2, coordinator.snapshot.value.activeSession?.segments?.size)
        assertTrue(speaker.spokenEvents.any { it is AudioCueEvent.SegmentCompleted })
        coordinator.stopRun()
    }
}
