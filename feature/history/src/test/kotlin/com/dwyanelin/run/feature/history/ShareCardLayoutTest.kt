package com.dwyanelin.run.feature.history

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class ShareCardLayoutTest {
    @Test
    fun `vertically centers 9_16 story card inside IG safe zone when splits are off`() {
        val plan = ShareCardLayout.computeStoryLayout(
            hasRoute = true,
            kpiRowCount = 1,
            availableSplitsCount = 0,
            domainOverflowCount = 0
        )

        val safeMidpoint = (
            ShareCardLayout.STORY_TOP_SAFE_PX + ShareCardLayout.STORY_SAFE_BOTTOM_LIMIT_PX
            ) / 2f
        val contentMidpoint = (plan.topStart + plan.contentBottom) / 2f

        assertEquals(ShareCardLayout.ROUTE_HEIGHT_STORY_NO_SPLITS, plan.routeHeight, 0.01f)
        assertEquals(0, plan.visibleSplitCount)
        assertEquals(0, plan.overflowSplitCount)
        assertEquals(safeMidpoint, contentMidpoint, 0.01f)
        assertTrue(plan.topStart >= ShareCardLayout.STORY_TOP_SAFE_PX)
        assertTrue(plan.contentBottom <= ShareCardLayout.STORY_SAFE_BOTTOM_LIMIT_PX)
    }

    @Test
    fun `fits 5 running split rows with 2 KPI rows cleanly inside calibrated 9_16 safe zone`() {
        val plan = ShareCardLayout.computeStoryLayout(
            hasRoute = true,
            kpiRowCount = 2,
            availableSplitsCount = 5,
            domainOverflowCount = 0
        )

        assertEquals(ShareCardLayout.ROUTE_HEIGHT_STORY_SPLITS_TWO_KPI, plan.routeHeight, 0.01f)
        assertEquals(5, plan.visibleSplitCount)
        assertEquals(0, plan.overflowSplitCount)
        assertTrue(plan.topStart >= ShareCardLayout.STORY_TOP_SAFE_PX)
        assertTrue(plan.contentBottom <= ShareCardLayout.STORY_SAFE_BOTTOM_LIMIT_PX)
    }

    @Test
    fun `caps overflowing splits on 2 KPI rows to 5 rows plus overflow pill within safe zone`() {
        val plan = ShareCardLayout.computeStoryLayout(
            hasRoute = true,
            kpiRowCount = 2,
            availableSplitsCount = 6,
            domainOverflowCount = 8
        )

        assertEquals(5, plan.visibleSplitCount)
        assertEquals(9, plan.overflowSplitCount)
        assertTrue(plan.topStart >= ShareCardLayout.STORY_TOP_SAFE_PX)
        assertTrue(plan.contentBottom <= ShareCardLayout.STORY_SAFE_BOTTOM_LIMIT_PX)
    }

    @Test
    fun `shows all 6 running split rows on 1 KPI row within calibrated safe zone`() {
        val plan = ShareCardLayout.computeStoryLayout(
            hasRoute = true,
            kpiRowCount = 1,
            availableSplitsCount = 6,
            domainOverflowCount = 0
        )

        assertEquals(ShareCardLayout.ROUTE_HEIGHT_STORY_SPLITS_ONE_KPI, plan.routeHeight, 0.01f)
        assertEquals(6, plan.visibleSplitCount)
        assertEquals(0, plan.overflowSplitCount)
        assertTrue(plan.topStart >= ShareCardLayout.STORY_TOP_SAFE_PX)
        assertTrue(plan.contentBottom <= ShareCardLayout.STORY_SAFE_BOTTOM_LIMIT_PX)
    }

    @Test
    fun `vertically centers no-route story workout cleanly inside safe zone`() {
        val plan = ShareCardLayout.computeStoryLayout(
            hasRoute = false,
            kpiRowCount = 1,
            availableSplitsCount = 2,
            domainOverflowCount = 0
        )

        val safeMidpoint = (
            ShareCardLayout.STORY_TOP_SAFE_PX + ShareCardLayout.STORY_SAFE_BOTTOM_LIMIT_PX
            ) / 2f
        val contentMidpoint = (plan.topStart + plan.contentBottom) / 2f

        assertEquals(0f, plan.routeHeight, 0.01f)
        assertEquals(2, plan.visibleSplitCount)
        assertEquals(safeMidpoint, contentMidpoint, 0.01f)
        assertTrue(plan.contentBottom <= ShareCardLayout.STORY_SAFE_BOTTOM_LIMIT_PX)
    }

    @Test
    fun `caps 4_5 post split grid to 6 slots placing overflow badge in the 6th slot`() {
        assertEquals(0 to 0, ShareCardLayout.resolvePostSplitCounts(0, 0))
        assertEquals(3 to 0, ShareCardLayout.resolvePostSplitCounts(3, 0))
        assertEquals(6 to 0, ShareCardLayout.resolvePostSplitCounts(6, 0))
        // 7 total splits -> 5 visible splits + "+2" in slot 6 (2 full rows, symmetric 72px margin)
        assertEquals(5 to 2, ShareCardLayout.resolvePostSplitCounts(6, 1))
        // 14 total splits -> 5 visible splits + "+9" in slot 6
        assertEquals(5 to 9, ShareCardLayout.resolvePostSplitCounts(6, 8))
    }
}
