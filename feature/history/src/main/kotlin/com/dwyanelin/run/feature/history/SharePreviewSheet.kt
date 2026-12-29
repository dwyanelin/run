package com.dwyanelin.run.feature.history

import android.graphics.Bitmap
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.dwyanelin.run.core.designsystem.theme.LocalPureRunIsDarkTheme
import com.dwyanelin.run.core.domain.model.ShareCardAspectRatio
import com.dwyanelin.run.core.domain.model.ShareCardConfig
import com.dwyanelin.run.core.domain.model.ShareCardContent
import com.dwyanelin.run.core.domain.model.ShareCardStyle
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun SharePreviewBottomSheet(
    content: ShareCardContent,
    config: ShareCardConfig,
    dateTimeText: String,
    runningSegmentCount: Int,
    mapSnapshot: MapSnapshotData?,
    isExporting: Boolean,
    onSelectAspectRatio: (ShareCardAspectRatio) -> Unit,
    onSelectStyle: (ShareCardStyle) -> Unit,
    onToggleRunningSplits: (Boolean) -> Unit,
    onShareBitmap: (Bitmap) -> Unit,
    onSaveBitmap: (Bitmap) -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val brandTitle = stringResource(R.string.share_card_brand)
    val paceLabel = stringResource(R.string.share_card_pace_label)
    val distanceLabel = stringResource(R.string.share_card_distance_label)
    val durationLabel = stringResource(R.string.share_card_duration_label)
    val stepsLabel = stringResource(R.string.share_card_steps_label)
    val cadenceLabel = stringResource(R.string.share_card_cadence_label)
    val splitChipTemplate = stringResource(R.string.share_card_split_chip)
    val splitRowTitleTemplate = stringResource(R.string.summary_segment_label_running)
    val splitRowPaceTemplate = stringResource(R.string.share_card_split_pace)
    val splitRowDistanceTemplate = stringResource(R.string.share_card_split_distance)
    val splitOverflowTemplate = stringResource(R.string.share_card_split_overflow)

    val labels = remember(
        brandTitle,
        paceLabel,
        distanceLabel,
        durationLabel,
        stepsLabel,
        cadenceLabel,
        splitChipTemplate,
        splitRowTitleTemplate,
        splitRowPaceTemplate,
        splitRowDistanceTemplate,
        splitOverflowTemplate
    ) {
        ShareCardLabels(
            brandTitle = brandTitle,
            paceLabel = paceLabel,
            distanceLabel = distanceLabel,
            durationLabel = durationLabel,
            stepsLabel = stepsLabel,
            cadenceLabel = cadenceLabel,
            splits = ShareCardSplitLabels(
                chipFormatter = { number, pace -> String.format(splitChipTemplate, number, pace) },
                rowTitleFormatter = { number -> String.format(splitRowTitleTemplate, number) },
                rowPaceFormatter = { pace -> String.format(splitRowPaceTemplate, pace) },
                rowDistanceFormatter = { km -> String.format(splitRowDistanceTemplate, km) },
                overflowFormatter = { count -> String.format(splitOverflowTemplate, count) }
            )
        )
    }

    val isDarkTheme = LocalPureRunIsDarkTheme.current
    var renderedBitmap by remember { mutableStateOf<Bitmap?>(null) }

    LaunchedEffect(content, dateTimeText, mapSnapshot, labels, isDarkTheme) {
        val nextBitmap = withContext(Dispatchers.Default) {
            ShareCardRenderer.render(
                content = content,
                dateTimeText = dateTimeText,
                labels = labels,
                mapSnapshot = mapSnapshot,
                isDarkTheme = isDarkTheme
            )
        }
        renderedBitmap = nextBitmap
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Text(
                text = stringResource(R.string.share_sheet_title),
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurface
            )

            ShareCardPreviewFrame(
                bitmap = renderedBitmap,
                aspectRatio = config.aspectRatio,
                isTransparentStyle = config.style == ShareCardStyle.TRANSPARENT_STICKER
            )

            OptionGroupSection(title = stringResource(R.string.share_section_ratio)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    ShareOptionPill(
                        text = stringResource(R.string.share_ratio_post),
                        selected = config.aspectRatio == ShareCardAspectRatio.POST_4_5,
                        onClick = { onSelectAspectRatio(ShareCardAspectRatio.POST_4_5) },
                        modifier = Modifier.weight(1f)
                    )
                    ShareOptionPill(
                        text = stringResource(R.string.share_ratio_story),
                        selected = config.aspectRatio == ShareCardAspectRatio.STORY_9_16,
                        onClick = { onSelectAspectRatio(ShareCardAspectRatio.STORY_9_16) },
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            OptionGroupSection(title = stringResource(R.string.share_section_style)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    ShareOptionPill(
                        text = stringResource(R.string.share_style_pure_route),
                        selected = config.style == ShareCardStyle.PURE_ROUTE,
                        onClick = { onSelectStyle(ShareCardStyle.PURE_ROUTE) },
                        modifier = Modifier.weight(1f)
                    )
                    ShareOptionPill(
                        text = stringResource(
                            if (isDarkTheme) {
                                R.string.share_style_dark_map
                            } else {
                                R.string.share_style_light_map
                            }
                        ),
                        selected = config.style == ShareCardStyle.DARK_MAP,
                        onClick = { onSelectStyle(ShareCardStyle.DARK_MAP) },
                        modifier = Modifier.weight(1f)
                    )
                    ShareOptionPill(
                        text = stringResource(R.string.share_style_sticker),
                        selected = config.style == ShareCardStyle.TRANSPARENT_STICKER,
                        onClick = { onSelectStyle(ShareCardStyle.TRANSPARENT_STICKER) },
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            if (runningSegmentCount >= 1) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(MaterialTheme.colorScheme.surfaceContainer)
                        .padding(horizontal = 14.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = stringResource(R.string.share_toggle_splits),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Switch(
                        checked = config.showRunningSplits,
                        onCheckedChange = onToggleRunningSplits,
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = MaterialTheme.colorScheme.onPrimary,
                            checkedTrackColor = MaterialTheme.colorScheme.primary
                        )
                    )
                }
            }

            val currentBitmap = renderedBitmap
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                OutlinedButton(
                    onClick = { currentBitmap?.let(onSaveBitmap) },
                    enabled = currentBitmap != null && !isExporting,
                    modifier = Modifier
                        .weight(0.45f)
                        .height(52.dp),
                    shape = RoundedCornerShape(26.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Download,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = stringResource(R.string.share_cta_save),
                        maxLines = 1
                    )
                }
                Button(
                    onClick = { currentBitmap?.let(onShareBitmap) },
                    enabled = currentBitmap != null && !isExporting,
                    modifier = Modifier
                        .weight(0.55f)
                        .height(52.dp),
                    shape = RoundedCornerShape(26.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary
                    )
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Share,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = stringResource(R.string.share_cta_share),
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontWeight = FontWeight.Bold
                        ),
                        maxLines = 1
                    )
                }
            }
        }
    }
}

@Composable
private fun ShareCardPreviewFrame(
    bitmap: Bitmap?,
    aspectRatio: ShareCardAspectRatio,
    isTransparentStyle: Boolean
) {
    val ratio = when (aspectRatio) {
        ShareCardAspectRatio.POST_4_5 -> 4f / 5f
        ShareCardAspectRatio.STORY_9_16 -> 9f / 16f
    }
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(310.dp)
            .clip(RoundedCornerShape(18.dp))
            .background(MaterialTheme.colorScheme.background)
            .padding(12.dp),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .fillMaxHeight()
                .aspectRatio(ratio)
                .clip(RoundedCornerShape(14.dp))
                .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(14.dp)),
            contentAlignment = Alignment.Center
        ) {
            if (isTransparentStyle) {
                CheckerboardBackdrop(modifier = Modifier.fillMaxSize())
            }
            if (bitmap != null) {
                Image(
                    bitmap = bitmap.asImageBitmap(),
                    contentDescription = null,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                CircularProgressIndicator(
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(28.dp)
                )
            }
        }
    }
}

@Composable
private fun CheckerboardBackdrop(modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val cellSize = 16.dp.toPx()
        val darkCell = Color(0xFF222832)
        val lightCell = Color(0xFF313946)
        val cols = (size.width / cellSize).toInt() + 1
        val rows = (size.height / cellSize).toInt() + 1
        for (row in 0 until rows) {
            for (col in 0 until cols) {
                val color = if ((row + col) % 2 == 0) lightCell else darkCell
                drawRect(
                    color = color,
                    topLeft = Offset(col * cellSize, row * cellSize),
                    size = Size(cellSize, cellSize)
                )
            }
        }
    }
}

@Composable
private fun OptionGroupSection(title: String, content: @Composable () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            text = title,
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        content()
    }
}

@Composable
private fun ShareOptionPill(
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
            .padding(horizontal = 10.dp, vertical = 10.dp),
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
