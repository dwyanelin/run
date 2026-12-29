package com.dwyanelin.run.feature.settings

import android.content.Context
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.RestartAlt
import androidx.compose.material.icons.outlined.SystemUpdate
import androidx.compose.material.icons.outlined.UploadFile
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.dwyanelin.run.core.designsystem.theme.LocalPureRunSemanticColors
import com.dwyanelin.run.core.designsystem.theme.PureRunNumericStyles
import com.dwyanelin.run.core.domain.model.AppThemeMode
import com.dwyanelin.run.core.domain.model.AutoLapOption
import com.dwyanelin.run.core.domain.model.DetectionConfig
import com.dwyanelin.run.core.domain.model.WorkoutBackupPayload
import java.io.IOException
import kotlin.math.roundToInt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private const val RUN_TO_WALK_SLIDER_MIN = 3.0f
private const val RUN_TO_WALK_SLIDER_MAX = 15.0f
private const val RUN_TO_WALK_SLIDER_STEPS = 23
private const val WALK_TO_RUN_SLIDER_MIN = 3.5f
private const val WALK_TO_RUN_SLIDER_MAX = 16.0f
private const val WALK_TO_RUN_SLIDER_STEPS = 24
private const val DEBOUNCE_SLIDER_STEPS = 11
private const val MIME_TYPE_JSON = "application/json"

@Composable
public fun SettingsRoute(
    versionDisplayText: String,
    updateStatusText: String?,
    isCheckingUpdate: Boolean,
    onCheckUpdateClicked: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: SettingsViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    var activeExportPayload by remember { mutableStateOf<WorkoutBackupPayload?>(null) }

    val createDocumentLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument(MIME_TYPE_JSON)
    ) { uri ->
        val payload = activeExportPayload
        activeExportPayload = null
        if (uri == null || payload == null) {
            viewModel.onIntent(SettingsUiIntent.OnExportPickerCancelled)
            return@rememberLauncherForActivityResult
        }
        coroutineScope.launch {
            val written = writeUtf8ToUri(context, uri, payload.jsonContent)
            viewModel.onIntent(
                SettingsUiIntent.OnExportFileWritten(
                    success = written,
                    workoutCount = payload.workoutCount
                )
            )
        }
    }

    val openDocumentLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri == null) {
            return@rememberLauncherForActivityResult
        }
        coroutineScope.launch {
            val content = readUtf8FromUri(context, uri)
            if (content == null) {
                viewModel.onIntent(SettingsUiIntent.OnImportReadFailed)
            } else {
                viewModel.onIntent(SettingsUiIntent.OnImportJsonLoaded(content))
            }
        }
    }

    LaunchedEffect(state.pendingExportPayload) {
        val payload = state.pendingExportPayload ?: return@LaunchedEffect
        activeExportPayload = payload
        viewModel.onIntent(SettingsUiIntent.OnExportPickerLaunched)
        createDocumentLauncher.launch(payload.suggestedFileName)
    }

    SettingsScreen(
        state = state,
        versionDisplayText = versionDisplayText,
        updateStatusText = updateStatusText,
        isCheckingUpdate = isCheckingUpdate,
        onRunToWalkChanged = { viewModel.onIntent(SettingsUiIntent.OnRunToWalkChanged(it)) },
        onWalkToRunChanged = { viewModel.onIntent(SettingsUiIntent.OnWalkToRunChanged(it)) },
        onDebounceChanged = { viewModel.onIntent(SettingsUiIntent.OnDebounceSecondsChanged(it)) },
        onResetToDefault = { viewModel.onIntent(SettingsUiIntent.OnResetToDefault) },
        onAutoLapOptionSelected = {
            viewModel.onIntent(SettingsUiIntent.OnAutoLapOptionSelected(it))
        },
        onAudioCueEnabledChanged = {
            viewModel.onIntent(SettingsUiIntent.OnAudioCueEnabledChanged(it))
        },
        onAudioCueHeadsetOnlyChanged = {
            viewModel.onIntent(SettingsUiIntent.OnAudioCueHeadsetOnlyChanged(it))
        },
        onAudioCueModeTransitionsChanged = {
            viewModel.onIntent(SettingsUiIntent.OnAudioCueModeTransitionsChanged(it))
        },
        onTestAudioCueClicked = { viewModel.onIntent(SettingsUiIntent.OnTestAudioCueClicked) },
        onThemeModeSelected = { viewModel.onIntent(SettingsUiIntent.OnThemeModeSelected(it)) },
        onDynamicColorEnabledChanged = {
            viewModel.onIntent(SettingsUiIntent.OnDynamicColorEnabledChanged(it))
        },
        onExportBackupClicked = { viewModel.onIntent(SettingsUiIntent.OnExportBackupClicked) },
        onImportBackupClicked = {
            openDocumentLauncher.launch(arrayOf(MIME_TYPE_JSON, "text/plain", "*/*"))
        },
        onCheckUpdateClicked = onCheckUpdateClicked,
        onBack = onBack,
        modifier = modifier
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
public fun SettingsScreen(
    state: SettingsUiState,
    versionDisplayText: String,
    updateStatusText: String?,
    isCheckingUpdate: Boolean,
    onRunToWalkChanged: (Double) -> Unit,
    onWalkToRunChanged: (Double) -> Unit,
    onDebounceChanged: (Int) -> Unit,
    onResetToDefault: () -> Unit,
    onExportBackupClicked: () -> Unit,
    onImportBackupClicked: () -> Unit,
    onCheckUpdateClicked: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    onAutoLapOptionSelected: (AutoLapOption) -> Unit = {},
    onAudioCueEnabledChanged: (Boolean) -> Unit = {},
    onAudioCueHeadsetOnlyChanged: (Boolean) -> Unit = {},
    onAudioCueModeTransitionsChanged: (Boolean) -> Unit = {},
    onTestAudioCueClicked: () -> Unit = {},
    onThemeModeSelected: (AppThemeMode) -> Unit = {},
    onDynamicColorEnabledChanged: (Boolean) -> Unit = {}
) {
    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = { Text(text = stringResource(R.string.settings_title)) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Outlined.ArrowBack,
                            contentDescription = stringResource(R.string.settings_back)
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background,
                    titleContentColor = MaterialTheme.colorScheme.onBackground,
                    navigationIconContentColor = MaterialTheme.colorScheme.onBackground
                )
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            DetectionThresholdsCard(
                state = state,
                onRunToWalkChanged = onRunToWalkChanged,
                onWalkToRunChanged = onWalkToRunChanged,
                onDebounceChanged = onDebounceChanged,
                onResetToDefault = onResetToDefault
            )

            RunAssistSettingsCard(
                autoLapOption = state.autoLapOption,
                audioCueConfig = state.audioCueConfig,
                isSampleAudioPlaying = state.isSampleAudioPlaying,
                onSelectAutoLap = onAutoLapOptionSelected,
                onAudioCueEnabledChanged = onAudioCueEnabledChanged,
                onHeadsetOnlyChanged = onAudioCueHeadsetOnlyChanged,
                onModeTransitionsChanged = onAudioCueModeTransitionsChanged,
                onTestAudioCueClicked = onTestAudioCueClicked
            )

            AppearanceSettingsCard(
                selectedThemeMode = state.themeMode,
                dynamicColorEnabled = state.dynamicColorEnabled,
                onSelectThemeMode = onThemeModeSelected,
                onDynamicColorEnabledChanged = onDynamicColorEnabledChanged
            )

            LocalDataBackupCard(
                backupStatus = state.backupStatus,
                onExportBackupClicked = onExportBackupClicked,
                onImportBackupClicked = onImportBackupClicked
            )

            AboutAndUpdateCard(
                versionDisplayText = versionDisplayText,
                updateStatusText = updateStatusText
                    ?: stringResource(R.string.settings_update_status_idle),
                isCheckingUpdate = isCheckingUpdate,
                onCheckUpdateClicked = onCheckUpdateClicked
            )
        }
    }
}

@Composable
private fun LocalDataBackupCard(
    backupStatus: BackupStatus,
    onExportBackupClicked: () -> Unit,
    onImportBackupClicked: () -> Unit
) {
    val isBusy = backupStatus == BackupStatus.InProgress
    val statusText = backupStatusLabel(backupStatus)
    val statusColor = when (backupStatus) {
        is BackupStatus.Exported,
        is BackupStatus.Imported -> MaterialTheme.colorScheme.primary

        else -> MaterialTheme.colorScheme.onSurfaceVariant
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(22.dp))
            .background(MaterialTheme.colorScheme.surface)
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(
            text = stringResource(R.string.settings_section_backup),
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface
        )
        Text(
            text = stringResource(R.string.settings_backup_hint),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        if (statusText != null) {
            Text(
                text = statusText,
                style = MaterialTheme.typography.bodyMedium,
                color = statusColor
            )
        }
        Spacer(modifier = Modifier.height(2.dp))
        FilledTonalButton(
            onClick = onExportBackupClicked,
            enabled = !isBusy,
            modifier = Modifier.fillMaxWidth()
        ) {
            Icon(
                imageVector = Icons.Outlined.UploadFile,
                contentDescription = null,
                modifier = Modifier.padding(end = 8.dp)
            )
            Text(text = stringResource(R.string.settings_backup_export))
        }
        OutlinedButton(
            onClick = onImportBackupClicked,
            enabled = !isBusy,
            modifier = Modifier.fillMaxWidth()
        ) {
            Icon(
                imageVector = Icons.Outlined.Download,
                contentDescription = null,
                modifier = Modifier.padding(end = 8.dp)
            )
            Text(text = stringResource(R.string.settings_backup_import))
        }
    }
}

@Composable
private fun backupStatusLabel(status: BackupStatus): String? = when (status) {
    BackupStatus.Idle -> null
    BackupStatus.InProgress -> stringResource(R.string.settings_backup_status_working)
    BackupStatus.ExportEmpty -> stringResource(R.string.settings_backup_status_empty)
    is BackupStatus.Exported -> stringResource(
        R.string.settings_backup_status_exported,
        status.workoutCount
    )

    is BackupStatus.Imported -> if (status.skippedCount > 0) {
        stringResource(
            R.string.settings_backup_status_imported_with_skipped,
            status.importedCount,
            status.skippedCount
        )
    } else {
        stringResource(R.string.settings_backup_status_imported, status.importedCount)
    }

    BackupStatus.Failed -> stringResource(R.string.settings_backup_status_failed)
}

private suspend fun writeUtf8ToUri(context: Context, uri: Uri, content: String): Boolean =
    withContext(Dispatchers.IO) {
        try {
            val stream = context.contentResolver.openOutputStream(uri) ?: return@withContext false
            stream.bufferedWriter(Charsets.UTF_8).use { writer ->
                writer.write(content)
            }
            true
        } catch (_: IOException) {
            false
        } catch (_: SecurityException) {
            false
        }
    }

private suspend fun readUtf8FromUri(context: Context, uri: Uri): String? =
    withContext(Dispatchers.IO) {
        try {
            val stream = context.contentResolver.openInputStream(uri) ?: return@withContext null
            stream.bufferedReader(Charsets.UTF_8).use { reader ->
                reader.readText()
            }
        } catch (_: IOException) {
            null
        } catch (_: SecurityException) {
            null
        }
    }

@Composable
private fun DetectionThresholdsCard(
    state: SettingsUiState,
    onRunToWalkChanged: (Double) -> Unit,
    onWalkToRunChanged: (Double) -> Unit,
    onDebounceChanged: (Int) -> Unit,
    onResetToDefault: () -> Unit
) {
    val semanticColors = LocalPureRunSemanticColors.current
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(22.dp))
            .background(MaterialTheme.colorScheme.surface)
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Text(
            text = stringResource(R.string.settings_section_detection),
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface
        )
        Text(
            text = stringResource(R.string.settings_detection_hint),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        ThresholdSliderRow(
            title = stringResource(R.string.settings_run_to_walk_label),
            valueSummary = stringResource(
                R.string.settings_threshold_speed_pace,
                state.runToWalkThresholdKmh,
                state.runToWalkPacePreview
            ),
            value = state.runToWalkThresholdKmh.toFloat()
                .coerceIn(RUN_TO_WALK_SLIDER_MIN, RUN_TO_WALK_SLIDER_MAX),
            valueRange = RUN_TO_WALK_SLIDER_MIN..RUN_TO_WALK_SLIDER_MAX,
            steps = RUN_TO_WALK_SLIDER_STEPS,
            accentColor = semanticColors.walkingAccent,
            onValueChange = { onRunToWalkChanged(it.toDouble()) }
        )

        ThresholdSliderRow(
            title = stringResource(R.string.settings_walk_to_run_label),
            valueSummary = stringResource(
                R.string.settings_threshold_speed_pace,
                state.walkToRunThresholdKmh,
                state.walkToRunPacePreview
            ),
            value = state.walkToRunThresholdKmh.toFloat()
                .coerceIn(WALK_TO_RUN_SLIDER_MIN, WALK_TO_RUN_SLIDER_MAX),
            valueRange = WALK_TO_RUN_SLIDER_MIN..WALK_TO_RUN_SLIDER_MAX,
            steps = WALK_TO_RUN_SLIDER_STEPS,
            accentColor = semanticColors.runningAccent,
            onValueChange = { onWalkToRunChanged(it.toDouble()) }
        )

        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = stringResource(R.string.settings_debounce_label),
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = stringResource(R.string.settings_debounce_value, state.debounceSeconds),
                    style = PureRunNumericStyles.tableMetric,
                    color = MaterialTheme.colorScheme.primary
                )
            }
            val minDebounce = DetectionConfig.MIN_DEBOUNCE_SECONDS.toFloat()
            val maxDebounce = DetectionConfig.MAX_DEBOUNCE_SECONDS.toFloat()
            Slider(
                value = state.debounceSeconds.toFloat(),
                onValueChange = { onDebounceChanged(it.roundToInt()) },
                valueRange = minDebounce..maxDebounce,
                steps = DEBOUNCE_SLIDER_STEPS,
                colors = SliderDefaults.colors(
                    thumbColor = MaterialTheme.colorScheme.primary,
                    activeTrackColor = MaterialTheme.colorScheme.primary
                )
            )
            Text(
                text = stringResource(R.string.settings_debounce_hint),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        OutlinedButton(
            onClick = onResetToDefault,
            enabled = !state.isDefault,
            modifier = Modifier.fillMaxWidth()
        ) {
            Icon(
                imageVector = Icons.Outlined.RestartAlt,
                contentDescription = null,
                modifier = Modifier.padding(end = 8.dp)
            )
            Text(text = stringResource(R.string.settings_reset_default))
        }
    }
}

@Composable
private fun ThresholdSliderRow(
    title: String,
    valueSummary: String,
    value: Float,
    valueRange: ClosedFloatingPointRange<Float>,
    steps: Int,
    accentColor: Color,
    onValueChange: (Float) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = valueSummary,
                style = PureRunNumericStyles.tableMetric,
                color = accentColor
            )
        }
        Slider(
            value = value,
            onValueChange = onValueChange,
            valueRange = valueRange,
            steps = steps,
            colors = SliderDefaults.colors(
                thumbColor = accentColor,
                activeTrackColor = accentColor
            )
        )
    }
}

@Composable
private fun AboutAndUpdateCard(
    versionDisplayText: String,
    updateStatusText: String,
    isCheckingUpdate: Boolean,
    onCheckUpdateClicked: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(22.dp))
            .background(MaterialTheme.colorScheme.surface)
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(
            text = stringResource(R.string.settings_section_about),
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = stringResource(R.string.settings_version_label),
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = versionDisplayText,
                style = PureRunNumericStyles.tableMetric,
                color = MaterialTheme.colorScheme.onSurface
            )
        }
        Text(
            text = updateStatusText,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(modifier = Modifier.height(2.dp))
        FilledTonalButton(
            onClick = onCheckUpdateClicked,
            enabled = !isCheckingUpdate,
            modifier = Modifier.fillMaxWidth()
        ) {
            Icon(
                imageVector = Icons.Outlined.SystemUpdate,
                contentDescription = null,
                modifier = Modifier.padding(end = 8.dp)
            )
            Text(text = stringResource(R.string.settings_check_update))
        }
    }
}
