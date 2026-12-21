package com.dwyanelin.run.feature.history

import android.graphics.Bitmap
import com.dwyanelin.run.core.domain.service.RouteNormalizer
import kotlin.math.max
import kotlin.math.min

internal data class FloatRect(
    val left: Float,
    val top: Float,
    val right: Float,
    val bottom: Float
) {
    val width: Float get() = right - left
    val height: Float get() = bottom - top
    val centerX: Float get() = (left + right) / HALF_DIVISOR
    val centerY: Float get() = (top + bottom) / HALF_DIVISOR

    private companion object {
        private const val HALF_DIVISOR = 2f
    }
}

internal data class MapSnapshotData(
    val bitmap: Bitmap,
    val routeBoundsPx: FloatRect?
)

internal object MapSnapshotTransform {
    private const val MIN_ROUTE_SPAN_PX = 1f
    private const val DOUBLE_MULTIPLIER = 2f

    fun computeTargetRouteMaxSpan(destWidth: Float, destHeight: Float, innerPadding: Float): Float {
        val innerWidth = (destWidth - DOUBLE_MULTIPLIER * innerPadding).coerceAtLeast(0f)
        val innerHeight = (destHeight - DOUBLE_MULTIPLIER * innerPadding).coerceAtLeast(0f)
        val side = min(innerWidth, innerHeight)
        val drawableFraction = 1f - DOUBLE_MULTIPLIER * RouteNormalizer.DEFAULT_PADDING_FRACTION
        return side * drawableFraction
    }

    fun computeAlignedBitmapRect(
        bitmapWidth: Int,
        bitmapHeight: Int,
        routeBoundsPx: FloatRect,
        destRect: FloatRect,
        innerPadding: Float
    ): FloatRect? {
        val srcMaxSpan = max(routeBoundsPx.width, routeBoundsPx.height)
        val targetMaxSpan = computeTargetRouteMaxSpan(
            destWidth = destRect.width,
            destHeight = destRect.height,
            innerPadding = innerPadding
        )
        if (srcMaxSpan < MIN_ROUTE_SPAN_PX || targetMaxSpan < MIN_ROUTE_SPAN_PX) {
            return null
        }

        val scale = targetMaxSpan / srcMaxSpan
        val left = destRect.centerX - routeBoundsPx.centerX * scale
        val top = destRect.centerY - routeBoundsPx.centerY * scale
        return FloatRect(
            left = left,
            top = top,
            right = left + bitmapWidth * scale,
            bottom = top + bitmapHeight * scale
        )
    }
}
