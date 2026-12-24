package com.dwyanelin.run.feature.history

internal data class StoryLayoutPlan(
    val topStart: Float,
    val routeHeight: Float,
    val visibleSplitCount: Int,
    val overflowSplitCount: Int,
    val contentBottom: Float
)

internal object ShareCardLayout {
    const val STORY_HEIGHT_PX: Float = 1920f
    const val STORY_TOP_SAFE_PX: Float = 160f
    const val STORY_BOTTOM_SAFE_PX: Float = 200f
    const val STORY_SAFE_BOTTOM_LIMIT_PX: Float = STORY_HEIGHT_PX - STORY_BOTTOM_SAFE_PX
    const val STORY_SAFE_HEIGHT_PX: Float = STORY_SAFE_BOTTOM_LIMIT_PX - STORY_TOP_SAFE_PX

    const val HEADER_HEIGHT: Float = 38f
    const val HEADER_GAP: Float = 42f
    const val ROUTE_BOTTOM_GAP: Float = 54f
    const val HERO_PACE_SIZE: Float = 124f
    const val HERO_BASELINE_RATIO: Float = 0.9f
    const val HERO_LABEL_OFFSET: Float = 46f
    const val HERO_BOTTOM_GAP: Float = 48f
    const val KPI_TILE_HEIGHT: Float = 126f
    const val KPI_GAP: Float = 20f
    const val SPLITS_TOP_GAP: Float = 28f

    const val ROUTE_HEIGHT_STORY_NO_SPLITS: Float = 660f
    const val ROUTE_HEIGHT_STORY_SPLITS_ONE_KPI: Float = 530f
    const val ROUTE_HEIGHT_STORY_SPLITS_TWO_KPI: Float = 430f

    const val STORY_SPLIT_ROW_HEIGHT: Float = 72f
    const val STORY_SPLIT_ROW_GAP: Float = 12f
    const val STORY_OVERFLOW_PILL_HEIGHT: Float = 54f
    const val POST_MAX_SPLIT_SLOTS: Int = 6

    private const val HALF_DIVISOR: Float = 2f
    private const val TWO_KPI_ROWS: Int = 2

    fun resolvePostSplitCounts(
        availableSplitsCount: Int,
        domainOverflowCount: Int
    ): Pair<Int, Int> = when {
        availableSplitsCount <= 0 -> 0 to 0
        domainOverflowCount == 0 && availableSplitsCount <= POST_MAX_SPLIT_SLOTS ->
            availableSplitsCount to 0

        else -> {
            val visibleCount = minOf(availableSplitsCount, POST_MAX_SPLIT_SLOTS - 1)
            val totalOverflow = domainOverflowCount + (availableSplitsCount - visibleCount)
            visibleCount to totalOverflow
        }
    }

    fun computeStoryLayout(
        hasRoute: Boolean,
        kpiRowCount: Int,
        availableSplitsCount: Int,
        domainOverflowCount: Int
    ): StoryLayoutPlan {
        val hasSplits = availableSplitsCount > 0
        val routeHeight = when {
            !hasRoute -> 0f
            !hasSplits -> ROUTE_HEIGHT_STORY_NO_SPLITS
            kpiRowCount >= TWO_KPI_ROWS -> ROUTE_HEIGHT_STORY_SPLITS_TWO_KPI
            else -> ROUTE_HEIGHT_STORY_SPLITS_ONE_KPI
        }
        val baseHeight = computeBaseHeight(hasRoute, routeHeight, kpiRowCount)
        val remainingSafeHeight = (STORY_SAFE_HEIGHT_PX - baseHeight).coerceAtLeast(0f)

        val (visibleCount, overflowCount) = resolveStorySplitCounts(
            availableSplitsCount = availableSplitsCount,
            domainOverflowCount = domainOverflowCount,
            maxSplitsHeight = remainingSafeHeight
        )
        val splitsHeight = computeStorySplitsBlockHeight(
            visibleCount = visibleCount,
            hasOverflow = overflowCount > 0
        )
        val totalContentHeight = baseHeight + splitsHeight
        val centeredTop = STORY_TOP_SAFE_PX + (STORY_SAFE_HEIGHT_PX - totalContentHeight) /
            HALF_DIVISOR
        val topStart = maxOf(STORY_TOP_SAFE_PX, centeredTop)

        return StoryLayoutPlan(
            topStart = topStart,
            routeHeight = routeHeight,
            visibleSplitCount = visibleCount,
            overflowSplitCount = overflowCount,
            contentBottom = topStart + totalContentHeight
        )
    }

    internal fun computeStorySplitsBlockHeight(visibleCount: Int, hasOverflow: Boolean): Float {
        if (visibleCount <= 0 && !hasOverflow) return 0f
        val rowsHeight = if (visibleCount > 0) {
            visibleCount * STORY_SPLIT_ROW_HEIGHT + (visibleCount - 1) * STORY_SPLIT_ROW_GAP
        } else {
            0f
        }
        val overflowHeight = if (hasOverflow) {
            val topGap = if (visibleCount > 0) STORY_SPLIT_ROW_GAP else 0f
            topGap + STORY_OVERFLOW_PILL_HEIGHT
        } else {
            0f
        }
        return SPLITS_TOP_GAP + rowsHeight + overflowHeight
    }

    private fun computeBaseHeight(hasRoute: Boolean, routeHeight: Float, kpiRowCount: Int): Float {
        val headerBlock = HEADER_HEIGHT + HEADER_GAP
        val routeBlock = if (hasRoute) routeHeight + ROUTE_BOTTOM_GAP else 0f
        val heroBlock = HERO_PACE_SIZE * HERO_BASELINE_RATIO + HERO_LABEL_OFFSET + HERO_BOTTOM_GAP
        val kpiBlock = if (kpiRowCount > 0) {
            kpiRowCount * KPI_TILE_HEIGHT + (kpiRowCount - 1) * KPI_GAP
        } else {
            0f
        }
        return headerBlock + routeBlock + heroBlock + kpiBlock
    }

    private fun resolveStorySplitCounts(
        availableSplitsCount: Int,
        domainOverflowCount: Int,
        maxSplitsHeight: Float
    ): Pair<Int, Int> = when {
        availableSplitsCount <= 0 -> 0 to 0
        computeStorySplitsBlockHeight(
            visibleCount = availableSplitsCount,
            hasOverflow = domainOverflowCount > 0
        ) <= maxSplitsHeight -> availableSplitsCount to domainOverflowCount

        else -> {
            val bestVisible = (availableSplitsCount - 1 downTo 1).firstOrNull { candidate ->
                computeStorySplitsBlockHeight(
                    visibleCount = candidate,
                    hasOverflow = true
                ) <= maxSplitsHeight
            } ?: 0
            val totalOverflow = domainOverflowCount + (availableSplitsCount - bestVisible)
            bestVisible to totalOverflow
        }
    }
}
