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
    val splitChipFormatter: (Int, String) -> String,
    val splitOverflowFormatter: (Int) -> String
)

internal object ShareCardRenderer {
    private const val CARD_WIDTH_PX = 1080
    private const val POST_HEIGHT_PX = 1350
    private const val STORY_HEIGHT_PX = 1920
    private const val HORIZONTAL_PADDING = 72f
    private const val HEADER_TOP_POST = 72f
    private const val HEADER_TOP_STORY = 148f
    private const val CARD_CORNER_RADIUS = 40f
    private const val TILE_CORNER_RADIUS = 28f
    private const val CHIP_CORNER_RADIUS = 20f

    private const val COLOR_BG_TOP = 0xFF0E1116.toInt()
    private const val COLOR_BG_BOTTOM = 0xFF131A24.toInt()
    private const val COLOR_SURFACE = 0xFF161B22.toInt()
    private const val COLOR_SURFACE_CONTAINER = 0xFF1F2630.toInt()
    private const val COLOR_BORDER = 0xFF2D3644.toInt()
    private const val COLOR_RUNNING = 0xFFA8FF60.toInt()
    private const val COLOR_RUNNING_GLOW = 0x4DA8FF60
    private const val COLOR_WALKING = 0xFFFFB74D.toInt()
    private const val COLOR_WALKING_GLOW = 0x4DFFB74D
    private const val COLOR_TEXT_PRIMARY = 0xFFF0F6FC.toInt()
    private const val COLOR_TEXT_SECONDARY = 0xFFB1BAC4.toInt()
    private const val COLOR_SHADOW = 0xB3000000.toInt()
    private const val COLOR_VIGNETTE_TOP = 0x1A0E1116
    private const val COLOR_VIGNETTE_BOTTOM = 0xCC0E1116.toInt()

    private const val BRAND_TEXT_SIZE = 38f
    private const val DATE_TEXT_SIZE = 28f
    private const val HERO_PACE_SIZE = 124f
    private const val HERO_UNIT_SIZE = 38f
    private const val HERO_LABEL_SIZE = 28f
    private const val KPI_VALUE_SIZE = 46f
    private const val KPI_LABEL_SIZE = 24f
    private const val SPLIT_TEXT_SIZE = 26f
    private const val ROUTE_STROKE_WIDTH = 12f
    private const val ROUTE_GLOW_WIDTH = 26f
    private const val SHADOW_RADIUS = 10f
    private const val SHADOW_DY = 3f
    private const val BORDER_STROKE_WIDTH = 2f
    private const val HALF_DIVISOR = 2f
    private const val ROUTE_HEIGHT_POST_COMPACT = 430f
    private const val ROUTE_HEIGHT_POST_MEDIUM = 530f
    private const val ROUTE_HEIGHT_POST_SPACIOUS = 600f
    private const val ROUTE_HEIGHT_STORY = 660f
    private const val EDGE_FADE_WIDTH_RATIO = 0.14f
    private const val COLOR_SURFACE_TRANSPARENT = 0x00161B22
    private const val HEADER_GAP = 42f
    private const val ROUTE_BOTTOM_GAP = 54f
    private const val HERO_LABEL_OFFSET = 46f
    private const val HERO_BOTTOM_GAP = 48f
    private const val KPI_TILE_HEIGHT = 126f
    private const val KPI_GAP = 20f
    private const val SPLITS_TOP_GAP = 28f
    private const val SPLIT_ROW_HEIGHT = 60f
    private const val SPLIT_COLUMNS = 3
    private const val SPLIT_GAP = 16f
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
        mapSnapshot: MapSnapshotData?
    ): Bitmap {
        val height = when (content.aspectRatio) {
            ShareCardAspectRatio.POST_4_5 -> POST_HEIGHT_PX
            ShareCardAspectRatio.STORY_9_16 -> STORY_HEIGHT_PX
        }
        val bitmap = createBitmap(CARD_WIDTH_PX, height)
        val canvas = Canvas(bitmap)
        val isTransparent = content.style == ShareCardStyle.TRANSPARENT_STICKER

        if (!isTransparent) {
            drawBackground(canvas, height.toFloat())
        }

        val topStart = when (content.aspectRatio) {
            ShareCardAspectRatio.POST_4_5 -> HEADER_TOP_POST
            ShareCardAspectRatio.STORY_9_16 -> HEADER_TOP_STORY
        }
        var cursorY = drawHeader(canvas, topStart, dateTimeText, labels.brandTitle, isTransparent)
        cursorY += HEADER_GAP

        if (content.polylines.isNotEmpty()) {
            val routeHeight = computeRouteHeight(content)
            val routeRect = RectF(
                HORIZONTAL_PADDING,
                cursorY,
                CARD_WIDTH_PX - HORIZONTAL_PADDING,
                cursorY + routeHeight
            )
            drawRouteVisual(canvas, routeRect, content, mapSnapshot, isTransparent)
            cursorY = routeRect.bottom + ROUTE_BOTTOM_GAP
        } else {
            cursorY += height * CENTER_OFFSET_NO_ROUTE_RATIO
        }

        cursorY = drawHeroPace(canvas, cursorY, content, labels.paceLabel, isTransparent)
        cursorY += HERO_BOTTOM_GAP
        cursorY = drawKpiGrid(canvas, cursorY, content, labels, isTransparent)

        if (content.visibleRunningSplits.isNotEmpty()) {
            drawRunningSplits(canvas, cursorY + SPLITS_TOP_GAP, content, labels, isTransparent)
        }
        return bitmap
    }

    private fun drawBackground(canvas: Canvas, height: Float) {
        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                0f,
                0f,
                0f,
                height,
                COLOR_BG_TOP,
                COLOR_BG_BOTTOM,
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
        isTransparent: Boolean
    ): Float {
        val brandPaint = createTextPaint(
            size = BRAND_TEXT_SIZE,
            color = COLOR_TEXT_PRIMARY,
            bold = true,
            shadow = isTransparent
        )
        val dotPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = COLOR_RUNNING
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
                color = if (isTransparent) COLOR_TEXT_PRIMARY else COLOR_TEXT_SECONDARY,
                bold = false,
                shadow = isTransparent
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
        isTransparent: Boolean
    ) {
        if (content.style == ShareCardStyle.DARK_MAP && mapSnapshot != null) {
            drawMapSnapshotFrame(canvas, rect, mapSnapshot)
            return
        }
        if (!isTransparent) {
            val framePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = COLOR_SURFACE }
            canvas.drawRoundRect(rect, CARD_CORNER_RADIUS, CARD_CORNER_RADIUS, framePaint)
            val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeWidth = BORDER_STROKE_WIDTH
                color = COLOR_BORDER
            }
            canvas.drawRoundRect(rect, CARD_CORNER_RADIUS, CARD_CORNER_RADIUS, borderPaint)
        }
        val innerRect = RectF(
            rect.left + ROUTE_INNER_PADDING,
            rect.top + ROUTE_INNER_PADDING,
            rect.right - ROUTE_INNER_PADDING,
            rect.bottom - ROUTE_INNER_PADDING
        )
        drawNormalizedPolylines(canvas, innerRect, content.polylines, isTransparent)
    }

    private fun computeRouteHeight(content: ShareCardContent): Float {
        if (content.aspectRatio == ShareCardAspectRatio.STORY_9_16) {
            return ROUTE_HEIGHT_STORY
        }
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
        snapshotData: MapSnapshotData
    ) {
        val snapshot = snapshotData.bitmap
        val clipPath = Path().apply {
            addRoundRect(destRect, CARD_CORNER_RADIUS, CARD_CORNER_RADIUS, Path.Direction.CW)
        }
        canvas.withClip(clipPath) {
            drawRect(destRect, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = COLOR_SURFACE })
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
                drawInsetEdgeFades(this, targetRect, destRect)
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
                    COLOR_VIGNETTE_TOP,
                    COLOR_VIGNETTE_BOTTOM,
                    Shader.TileMode.CLAMP
                )
            }
            drawRect(destRect, vignettePaint)
        }

        val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = BORDER_STROKE_WIDTH
            color = COLOR_BORDER
        }
        canvas.drawRoundRect(destRect, CARD_CORNER_RADIUS, CARD_CORNER_RADIUS, borderPaint)
    }

    private fun drawInsetEdgeFades(canvas: Canvas, drawnRect: RectF, destRect: RectF) {
        val fadeX = drawnRect.width() * EDGE_FADE_WIDTH_RATIO
        val fadeY = drawnRect.height() * EDGE_FADE_WIDTH_RATIO
        fun drawFade(rect: RectF, x0: Float, y0: Float, x1: Float, y1: Float) {
            val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = LinearGradient(
                    x0,
                    y0,
                    x1,
                    y1,
                    COLOR_SURFACE,
                    COLOR_SURFACE_TRANSPARENT,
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
        isTransparent: Boolean
    ) {
        val side = min(bounds.width(), bounds.height())
        val offsetX = bounds.left + (bounds.width() - side) / HALF_DIVISOR
        val offsetY = bounds.top + (bounds.height() - side) / HALF_DIVISOR

        for (line in polylines) {
            drawSinglePolyline(canvas, line, offsetX, offsetY, side, isTransparent)
        }
    }

    private fun drawSinglePolyline(
        canvas: Canvas,
        line: NormalizedPolyline,
        offsetX: Float,
        offsetY: Float,
        side: Float,
        isTransparent: Boolean
    ) {
        val isRun = line.type == SegmentType.RUNNING
        val coreColor = if (isRun) COLOR_RUNNING else COLOR_WALKING
        val glowColor = if (isRun) COLOR_RUNNING_GLOW else COLOR_WALKING_GLOW

        when {
            line.points.isEmpty() -> Unit
            line.points.size == 1 -> {
                val pt = line.points.first()
                val dotPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = coreColor }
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
                val glowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    style = Paint.Style.STROKE
                    strokeWidth = ROUTE_GLOW_WIDTH
                    strokeCap = Paint.Cap.ROUND
                    strokeJoin = Paint.Join.ROUND
                    color = if (isTransparent) COLOR_SHADOW else glowColor
                }
                val linePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    style = Paint.Style.STROKE
                    strokeWidth = ROUTE_STROKE_WIDTH
                    strokeCap = Paint.Cap.ROUND
                    strokeJoin = Paint.Join.ROUND
                    color = coreColor
                }
                canvas.drawPath(path, glowPaint)
                canvas.drawPath(path, linePaint)
            }
        }
    }

    private fun drawHeroPace(
        canvas: Canvas,
        topY: Float,
        content: ShareCardContent,
        paceLabel: String,
        isTransparent: Boolean
    ): Float {
        val pacePaint = createTextPaint(
            size = HERO_PACE_SIZE,
            color = COLOR_RUNNING,
            bold = true,
            shadow = isTransparent
        )
        val unitPaint = createTextPaint(
            size = HERO_UNIT_SIZE,
            color = if (isTransparent) COLOR_TEXT_PRIMARY else COLOR_TEXT_SECONDARY,
            bold = false,
            shadow = isTransparent
        )
        val labelPaint = createTextPaint(
            size = HERO_LABEL_SIZE,
            color = if (isTransparent) COLOR_TEXT_PRIMARY else COLOR_TEXT_SECONDARY,
            bold = false,
            shadow = isTransparent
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
        isTransparent: Boolean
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
                drawKpiTile(canvas, rect, label, value, isTransparent)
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
        isTransparent: Boolean
    ) {
        if (!isTransparent) {
            val tilePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = COLOR_SURFACE_CONTAINER }
            canvas.drawRoundRect(rect, TILE_CORNER_RADIUS, TILE_CORNER_RADIUS, tilePaint)
        }
        val valuePaint = createTextPaint(
            size = KPI_VALUE_SIZE,
            color = COLOR_TEXT_PRIMARY,
            bold = true,
            shadow = isTransparent
        ).apply {
            textAlign = Paint.Align.CENTER
        }
        val labelPaint = createTextPaint(
            size = KPI_LABEL_SIZE,
            color = if (isTransparent) COLOR_TEXT_PRIMARY else COLOR_TEXT_SECONDARY,
            bold = false,
            shadow = isTransparent
        ).apply {
            textAlign = Paint.Align.CENTER
        }
        val centerX = rect.centerX()
        canvas.drawText(value, centerX, rect.top + KPI_VALUE_OFFSET, valuePaint)
        canvas.drawText(label, centerX, rect.top + KPI_LABEL_OFFSET, labelPaint)
    }

    private fun drawRunningSplits(
        canvas: Canvas,
        topY: Float,
        content: ShareCardContent,
        labels: ShareCardLabels,
        isTransparent: Boolean
    ) {
        val chips = buildList {
            content.visibleRunningSplits.forEach { split ->
                add(labels.splitChipFormatter(split.runningSequenceNumber, split.paceText))
            }
            if (content.overflowRunningSplitCount > 0) {
                add(labels.splitOverflowFormatter(content.overflowRunningSplitCount))
            }
        }
        val availableWidth = CARD_WIDTH_PX - HORIZONTAL_PADDING * HALF_DIVISOR
        val chipWidth = (availableWidth - SPLIT_GAP * (SPLIT_COLUMNS - 1)) / SPLIT_COLUMNS
        val chipBgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = COLOR_SURFACE }
        val chipTextPaint = createTextPaint(
            size = SPLIT_TEXT_SIZE,
            color = COLOR_TEXT_PRIMARY,
            bold = true,
            shadow = isTransparent
        ).apply {
            textAlign = Paint.Align.CENTER
        }

        chips.forEachIndexed { index, text ->
            val row = index / SPLIT_COLUMNS
            val col = index % SPLIT_COLUMNS
            val left = HORIZONTAL_PADDING + col * (chipWidth + SPLIT_GAP)
            val top = topY + row * (SPLIT_ROW_HEIGHT + SPLIT_GAP)
            val rect = RectF(left, top, left + chipWidth, top + SPLIT_ROW_HEIGHT)
            if (!isTransparent) {
                canvas.drawRoundRect(rect, CHIP_CORNER_RADIUS, CHIP_CORNER_RADIUS, chipBgPaint)
            }
            val baseline = rect.centerY() + SPLIT_TEXT_SIZE * TEXT_VERTICAL_CENTER_BIAS
            canvas.drawText(text, rect.centerX(), baseline, chipTextPaint)
        }
    }

    private fun createTextPaint(size: Float, color: Int, bold: Boolean, shadow: Boolean): Paint =
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textSize = size
            this.color = color
            typeface = if (bold) Typeface.DEFAULT_BOLD else Typeface.DEFAULT
            fontFeatureSettings = "tnum"
            if (shadow) {
                setShadowLayer(SHADOW_RADIUS, 0f, SHADOW_DY, COLOR_SHADOW)
            }
        }
}
