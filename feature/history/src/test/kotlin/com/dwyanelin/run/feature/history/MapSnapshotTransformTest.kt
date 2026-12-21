package com.dwyanelin.run.feature.history

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class MapSnapshotTransformTest {
    @Test
    fun `aligns tall north-south route in dark map to exact pure-route scale and center`() {
        val destRect = FloatRect(left = 72f, top = 152f, right = 1008f, bottom = 682f)
        val innerPadding = 36f
        val routeBounds = FloatRect(left = 470f, top = 170f, right = 610f, bottom = 610f)

        val aligned = MapSnapshotTransform.computeAlignedBitmapRect(
            bitmapWidth = 1080,
            bitmapHeight = 780,
            routeBoundsPx = routeBounds,
            destRect = destRect,
            innerPadding = innerPadding
        )
        assertNotNull(aligned)

        val scale = aligned!!.width / 1080f
        val renderedRouteHeight = routeBounds.height * scale
        val renderedRouteCenterX = aligned.left + routeBounds.centerX * scale
        val renderedRouteCenterY = aligned.top + routeBounds.centerY * scale
        val expectedMaxSpan = MapSnapshotTransform.computeTargetRouteMaxSpan(
            destWidth = destRect.width,
            destHeight = destRect.height,
            innerPadding = innerPadding
        )

        assertEquals(expectedMaxSpan, renderedRouteHeight, 0.01f)
        assertEquals(destRect.centerX, renderedRouteCenterX, 0.01f)
        assertEquals(destRect.centerY, renderedRouteCenterY, 0.01f)
        // Map snapshot covers the entire destination card frame cleanly
        assertTrue(aligned.top <= destRect.top)
        assertTrue(aligned.bottom >= destRect.bottom)
    }

    @Test
    fun `re-centers off-center wide route to exact target span and center`() {
        val destRect = FloatRect(left = 72f, top = 190f, right = 1008f, bottom = 850f)
        val innerPadding = 36f
        val offCenterRoute = FloatRect(left = 100f, top = 200f, right = 700f, bottom = 400f)

        val aligned = MapSnapshotTransform.computeAlignedBitmapRect(
            bitmapWidth = 1080,
            bitmapHeight = 780,
            routeBoundsPx = offCenterRoute,
            destRect = destRect,
            innerPadding = innerPadding
        )
        assertNotNull(aligned)

        val scale = aligned!!.width / 1080f
        val expectedMaxSpan = MapSnapshotTransform.computeTargetRouteMaxSpan(
            destWidth = destRect.width,
            destHeight = destRect.height,
            innerPadding = innerPadding
        )
        assertEquals(expectedMaxSpan, offCenterRoute.width * scale, 0.01f)
        assertEquals(destRect.centerX, aligned.left + offCenterRoute.centerX * scale, 0.01f)
        assertEquals(destRect.centerY, aligned.top + offCenterRoute.centerY * scale, 0.01f)
    }

    @Test
    fun `returns null for degenerate zero-span route bounds`() {
        val destRect = FloatRect(left = 72f, top = 152f, right = 1008f, bottom = 682f)
        val pointBounds = FloatRect(left = 540f, top = 390f, right = 540f, bottom = 390f)
        assertNull(
            MapSnapshotTransform.computeAlignedBitmapRect(
                bitmapWidth = 1080,
                bitmapHeight = 780,
                routeBoundsPx = pointBounds,
                destRect = destRect,
                innerPadding = 36f
            )
        )
    }
}
