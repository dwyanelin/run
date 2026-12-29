package com.dwyanelin.run.feature.history

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.dwyanelin.run.core.designsystem.theme.PureRunNumericStyles
import com.dwyanelin.run.core.domain.model.Pace
import com.dwyanelin.run.core.domain.model.TrendGranularity
import kotlin.math.max

private const val GRID_LINE_ALPHA = 0.28f
private const val BAR_UNSELECTED_ALPHA = 0.48f
private const val BAR_WIDTH_RATIO = 0.56f
private const val MIN_BAR_HEIGHT_PX = 6f
private const val PACE_AXIS_PADDING_SECONDS = 15
private const val PACE_MIN_SPAN_SECONDS = 30
private const val CHART_VERTICAL_PADDING_RATIO = 0.12f
private const val PACE_AVG_LINE_ALPHA = 0.45f
private const val DOT_HALO_ALPHA = 0.24f

@Composable
internal fun HistoryTrendsSection(
    trends: HistoryTrendsUiModel,
    onSelectGranularity: (TrendGranularity) -> Unit,
    onSelectBucket: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            TrendPillButton(
                text = stringResource(R.string.trends_granularity_weekly),
                selected = trends.granularity == TrendGranularity.WEEKLY,
                onClick = { onSelectGranularity(TrendGranularity.WEEKLY) },
                modifier = Modifier.weight(1f)
            )
            TrendPillButton(
                text = stringResource(R.string.trends_granularity_monthly),
                selected = trends.granularity == TrendGranularity.MONTHLY,
                onClick = { onSelectGranularity(TrendGranularity.MONTHLY) },
                modifier = Modifier.weight(1f)
            )
        }

        if (trends.totalWorkouts == 0) {
            TrendsEmptyCard()
        } else {
            TrendsKpiSummaryCard(trends = trends)
            RunningDistanceBarChartCard(
                buckets = trends.buckets,
                selectedIndex = trends.selectedBucketIndex,
                onSelectBucket = onSelectBucket
            )
            RunningPaceTrendChartCard(
                buckets = trends.buckets,
                overallAveragePaceSeconds = trends.overallAveragePaceSeconds,
                selectedIndex = trends.selectedBucketIndex,
                onSelectBucket = onSelectBucket
            )
        }
    }
}

@Composable
private fun TrendsEmptyCard() {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(MaterialTheme.colorScheme.surface)
            .padding(horizontal = 24.dp, vertical = 40.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text(
            text = stringResource(R.string.trends_empty_title),
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface
        )
        Text(
            text = stringResource(R.string.trends_empty_body),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
    }
}

@Composable
private fun TrendsKpiSummaryCard(trends: HistoryTrendsUiModel) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(MaterialTheme.colorScheme.surface)
            .padding(horizontal = 16.dp, vertical = 16.dp),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        TrendKpiColumn(
            label = stringResource(R.string.trends_kpi_running_distance),
            value = trends.totalRunningDistanceText,
            accent = false
        )
        TrendKpiColumn(
            label = stringResource(R.string.trends_kpi_avg_pace),
            value = trends.overallAveragePaceText,
            accent = true
        )
        TrendKpiColumn(
            label = stringResource(R.string.trends_kpi_workouts),
            value = stringResource(R.string.trends_workouts_count, trends.totalWorkouts),
            accent = false
        )
    }
}

@Composable
private fun TrendKpiColumn(label: String, value: String, accent: Boolean) {
    Column {
        Text(
            text = value,
            style = PureRunNumericStyles.secondaryMetric,
            color = if (accent) {
                MaterialTheme.colorScheme.primary
            } else {
                MaterialTheme.colorScheme.onSurface
            }
        )
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun RunningDistanceBarChartCard(
    buckets: List<TrendBucketUiModel>,
    selectedIndex: Int?,
    onSelectBucket: (Int) -> Unit
) {
    val selected = selectedIndex?.let { buckets.getOrNull(it) }
    val maxKm = max(buckets.maxOfOrNull { it.runningDistanceKm } ?: 0.0, 1.0)
    val gridColor = MaterialTheme.colorScheme.outline.copy(alpha = GRID_LINE_ALPHA)
    val runningAccent = MaterialTheme.colorScheme.primary
    val emptyBarColor = MaterialTheme.colorScheme.surfaceContainer

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(MaterialTheme.colorScheme.surface)
            .padding(18.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = stringResource(R.string.trends_chart_distance_title),
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface
            )
            if (selected != null) {
                Text(
                    text = stringResource(
                        R.string.trends_bucket_distance_callout,
                        selected.label,
                        selected.runningDistanceKmText,
                        selected.workoutCount
                    ),
                    style = PureRunNumericStyles.tableMetric,
                    color = runningAccent
                )
            }
        }

        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(170.dp)
                .pointerInput(buckets) {
                    detectTapGestures { offset ->
                        if (buckets.isNotEmpty() && size.width > 0) {
                            val idx = ((offset.x / size.width) * buckets.size)
                                .toInt()
                                .coerceIn(0, buckets.lastIndex)
                            onSelectBucket(idx)
                        }
                    }
                }
        ) {
            val dashEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 8f), 0f)
            for (step in 0..2) {
                val y = size.height * (step / 2f)
                drawLine(
                    color = gridColor,
                    start = Offset(0f, y),
                    end = Offset(size.width, y),
                    strokeWidth = 1.dp.toPx(),
                    pathEffect = if (step < 2) dashEffect else null
                )
            }

            if (buckets.isEmpty()) return@Canvas
            val slotWidth = size.width / buckets.size
            val barWidth = slotWidth * BAR_WIDTH_RATIO
            val cornerRadius = CornerRadius(8.dp.toPx(), 8.dp.toPx())

            buckets.forEachIndexed { index, bucket ->
                val ratio = (bucket.runningDistanceKm / maxKm).toFloat().coerceIn(0f, 1f)
                val barHeight = if (bucket.runningDistanceKm > 0.0) {
                    max(ratio * (size.height - 8.dp.toPx()), MIN_BAR_HEIGHT_PX)
                } else {
                    MIN_BAR_HEIGHT_PX
                }
                val left = index * slotWidth + (slotWidth - barWidth) / 2f
                val top = size.height - barHeight
                val barColor = when {
                    bucket.runningDistanceKm <= 0.0 -> emptyBarColor
                    index == selectedIndex -> runningAccent
                    else -> runningAccent.copy(alpha = BAR_UNSELECTED_ALPHA)
                }
                drawRoundRect(
                    color = barColor,
                    topLeft = Offset(left, top),
                    size = Size(barWidth, barHeight),
                    cornerRadius = cornerRadius
                )
            }
        }

        TrendXAxisLabels(buckets = buckets, selectedIndex = selectedIndex)
    }
}

@Composable
private fun RunningPaceTrendChartCard(
    buckets: List<TrendBucketUiModel>,
    overallAveragePaceSeconds: Int?,
    selectedIndex: Int?,
    onSelectBucket: (Int) -> Unit
) {
    val selected = selectedIndex?.let { buckets.getOrNull(it) }
    val paceValues = buckets.mapNotNull { it.averagePaceSeconds }
    val minSec = (paceValues.minOrNull() ?: 300) - PACE_AXIS_PADDING_SECONDS
    val maxSec = max(
        (paceValues.maxOrNull() ?: 360) + PACE_AXIS_PADDING_SECONDS,
        minSec + PACE_MIN_SPAN_SECONDS
    )
    val fastLabel = Pace(minSec.coerceIn(Pace.MIN_SECONDS_PER_KM, Pace.MAX_SECONDS_PER_KM)).format()
    val slowLabel = Pace(maxSec.coerceIn(Pace.MIN_SECONDS_PER_KM, Pace.MAX_SECONDS_PER_KM)).format()
    val gridColor = MaterialTheme.colorScheme.outline.copy(alpha = GRID_LINE_ALPHA)
    val runningAccent = MaterialTheme.colorScheme.primary

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(MaterialTheme.colorScheme.surface)
            .padding(18.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text(
                    text = stringResource(R.string.trends_chart_pace_title),
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = stringResource(R.string.trends_chart_pace_hint),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            if (selected != null) {
                Text(
                    text = stringResource(
                        R.string.trends_bucket_pace_callout,
                        selected.label,
                        selected.averagePaceText
                    ),
                    style = PureRunNumericStyles.tableMetric,
                    color = runningAccent
                )
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = fastLabel,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = slowLabel,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(170.dp)
                .pointerInput(buckets) {
                    detectTapGestures { offset ->
                        if (buckets.isNotEmpty() && size.width > 0) {
                            val idx = ((offset.x / size.width) * buckets.size)
                                .toInt()
                                .coerceIn(0, buckets.lastIndex)
                            onSelectBucket(idx)
                        }
                    }
                }
        ) {
            val dashEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 8f), 0f)
            val topPad = size.height * CHART_VERTICAL_PADDING_RATIO
            val usableHeight = size.height * (1f - 2f * CHART_VERTICAL_PADDING_RATIO)
            val span = (maxSec - minSec).toFloat().coerceAtLeast(1f)

            fun paceToY(seconds: Int): Float {
                // Inverted Y-axis: faster (fewer seconds/km) renders closer to top
                val normalized = ((seconds - minSec) / span).coerceIn(0f, 1f)
                return topPad + normalized * usableHeight
            }

            drawLine(
                color = gridColor,
                start = Offset(0f, topPad),
                end = Offset(size.width, topPad),
                strokeWidth = 1.dp.toPx(),
                pathEffect = dashEffect
            )
            drawLine(
                color = gridColor,
                start = Offset(0f, size.height - topPad),
                end = Offset(size.width, size.height - topPad),
                strokeWidth = 1.dp.toPx(),
                pathEffect = dashEffect
            )
            if (overallAveragePaceSeconds != null) {
                val avgY = paceToY(overallAveragePaceSeconds)
                drawLine(
                    color = runningAccent.copy(alpha = PACE_AVG_LINE_ALPHA),
                    start = Offset(0f, avgY),
                    end = Offset(size.width, avgY),
                    strokeWidth = 1.2.dp.toPx(),
                    pathEffect = dashEffect
                )
            }

            if (buckets.isEmpty()) return@Canvas
            val slotWidth = size.width / buckets.size
            val points = buckets.mapIndexedNotNull { idx, bucket ->
                bucket.averagePaceSeconds?.let { sec ->
                    idx to Offset(idx * slotWidth + slotWidth / 2f, paceToY(sec))
                }
            }

            for (i in 1 until points.size) {
                val (prevIdx, prevOffset) = points[i - 1]
                val (currIdx, currOffset) = points[i]
                val isConsecutive = currIdx - prevIdx == 1
                drawLine(
                    color = runningAccent,
                    start = prevOffset,
                    end = currOffset,
                    strokeWidth = 2.8.dp.toPx(),
                    cap = StrokeCap.Round,
                    pathEffect = if (isConsecutive) null else dashEffect
                )
            }

            for ((idx, center) in points) {
                val isSelected = idx == selectedIndex
                if (isSelected) {
                    drawCircle(
                        color = runningAccent.copy(alpha = DOT_HALO_ALPHA),
                        radius = 12.dp.toPx(),
                        center = center
                    )
                }
                drawCircle(
                    color = runningAccent,
                    radius = if (isSelected) 6.dp.toPx() else 4.5.dp.toPx(),
                    center = center
                )
            }
        }

        TrendXAxisLabels(buckets = buckets, selectedIndex = selectedIndex)
    }
}

@Composable
private fun TrendXAxisLabels(buckets: List<TrendBucketUiModel>, selectedIndex: Int?) {
    Row(modifier = Modifier.fillMaxWidth()) {
        buckets.forEachIndexed { index, bucket ->
            val isSelected = index == selectedIndex
            Text(
                text = bucket.label,
                style = MaterialTheme.typography.labelSmall.copy(
                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal
                ),
                color = if (isSelected) {
                    MaterialTheme.colorScheme.primary
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                },
                textAlign = TextAlign.Center,
                maxLines = 1,
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
internal fun TrendPillButton(
    text: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val accent = MaterialTheme.colorScheme.primary
    val bgColor = if (selected) {
        accent.copy(alpha = 0.14f)
    } else {
        MaterialTheme.colorScheme.surfaceContainer
    }
    val borderColor = if (selected) accent else Color.Transparent
    val textColor = if (selected) accent else MaterialTheme.colorScheme.onSurface

    Box(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(bgColor)
            .border(1.dp, borderColor, RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelLarge,
            color = textColor,
            textAlign = TextAlign.Center,
            maxLines = 1
        )
    }
}
