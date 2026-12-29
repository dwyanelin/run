package com.dwyanelin.run.feature.history

import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import com.dwyanelin.run.core.domain.model.ShareCardContent
import com.dwyanelin.run.core.domain.model.ShareCardSplitItem

internal data class ShareCardSplitLabels(
    val chipFormatter: (Int, String) -> String,
    val rowTitleFormatter: (Int) -> String,
    val rowPaceFormatter: (String) -> String,
    val rowDistanceFormatter: (String) -> String,
    val overflowFormatter: (Int) -> String
)

internal object ShareCardSplitsRenderer {
    private const val CARD_WIDTH_PX = 1080f
    private const val HORIZONTAL_PADDING = 72f
    private const val HALF_DIVISOR = 2f

    private const val SHADOW_RADIUS = 10f
    private const val SHADOW_DY = 3f
    private const val TEXT_VERTICAL_CENTER_BIAS = 0.34f

    private const val CHIP_CORNER_RADIUS = 20f
    private const val SPLIT_CHIP_TEXT_SIZE = 26f
    private const val SPLIT_CHIP_ROW_HEIGHT = 60f
    private const val SPLIT_CHIP_COLUMNS = 3
    private const val SPLIT_CHIP_GAP = 16f

    private const val STORY_ROW_CORNER_RADIUS = 22f
    private const val STORY_ROW_INNER_PADDING = 28f
    private const val STORY_ROW_DOT_RADIUS = 8f
    private const val STORY_ROW_DOT_TEXT_GAP = 16f
    private const val STORY_ROW_TITLE_SIZE = 30f
    private const val STORY_ROW_PACE_SIZE = 30f
    private const val STORY_ROW_METRIC_SIZE = 28f
    private const val STORY_PACE_COL_RATIO = 0.56f
    private const val STORY_DISTANCE_COL_RATIO = 0.78f
    private const val STORY_OVERFLOW_PILL_WIDTH = 220f
    private const val STORY_OVERFLOW_TEXT_SIZE = 26f

    fun drawSplitsSection(
        canvas: Canvas,
        topY: Float,
        content: ShareCardContent,
        storyPlan: StoryLayoutPlan?,
        splitLabels: ShareCardSplitLabels,
        palette: ShareCardPalette
    ) {
        if (storyPlan != null) {
            if (storyPlan.visibleSplitCount > 0 || storyPlan.overflowSplitCount > 0) {
                drawStorySplitTable(
                    canvas = canvas,
                    topY = topY,
                    visibleSplits = content.visibleRunningSplits.take(storyPlan.visibleSplitCount),
                    overflowCount = storyPlan.overflowSplitCount,
                    splitLabels = splitLabels,
                    palette = palette
                )
            }
        } else if (content.visibleRunningSplits.isNotEmpty()) {
            drawPostSplitChips(
                canvas = canvas,
                topY = topY,
                content = content,
                splitLabels = splitLabels,
                palette = palette
            )
        }
    }

    fun drawPostSplitChips(
        canvas: Canvas,
        topY: Float,
        content: ShareCardContent,
        splitLabels: ShareCardSplitLabels,
        palette: ShareCardPalette
    ) {
        val (visibleCount, overflowCount) = ShareCardLayout.resolvePostSplitCounts(
            availableSplitsCount = content.visibleRunningSplits.size,
            domainOverflowCount = content.overflowRunningSplitCount
        )
        val chips = buildList {
            content.visibleRunningSplits.take(visibleCount).forEach { split ->
                add(splitLabels.chipFormatter(split.runningSequenceNumber, split.paceText) to false)
            }
            if (overflowCount > 0) {
                add(splitLabels.overflowFormatter(overflowCount) to true)
            }
        }
        val availableWidth = CARD_WIDTH_PX - HORIZONTAL_PADDING * HALF_DIVISOR
        val chipWidth = (availableWidth - SPLIT_CHIP_GAP * (SPLIT_CHIP_COLUMNS - 1)) /
            SPLIT_CHIP_COLUMNS
        val chipBgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = palette.surface }
        val chipTextPaint = createTextPaint(
            size = SPLIT_CHIP_TEXT_SIZE,
            color = palette.textPrimary,
            bold = true,
            palette = palette
        ).apply {
            textAlign = Paint.Align.CENTER
        }
        val overflowTextPaint = createTextPaint(
            size = SPLIT_CHIP_TEXT_SIZE,
            color = palette.textSecondary,
            bold = true,
            palette = palette
        ).apply {
            textAlign = Paint.Align.CENTER
        }

        chips.forEachIndexed { index, (text, isOverflow) ->
            val row = index / SPLIT_CHIP_COLUMNS
            val col = index % SPLIT_CHIP_COLUMNS
            val left = HORIZONTAL_PADDING + col * (chipWidth + SPLIT_CHIP_GAP)
            val top = topY + row * (SPLIT_CHIP_ROW_HEIGHT + SPLIT_CHIP_GAP)
            val rect = RectF(left, top, left + chipWidth, top + SPLIT_CHIP_ROW_HEIGHT)
            if (!palette.isTransparent) {
                canvas.drawRoundRect(rect, CHIP_CORNER_RADIUS, CHIP_CORNER_RADIUS, chipBgPaint)
            }
            val baseline = rect.centerY() + SPLIT_CHIP_TEXT_SIZE * TEXT_VERTICAL_CENTER_BIAS
            canvas.drawText(
                text,
                rect.centerX(),
                baseline,
                if (isOverflow) overflowTextPaint else chipTextPaint
            )
        }
    }

    private class StorySplitPaints(
        val rowBg: Paint,
        val dot: Paint,
        val title: Paint,
        val pace: Paint,
        val distance: Paint,
        val duration: Paint
    )

    fun drawStorySplitTable(
        canvas: Canvas,
        topY: Float,
        visibleSplits: List<ShareCardSplitItem>,
        overflowCount: Int,
        splitLabels: ShareCardSplitLabels,
        palette: ShareCardPalette
    ) {
        val paints = createStorySplitPaints(palette)
        var currentY = topY
        for (split in visibleSplits) {
            drawStorySplitRow(
                canvas = canvas,
                topY = currentY,
                split = split,
                splitLabels = splitLabels,
                paints = paints,
                isTransparent = palette.isTransparent
            )
            currentY += ShareCardLayout.STORY_SPLIT_ROW_HEIGHT + ShareCardLayout.STORY_SPLIT_ROW_GAP
        }
        if (overflowCount > 0) {
            drawOverflowPill(
                canvas = canvas,
                topY = currentY,
                text = splitLabels.overflowFormatter(overflowCount),
                palette = palette
            )
        }
    }

    private fun createStorySplitPaints(palette: ShareCardPalette): StorySplitPaints =
        StorySplitPaints(
            rowBg = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = palette.surfaceContainer },
            dot = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = palette.running
                if (palette.isTransparent) {
                    setShadowLayer(SHADOW_RADIUS, 0f, SHADOW_DY, palette.shadow)
                }
            },
            title = createTextPaint(
                size = STORY_ROW_TITLE_SIZE,
                color = palette.textPrimary,
                bold = true,
                palette = palette
            ),
            pace = createTextPaint(
                size = STORY_ROW_PACE_SIZE,
                color = palette.running,
                bold = true,
                palette = palette
            ).apply { textAlign = Paint.Align.RIGHT },
            distance = createTextPaint(
                size = STORY_ROW_METRIC_SIZE,
                color = palette.textPrimary,
                bold = true,
                palette = palette
            ).apply { textAlign = Paint.Align.RIGHT },
            duration = createTextPaint(
                size = STORY_ROW_METRIC_SIZE,
                color = palette.textSecondary,
                bold = false,
                palette = palette
            ).apply { textAlign = Paint.Align.RIGHT }
        )

    private fun drawStorySplitRow(
        canvas: Canvas,
        topY: Float,
        split: ShareCardSplitItem,
        splitLabels: ShareCardSplitLabels,
        paints: StorySplitPaints,
        isTransparent: Boolean
    ) {
        val rowWidth = CARD_WIDTH_PX - HORIZONTAL_PADDING * HALF_DIVISOR
        val rect = RectF(
            HORIZONTAL_PADDING,
            topY,
            CARD_WIDTH_PX - HORIZONTAL_PADDING,
            topY + ShareCardLayout.STORY_SPLIT_ROW_HEIGHT
        )
        if (!isTransparent) {
            canvas.drawRoundRect(
                rect,
                STORY_ROW_CORNER_RADIUS,
                STORY_ROW_CORNER_RADIUS,
                paints.rowBg
            )
        }
        val dotCenterX = rect.left + STORY_ROW_INNER_PADDING + STORY_ROW_DOT_RADIUS
        canvas.drawCircle(dotCenterX, rect.centerY(), STORY_ROW_DOT_RADIUS, paints.dot)

        val titleX = dotCenterX + STORY_ROW_DOT_RADIUS + STORY_ROW_DOT_TEXT_GAP
        val titleBaseline = rect.centerY() + STORY_ROW_TITLE_SIZE * TEXT_VERTICAL_CENTER_BIAS
        val metricBaseline = rect.centerY() + STORY_ROW_METRIC_SIZE * TEXT_VERTICAL_CENTER_BIAS
        val paceRightX = HORIZONTAL_PADDING + rowWidth * STORY_PACE_COL_RATIO
        val distanceRightX = HORIZONTAL_PADDING + rowWidth * STORY_DISTANCE_COL_RATIO
        val durationRightX = CARD_WIDTH_PX - HORIZONTAL_PADDING - STORY_ROW_INNER_PADDING

        canvas.drawText(
            splitLabels.rowTitleFormatter(split.runningSequenceNumber),
            titleX,
            titleBaseline,
            paints.title
        )
        canvas.drawText(
            splitLabels.rowPaceFormatter(split.paceText),
            paceRightX,
            titleBaseline,
            paints.pace
        )
        canvas.drawText(
            splitLabels.rowDistanceFormatter(split.distanceKmText),
            distanceRightX,
            metricBaseline,
            paints.distance
        )
        canvas.drawText(split.durationText, durationRightX, metricBaseline, paints.duration)
    }

    private fun drawOverflowPill(
        canvas: Canvas,
        topY: Float,
        text: String,
        palette: ShareCardPalette
    ) {
        val left = (CARD_WIDTH_PX - STORY_OVERFLOW_PILL_WIDTH) / HALF_DIVISOR
        val rect = RectF(
            left,
            topY,
            left + STORY_OVERFLOW_PILL_WIDTH,
            topY + ShareCardLayout.STORY_OVERFLOW_PILL_HEIGHT
        )
        if (!palette.isTransparent) {
            val pillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = palette.surfaceContainer }
            canvas.drawRoundRect(rect, CHIP_CORNER_RADIUS, CHIP_CORNER_RADIUS, pillPaint)
        }
        val textPaint = createTextPaint(
            size = STORY_OVERFLOW_TEXT_SIZE,
            color = palette.textSecondary,
            bold = true,
            palette = palette
        ).apply { textAlign = Paint.Align.CENTER }
        val baseline = rect.centerY() + STORY_OVERFLOW_TEXT_SIZE * TEXT_VERTICAL_CENTER_BIAS
        canvas.drawText(text, rect.centerX(), baseline, textPaint)
    }

    private fun createTextPaint(
        size: Float,
        color: Int,
        bold: Boolean,
        palette: ShareCardPalette
    ): Paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textSize = size
        this.color = color
        typeface = if (bold) Typeface.DEFAULT_BOLD else Typeface.DEFAULT
        fontFeatureSettings = "tnum"
        if (palette.isTransparent) {
            setShadowLayer(SHADOW_RADIUS, 0f, SHADOW_DY, palette.shadow)
        }
    }
}
