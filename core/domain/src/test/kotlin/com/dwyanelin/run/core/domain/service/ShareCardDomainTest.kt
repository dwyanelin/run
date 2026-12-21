package com.dwyanelin.run.core.domain.service

import com.dwyanelin.run.core.domain.model.Distance
import com.dwyanelin.run.core.domain.model.GeoPoint
import com.dwyanelin.run.core.domain.model.NormalizedPoint
import com.dwyanelin.run.core.domain.model.NormalizedPolyline
import com.dwyanelin.run.core.domain.model.Pace
import com.dwyanelin.run.core.domain.model.SegmentType
import com.dwyanelin.run.core.domain.model.ShareCardAspectRatio
import com.dwyanelin.run.core.domain.model.ShareCardConfig
import com.dwyanelin.run.core.domain.model.ShareCardContent
import com.dwyanelin.run.core.domain.model.ShareCardMetrics
import com.dwyanelin.run.core.domain.model.ShareCardSplitItem
import com.dwyanelin.run.core.domain.model.ShareCardStyle
import com.dwyanelin.run.core.domain.model.WorkoutSegment
import com.dwyanelin.run.core.domain.model.WorkoutSession
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNotEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class ShareCardDomainTest {
    private fun geo(lat: Double, lon: Double, timeMillis: Long): GeoPoint =
        GeoPoint(lat, lon, 4.0f, null, timeMillis)

    @Test
    fun `share card config and geometry models enforce invariants and equality`() {
        assertEquals(2, ShareCardAspectRatio.entries.size)
        assertEquals(ShareCardAspectRatio.STORY_9_16, ShareCardAspectRatio.valueOf("STORY_9_16"))
        assertEquals(3, ShareCardStyle.entries.size)
        assertEquals(
            ShareCardStyle.TRANSPARENT_STICKER,
            ShareCardStyle.valueOf("TRANSPARENT_STICKER")
        )

        val singleDefault = ShareCardConfig.defaultFor(1)
        assertEquals(ShareCardAspectRatio.POST_4_5, singleDefault.aspectRatio)
        assertEquals(ShareCardStyle.PURE_ROUTE, singleDefault.style)
        assertFalse(singleDefault.showRunningSplits)

        val multiDefault = ShareCardConfig.defaultFor(2)
        assertTrue(multiDefault.showRunningSplits)

        val sameSingle = ShareCardConfig(
            ShareCardAspectRatio.POST_4_5,
            ShareCardStyle.PURE_ROUTE,
            false
        )
        assertEquals(singleDefault, singleDefault)
        assertEquals(singleDefault, sameSingle)
        assertNotEquals(singleDefault, multiDefault)
        assertNotEquals(
            singleDefault,
            ShareCardConfig(ShareCardAspectRatio.STORY_9_16, ShareCardStyle.PURE_ROUTE, false)
        )
        assertNotEquals(
            singleDefault,
            ShareCardConfig(ShareCardAspectRatio.POST_4_5, ShareCardStyle.DARK_MAP, false)
        )
        assertFalse(singleDefault.equals("config"))
        assertNotEquals(singleDefault.hashCode(), multiDefault.hashCode())

        assertThrows(IllegalArgumentException::class.java) { NormalizedPoint(Float.NaN, 0.5f) }
        assertThrows(IllegalArgumentException::class.java) {
            NormalizedPoint(Float.POSITIVE_INFINITY, 0.5f)
        }
        assertThrows(IllegalArgumentException::class.java) { NormalizedPoint(-0.1f, 0.5f) }
        assertThrows(IllegalArgumentException::class.java) { NormalizedPoint(1.1f, 0.5f) }
        assertThrows(IllegalArgumentException::class.java) { NormalizedPoint(0.5f, Float.NaN) }
        assertThrows(IllegalArgumentException::class.java) {
            NormalizedPoint(0.5f, Float.POSITIVE_INFINITY)
        }
        assertThrows(IllegalArgumentException::class.java) { NormalizedPoint(0.5f, -0.1f) }
        assertThrows(IllegalArgumentException::class.java) { NormalizedPoint(0.5f, 1.1f) }

        val np1 = NormalizedPoint(0.2f, 0.8f)
        assertEquals(np1, np1)
        assertEquals(np1, NormalizedPoint(0.2f, 0.8f))
        assertNotEquals(np1, NormalizedPoint(0.3f, 0.8f))
        assertNotEquals(np1, NormalizedPoint(0.2f, 0.7f))
        assertFalse(np1.equals("pt"))
        assertEquals(np1.hashCode(), NormalizedPoint(0.2f, 0.8f).hashCode())

        assertThrows(IllegalArgumentException::class.java) {
            NormalizedPolyline(" ", SegmentType.RUNNING, listOf(np1))
        }
        val pl1 = NormalizedPolyline("seg-1", SegmentType.RUNNING, listOf(np1))
        val plCopy = NormalizedPolyline("seg-1", SegmentType.RUNNING, listOf(np1))
        assertEquals(pl1, pl1)
        assertEquals(pl1, plCopy)
        assertNotEquals(pl1, NormalizedPolyline("seg-2", SegmentType.RUNNING, listOf(np1)))
        assertNotEquals(pl1, NormalizedPolyline("seg-1", SegmentType.WALKING, listOf(np1)))
        assertNotEquals(pl1, NormalizedPolyline("seg-1", SegmentType.RUNNING, emptyList()))
        assertFalse(pl1.equals("pl"))
        assertEquals(pl1.hashCode(), plCopy.hashCode())
    }

    @Test
    fun `share card metrics and split items enforce invariants and equality`() {
        val m1 = ShareCardMetrics("5'30\"", "5.00", "27:30", "4,850", "176 spm")
        val mNulls = ShareCardMetrics("5'30\"", "5.00", "27:30", null, null)
        assertEquals(m1, m1)
        assertEquals(m1, ShareCardMetrics("5'30\"", "5.00", "27:30", "4,850", "176 spm"))
        assertNotEquals(m1, ShareCardMetrics("6'00\"", "5.00", "27:30", "4,850", "176 spm"))
        assertNotEquals(m1, ShareCardMetrics("5'30\"", "6.00", "27:30", "4,850", "176 spm"))
        assertNotEquals(m1, ShareCardMetrics("5'30\"", "5.00", "28:00", "4,850", "176 spm"))
        assertNotEquals(m1, ShareCardMetrics("5'30\"", "5.00", "27:30", null, "176 spm"))
        assertNotEquals(m1, ShareCardMetrics("5'30\"", "5.00", "27:30", "4,850", null))
        assertFalse(m1.equals("metrics"))
        assertNotEquals(m1.hashCode(), mNulls.hashCode())

        assertThrows(IllegalArgumentException::class.java) {
            ShareCardSplitItem(0, "5'30\"", "1.00", "05:30")
        }
        val sp1 = ShareCardSplitItem(1, "5'30\"", "1.00", "05:30")
        assertEquals(sp1, sp1)
        assertEquals(sp1, ShareCardSplitItem(1, "5'30\"", "1.00", "05:30"))
        assertNotEquals(sp1, ShareCardSplitItem(2, "5'30\"", "1.00", "05:30"))
        assertNotEquals(sp1, ShareCardSplitItem(1, "5'20\"", "1.00", "05:30"))
        assertNotEquals(sp1, ShareCardSplitItem(1, "5'30\"", "2.00", "05:30"))
        assertNotEquals(sp1, ShareCardSplitItem(1, "5'30\"", "1.00", "06:00"))
        assertFalse(sp1.equals("split"))
        assertEquals(sp1.hashCode(), ShareCardSplitItem(1, "5'30\"", "1.00", "05:30").hashCode())
    }

    @Test
    fun `share card content enforces overflow invariant and structural equality`() {
        val m1 = ShareCardMetrics("5'30\"", "5.00", "27:30", "4,850", "176 spm")
        val mNulls = ShareCardMetrics("5'30\"", "5.00", "27:30", null, null)
        val sp1 = ShareCardSplitItem(1, "5'30\"", "1.00", "05:30")
        val pl1 = NormalizedPolyline(
            "seg-1",
            SegmentType.RUNNING,
            listOf(NormalizedPoint(0.2f, 0.8f))
        )
        fun content(
            ratio: ShareCardAspectRatio = ShareCardAspectRatio.POST_4_5,
            style: ShareCardStyle = ShareCardStyle.PURE_ROUTE,
            metrics: ShareCardMetrics = m1,
            polylines: List<NormalizedPolyline> = listOf(pl1),
            splits: List<ShareCardSplitItem> = listOf(sp1),
            overflow: Int = 0
        ): ShareCardContent = ShareCardContent(ratio, style, metrics, polylines, splits, overflow)

        assertThrows(IllegalArgumentException::class.java) { content(overflow = -1) }

        val c1 = content()
        val cCopy = content()
        assertEquals(c1, c1)
        assertEquals(c1, cCopy)
        assertNotEquals(c1, content(ratio = ShareCardAspectRatio.STORY_9_16))
        assertNotEquals(c1, content(style = ShareCardStyle.DARK_MAP))
        assertNotEquals(c1, content(metrics = mNulls))
        assertNotEquals(c1, content(polylines = emptyList()))
        assertNotEquals(c1, content(splits = emptyList()))
        assertNotEquals(c1, content(overflow = 2))
        assertFalse(c1.equals("content"))
        assertEquals(c1.hashCode(), cCopy.hashCode())
    }

    @Test
    fun `route normalizer handles empty single-point aspect-ratio projection and north-up flip`() {
        assertThrows(IllegalArgumentException::class.java) { RouteNormalizer(Float.NaN) }
        assertThrows(IllegalArgumentException::class.java) { RouteNormalizer(-0.05f) }
        assertThrows(IllegalArgumentException::class.java) { RouteNormalizer(0.45f) }

        val normalizer = RouteNormalizer()
        val emptySeg = WorkoutSegment(
            "e",
            0,
            SegmentType.RUNNING,
            1,
            1_000L,
            2_000L,
            emptyList(),
            Distance.ZERO
        )
        assertEquals(emptyList<NormalizedPolyline>(), normalizer.normalize(emptyList()))
        assertEquals(emptyList<NormalizedPolyline>(), normalizer.normalize(listOf(emptySeg)))

        val singlePointSeg = WorkoutSegment(
            "single",
            0,
            SegmentType.RUNNING,
            1,
            1_000L,
            2_000L,
            listOf(geo(25.0, 121.5, 1_000L), geo(25.0, 121.5, 2_000L)),
            Distance.ZERO
        )
        val singleNormalized = normalizer.normalize(listOf(singlePointSeg))
        assertEquals(1, singleNormalized.size)
        assertEquals(NormalizedPoint(0.5f, 0.5f), singleNormalized[0].points[0])

        val runSeg = WorkoutSegment(
            "run-1",
            0,
            SegmentType.RUNNING,
            1,
            1_000L,
            10_000L,
            listOf(geo(25.00, 121.50, 1_000L), geo(25.02, 121.505, 10_000L)),
            Distance.ofKilometers(2.0)
        )
        val walkSeg = WorkoutSegment(
            "walk-1",
            1,
            SegmentType.WALKING,
            1,
            10_000L,
            20_000L,
            listOf(geo(25.02, 121.505, 10_000L), geo(25.03, 121.50, 20_000L)),
            Distance.ofKilometers(1.0)
        )
        val normalized = normalizer.normalize(listOf(runSeg, walkSeg))
        assertEquals(2, normalized.size)
        assertEquals(SegmentType.RUNNING, normalized[0].type)
        assertEquals(SegmentType.WALKING, normalized[1].type)

        val southPoint = normalized[0].points.first()
        val northPoint = normalized[1].points.last()
        assertEquals(0.92f, southPoint.y, 0.001f)
        assertEquals(0.08f, northPoint.y, 0.001f)

        val wideSeg = WorkoutSegment(
            "wide",
            0,
            SegmentType.RUNNING,
            1,
            1_000L,
            10_000L,
            listOf(geo(89.99, 0.0, 1_000L), geo(89.99, 10.0, 10_000L)),
            Distance.ofKilometers(1.0)
        )
        val wideNorm = RouteNormalizer(0.1f).normalize(listOf(wideSeg))
        assertEquals(0.1f, wideNorm[0].points.first().x, 0.001f)
        assertEquals(0.9f, wideNorm[0].points.last().x, 0.001f)
        assertEquals(0.5f, wideNorm[0].points.first().y, 0.001f)
    }

    @Test
    fun `share card content builder handles legacy runs without steps or gps points`() {
        val builder = ShareCardContentBuilder()
        val legacySeg = WorkoutSegment(
            "legacy-1",
            0,
            SegmentType.RUNNING,
            1,
            1_000L,
            1_500L,
            emptyList(),
            Distance.ZERO,
            0
        )
        val legacySession = WorkoutSession("w-legacy", 1_000L, 1_500L, listOf(legacySeg))
        val legacyConfig = ShareCardConfig(
            ShareCardAspectRatio.POST_4_5,
            ShareCardStyle.PURE_ROUTE,
            true
        )
        val legacyCard = builder.build(
            session = legacySession,
            config = legacyConfig,
            currentTimeMillis = 1_500L
        )
        assertEquals(Pace.PLACEHOLDER, legacyCard.metrics.pureRunningPaceText)
        assertNull(legacyCard.metrics.totalStepsText)
        assertNull(legacyCard.metrics.runningCadenceText)
        assertTrue(legacyCard.polylines.isEmpty())
        assertEquals(1, legacyCard.visibleRunningSplits.size)
        assertEquals(Pace.PLACEHOLDER, legacyCard.visibleRunningSplits[0].paceText)
        assertEquals(0, legacyCard.overflowRunningSplitCount)
    }

    @Test
    fun `share card content builder builds metrics and caps running splits for pro intervals`() {
        val builder = ShareCardContentBuilder()
        val segments = mutableListOf<WorkoutSegment>()
        var t = 1_000L
        for (index in 1..8) {
            val start = t
            val end = t + 180_000L
            segments.add(
                WorkoutSegment(
                    id = "run-$index",
                    orderIndex = segments.size,
                    type = SegmentType.RUNNING,
                    sequenceNumberForType = index,
                    startTimeMillis = start,
                    endTimeMillis = end,
                    points = listOf(
                        geo(25.0 + index * 0.001, 121.5, start),
                        geo(25.0 + (index + 1) * 0.001, 121.501, end)
                    ),
                    distance = Distance.ofMeters(600.0),
                    stepCount = 540
                )
            )
            t = end
        }
        segments.add(
            WorkoutSegment(
                id = "walk-1",
                orderIndex = segments.size,
                type = SegmentType.WALKING,
                sequenceNumberForType = 1,
                startTimeMillis = t,
                endTimeMillis = t + 60_000L,
                points = listOf(geo(25.009, 121.501, t), geo(25.010, 121.501, t + 60_000L)),
                distance = Distance.ofMeters(100.0),
                stepCount = 100
            )
        )
        val intervalSession = WorkoutSession("w-pro", 1_000L, t + 60_000L, segments)

        val splitsConfig = ShareCardConfig(
            ShareCardAspectRatio.STORY_9_16,
            ShareCardStyle.DARK_MAP,
            true
        )
        val withSplits = builder.build(
            session = intervalSession,
            config = splitsConfig,
            currentTimeMillis = t + 60_000L
        )
        assertEquals(ShareCardAspectRatio.STORY_9_16, withSplits.aspectRatio)
        assertEquals(ShareCardStyle.DARK_MAP, withSplits.style)
        assertEquals("5'00\"", withSplits.metrics.pureRunningPaceText)
        assertEquals("4.90", withSplits.metrics.totalDistanceKmText)
        assertEquals("25:00", withSplits.metrics.totalDurationText)
        assertEquals("4,420", withSplits.metrics.totalStepsText)
        assertEquals("180 spm", withSplits.metrics.runningCadenceText)
        assertEquals(9, withSplits.polylines.size)
        assertEquals(6, withSplits.visibleRunningSplits.size)
        assertEquals(2, withSplits.overflowRunningSplitCount)
        assertEquals(1, withSplits.visibleRunningSplits[0].runningSequenceNumber)
        assertEquals("5'00\"", withSplits.visibleRunningSplits[0].paceText)

        val stickerConfig = ShareCardConfig(
            ShareCardAspectRatio.STORY_9_16,
            ShareCardStyle.TRANSPARENT_STICKER,
            false
        )
        val withoutSplits = builder.build(
            session = intervalSession,
            config = stickerConfig,
            currentTimeMillis = t + 60_000L
        )
        assertTrue(withoutSplits.visibleRunningSplits.isEmpty())
        assertEquals(0, withoutSplits.overflowRunningSplitCount)
    }
}
