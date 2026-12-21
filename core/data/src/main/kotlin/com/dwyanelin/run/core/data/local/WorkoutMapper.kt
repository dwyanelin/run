package com.dwyanelin.run.core.data.local

import com.dwyanelin.run.core.domain.model.Distance
import com.dwyanelin.run.core.domain.model.GeoPoint
import com.dwyanelin.run.core.domain.model.SegmentType
import com.dwyanelin.run.core.domain.model.WorkoutSegment
import com.dwyanelin.run.core.domain.model.WorkoutSession

internal object WorkoutMapper {
    data class FlattenedSessionEntities(
        val session: WorkoutSessionEntity,
        val segments: List<WorkoutSegmentEntity>,
        val points: List<TrackPointEntity>
    )

    fun toEntities(domain: WorkoutSession): FlattenedSessionEntities {
        val sessionEntity = WorkoutSessionEntity(
            id = domain.id,
            startTimeMillis = domain.startTimeMillis,
            endTimeMillis = domain.endTimeMillis
        )
        val segmentEntities = mutableListOf<WorkoutSegmentEntity>()
        val pointEntities = mutableListOf<TrackPointEntity>()

        for (segment in domain.segments) {
            segmentEntities.add(
                WorkoutSegmentEntity(
                    id = segment.id,
                    sessionId = domain.id,
                    orderIndex = segment.orderIndex,
                    type = segment.type.name,
                    sequenceNumberForType = segment.sequenceNumberForType,
                    startTimeMillis = segment.startTimeMillis,
                    endTimeMillis = segment.endTimeMillis,
                    distanceMeters = segment.distance.meters,
                    stepCount = segment.stepCount
                )
            )
            segment.points.forEachIndexed { index, point ->
                pointEntities.add(
                    TrackPointEntity(
                        segmentId = segment.id,
                        pointOrder = index,
                        latitude = point.latitude,
                        longitude = point.longitude,
                        accuracyMeters = point.accuracyMeters,
                        speedMps = point.speedMps,
                        timestampMillis = point.timestampMillis
                    )
                )
            }
        }
        return FlattenedSessionEntities(
            session = sessionEntity,
            segments = segmentEntities,
            points = pointEntities
        )
    }

    fun toDomainSummary(relation: SessionWithSegments): WorkoutSession {
        val orderedSegments = relation.segments
            .sortedBy { it.orderIndex }
            .map { seg ->
                WorkoutSegment(
                    id = seg.id,
                    orderIndex = seg.orderIndex,
                    type = parseSegmentType(seg.type),
                    sequenceNumberForType = seg.sequenceNumberForType,
                    startTimeMillis = seg.startTimeMillis,
                    endTimeMillis = seg.endTimeMillis,
                    points = emptyList(),
                    distance = Distance.ofMeters(seg.distanceMeters.coerceAtLeast(0.0)),
                    stepCount = seg.stepCount.coerceAtLeast(0)
                )
            }
        return WorkoutSession(
            id = relation.session.id,
            startTimeMillis = relation.session.startTimeMillis,
            endTimeMillis = relation.session.endTimeMillis,
            segments = orderedSegments
        )
    }

    fun toDomainFull(relation: SessionWithSegmentsAndPoints): WorkoutSession {
        val orderedSegments = relation.segments
            .sortedBy { it.segment.orderIndex }
            .map { segWithPoints ->
                val seg = segWithPoints.segment
                val domainPoints = segWithPoints.points
                    .sortedBy { it.pointOrder }
                    .map(::toDomainPoint)
                WorkoutSegment(
                    id = seg.id,
                    orderIndex = seg.orderIndex,
                    type = parseSegmentType(seg.type),
                    sequenceNumberForType = seg.sequenceNumberForType,
                    startTimeMillis = seg.startTimeMillis,
                    endTimeMillis = seg.endTimeMillis,
                    points = domainPoints,
                    distance = Distance.ofMeters(seg.distanceMeters.coerceAtLeast(0.0)),
                    stepCount = seg.stepCount.coerceAtLeast(0)
                )
            }
        return WorkoutSession(
            id = relation.session.id,
            startTimeMillis = relation.session.startTimeMillis,
            endTimeMillis = relation.session.endTimeMillis,
            segments = orderedSegments
        )
    }

    private fun toDomainPoint(entity: TrackPointEntity): GeoPoint = GeoPoint(
        latitude = entity.latitude,
        longitude = entity.longitude,
        accuracyMeters = entity.accuracyMeters,
        speedMps = entity.speedMps,
        timestampMillis = entity.timestampMillis
    )

    private fun parseSegmentType(value: String): SegmentType =
        SegmentType.entries.firstOrNull { it.name == value } ?: SegmentType.RUNNING
}
