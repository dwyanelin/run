package com.dwyanelin.run.core.designsystem.component

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.dwyanelin.run.core.designsystem.theme.PureRunDangerAccent
import com.dwyanelin.run.core.designsystem.theme.PureRunNumericStyles
import com.dwyanelin.run.core.designsystem.theme.PureRunRunningAccent
import com.dwyanelin.run.core.designsystem.theme.PureRunSurfaceContainer
import com.dwyanelin.run.core.designsystem.theme.PureRunWalkingAccent
import kotlinx.coroutines.launch

@Composable
public fun ModeStatusPill(isRunning: Boolean, text: String, modifier: Modifier = Modifier) {
    val accent = if (isRunning) PureRunRunningAccent else PureRunWalkingAccent
    val container = accent.copy(alpha = 0.16f)
    Row(
        modifier = modifier
            .clip(CircleShape)
            .background(container)
            .border(1.dp, accent.copy(alpha = 0.45f), CircleShape)
            .padding(horizontal = 14.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(8.dp)
                .clip(CircleShape)
                .background(accent)
        )
        Spacer(modifier = Modifier.width(8.dp))
        Text(
            text = text,
            style = MaterialTheme.typography.labelLarge,
            color = accent
        )
    }
}

@Composable
public fun SegmentBreakdownRow(item: SegmentRowUiModel, modifier: Modifier = Modifier) {
    val accent = if (item.isRunning) PureRunRunningAccent else PureRunWalkingAccent
    val rowBg = if (item.isActive) {
        accent.copy(alpha = 0.10f)
    } else {
        PureRunSurfaceContainer
    }
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(rowBg)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            modifier = Modifier.weight(1.1f),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(10.dp)
                    .clip(CircleShape)
                    .background(accent)
            )
            Spacer(modifier = Modifier.width(10.dp))
            Text(
                text = item.label,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
        }
        Text(
            text = item.paceText,
            style = PureRunNumericStyles.tableMetric,
            color = accent,
            textAlign = TextAlign.End,
            modifier = Modifier.weight(1f)
        )
        Text(
            text = item.distanceText,
            style = PureRunNumericStyles.tableMetric,
            color = MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.End,
            modifier = Modifier.weight(0.9f)
        )
        Text(
            text = item.durationText,
            style = PureRunNumericStyles.tableMetric,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.End,
            modifier = Modifier.weight(0.8f)
        )
    }
}

@Composable
public fun LongPressStopButton(
    label: String,
    hintText: String,
    onStopConfirmed: () -> Unit,
    modifier: Modifier = Modifier,
    holdDurationMillis: Int = 1000
) {
    val progress = remember { Animatable(0f) }
    val scope = rememberCoroutineScope()
    val haptic = LocalHapticFeedback.current
    val currentCallback by rememberUpdatedState(onStopConfirmed)
    var showBriefTapHint by remember { mutableStateOf(false) }
    val buttonShape = RoundedCornerShape(28.dp)

    Column(
        modifier = modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(56.dp)
                .clip(buttonShape)
                .background(PureRunDangerAccent.copy(alpha = 0.16f))
                .border(1.5.dp, PureRunDangerAccent.copy(alpha = 0.65f), buttonShape)
                .semantics {
                    role = Role.Button
                    contentDescription = label
                }
                .pointerInput(holdDurationMillis) {
                    awaitEachGesture {
                        awaitFirstDown(requireUnconsumed = false)
                        var completed = false
                        val animJob = scope.launch {
                            progress.snapTo(0f)
                            progress.animateTo(
                                targetValue = 1f,
                                animationSpec = tween(
                                    durationMillis = holdDurationMillis,
                                    easing = LinearEasing
                                )
                            )
                            completed = true
                            showBriefTapHint = false
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            currentCallback()
                        }
                        waitForUpOrCancellation()
                        if (!completed) {
                            animJob.cancel()
                            showBriefTapHint = true
                            scope.launch {
                                progress.animateTo(0f, animationSpec = tween(180))
                            }
                        } else {
                            scope.launch { progress.snapTo(0f) }
                        }
                    }
                },
            contentAlignment = Alignment.Center
        ) {
            Box(
                modifier = Modifier
                    .fillMaxHeight()
                    .fillMaxWidth(progress.value)
                    .align(Alignment.CenterStart)
                    .background(PureRunDangerAccent.copy(alpha = 0.45f))
            )
            Text(
                text = label,
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1
            )
        }
        if (showBriefTapHint) {
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = hintText,
                style = MaterialTheme.typography.bodyMedium,
                color = PureRunDangerAccent
            )
        }
    }
}
