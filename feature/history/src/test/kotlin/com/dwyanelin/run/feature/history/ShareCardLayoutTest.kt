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
    fun `fits 3 running split rows with 2 KPI rows cleanly inside 9_16 safe zone`() {
        val plan = ShareCardLayout.computeStoryLayout(
            hasRoute = true,
            kpiRowCount = 2,
            availableSplitsCount = 3,
            domainOverflowCount = 0
        )

        assertEquals(ShareCardLayout.ROUTE_HEIGHT_STORY_SPLITS_TWO_KPI, plan.routeHeight, 0.01f)
        assertEquals(3, plan.visibleSplitCount)
        assertEquals(0, plan.overflowSplitCount)
        assertTrue(plan.topStart >= ShareCardLayout.STORY_TOP_SAFE_PX)
        assertTrue(plan.contentBottom <= ShareCardLayout.STORY_SAFE_BOTTOM_LIMIT_PX)
    }

    @Test
    fun `caps 6 running splits on 2 KPI rows so bottom never enters 15 percent IG safe zone`() {
        val plan = ShareCardLayout.computeStoryLayout(
            hasRoute = true,
            kpiRowCount = 2,
            availableSplitsCount = 6,
            domainOverflowCount = 2
        )

        assertTrue(plan.visibleSplitCount in 1..4)
        assertEquals(2 + (6 - plan.visibleSplitCount), plan.overflowSplitCount)
        assertTrue(plan.topStart >= ShareCardLayout.STORY_TOP_SAFE_PX)
        assertTrue(plan.contentBottom <= ShareCardLayout.STORY_SAFE_BOTTOM_LIMIT_PX)
    }

    @Test
    fun `shows up to 5 running split rows on 1 KPI row within safe zone`() {
        val plan = ShareCardLayout.computeStoryLayout(
            hasRoute = true,
            kpiRowCount = 1,
            availableSplitsCount = 5,
            domainOverflowCount = 0
        )

        assertEquals(ShareCardLayout.ROUTE_HEIGHT_STORY_SPLITS_ONE_KPI, plan.routeHeight, 0.01f)
        assertEquals(5, plan.visibleSplitCount)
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
}
