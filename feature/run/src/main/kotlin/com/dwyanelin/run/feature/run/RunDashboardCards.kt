package com.dwyanelin.run.feature.run

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.DirectionsWalk
import androidx.compose.material.icons.outlined.BatteryAlert
import androidx.compose.material.icons.outlined.ExpandLess
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material.icons.outlined.Flag
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.dwyanelin.run.core.designsystem.component.LongPressStopButton
import com.dwyanelin.run.core.designsystem.component.ModeStatusPill
import com.dwyanelin.run.core.designsystem.component.SegmentBreakdownRow
import com.dwyanelin.run.core.designsystem.component.SegmentRowUiModel
import com.dwyanelin.run.core.designsystem.theme.LocalPureRunSemanticColors
import com.dwyanelin.run.core.designsystem.theme.PureRunNumericStyles
import com.dwyanelin.run.core.domain.model.Cadence
import com.dwyanelin.run.core.domain.model.GpsReadiness
import com.dwyanelin.run.core.domain.model.SegmentType

@Composable
internal fun RunTopOverlayBar(
    gpsReadiness: GpsReadiness,
    isWorkoutActive: Boolean,
    totalStepsDisplay: String?,
    onNavigateToHistory: () -> Unit,
    onNavigateToSettings: () -> Unit,
    modifier: Modifier = Modifier,
    onStepPillClicked: () -> Unit = {}
) {
    val semantic = LocalPureRunSemanticColors.current
    val (gpsDotColor, gpsTextRes) = when (gpsReadiness) {
        GpsReadiness.READY -> semantic.runningAccent to R.string.run_gps_ready
        GpsReadiness.SEARCHING -> semantic.walkingAccent to R.string.run_gps_searching
        GpsReadiness.PERMISSION_REQUIRED ->
            MaterialTheme.colorScheme.onSurfaceVariant to R.string.run_gps_permission_needed
    }
    val pillBorder = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f))

    Row(
        modifier = modifier
            .fillMaxWidth()
            .statusBarsPadding()
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Surface(
            color = MaterialTheme.colorScheme.surface.copy(alpha = 0.92f),
            shape = CircleShape,
            border = pillBorder,
            shadowElevation = 2.dp
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = stringResource(R.string.run_brand_title),
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSurface
                )
                Spacer(modifier = Modifier.width(10.dp))
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .clip(CircleShape)
                        .background(gpsDotColor)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = stringResource(gpsTextRes),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        if (!isWorkoutActive) {
            Surface(
                color = MaterialTheme.colorScheme.surface.copy(alpha = 0.92f),
                shape = CircleShape,
                border = pillBorder,
                shadowElevation = 2.dp
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = onNavigateToHistory) {
                        Icon(
                            imageVector = Icons.Outlined.History,
                            contentDescription = stringResource(R.string.run_nav_history),
                            tint = MaterialTheme.colorScheme.onSurface
                        )
                    }
                    IconButton(onClick = onNavigateToSettings) {
                        Icon(
                            imageVector = Icons.Outlined.Settings,
                            contentDescription = stringResource(R.string.run_nav_settings),
                            tint = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }
        } else {
            val isStepsAvailable = totalStepsDisplay != null
            val stepValue = totalStepsDisplay ?: Cadence.PLACEHOLDER
            val pillModifier = if (isStepsAvailable) {
                Modifier
            } else {
                Modifier
                    .clip(CircleShape)
                    .clickable(onClick = onStepPillClicked)
            }
            Surface(
                modifier = pillModifier,
                color = MaterialTheme.colorScheme.surface.copy(alpha = 0.92f),
                shape = CircleShape,
                border = pillBorder,
                shadowElevation = 2.dp
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Outlined.DirectionsWalk,
                        contentDescription = null,
                        tint = if (isStepsAvailable) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = stringResource(R.string.run_steps_pill, stepValue),
                        style = MaterialTheme.typography.labelLarge,
                        color = if (isStepsAvailable) {
                            MaterialTheme.colorScheme.onSurface
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        maxLines = 1
                    )
                }
            }
        }
    }
}

@Composable
internal fun BatterySaverWarningBanner(
    onOpenBatterySaverSettings: () -> Unit,
    modifier: Modifier = Modifier
) {
    val warningAccent = LocalPureRunSemanticColors.current.walkingAccent
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp),
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.95f),
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, warningAccent.copy(alpha = 0.55f)),
        shadowElevation = 2.dp
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 14.dp, end = 6.dp, top = 4.dp, bottom = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.Outlined.BatteryAlert,
                contentDescription = null,
                tint = warningAccent,
                modifier = Modifier.size(20.dp)
            )
            Spacer(modifier = Modifier.width(10.dp))
            Text(
                text = stringResource(R.string.run_battery_saver_warning),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.weight(1f)
            )
            TextButton(
                onClick = onOpenBatterySaverSettings,
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
            ) {
                Text(
                    text = stringResource(R.string.run_battery_saver_action),
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                    color = warningAccent,
                    maxLines = 1
                )
            }
        }
    }
}

@Composable
internal fun ReadyToRunBottomPanel(
    showPermissionRationale: Boolean,
    onStartClicked: () -> Unit,
    onRetryPermissionClicked: () -> Unit,
    onOpenSystemSettingsClicked: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        tonalElevation = 4.dp,
        shadowElevation = 8.dp
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 24.dp, vertical = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            if (showPermissionRationale) {
                PermissionRationaleCard(
                    onRetryClicked = onRetryPermissionClicked,
                    onOpenSettingsClicked = onOpenSystemSettingsClicked
                )
                Spacer(modifier = Modifier.height(16.dp))
            }

            Text(
                text = stringResource(R.string.run_ready_subtitle),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(18.dp))
            Button(
                onClick = onStartClicked,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(58.dp),
                shape = RoundedCornerShape(29.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary
                )
            ) {
                Icon(
                    imageVector = Icons.Outlined.PlayArrow,
                    contentDescription = null,
                    modifier = Modifier.padding(end = 8.dp)
                )
                Text(
                    text = stringResource(R.string.run_cta_start),
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                )
            }
        }
    }
}

@Composable
private fun PermissionRationaleCard(onRetryClicked: () -> Unit, onOpenSettingsClicked: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(MaterialTheme.colorScheme.surfaceContainer)
            .padding(16.dp)
    ) {
        Text(
            text = stringResource(R.string.run_permission_rationale_title),
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface
        )
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = stringResource(R.string.run_permission_rationale_body),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(modifier = Modifier.height(12.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Button(onClick = onRetryClicked) {
                Text(text = stringResource(R.string.run_permission_retry))
            }
            OutlinedButton(onClick = onOpenSettingsClicked) {
                Text(text = stringResource(R.string.run_permission_open_settings))
            }
        }
    }
}

@Composable
internal fun ActiveWorkoutBottomPanel(
    state: RunUiState,
    onToggleSegmentSheet: () -> Unit,
    onNextSegmentClicked: () -> Unit,
    onLongPressStopConfirmed: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isRunningMode = state.currentMode == SegmentType.RUNNING
    val haptic = LocalHapticFeedback.current
    val modeLabel = if (isRunningMode) {
        stringResource(R.string.run_mode_running, state.currentSegmentNumber)
    } else {
        stringResource(R.string.run_mode_walking, state.currentSegmentNumber)
    }

    Surface(
        modifier = modifier.fillMaxWidth(),
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        tonalElevation = 6.dp,
        shadowElevation = 8.dp
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp, vertical = 18.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                ModeStatusPill(isRunning = isRunningMode, text = modeLabel)

                Row(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.surfaceContainer)
                        .clickable(onClick = onToggleSegmentSheet)
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = stringResource(
                            R.string.run_segments_sheet_toggle,
                            state.segments.size
                        ),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Icon(
                        imageVector = if (state.isSegmentSheetExpanded) {
                            Icons.Outlined.ExpandMore
                        } else {
                            Icons.Outlined.ExpandLess
                        },
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(start = 4.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(14.dp))
            PrimaryPaceHeroBlock(
                paceText = state.primaryPaceDisplay,
                isFrozenForWalking = state.isPrimaryPaceFrozenForWalking
            )

            Spacer(modifier = Modifier.height(16.dp))
            SecondaryMetricsGrid(
                instantPace = state.instantRollingPaceDisplay,
                totalDistanceKm = state.totalDistanceKilometersDisplay,
                totalElapsed = state.totalElapsedDisplay
            )

            AnimatedVisibility(visible = state.isSegmentSheetExpanded) {
                SegmentBreakdownSheetContent(segments = state.segments)
            }

            Spacer(modifier = Modifier.height(18.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.Top
            ) {
                FilledTonalButton(
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        onNextSegmentClicked()
                    },
                    enabled = !state.isNextSegmentOnCooldown,
                    modifier = Modifier
                        .weight(0.42f)
                        .height(56.dp),
                    shape = RoundedCornerShape(28.dp),
                    colors = ButtonDefaults.filledTonalButtonColors(
                        containerColor = MaterialTheme.colorScheme.surfaceContainer,
                        contentColor = MaterialTheme.colorScheme.onSurface,
                        disabledContainerColor = MaterialTheme.colorScheme.surfaceContainer
                            .copy(alpha = 0.50f),
                        disabledContentColor = MaterialTheme.colorScheme.onSurfaceVariant
                            .copy(alpha = 0.60f)
                    )
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Flag,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = stringResource(R.string.run_cta_next_segment),
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontWeight = FontWeight.Bold
                        ),
                        maxLines = 1
                    )
                }

                LongPressStopButton(
                    label = stringResource(R.string.run_cta_long_press_stop),
                    hintText = stringResource(R.string.run_stop_hold_hint),
                    onStopConfirmed = onLongPressStopConfirmed,
                    modifier = Modifier.weight(0.58f)
                )
            }
        }
    }
}

@Composable
private fun PrimaryPaceHeroBlock(paceText: String, isFrozenForWalking: Boolean) {
    val alphaValue = if (isFrozenForWalking) 0.48f else 1.0f
    val captionText = if (isFrozenForWalking) {
        stringResource(R.string.run_primary_pace_caption_walking)
    } else {
        stringResource(R.string.run_primary_pace_caption_running)
    }
    val captionColor = if (isFrozenForWalking) {
        LocalPureRunSemanticColors.current.walkingAccent
    } else {
        MaterialTheme.colorScheme.onSurfaceVariant
    }

    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Row(
            modifier = Modifier.alpha(alphaValue),
            verticalAlignment = Alignment.Bottom
        ) {
            Text(
                text = paceText,
                style = PureRunNumericStyles.heroPace,
                color = MaterialTheme.colorScheme.onSurface
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = stringResource(R.string.run_unit_per_km),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(bottom = 10.dp)
            )
        }
        Text(
            text = captionText,
            style = MaterialTheme.typography.labelLarge,
            color = captionColor
        )
    }
}

@Composable
private fun SecondaryMetricsGrid(
    instantPace: String,
    totalDistanceKm: String,
    totalElapsed: String
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(MaterialTheme.colorScheme.surfaceContainer)
            .padding(horizontal = 12.dp, vertical = 14.dp),
        horizontalArrangement = Arrangement.SpaceEvenly
    ) {
        MetricCell(
            label = stringResource(R.string.run_metric_instant_pace),
            value = instantPace,
            modifier = Modifier.weight(1f)
        )
        MetricCell(
            label = stringResource(R.string.run_metric_total_distance),
            value = totalDistanceKm,
            modifier = Modifier.weight(1f)
        )
        MetricCell(
            label = stringResource(R.string.run_metric_total_time),
            value = totalElapsed,
            modifier = Modifier.weight(1f)
        )
    }
}

@Composable
private fun MetricCell(label: String, value: String, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = value,
            style = PureRunNumericStyles.secondaryMetric,
            color = MaterialTheme.colorScheme.onSurface
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun SegmentBreakdownSheetContent(segments: List<SegmentItemUiModel>) {
    val rows = segments.asReversed().map { seg ->
        val isRun = seg.type == SegmentType.RUNNING
        val label = if (isRun) {
            stringResource(R.string.run_segment_label_running, seg.sequenceNumber)
        } else {
            stringResource(R.string.run_segment_label_walking, seg.sequenceNumber)
        }
        SegmentRowUiModel(
            id = seg.id,
            isRunning = isRun,
            label = label,
            paceText = seg.paceText,
            distanceText = seg.distanceText,
            durationText = seg.durationText,
            isActive = seg.isActive
        )
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 14.dp)
            .heightIn(max = 200.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        items(items = rows, key = { it.id }) { row ->
            SegmentBreakdownRow(item = row)
        }
    }
}
