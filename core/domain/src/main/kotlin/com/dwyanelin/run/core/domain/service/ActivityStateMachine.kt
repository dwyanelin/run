package com.dwyanelin.run.core.domain.service

import com.dwyanelin.run.core.domain.model.AudioCueEvent
import com.dwyanelin.run.core.domain.model.AutoLapOption
import com.dwyanelin.run.core.domain.model.DetectionConfig
import com.dwyanelin.run.core.domain.model.Distance
import com.dwyanelin.run.core.domain.model.GeoPoint
import com.dwyanelin.run.core.domain.model.LiveRunMetrics
import com.dwyanelin.run.core.domain.model.SegmentType
import com.dwyanelin.run.core.domain.model.StepDelta
import com.dwyanelin.run.core.domain.model.WorkoutSegment
import com.dwyanelin.run.core.domain.model.WorkoutSession
import com.dwyanelin.run.core.domain.port.Clock
import com.dwyanelin.run.core.domain.port.IdGenerator
import kotlin.math.max

public class ActivityStateMachine(
    private val clock: Clock,
    private val idGenerator: IdGenerator,
    private val gpsFilter: GpsFilter,
    private val paceCalculator: PaceCalculator,
    initialConfig: DetectionConfig
) {
    private val recentAcceptedPoints: MutableList<GeoPoint> = mutableListOf()
    private val recentStepDeltas: MutableList<StepDelta> = mutableListOf()
    private val pendingAudioCues: MutableList<AudioCueEvent> = mutableListOf()
    private var session: WorkoutSession? = null
    private var pendingTransitionStartMillis: Long? = null
    private var lastManualSplitMillis: Long? = null

    public var config: DetectionConfig = initialConfig
        private set

    public var autoLapOption: AutoLapOption = AutoLapOption.OFF
        private set

    public val currentSession: WorkoutSession?
        get() = session

    public fun updateConfig(newConfig: DetectionConfig) {
        config = newConfig
    }

    public fun updateAutoLapOption(option: AutoLapOption) {
        autoLapOption = option
    }

    public fun consumeAudioCueEvents(): List<AudioCueEvent> {
        val snapshot = pendingAudioCues.toList()
        pendingAudioCues.clear()
        return snapshot
    }

    public fun startSession(): WorkoutSession {
        val now = clock.currentTimeMillis()
        recentAcceptedPoints.clear()
        recentStepDeltas.clear()
        pendingAudioCues.clear()
        pendingTransitionStartMillis = null
        lastManualSplitMillis = null

        val initialSegment = WorkoutSegment(
            id = idGenerator.nextId(),
            orderIndex = 0,
            type = SegmentType.RUNNING,
            sequenceNumberForType = 1,
            startTimeMillis = now,
            endTimeMillis = null,
            points = emptyList(),
            distance = Distance.ZERO,
            stepCount = 0
        )
        val created = WorkoutSession(
            id = idGenerator.nextId(),
            startTimeMillis = now,
            endTimeMillis = null,
            segments = listOf(initialSegment)
        )
        session = created
        return created
    }

    public fun restoreSession(persistedSession: WorkoutSession, detectionConfig: DetectionConfig) {
        config = detectionConfig
        session = persistedSession
        pendingTransitionStartMillis = null
        recentAcceptedPoints.clear()
        recentStepDeltas.clear()
        pendingAudioCues.clear()
        lastManualSplitMillis = null

        val allPoints = mutableListOf<GeoPoint>()
        for (segment in persistedSession.segments) {
            for (point in segment.points) {
                val last = allPoints.lastOrNull()
                if (last == null || point.timestampMillis > last.timestampMillis) {
                    allPoints.add(point)
                }
            }
        }
        val latestTimestamp = allPoints.lastOrNull()?.timestampMillis
        if (latestTimestamp != null) {
            val cutoff = latestTimestamp - MAX_RETAINED_WINDOW_MILLIS
            recentAcceptedPoints.addAll(allPoints.filter { it.timestampMillis >= cutoff })
        }
    }

    public fun onLocationSample(sample: GeoPoint): WorkoutSession? {
        val active = session ?: return null
        val decision = gpsFilter.evaluate(sample, recentAcceptedPoints.lastOrNull())
        return if (!active.isActive || decision is GpsFilterDecision.Rejected) {
            active
        } else {
            processAcceptedSample(active, sample)
        }
    }

    public fun onStepDelta(delta: StepDelta): WorkoutSession? {
        val active = session ?: return null
        return if (!active.isActive || delta.deltaSteps == 0) {
            active
        } else {
            appendRecentStepDelta(delta)
            val updatedCurrent = active.currentSegment.addSteps(delta.deltaSteps)
            replaceCurrentSegment(active, updatedCurrent)
        }
    }

    public fun manualSplitToNextRunningSegment(): WorkoutSession? {
        val active = session ?: return null
        val now = clock.currentTimeMillis()
        val cooldownAnchor = lastManualSplitMillis ?: active.startTimeMillis
        return if (!active.isActive || now - cooldownAnchor < MANUAL_SPLIT_COOLDOWN_MILLIS) {
            active
        } else {
            executeManualSplitToRunning(active, now)
        }
    }

    private fun executeManualSplitToRunning(active: WorkoutSession, now: Long): WorkoutSession {
        val current = active.currentSegment
        val finalizedPrevious = current.finalizeWithPoints(
            retainedPoints = current.points,
            finalizedEndTimeMillis = now,
            finalizedStepCount = current.stepCount
        )
        val junctionPoint = current.points.lastOrNull()
        val nextPoints = if (junctionPoint != null) listOf(junctionPoint) else emptyList()
        val nextRunningSequence = active.segments.count { it.type == SegmentType.RUNNING } + 1

        val newSegment = WorkoutSegment(
            id = idGenerator.nextId(),
            orderIndex = current.orderIndex + 1,
            type = SegmentType.RUNNING,
            sequenceNumberForType = nextRunningSequence,
            startTimeMillis = now,
            endTimeMillis = null,
            points = nextPoints,
            distance = Distance.ZERO,
            stepCount = 0
        )

        pendingTransitionStartMillis = null
        recentStepDeltas.clear()
        recentAcceptedPoints.clear()
        if (junctionPoint != null) {
            recentAcceptedPoints.add(junctionPoint)
        }
        lastManualSplitMillis = now

        val updatedSession = WorkoutSession(
            id = active.id,
            startTimeMillis = active.startTimeMillis,
            endTimeMillis = active.endTimeMillis,
            segments = active.segments.dropLast(1) + finalizedPrevious + newSegment
        )
        if (current.type == SegmentType.RUNNING) {
            pendingAudioCues.add(
                AudioCueEvent.SegmentCompleted(
                    runningSegmentNumber = finalizedPrevious.sequenceNumberForType,
                    pace = finalizedPrevious.averagePace(now),
                    distance = finalizedPrevious.distance,
                    durationMillis = finalizedPrevious.durationMillis(now)
                )
            )
        } else {
            pendingAudioCues.add(
                AudioCueEvent.ModeTransition(
                    newMode = SegmentType.RUNNING,
                    segmentNumber = nextRunningSequence
                )
            )
        }
        session = updatedSession
        return updatedSession
    }

    private fun processAcceptedSample(active: WorkoutSession, sample: GeoPoint): WorkoutSession {
        appendRecentPoint(sample)
        val updatedCurrent = active.currentSegment.appendPoint(sample)
        if (recentAcceptedPoints.size < 2) {
            return replaceCurrentSegment(active, updatedCurrent)
        }

        val smoothingStart = sample.timestampMillis - gpsFilter.smoothingWindowMillis
        val smoothingWindow =
            recentAcceptedPoints.filter { it.timestampMillis >= smoothingStart }
        val smoothedSpeedKmh = gpsFilter.computeSmoothedSpeed(smoothingWindow).kilometersPerHour
        val desiredTarget = evaluateTargetState(updatedCurrent.type, smoothedSpeedKmh)
        val afterTransition = evaluateTransitionStep(
            active = active,
            updatedCurrent = updatedCurrent,
            sampleTimestampMillis = sample.timestampMillis,
            desiredTarget = desiredTarget
        )
        val lapTargetMeters = autoLapOption.distanceMeters
        val latestSegment = afterTransition.currentSegment
        return if (
            lapTargetMeters != null &&
            latestSegment.type == SegmentType.RUNNING &&
            latestSegment.distance.meters >= lapTargetMeters
        ) {
            executeAutoLapSplit(afterTransition, sample)
        } else {
            afterTransition
        }
    }

    private fun executeAutoLapSplit(active: WorkoutSession, sample: GeoPoint): WorkoutSession {
        val current = active.currentSegment
        val now = sample.timestampMillis
        val finalizedPrevious = current.finalizeWithPoints(
            retainedPoints = current.points,
            finalizedEndTimeMillis = now,
            finalizedStepCount = current.stepCount
        )
        val nextRunningSequence = active.segments.count { it.type == SegmentType.RUNNING } + 1
        val newSegment = WorkoutSegment(
            id = idGenerator.nextId(),
            orderIndex = current.orderIndex + 1,
            type = SegmentType.RUNNING,
            sequenceNumberForType = nextRunningSequence,
            startTimeMillis = now,
            endTimeMillis = null,
            points = listOf(sample),
            distance = Distance.ZERO,
            stepCount = 0
        )

        pendingTransitionStartMillis = null
        recentStepDeltas.clear()
        recentAcceptedPoints.clear()
        recentAcceptedPoints.add(sample)

        pendingAudioCues.add(
            AudioCueEvent.SegmentCompleted(
                runningSegmentNumber = finalizedPrevious.sequenceNumberForType,
                pace = finalizedPrevious.averagePace(now),
                distance = finalizedPrevious.distance,
                durationMillis = finalizedPrevious.durationMillis(now)
            )
        )

        val updatedSession = WorkoutSession(
            id = active.id,
            startTimeMillis = active.startTimeMillis,
            endTimeMillis = active.endTimeMillis,
            segments = active.segments.dropLast(1) + finalizedPrevious + newSegment
        )
        session = updatedSession
        return updatedSession
    }

    private fun evaluateTransitionStep(
        active: WorkoutSession,
        updatedCurrent: WorkoutSegment,
        sampleTimestampMillis: Long,
        desiredTarget: SegmentType?
    ): WorkoutSession {
        if (desiredTarget == null) {
            pendingTransitionStartMillis = null
            return replaceCurrentSegment(active, updatedCurrent)
        }
        val pendingStart = pendingTransitionStartMillis
        return when {
            pendingStart == null -> {
                pendingTransitionStartMillis = sampleTimestampMillis
                replaceCurrentSegment(active, updatedCurrent)
            }

            sampleTimestampMillis - pendingStart < config.debounceMillis ->
                replaceCurrentSegment(active, updatedCurrent)

            else ->
                applyRetroactiveSplit(
                    active = active,
                    updatedCurrent = updatedCurrent,
                    transitionStartMillis = pendingStart,
                    targetType = desiredTarget
                )
        }
    }

    public fun currentLiveMetrics(): LiveRunMetrics? =
        currentLiveMetrics(isStepTrackingAvailable = false)

    public fun currentLiveMetrics(isStepTrackingAvailable: Boolean): LiveRunMetrics? {
        val active = session ?: return null
        return paceCalculator.computeLiveMetrics(
            session = active,
            recentPoints = recentAcceptedPoints.toList(),
            currentTimeMillis = clock.currentTimeMillis(),
            isStepTrackingAvailable = isStepTrackingAvailable
        )
    }

    public fun finishSession(): WorkoutSession? {
        val active = session ?: return null
        pendingTransitionStartMillis = null
        recentStepDeltas.clear()
        val finalized = active.finalizeSession(clock.currentTimeMillis())
        session = finalized
        return finalized
    }

    private fun evaluateTargetState(
        currentType: SegmentType,
        smoothedSpeedKmh: Double
    ): SegmentType? = when (currentType) {
        SegmentType.RUNNING ->
            if (smoothedSpeedKmh < config.runToWalkThresholdKmh) {
                SegmentType.WALKING
            } else {
                null
            }

        SegmentType.WALKING ->
            if (smoothedSpeedKmh > config.walkToRunThresholdKmh) {
                SegmentType.RUNNING
            } else {
                null
            }
    }

    private fun applyRetroactiveSplit(
        active: WorkoutSession,
        updatedCurrent: WorkoutSegment,
        transitionStartMillis: Long,
        targetType: SegmentType
    ): WorkoutSession {
        val points = updatedCurrent.points
        val rawSplitIndex = points.indexOfFirst { it.timestampMillis >= transitionStartMillis }
        val splitIndex = max(0, rawSplitIndex)

        val retainedPoints: List<GeoPoint>
        val movedPoints: List<GeoPoint>
        val boundaryTimeMillis: Long

        if (splitIndex > 0) {
            val junctionPoint = points[splitIndex - 1]
            retainedPoints = points.subList(0, splitIndex)
            movedPoints = listOf(junctionPoint) + points.subList(splitIndex, points.size)
            boundaryTimeMillis = max(updatedCurrent.startTimeMillis, junctionPoint.timestampMillis)
        } else {
            retainedPoints = emptyList()
            movedPoints = points
            boundaryTimeMillis = updatedCurrent.startTimeMillis
        }

        val movedSteps = recentStepDeltas
            .filter { it.timestampMillis >= transitionStartMillis }
            .sumOf { it.deltaSteps }
        val retainedSteps = updatedCurrent.stepCount - movedSteps
        recentStepDeltas.removeAll { it.timestampMillis < transitionStartMillis }

        val finalizedPrevious = updatedCurrent.finalizeWithPoints(
            retainedPoints = retainedPoints,
            finalizedEndTimeMillis = boundaryTimeMillis,
            finalizedStepCount = retainedSteps
        )

        val nextSequenceForType = active.segments.count { it.type == targetType } + 1
        val newSegment = WorkoutSegment(
            id = idGenerator.nextId(),
            orderIndex = updatedCurrent.orderIndex + 1,
            type = targetType,
            sequenceNumberForType = nextSequenceForType,
            startTimeMillis = boundaryTimeMillis,
            endTimeMillis = null,
            points = movedPoints,
            distance = WorkoutSegment.calculatePolylineDistance(movedPoints),
            stepCount = movedSteps
        )

        pendingTransitionStartMillis = null
        pendingAudioCues.add(
            AudioCueEvent.ModeTransition(
                newMode = targetType,
                segmentNumber = nextSequenceForType
            )
        )
        val updatedSegments = active.segments.dropLast(1) + finalizedPrevious + newSegment
        val updatedSession = WorkoutSession(
            id = active.id,
            startTimeMillis = active.startTimeMillis,
            endTimeMillis = active.endTimeMillis,
            segments = updatedSegments
        )
        session = updatedSession
        return updatedSession
    }

    private fun replaceCurrentSegment(
        active: WorkoutSession,
        updatedCurrent: WorkoutSegment
    ): WorkoutSession {
        val updated = WorkoutSession(
            id = active.id,
            startTimeMillis = active.startTimeMillis,
            endTimeMillis = active.endTimeMillis,
            segments = active.segments.dropLast(1) + updatedCurrent
        )
        session = updated
        return updated
    }

    private fun appendRecentPoint(sample: GeoPoint) {
        recentAcceptedPoints.add(sample)
        val cutoff = sample.timestampMillis - MAX_RETAINED_WINDOW_MILLIS
        recentAcceptedPoints.removeAll { it.timestampMillis < cutoff }
    }

    private fun appendRecentStepDelta(delta: StepDelta) {
        recentStepDeltas.add(delta)
        val cutoff = delta.timestampMillis - MAX_RETAINED_WINDOW_MILLIS
        recentStepDeltas.removeAll { it.timestampMillis < cutoff }
    }

    public companion object {
        public const val MAX_RETAINED_WINDOW_MILLIS: Long = 15_000L
        public const val MANUAL_SPLIT_COOLDOWN_MILLIS: Long = 2_000L
    }
}
