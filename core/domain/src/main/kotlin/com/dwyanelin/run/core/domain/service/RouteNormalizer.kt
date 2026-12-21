package com.dwyanelin.run.core.domain.service

import com.dwyanelin.run.core.domain.model.NormalizedPoint
import com.dwyanelin.run.core.domain.model.NormalizedPolyline
import com.dwyanelin.run.core.domain.model.WorkoutSegment
import kotlin.math.cos
import kotlin.math.max

public class RouteNormalizer(
    private val paddingFraction: Float
) {
    public constructor() : this(DEFAULT_PADDING_FRACTION)

    init {
        require(paddingFraction in 0.0f..MAX_PADDING_FRACTION) {
            "paddingFraction must be between 0.0 and $MAX_PADDING_FRACTION."
        }
    }

    public fun normalize(segments: List<WorkoutSegment>): List<NormalizedPolyline> {
        val nonEmptySegments = segments.filter { it.points.isNotEmpty() }
        if (nonEmptySegments.isEmpty()) {
            return emptyList()
        }

        val allPoints = nonEmptySegments.flatMap { it.points }
        val averageLatitudeRadians = Math.toRadians(allPoints.map { it.latitude }.average())
        val longitudeScale = max(MIN_COSINE_LATITUDE, cos(averageLatitudeRadians))

        var minX = Double.POSITIVE_INFINITY
        var maxX = Double.NEGATIVE_INFINITY
        var minY = Double.POSITIVE_INFINITY
        var maxY = Double.NEGATIVE_INFINITY

        for (point in allPoints) {
            val projectedX = point.longitude * longitudeScale
            val projectedY = point.latitude
            if (projectedX < minX) minX = projectedX
            if (projectedX > maxX) maxX = projectedX
            if (projectedY < minY) minY = projectedY
            if (projectedY > maxY) maxY = projectedY
        }

        val spanX = maxX - minX
        val spanY = maxY - minY
        val maxSpan = max(spanX, spanY)
        val drawableSpan = 1.0 - (HALF_DIVISOR * paddingFraction)

        return nonEmptySegments.map { segment ->
            val normalizedPoints = segment.points.map { point ->
                if (maxSpan == 0.0) {
                    NormalizedPoint(CENTER_COORDINATE, CENTER_COORDINATE)
                } else {
                    val projectedX = point.longitude * longitudeScale
                    val projectedY = point.latitude
                    val offsetX = (maxSpan - spanX) / HALF_DIVISOR
                    val offsetY = (maxSpan - spanY) / HALF_DIVISOR
                    val normX = ((projectedX - minX + offsetX) / maxSpan) * drawableSpan
                    val x = (paddingFraction + normX).toFloat().coerceIn(0.0f, 1.0f)
                    val normY = ((projectedY - minY + offsetY) / maxSpan) * drawableSpan
                    val y = (1.0 - (paddingFraction + normY)).toFloat().coerceIn(0.0f, 1.0f)
                    NormalizedPoint(x = x, y = y)
                }
            }
            NormalizedPolyline(
                segmentId = segment.id,
                type = segment.type,
                points = normalizedPoints
            )
        }
    }

    public companion object {
        public const val DEFAULT_PADDING_FRACTION: Float = 0.08f
        public const val MAX_PADDING_FRACTION: Float = 0.4f

        private const val MIN_COSINE_LATITUDE: Double = 0.01
        private const val CENTER_COORDINATE: Float = 0.5f
        private const val HALF_DIVISOR: Double = 2.0
    }
}
