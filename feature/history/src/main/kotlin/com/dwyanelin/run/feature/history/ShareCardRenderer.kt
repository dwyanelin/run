package com.dwyanelin.run.feature.history

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import androidx.core.graphics.createBitmap
import androidx.core.graphics.withClip
import com.dwyanelin.run.core.domain.model.NormalizedPolyline
import com.dwyanelin.run.core.domain.model.SegmentType
import com.dwyanelin.run.core.domain.model.ShareCardAspectRatio
import com.dwyanelin.run.core.domain.model.ShareCardContent
import com.dwyanelin.run.core.domain.model.ShareCardStyle
import kotlin.math.min

internal data class ShareCardLabels(
    val brandTitle: String,
    val paceLabel: String,
    val distanceLabel: String,
    val durationLabel: String,
    val stepsLabel: String,
    val cadenceLabel: String,
    val splits: ShareCardSplitLabels
)

internal object ShareCardRenderer {
    private const val CARD_WIDTH_PX = 1080
    private const val POST_HEIGHT_PX = 1350
    private const val STORY_HEIGHT_PX = 1920
    private const val HORIZONTAL_PADDING = 72f
    private const val HEADER_TOP_POST = 72f
    private const val CARD_CORNER_RADIUS = 40f
    private const val TILE_CORNER_RADIUS = 28f

    private const val BRAND_TEXT_SIZE = 38f
    private const val DATE_TEXT_SIZE = 28f
    private const val HERO_PACE_SIZE = 124f
    private const val HERO_UNIT_SIZE = 38f
    private const val HERO_LABEL_SIZE = 28f
    private const val KPI_VALUE_SIZE = 46f
    private const val KPI_LABEL_SIZE = 24f
    private const val ROUTE_STROKE_WIDTH = 12f
    private const val SHADOW_RADIUS = 10f
    private const val SHADOW_DY = 3f
    private const val BORDER_STROKE_WIDTH = 2f
    private const val HALF_DIVISOR = 2f
    private const val ROUTE_HEIGHT_POST_COMPACT = 430f
    private const val ROUTE_HEIGHT_POST_MEDIUM = 530f
    private const val ROUTE_HEIGHT_POST_SPACIOUS = 600f
    private const val EDGE_FADE_WIDTH_RATIO = 0.14f
    private const val HEADER_GAP = ShareCardLayout.HEADER_GAP
    private const val ROUTE_BOTTOM_GAP = ShareCardLayout.ROUTE_BOTTOM_GAP
    private const val HERO_LABEL_OFFSET = ShareCardLayout.HERO_LABEL_OFFSET
    private const val HERO_BOTTOM_GAP = ShareCardLayout.HERO_BOTTOM_GAP
    private const val KPI_TILE_HEIGHT = ShareCardLayout.KPI_TILE_HEIGHT
    private const val KPI_GAP = ShareCardLayout.KPI_GAP
    private const val SPLITS_TOP_GAP = ShareCardLayout.SPLITS_TOP_GAP
    private const val DOT_RADIUS = 10f
    private const val DOT_TEXT_GAP = 22f
    private const val HERO_UNIT_GAP = 14f
    private const val HERO_BASELINE_RATIO = 0.9f
    private const val HERO_UNIT_BASELINE_OFFSET = 14f
    private const val KPI_VALUE_OFFSET = 58f
    private const val KPI_LABEL_OFFSET = 96f
    private const val TEXT_VERTICAL_CENTER_BIAS = 0.34f
    private const val CENTER_OFFSET_NO_ROUTE_RATIO = 0.22f
    private const val POINT_RADIUS = 12f
    private const val ROUTE_INNER_PADDING = 36f

    fun render(
        content: ShareCardContent,
        dateTimeText: String,
        labels: ShareCardLabels,
        mapSnapshot: MapSnapshotData?,
        isDarkTheme: Boolean = true
    ): Bitmap {
        val height = when (content.aspectRatio) {
            ShareCardAspectRatio.POST_4_5 -> POST_HEIGHT_PX
            ShareCardAspectRatio.STORY_9_16 -> STORY_HEIGHT_PX
        }
        val bitmap = createBitmap(CARD_WIDTH_PX, height)
        val canvas = Canvas(bitmap)
        val palette = ShareCardPalette.resolve(
            isDarkTheme = isDarkTheme,
            isTransparent = content.style == ShareCardStyle.TRANSPARENT_STICKER
        )

        if (!palette.isTransparent) {
            drawBackground(canvas, height.toFloat(), palette)
        }

        val storyPlan = resolveStoryPlan(content)
        val topStart = storyPlan?.topStart ?: HEADER_TOP_POST
        var cursorY = drawHeader(canvas, topStart, dateTimeText, labels.brandTitle, palette)
        cursorY += HEADER_GAP

        if (content.polylines.isNotEmpty()) {
            val routeHeight = storyPlan?.routeHeight ?: computePostRouteHeight(content)
            val routeRect = RectF(
                HORIZONTAL_PADDING,
                cursorY,
                CARD_WIDTH_PX - HORIZONTAL_PADDING,
                cursorY + routeHeight
            )
            drawRouteVisual(canvas, routeRect, content, mapSnapshot, palette)
            cursorY = routeRect.bottom + ROUTE_BOTTOM_GAP
        } else if (storyPlan == null) {
            cursorY += height * CENTER_OFFSET_NO_ROUTE_RATIO
        }

        cursorY = drawHeroPace(canvas, cursorY, content, labels.paceLabel, palette)
        cursorY += HERO_BOTTOM_GAP
        cursorY = drawKpiGrid(canvas, cursorY, content, labels, palette)
        ShareCardSplitsRenderer.drawSplitsSection(
            canvas = canvas,
            topY = cursorY + SPLITS_TOP_GAP,
            content = content,
            storyPlan = storyPlan,
            splitLabels = labels.splits,
            palette = palette
        )
        return bitmap
    }

    private fun resolveStoryPlan(content: ShareCardContent): StoryLayoutPlan? {
        if (content.aspectRatio != ShareCardAspectRatio.STORY_9_16) return null
        val kpiRowCount = if (
            content.metrics.totalStepsText != null || content.metrics.runningCadenceText != null
        ) {
            2
        } else {
            1
        }
        return ShareCardLayout.computeStoryLayout(
            hasRoute = content.polylines.isNotEmpty(),
            kpiRowCount = kpiRowCount,
            availableSplitsCount = content.visibleRunningSplits.size,
            domainOverflowCount = content.overflowRunningSplitCount
        )
    }

    private fun drawBackground(canvas: Canvas, height: Float, palette: ShareCardPalette) {
        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                0f,
                0f,
                0f,
                height,
                palette.bgTop,
                palette.bgBottom,
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawRect(0f, 0f, CARD_WIDTH_PX.toFloat(), height, bgPaint)
    }

    private fun drawHeader(
        canvas: Canvas,
        topY: Float,
        dateTimeText: String,
        brandTitle: String,
        palette: ShareCardPalette
    ): Float {
        val brandPaint = createTextPaint(
            size = BRAND_TEXT_SIZE,
            color = palette.textPrimary,
            bold = true,
            palette = palette
        )
        val dotPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = palette.running
        }
        val baseline = topY + BRAND_TEXT_SIZE
        canvas.drawCircle(
            HORIZONTAL_PADDING + DOT_RADIUS,
            baseline - BRAND_TEXT_SIZE * TEXT_VERTICAL_CENTER_BIAS,
            DOT_RADIUS,
            dotPaint
        )
        canvas.drawText(
            brandTitle,
            HORIZONTAL_PADDING + DOT_RADIUS * HALF_DIVISOR + DOT_TEXT_GAP,
            baseline,
            brandPaint
        )

        if (dateTimeText.isNotBlank()) {
            val datePaint = createTextPaint(
                size = DATE_TEXT_SIZE,
                color = palette.textSecondary,
                bold = false,
                palette = palette
            ).apply {
                textAlign = Paint.Align.RIGHT
            }
            canvas.drawText(
                dateTimeText,
                CARD_WIDTH_PX - HORIZONTAL_PADDING,
                baseline,
                datePaint
            )
        }
        return baseline
    }

    private fun drawRouteVisual(
        canvas: Canvas,
        rect: RectF,
        content: ShareCardContent,
        mapSnapshot: MapSnapshotData?,
        palette: ShareCardPalette
    ) {
        if (content.style == ShareCardStyle.DARK_MAP && mapSnapshot != null) {
            drawMapSnapshotFrame(canvas, rect, mapSnapshot, palette)
            return
        }
        if (!palette.isTransparent) {
            val framePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = palette.surface }
            canvas.drawRoundRect(rect, CARD_CORNER_RADIUS, CARD_CORNER_RADIUS, framePaint)
            val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeWidth = BORDER_STROKE_WIDTH
                color = palette.border
            }
            canvas.drawRoundRect(rect, CARD_CORNER_RADIUS, CARD_CORNER_RADIUS, borderPaint)
        }
        val innerRect = RectF(
            rect.left + ROUTE_INNER_PADDING,
            rect.top + ROUTE_INNER_PADDING,
            rect.right - ROUTE_INNER_PADDING,
            rect.bottom - ROUTE_INNER_PADDING
        )
        drawNormalizedPolylines(canvas, innerRect, content.polylines, palette)
    }

    private fun computePostRouteHeight(content: ShareCardContent): Float {
        val hasSecondKpiRow = content.metrics.totalStepsText != null ||
            content.metrics.runningCadenceText != null
        val hasSplits = content.visibleRunningSplits.isNotEmpty()
        return when {
            hasSecondKpiRow && hasSplits -> ROUTE_HEIGHT_POST_COMPACT
            hasSecondKpiRow || hasSplits -> ROUTE_HEIGHT_POST_MEDIUM
            else -> ROUTE_HEIGHT_POST_SPACIOUS
        }
    }

    private fun drawMapSnapshotFrame(
        canvas: Canvas,
        destRect: RectF,
        snapshotData: MapSnapshotData,
        palette: ShareCardPalette
    ) {
        val snapshot = snapshotData.bitmap
        val clipPath = Path().apply {
            addRoundRect(destRect, CARD_CORNER_RADIUS, CARD_CORNER_RADIUS, Path.Direction.CW)
        }
        canvas.withClip(clipPath) {
            drawRect(destRect, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = palette.surface })
            val alignedRect = snapshotData.routeBoundsPx?.let { bounds ->
                MapSnapshotTransform.computeAlignedBitmapRect(
                    bitmapWidth = snapshot.width,
                    bitmapHeight = snapshot.height,
                    routeBoundsPx = bounds,
                    destRect = FloatRect(
                        left = destRect.left,
                        top = destRect.top,
                        right = destRect.right,
                        bottom = destRect.bottom
                    ),
                    innerPadding = ROUTE_INNER_PADDING
                )
            }
            if (alignedRect != null) {
                val targetRect = RectF(
                    alignedRect.left,
                    alignedRect.top,
                    alignedRect.right,
                    alignedRect.bottom
                )
                drawBitmap(snapshot, null, targetRect, Paint(Paint.FILTER_BITMAP_FLAG))
                drawInsetEdgeFades(this, targetRect, destRect, palette)
            } else {
                val srcAspect = snapshot.width.toFloat() / snapshot.height.toFloat()
                val destAspect = destRect.width() / destRect.height()
                val srcRect = if (srcAspect > destAspect) {
                    val cropWidth = (snapshot.height * destAspect).toInt()
                    val left = (snapshot.width - cropWidth) / 2
                    Rect(left, 0, left + cropWidth, snapshot.height)
                } else {
                    val cropHeight = (snapshot.width / destAspect).toInt()
                    val top = (snapshot.height - cropHeight) / 2
                    Rect(0, top, snapshot.width, top + cropHeight)
                }
                drawBitmap(snapshot, srcRect, destRect, Paint(Paint.FILTER_BITMAP_FLAG))
            }

            val vignettePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = LinearGradient(
                    0f,
                    destRect.top,
                    0f,
                    destRect.bottom,
                    palette.vignetteTop,
                    palette.vignetteBottom,
                    Shader.TileMode.CLAMP
                )
            }
            drawRect(destRect, vignettePaint)
        }

        val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = BORDER_STROKE_WIDTH
            color = palette.border
        }
        canvas.drawRoundRect(destRect, CARD_CORNER_RADIUS, CARD_CORNER_RADIUS, borderPaint)
    }

    private fun drawInsetEdgeFades(
        canvas: Canvas,
        drawnRect: RectF,
        destRect: RectF,
        palette: ShareCardPalette
    ) {
        val fadeX = drawnRect.width() * EDGE_FADE_WIDTH_RATIO
        val fadeY = drawnRect.height() * EDGE_FADE_WIDTH_RATIO
        fun drawFade(rect: RectF, x0: Float, y0: Float, x1: Float, y1: Float) {
            val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = LinearGradient(
                    x0,
                    y0,
                    x1,
                    y1,
                    palette.surface,
                    palette.surfaceTransparent,
                    Shader.TileMode.CLAMP
                )
            }
            canvas.drawRect(rect, paint)
        }
        if (drawnRect.left > destRect.left) {
            val r = RectF(drawnRect.left, drawnRect.top, drawnRect.left + fadeX, drawnRect.bottom)
            drawFade(r, r.left, 0f, r.right, 0f)
        }
        if (drawnRect.right < destRect.right) {
            val r = RectF(drawnRect.right - fadeX, drawnRect.top, drawnRect.right, drawnRect.bottom)
            drawFade(r, r.right, 0f, r.left, 0f)
        }
        if (drawnRect.top > destRect.top) {
            val r = RectF(drawnRect.left, drawnRect.top, drawnRect.right, drawnRect.top + fadeY)
            drawFade(r, 0f, r.top, 0f, r.bottom)
        }
        if (drawnRect.bottom < destRect.bottom) {
            val r =
                RectF(drawnRect.left, drawnRect.bottom - fadeY, drawnRect.right, drawnRect.bottom)
            drawFade(r, 0f, r.bottom, 0f, r.top)
        }
    }

    private fun drawNormalizedPolylines(
        canvas: Canvas,
        bounds: RectF,
        polylines: List<NormalizedPolyline>,
        palette: ShareCardPalette
    ) {
        val side = min(bounds.width(), bounds.height())
        val offsetX = bounds.left + (bounds.width() - side) / HALF_DIVISOR
        val offsetY = bounds.top + (bounds.height() - side) / HALF_DIVISOR

        for (line in polylines) {
            drawSinglePolyline(canvas, line, offsetX, offsetY, side, palette)
        }
    }

    private fun drawSinglePolyline(
        canvas: Canvas,
        line: NormalizedPolyline,
        offsetX: Float,
        offsetY: Float,
        side: Float,
        palette: ShareCardPalette
    ) {
        val coreColor = if (line.type == SegmentType.RUNNING) palette.running else palette.walking

        when {
            line.points.isEmpty() -> Unit
            line.points.size == 1 -> {
                val pt = line.points.first()
                val dotPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = coreColor
                    if (palette.isTransparent) {
                        setShadowLayer(SHADOW_RADIUS, 0f, SHADOW_DY, palette.shadow)
                    }
                }
                canvas.drawCircle(
                    offsetX + pt.x * side,
                    offsetY + pt.y * side,
                    POINT_RADIUS,
                    dotPaint
                )
            }

            else -> {
                val path = Path()
                line.points.forEachIndexed { idx, pt ->
                    val px = offsetX + pt.x * side
                    val py = offsetY + pt.y * side
                    if (idx == 0) path.moveTo(px, py) else path.lineTo(px, py)
                }
                val linePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    style = Paint.Style.STROKE
                    strokeWidth = ROUTE_STROKE_WIDTH
                    strokeCap = Paint.Cap.ROUND
                    strokeJoin = Paint.Join.ROUND
                    color = coreColor
                    if (palette.isTransparent) {
                        setShadowLayer(SHADOW_RADIUS, 0f, SHADOW_DY, palette.shadow)
                    }
                }
                canvas.drawPath(path, linePaint)
            }
        }
    }

    private fun drawHeroPace(
        canvas: Canvas,
        topY: Float,
        content: ShareCardContent,
        paceLabel: String,
        palette: ShareCardPalette
    ): Float {
        val pacePaint = createTextPaint(
            size = HERO_PACE_SIZE,
            color = palette.running,
            bold = true,
            palette = palette
        )
        val unitPaint = createTextPaint(
            size = HERO_UNIT_SIZE,
            color = palette.textSecondary,
            bold = false,
            palette = palette
        )
        val labelPaint = createTextPaint(
            size = HERO_LABEL_SIZE,
            color = palette.textSecondary,
            bold = false,
            palette = palette
        ).apply {
            textAlign = Paint.Align.CENTER
        }

        val paceText = content.metrics.pureRunningPaceText
        val unitText = "/km"
        val paceWidth = pacePaint.measureText(paceText)
        val unitWidth = unitPaint.measureText(unitText)
        val totalWidth = paceWidth + HERO_UNIT_GAP + unitWidth
        val startX = (CARD_WIDTH_PX - totalWidth) / HALF_DIVISOR
        val paceBaseline = topY + HERO_PACE_SIZE * HERO_BASELINE_RATIO

        canvas.drawText(paceText, startX, paceBaseline, pacePaint)
        canvas.drawText(
            unitText,
            startX + paceWidth + HERO_UNIT_GAP,
            paceBaseline - HERO_UNIT_BASELINE_OFFSET,
            unitPaint
        )

        val labelBaseline = paceBaseline + HERO_LABEL_OFFSET
        canvas.drawText(paceLabel, CARD_WIDTH_PX / HALF_DIVISOR, labelBaseline, labelPaint)
        return labelBaseline
    }

    private fun drawKpiGrid(
        canvas: Canvas,
        topY: Float,
        content: ShareCardContent,
        labels: ShareCardLabels,
        palette: ShareCardPalette
    ): Float {
        val kpis = buildList {
            add(labels.distanceLabel to content.metrics.totalDistanceKmText)
            add(labels.durationLabel to content.metrics.totalDurationText)
            content.metrics.totalStepsText?.let { add(labels.stepsLabel to it) }
            content.metrics.runningCadenceText?.let { add(labels.cadenceLabel to it) }
        }
        val availableWidth = CARD_WIDTH_PX - HORIZONTAL_PADDING * HALF_DIVISOR
        val rows = kpis.chunked(2)
        var currentY = topY

        for (rowItems in rows) {
            val colCount = rowItems.size
            val tileWidth = (availableWidth - KPI_GAP * (colCount - 1)) / colCount
            rowItems.forEachIndexed { idx, (label, value) ->
                val left = HORIZONTAL_PADDING + idx * (tileWidth + KPI_GAP)
                val rect = RectF(left, currentY, left + tileWidth, currentY + KPI_TILE_HEIGHT)
                drawKpiTile(canvas, rect, label, value, palette)
            }
            currentY += KPI_TILE_HEIGHT + KPI_GAP
        }
        return currentY - KPI_GAP
    }

    private fun drawKpiTile(
        canvas: Canvas,
        rect: RectF,
        label: String,
        value: String,
        palette: ShareCardPalette
    ) {
        if (!palette.isTransparent) {
            val tilePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = palette.surfaceContainer }
            canvas.drawRoundRect(rect, TILE_CORNER_RADIUS, TILE_CORNER_RADIUS, tilePaint)
        }
        val valuePaint = createTextPaint(
            size = KPI_VALUE_SIZE,
            color = palette.textPrimary,
            bold = true,
            palette = palette
        ).apply {
            textAlign = Paint.Align.CENTER
        }
        val labelPaint = createTextPaint(
            size = KPI_LABEL_SIZE,
            color = palette.textSecondary,
            bold = false,
            palette = palette
        ).apply {
            textAlign = Paint.Align.CENTER
        }
        val centerX = rect.centerX()
        canvas.drawText(value, centerX, rect.top + KPI_VALUE_OFFSET, valuePaint)
        canvas.drawText(label, centerX, rect.top + KPI_LABEL_OFFSET, labelPaint)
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
