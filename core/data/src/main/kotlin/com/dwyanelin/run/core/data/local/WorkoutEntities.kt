package com.dwyanelin.run.core.data.local

import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import androidx.room.Relation

@Entity(
    tableName = "workout_sessions",
    indices = [
        Index(value = ["endTimeMillis"]),
        Index(value = ["startTimeMillis"])
    ]
)
public data class WorkoutSessionEntity(
    @PrimaryKey
    val id: String,
    val startTimeMillis: Long,
    val endTimeMillis: Long?
)

@Entity(
    tableName = "workout_segments",
    foreignKeys = [
        ForeignKey(
            entity = WorkoutSessionEntity::class,
            parentColumns = ["id"],
            childColumns = ["sessionId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [
        Index(value = ["sessionId"])
    ]
)
public data class WorkoutSegmentEntity(
    @PrimaryKey
    val id: String,
    val sessionId: String,
    val orderIndex: Int,
    val type: String,
    val sequenceNumberForType: Int,
    val startTimeMillis: Long,
    val endTimeMillis: Long?,
    val distanceMeters: Double,
    val stepCount: Int = 0
)

@Entity(
    tableName = "track_points",
    foreignKeys = [
        ForeignKey(
            entity = WorkoutSegmentEntity::class,
            parentColumns = ["id"],
            childColumns = ["segmentId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [
        Index(value = ["segmentId"])
    ]
)
public data class TrackPointEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0L,
    val segmentId: String,
    val pointOrder: Int,
    val latitude: Double,
    val longitude: Double,
    val accuracyMeters: Float,
    val speedMps: Float?,
    val timestampMillis: Long
)

public data class SegmentWithPoints(
    @Embedded
    val segment: WorkoutSegmentEntity,
    @Relation(
        parentColumn = "id",
        entityColumn = "segmentId"
    )
    val points: List<TrackPointEntity>
)

public data class SessionWithSegments(
    @Embedded
    val session: WorkoutSessionEntity,
    @Relation(
        parentColumn = "id",
        entityColumn = "sessionId"
    )
    val segments: List<WorkoutSegmentEntity>
)

public data class SessionWithSegmentsAndPoints(
    @Embedded
    val session: WorkoutSessionEntity,
    @Relation(
        entity = WorkoutSegmentEntity::class,
        parentColumn = "id",
        entityColumn = "sessionId"
    )
    val segments: List<SegmentWithPoints>
)
