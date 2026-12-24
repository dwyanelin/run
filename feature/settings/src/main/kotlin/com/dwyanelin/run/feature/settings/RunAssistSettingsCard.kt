package com.dwyanelin.run.feature.settings

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.VolumeUp
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.dwyanelin.run.core.designsystem.theme.PureRunRunningAccent
import com.dwyanelin.run.core.designsystem.theme.PureRunSurface
import com.dwyanelin.run.core.designsystem.theme.PureRunSurfaceContainer
import com.dwyanelin.run.core.domain.model.AudioCueConfig
import com.dwyanelin.run.core.domain.model.AutoLapOption

@Composable
internal fun RunAssistSettingsCard(
    autoLapOption: AutoLapOption,
    audioCueConfig: AudioCueConfig,
    isSampleAudioPlaying: Boolean,
    onSelectAutoLap: (AutoLapOption) -> Unit,
    onAudioCueEnabledChanged: (Boolean) -> Unit,
    onHeadsetOnlyChanged: (Boolean) -> Unit,
    onModeTransitionsChanged: (Boolean) -> Unit,
    onTestAudioCueClicked: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(22.dp))
            .background(PureRunSurface)
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Text(
            text = stringResource(R.string.settings_section_assist),
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface
        )

        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                text = stringResource(R.string.settings_auto_lap_label),
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurface
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                AutoLapOptionPill(
                    label = stringResource(R.string.settings_auto_lap_off),
                    selected = autoLapOption == AutoLapOption.OFF,
                    onClick = { onSelectAutoLap(AutoLapOption.OFF) },
                    modifier = Modifier.weight(1f)
                )
                AutoLapOptionPill(
                    label = stringResource(R.string.settings_auto_lap_400m),
                    selected = autoLapOption == AutoLapOption.METERS_400,
                    onClick = { onSelectAutoLap(AutoLapOption.METERS_400) },
                    modifier = Modifier.weight(1f)
                )
                AutoLapOptionPill(
                    label = stringResource(R.string.settings_auto_lap_1km),
                    selected = autoLapOption == AutoLapOption.KM_1,
                    onClick = { onSelectAutoLap(AutoLapOption.KM_1) },
                    modifier = Modifier.weight(1f)
                )
                AutoLapOptionPill(
                    label = stringResource(R.string.settings_auto_lap_2km),
                    selected = autoLapOption == AutoLapOption.KM_2,
                    onClick = { onSelectAutoLap(AutoLapOption.KM_2) },
                    modifier = Modifier.weight(1f)
                )
            }
            Text(
                text = stringResource(R.string.settings_auto_lap_hint),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

        AssistToggleRow(
            title = stringResource(R.string.settings_audio_cue_label),
            subtitle = stringResource(R.string.settings_audio_cue_hint),
            checked = audioCueConfig.enabled,
            onCheckedChange = onAudioCueEnabledChanged
        )

        AnimatedVisibility(visible = audioCueConfig.enabled) {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                AssistToggleRow(
                    title = stringResource(R.string.settings_audio_headset_only_label),
                    subtitle = stringResource(R.string.settings_audio_headset_only_hint),
                    checked = audioCueConfig.headsetOnly,
                    onCheckedChange = onHeadsetOnlyChanged
                )
                AssistToggleRow(
                    title = stringResource(R.string.settings_audio_mode_transition_label),
                    subtitle = stringResource(R.string.settings_audio_mode_transition_hint),
                    checked = audioCueConfig.announceModeTransitions,
                    onCheckedChange = onModeTransitionsChanged
                )
                Spacer(modifier = Modifier.height(2.dp))
                OutlinedButton(
                    onClick = onTestAudioCueClicked,
                    enabled = !isSampleAudioPlaying,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Outlined.VolumeUp,
                        contentDescription = null,
                        modifier = Modifier.padding(end = 8.dp)
                    )
                    Text(
                        text = stringResource(
                            if (isSampleAudioPlaying) {
                                R.string.settings_audio_test_playing
                            } else {
                                R.string.settings_audio_test_button
                            }
                        )
                    )
                }
            }
        }
    }
}

@Composable
private fun AutoLapOptionPill(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val bgColor = if (selected) {
        PureRunRunningAccent.copy(alpha = 0.16f)
    } else {
        PureRunSurfaceContainer
    }
    val borderColor = if (selected) PureRunRunningAccent else Color.Transparent
    val textColor = if (selected) PureRunRunningAccent else MaterialTheme.colorScheme.onSurface

    Box(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(bgColor)
            .border(1.dp, borderColor, RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 6.dp, vertical = 10.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            color = textColor,
            textAlign = TextAlign.Center,
            maxLines = 1
        )
    }
}

@Composable
private fun AssistToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = MaterialTheme.colorScheme.onPrimary,
                checkedTrackColor = PureRunRunningAccent
            )
        )
    }
}
