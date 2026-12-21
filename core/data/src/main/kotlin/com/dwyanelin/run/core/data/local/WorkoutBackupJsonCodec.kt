package com.dwyanelin.run.core.data.local

import com.dwyanelin.run.core.domain.model.Distance
import com.dwyanelin.run.core.domain.model.GeoPoint
import com.dwyanelin.run.core.domain.model.SegmentType
import com.dwyanelin.run.core.domain.model.WorkoutSegment
import com.dwyanelin.run.core.domain.model.WorkoutSession
import com.dwyanelin.run.core.domain.service.WorkoutBackupMerger
import org.json.JSONArray
import org.json.JSONObject

internal object WorkoutBackupJsonCodec {
    private const val APP_IDENTIFIER = "PureRun"
    private const val JSON_INDENT_SPACES = 2

    private const val KEY_APP = "app"
    private const val KEY_SCHEMA_VERSION = "schemaVersion"
    private const val KEY_EXPORTED_AT_MILLIS = "exportedAtMillis"
    private const val KEY_WORKOUTS = "workouts"
    private const val KEY_ID = "id"
    private const val KEY_START_TIME_MILLIS = "startTimeMillis"
    private const val KEY_END_TIME_MILLIS = "endTimeMillis"
    private const val KEY_SEGMENTS = "segments"
    private const val KEY_ORDER_INDEX = "orderIndex"
    private const val KEY_TYPE = "type"
    private const val KEY_SEQUENCE_NUMBER = "sequenceNumberForType"
    private const val KEY_DISTANCE_METERS = "distanceMeters"
    private const val KEY_STEP_COUNT = "stepCount"
    private const val KEY_POINTS = "points"
    private const val KEY_LATITUDE = "latitude"
    private const val KEY_LONGITUDE = "longitude"
    private const val KEY_ACCURACY_METERS = "accuracyMeters"
    private const val KEY_SPEED_MPS = "speedMps"
    private const val KEY_TIMESTAMP_MILLIS = "timestampMillis"

    fun encode(workouts: List<WorkoutSession>, exportedAtMillis: Long): String {
        val workoutsArray = JSONArray()
        for (workout in workouts) {
            workoutsArray.put(encodeWorkout(workout))
        }
        val root = JSONObject().apply {
            put(KEY_APP, APP_IDENTIFIER)
            put(KEY_SCHEMA_VERSION, WorkoutBackupMerger.CURRENT_SCHEMA_VERSION)
            put(KEY_EXPORTED_AT_MILLIS, exportedAtMillis)
            put(KEY_WORKOUTS, workoutsArray)
        }
        return root.toString(JSON_INDENT_SPACES)
    }

    fun decode(rawJson: String): List<WorkoutSession> {
        val root = JSONObject(rawJson)
        val schemaVersion = root.getInt(KEY_SCHEMA_VERSION)
        require(schemaVersion == WorkoutBackupMerger.CURRENT_SCHEMA_VERSION) {
            "Unsupported backup schema version: $schemaVersion"
        }
        val workoutsArray = root.getJSONArray(KEY_WORKOUTS)
        val result = ArrayList<WorkoutSession>(workoutsArray.length())
        for (index in 0 until workoutsArray.length()) {
            result.add(decodeWorkout(workoutsArray.getJSONObject(index)))
        }
        return result
    }

    private fun encodeWorkout(workout: WorkoutSession): JSONObject {
        val segmentsArray = JSONArray()
        for (segment in workout.segments) {
            segmentsArray.put(encodeSegment(segment))
        }
        return JSONObject().apply {
            put(KEY_ID, workout.id)
            put(KEY_START_TIME_MILLIS, workout.startTimeMillis)
            put(KEY_END_TIME_MILLIS, workout.endTimeMillis ?: JSONObject.NULL)
            put(KEY_SEGMENTS, segmentsArray)
        }
    }

    private fun encodeSegment(segment: WorkoutSegment): JSONObject {
        val pointsArray = JSONArray()
        for (point in segment.points) {
            pointsArray.put(encodePoint(point))
        }
        return JSONObject().apply {
            put(KEY_ID, segment.id)
            put(KEY_ORDER_INDEX, segment.orderIndex)
            put(KEY_TYPE, segment.type.name)
            put(KEY_SEQUENCE_NUMBER, segment.sequenceNumberForType)
            put(KEY_START_TIME_MILLIS, segment.startTimeMillis)
            put(KEY_END_TIME_MILLIS, segment.endTimeMillis ?: JSONObject.NULL)
            put(KEY_DISTANCE_METERS, segment.distance.meters)
            put(KEY_STEP_COUNT, segment.stepCount)
            put(KEY_POINTS, pointsArray)
        }
    }

    private fun encodePoint(point: GeoPoint): JSONObject = JSONObject().apply {
        put(KEY_LATITUDE, point.latitude)
        put(KEY_LONGITUDE, point.longitude)
        put(KEY_ACCURACY_METERS, point.accuracyMeters.toDouble())
        put(KEY_SPEED_MPS, point.speedMps?.toDouble() ?: JSONObject.NULL)
        put(KEY_TIMESTAMP_MILLIS, point.timestampMillis)
    }

    private fun decodeWorkout(obj: JSONObject): WorkoutSession {
        val segmentsArray = obj.getJSONArray(KEY_SEGMENTS)
        val segments = ArrayList<WorkoutSegment>(segmentsArray.length())
        for (index in 0 until segmentsArray.length()) {
            segments.add(decodeSegment(segmentsArray.getJSONObject(index)))
        }
        return WorkoutSession(
            id = obj.getString(KEY_ID),
            startTimeMillis = obj.getLong(KEY_START_TIME_MILLIS),
            endTimeMillis = obj.optNullableLong(KEY_END_TIME_MILLIS),
            segments = segments
        )
    }

    private fun decodeSegment(obj: JSONObject): WorkoutSegment {
        val typeName = obj.getString(KEY_TYPE)
        val type = SegmentType.entries.firstOrNull { it.name == typeName }
            ?: throw IllegalArgumentException("Unknown segment type: $typeName")
        val pointsArray = obj.getJSONArray(KEY_POINTS)
        val points = ArrayList<GeoPoint>(pointsArray.length())
        for (index in 0 until pointsArray.length()) {
            points.add(decodePoint(pointsArray.getJSONObject(index)))
        }
        return WorkoutSegment(
            id = obj.getString(KEY_ID),
            orderIndex = obj.getInt(KEY_ORDER_INDEX),
            type = type,
            sequenceNumberForType = obj.getInt(KEY_SEQUENCE_NUMBER),
            startTimeMillis = obj.getLong(KEY_START_TIME_MILLIS),
            endTimeMillis = obj.optNullableLong(KEY_END_TIME_MILLIS),
            points = points,
            distance = Distance.ofMeters(obj.getDouble(KEY_DISTANCE_METERS)),
            stepCount = obj.optInt(KEY_STEP_COUNT, 0).coerceAtLeast(0)
        )
    }

    private fun decodePoint(obj: JSONObject): GeoPoint = GeoPoint(
        latitude = obj.getDouble(KEY_LATITUDE),
        longitude = obj.getDouble(KEY_LONGITUDE),
        accuracyMeters = obj.getDouble(KEY_ACCURACY_METERS).toFloat(),
        speedMps = obj.optNullableFloat(KEY_SPEED_MPS),
        timestampMillis = obj.getLong(KEY_TIMESTAMP_MILLIS)
    )

    private fun JSONObject.optNullableLong(key: String): Long? =
        if (!has(key) || isNull(key)) null else getLong(key)

    private fun JSONObject.optNullableFloat(key: String): Float? =
        if (!has(key) || isNull(key)) null else getDouble(key).toFloat()
}
