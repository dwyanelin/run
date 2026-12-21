package com.dwyanelin.run.feature.history

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.dwyanelin.run.core.designsystem.theme.PureRunBackground
import com.dwyanelin.run.core.designsystem.theme.PureRunDangerAccent
import com.dwyanelin.run.core.designsystem.theme.PureRunNumericStyles
import com.dwyanelin.run.core.designsystem.theme.PureRunRunningAccent
import com.dwyanelin.run.core.designsystem.theme.PureRunSurface
import com.dwyanelin.run.core.domain.model.TrendGranularity

@Composable
public fun HistoryRoute(
    onBack: () -> Unit,
    onOpenSummary: (String) -> Unit,
    modifier: Modifier = Modifier,
    viewModel: HistoryViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    HistoryScreen(
        state = state,
        onBack = onBack,
        onOpenSummary = onOpenSummary,
        onSelectTab = viewModel::onSelectTab,
        onSelectTrendGranularity = viewModel::onSelectTrendGranularity,
        onSelectTrendBucket = viewModel::onSelectTrendBucket,
        onRequestDelete = viewModel::onRequestDelete,
        onDismissDeleteDialog = viewModel::onDismissDeleteDialog,
        onConfirmDelete = viewModel::onConfirmDelete,
        modifier = modifier
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
public fun HistoryScreen(
    state: HistoryUiState,
    onBack: () -> Unit,
    onOpenSummary: (String) -> Unit,
    onRequestDelete: (String) -> Unit,
    onDismissDeleteDialog: () -> Unit,
    onConfirmDelete: () -> Unit,
    modifier: Modifier = Modifier,
    onSelectTab: (HistoryTab) -> Unit = {},
    onSelectTrendGranularity: (TrendGranularity) -> Unit = {},
    onSelectTrendBucket: (Int) -> Unit = {}
) {
    if (state.pendingDeleteSessionId != null) {
        DeleteWorkoutConfirmationDialog(
            onDismiss = onDismissDeleteDialog,
            onConfirm = onConfirmDelete
        )
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = PureRunBackground,
        topBar = {
            TopAppBar(
                title = { Text(text = stringResource(R.string.history_title)) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Outlined.ArrowBack,
                            contentDescription = stringResource(R.string.history_back)
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = PureRunBackground,
                    titleContentColor = MaterialTheme.colorScheme.onBackground,
                    navigationIconContentColor = MaterialTheme.colorScheme.onBackground
                )
            )
        }
    ) { innerPadding ->
        if (state.isLoading) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
                contentAlignment = Alignment.Center
            ) {
                CircularProgressIndicator(color = PureRunRunningAccent)
            }
        } else {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    TrendPillButton(
                        text = stringResource(R.string.history_tab_list),
                        selected = state.selectedTab == HistoryTab.LIST,
                        onClick = { onSelectTab(HistoryTab.LIST) },
                        modifier = Modifier.weight(1f)
                    )
                    TrendPillButton(
                        text = stringResource(R.string.history_tab_trends),
                        selected = state.selectedTab == HistoryTab.TRENDS,
                        onClick = { onSelectTab(HistoryTab.TRENDS) },
                        modifier = Modifier.weight(1f)
                    )
                }

                when (state.selectedTab) {
                    HistoryTab.LIST -> if (state.items.isEmpty()) {
                        HistoryEmptyState(modifier = Modifier.fillMaxSize())
                    } else {
                        LazyColumn(
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            items(items = state.items, key = { it.sessionId }) { item ->
                                HistoryWorkoutCard(
                                    item = item,
                                    onClick = { onOpenSummary(item.sessionId) },
                                    onDeleteClick = { onRequestDelete(item.sessionId) }
                                )
                            }
                        }
                    }

                    HistoryTab.TRENDS -> {
                        val trends = state.trends
                        if (trends != null) {
                            HistoryTrendsSection(
                                trends = trends,
                                onSelectGranularity = onSelectTrendGranularity,
                                onSelectBucket = onSelectTrendBucket
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun HistoryEmptyState(modifier: Modifier = Modifier) {
    Column(
        modifier = modifier.padding(32.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = stringResource(R.string.history_empty_title),
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onBackground
        )
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = stringResource(R.string.history_empty_body),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun HistoryWorkoutCard(
    item: HistoryListItemUiModel,
    onClick: () -> Unit,
    onDeleteClick: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(PureRunSurface)
            .clickable(onClick = onClick)
            .padding(16.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = item.dateTimeText,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
            IconButton(onClick = onDeleteClick) {
                Icon(
                    imageVector = Icons.Outlined.DeleteOutline,
                    contentDescription = stringResource(R.string.history_delete_action),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        Spacer(modifier = Modifier.height(8.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            HistoryMetricColumn(
                label = stringResource(R.string.history_metric_distance),
                value = item.totalDistanceText,
                accent = false
            )
            HistoryMetricColumn(
                label = stringResource(R.string.history_metric_duration),
                value = item.totalDurationText,
                accent = false
            )
            HistoryMetricColumn(
                label = stringResource(R.string.history_metric_run_pace),
                value = item.runningAveragePaceText,
                accent = true
            )
        }
    }
}

@Composable
private fun HistoryMetricColumn(label: String, value: String, accent: Boolean) {
    Column {
        Text(
            text = value,
            style = PureRunNumericStyles.secondaryMetric,
            color = if (accent) PureRunRunningAccent else MaterialTheme.colorScheme.onSurface
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
internal fun DeleteWorkoutConfirmationDialog(onDismiss: () -> Unit, onConfirm: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(text = stringResource(R.string.history_delete_dialog_title)) },
        text = { Text(text = stringResource(R.string.history_delete_dialog_body)) },
        confirmButton = {
            TextButton(onClick = onConfirm) {
                Text(
                    text = stringResource(R.string.history_delete_confirm),
                    color = PureRunDangerAccent
                )
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(text = stringResource(R.string.history_delete_cancel))
            }
        }
    )
}
