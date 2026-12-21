package com.dwyanelin.run.core.data.location

import com.dwyanelin.run.core.data.di.ApplicationScope
import com.dwyanelin.run.core.domain.model.ActiveRunSnapshot
import com.dwyanelin.run.core.domain.model.AudioCueEvent
import com.dwyanelin.run.core.domain.model.DetectionConfig
import com.dwyanelin.run.core.domain.model.GeoPoint
import com.dwyanelin.run.core.domain.model.GpsReadiness
import com.dwyanelin.run.core.domain.model.RunAssistConfig
import com.dwyanelin.run.core.domain.model.StepDelta
import com.dwyanelin.run.core.domain.model.WorkoutSession
import com.dwyanelin.run.core.domain.port.ActiveRunController
import com.dwyanelin.run.core.domain.port.Clock
import com.dwyanelin.run.core.domain.port.DetectionConfigRepository
import com.dwyanelin.run.core.domain.port.IdGenerator
import com.dwyanelin.run.core.domain.port.LocationStream
import com.dwyanelin.run.core.domain.port.StepStream
import com.dwyanelin.run.core.domain.port.WorkoutRepository
import com.dwyanelin.run.core.domain.service.ActivityStateMachine
import com.dwyanelin.run.core.domain.service.GpsFilter
import com.dwyanelin.run.core.domain.service.PaceCalculator
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

@Singleton
public class RunSessionCoordinator @Inject constructor(
    private val locationStream: LocationStream,
    private val stepStream: StepStream,
    private val workoutRepository: WorkoutRepository,
    private val detectionConfigRepository: DetectionConfigRepository,
    private val runAssist: RunAssistCollaborator,
    private val serviceBridge: ForegroundServiceBridge,
    private val clock: Clock,
    idGenerator: IdGenerator,
    @ApplicationScope private val appScope: CoroutineScope
) : ActiveRunController {
    private val mutex: Mutex = Mutex()
    private val stateMachine: ActivityStateMachine = ActivityStateMachine(
        clock = clock,
        idGenerator = idGenerator,
        gpsFilter = GpsFilter(),
        paceCalculator = PaceCalculator(),
        initialConfig = DetectionConfig.default()
    )

    private val mutableSnapshot: MutableStateFlow<ActiveRunSnapshot> = MutableStateFlow(
        ActiveRunSnapshot.idle(
            gpsReadiness = initialReadiness(),
            latestLocation = null
        )
    )
    override val snapshot: StateFlow<ActiveRunSnapshot> = mutableSnapshot.asStateFlow()

    private var locationJob: Job? = null
    private var stepJob: Job? = null
    private var tickerJob: Job? = null
    private var lastCheckpointMillis: Long = 0L
    private var activeAssistConfig: RunAssistConfig = RunAssistConfig.default()

    init {
        if (locationStream.hasLocationPermission()) {
            prefetchLastKnownLocation()
        }
    }

    override fun onPermissionsChanged(granted: Boolean) {
        if (!granted) {
            mutableSnapshot.value = ActiveRunSnapshot(
                gpsReadiness = GpsReadiness.PERMISSION_REQUIRED,
                latestLocation = mutableSnapshot.value.latestLocation,
                activeSession = mutableSnapshot.value.activeSession,
                liveMetrics = mutableSnapshot.value.liveMetrics
            )
            return
        }
        prefetchLastKnownLocation()
    }

    private fun prefetchLastKnownLocation() {
        appScope.launch {
            val lastKnown = locationStream.getLastKnownLocation()
            mutex.withLock {
                val current = mutableSnapshot.value
                val resolvedLocation = current.latestLocation ?: lastKnown
                if (stateMachine.currentSession?.isActive == true) {
                    ensureStepJobStartedLocked()
                    publishActiveStateLocked(latestPoint = resolvedLocation)
                } else {
                    val readiness = if (resolvedLocation != null) {
                        GpsReadiness.READY
                    } else {
                        GpsReadiness.SEARCHING
                    }
                    mutableSnapshot.value = ActiveRunSnapshot(
                        gpsReadiness = readiness,
                        latestLocation = resolvedLocation,
                        activeSession = current.activeSession,
                        liveMetrics = current.liveMetrics
                    )
                }
            }
        }
    }

    override suspend fun recoverActiveSessionIfAny() {
        mutex.withLock {
            if (stateMachine.currentSession?.isActive == true) {
                return
            }
            val persisted = workoutRepository.getActiveSession() ?: return
            val config = detectionConfigRepository.getConfig()
            val assistConfig = runAssist.configRepository.getConfig()
            activeAssistConfig = assistConfig
            stateMachine.updateAutoLapOption(assistConfig.autoLapOption)
            stateMachine.restoreSession(persisted, config)
            lastCheckpointMillis = clock.currentTimeMillis()
            val tailPoint = persisted.segments
                .asReversed()
                .firstNotNullOfOrNull { it.points.lastOrNull() }
            val resolvedTail = tailPoint ?: mutableSnapshot.value.latestLocation
            publishActiveStateLocked(latestPoint = resolvedTail)
            serviceBridge.startForegroundTracking()
            startTrackingJobsLocked()
        }
    }

    override suspend fun startRun() {
        mutex.withLock {
            if (stateMachine.currentSession?.isActive == true) {
                return
            }
            val config = detectionConfigRepository.getConfig()
            val assistConfig = runAssist.configRepository.getConfig()
            activeAssistConfig = assistConfig
            stateMachine.updateConfig(config)
            stateMachine.updateAutoLapOption(assistConfig.autoLapOption)
            val created = stateMachine.startSession()
            lastCheckpointMillis = clock.currentTimeMillis()
            workoutRepository.upsertSession(created)
            val seedLocation =
                mutableSnapshot.value.latestLocation ?: locationStream.getLastKnownLocation()
            publishActiveStateLocked(latestPoint = seedLocation)
            serviceBridge.startForegroundTracking()
            startTrackingJobsLocked()
        }
    }

    override suspend fun manualNextSegment(): Boolean {
        var checkpointCandidate: WorkoutSession? = null
        var emittedCues: List<AudioCueEvent> = emptyList()
        var audioConfig = activeAssistConfig.audioCueConfig
        mutex.withLock {
            val previousCount = stateMachine.currentSession?.segments?.size ?: 0
            val updated = stateMachine.manualSplitToNextRunningSegment()
            if (updated != null && updated.segments.size > previousCount) {
                publishActiveStateLocked(mutableSnapshot.value.latestLocation)
                lastCheckpointMillis = clock.currentTimeMillis()
                checkpointCandidate = updated
                emittedCues = stateMachine.consumeAudioCueEvents()
                audioConfig = activeAssistConfig.audioCueConfig
            }
        }
        val toSave = checkpointCandidate ?: return false
        workoutRepository.upsertSession(toSave)
        emittedCues.forEach { cue -> runAssist.audioCueSpeaker.speak(cue, audioConfig) }
        return true
    }

    override suspend fun stopRun(): String? = mutex.withLock {
        cancelTrackingJobsLocked()
        val current = stateMachine.currentSession
        if (current == null || !current.isActive) {
            serviceBridge.stopForegroundTracking()
            return@withLock null
        }
        val finalized = stateMachine.finishSession() ?: return@withLock null
        workoutRepository.upsertSession(finalized)
        serviceBridge.stopForegroundTracking()
        val lastLoc = mutableSnapshot.value.latestLocation
        val readiness = when {
            !locationStream.hasLocationPermission() -> GpsReadiness.PERMISSION_REQUIRED
            lastLoc != null -> GpsReadiness.READY
            else -> GpsReadiness.SEARCHING
        }
        mutableSnapshot.value = ActiveRunSnapshot.idle(
            gpsReadiness = readiness,
            latestLocation = lastLoc
        )
        finalized.id
    }

    private fun startTrackingJobsLocked() {
        cancelTrackingJobsLocked()
        locationJob = appScope.launch {
            locationStream.observeLocations().collect { sample ->
                handleIncomingLocation(sample)
            }
        }
        ensureStepJobStartedLocked()
        tickerJob = appScope.launch {
            while (isActive) {
                delay(TICKER_INTERVAL_MS)
                mutex.withLock {
                    if (stateMachine.currentSession?.isActive == true) {
                        publishActiveStateLocked(mutableSnapshot.value.latestLocation)
                    }
                }
            }
        }
    }

    private fun ensureStepJobStartedLocked() {
        val canTrackSteps = stepStream.isStepSensorAvailable() && stepStream.hasStepPermission()
        if (!canTrackSteps || stepJob?.isActive == true) {
            return
        }
        stepJob = appScope.launch {
            stepStream.observeStepDeltas().collect { delta ->
                handleIncomingStepDelta(delta)
            }
        }
    }

    private suspend fun handleIncomingLocation(sample: GeoPoint) {
        var checkpointCandidate: WorkoutSession? = null
        var emittedCues: List<AudioCueEvent> = emptyList()
        var audioConfig = activeAssistConfig.audioCueConfig
        mutex.withLock {
            val previousSegmentCount = stateMachine.currentSession?.segments?.size ?: 0
            val updated = stateMachine.onLocationSample(sample) ?: return
            publishActiveStateLocked(latestPoint = sample)
            emittedCues = stateMachine.consumeAudioCueEvents()
            audioConfig = activeAssistConfig.audioCueConfig
            val now = clock.currentTimeMillis()
            val segmentSplitOccurred = updated.segments.size != previousSegmentCount
            if (segmentSplitOccurred || now - lastCheckpointMillis >= CHECKPOINT_INTERVAL_MS) {
                lastCheckpointMillis = now
                checkpointCandidate = updated
            }
        }
        checkpointCandidate?.let { sessionToSave ->
            workoutRepository.upsertSession(sessionToSave)
        }
        emittedCues.forEach { cue -> runAssist.audioCueSpeaker.speak(cue, audioConfig) }
    }

    private suspend fun handleIncomingStepDelta(delta: StepDelta) {
        var checkpointCandidate: WorkoutSession? = null
        mutex.withLock {
            val updated = stateMachine.onStepDelta(delta) ?: return
            publishActiveStateLocked(latestPoint = mutableSnapshot.value.latestLocation)
            val now = clock.currentTimeMillis()
            if (now - lastCheckpointMillis >= CHECKPOINT_INTERVAL_MS) {
                lastCheckpointMillis = now
                checkpointCandidate = updated
            }
        }
        checkpointCandidate?.let { sessionToSave ->
            workoutRepository.upsertSession(sessionToSave)
        }
    }

    private fun publishActiveStateLocked(latestPoint: GeoPoint?) {
        val activeSession = stateMachine.currentSession
        val stepTrackingAvailable =
            stepStream.isStepSensorAvailable() && stepStream.hasStepPermission()
        val metrics = stateMachine.currentLiveMetrics(
            isStepTrackingAvailable = stepTrackingAvailable
        )
        val readiness = when {
            !locationStream.hasLocationPermission() -> GpsReadiness.PERMISSION_REQUIRED
            latestPoint != null -> GpsReadiness.READY
            else -> GpsReadiness.SEARCHING
        }
        mutableSnapshot.value = ActiveRunSnapshot(
            gpsReadiness = readiness,
            latestLocation = latestPoint,
            activeSession = activeSession,
            liveMetrics = metrics
        )
    }

    private fun cancelTrackingJobsLocked() {
        locationJob?.cancel()
        locationJob = null
        stepJob?.cancel()
        stepJob = null
        tickerJob?.cancel()
        tickerJob = null
    }

    private fun initialReadiness(): GpsReadiness = if (locationStream.hasLocationPermission()) {
        GpsReadiness.SEARCHING
    } else {
        GpsReadiness.PERMISSION_REQUIRED
    }

    public companion object {
        public const val CHECKPOINT_INTERVAL_MS: Long = 5_000L
        public const val TICKER_INTERVAL_MS: Long = 1_000L
    }
}
