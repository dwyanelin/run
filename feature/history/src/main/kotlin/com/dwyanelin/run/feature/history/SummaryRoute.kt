package com.dwyanelin.run.feature.history

import android.content.Context
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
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
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.dwyanelin.run.core.designsystem.component.SegmentBreakdownRow
import com.dwyanelin.run.core.designsystem.component.SegmentRowUiModel
import com.dwyanelin.run.core.designsystem.theme.DarkMapStyle
import com.dwyanelin.run.core.designsystem.theme.LightMapStyle
import com.dwyanelin.run.core.designsystem.theme.LocalPureRunIsDarkTheme
import com.dwyanelin.run.core.designsystem.theme.LocalPureRunSemanticColors
import com.dwyanelin.run.core.designsystem.theme.PureRunNumericStyles
import com.dwyanelin.run.core.domain.model.Cadence
import com.dwyanelin.run.core.domain.model.SegmentFilter
import com.dwyanelin.run.core.domain.model.SegmentType
import com.dwyanelin.run.core.domain.model.ShareCardStyle
import com.dwyanelin.run.core.domain.service.TrackExportFormat
import com.google.android.gms.maps.CameraUpdateFactory
import com.google.android.gms.maps.GoogleMap as GmsGoogleMap
import com.google.android.gms.maps.model.CameraPosition
import com.google.android.gms.maps.model.JointType
import com.google.android.gms.maps.model.LatLng
import com.google.android.gms.maps.model.LatLngBounds
import com.google.android.gms.maps.model.MapStyleOptions
import com.google.android.gms.maps.model.RoundCap
import com.google.maps.android.compose.GoogleMap
import com.google.maps.android.compose.MapEffect
import com.google.maps.android.compose.MapProperties
import com.google.maps.android.compose.MapUiSettings
import com.google.maps.android.compose.MapsComposeExperimentalApi
import com.google.maps.android.compose.Polyline
import com.google.maps.android.compose.rememberCameraPositionState
import java.io.IOException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private val DefaultSummaryLatLng = LatLng(25.0330, 121.5654)
private const val SINGLE_POINT_ZOOM = 16.5f
private val ROUTE_BOUNDS_PADDING = 56.dp
private const val SUMMARY_POLYLINE_WIDTH_PX = 14f

@Composable
public fun SummaryRoute(
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: SummaryViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    var googleMapRef by remember { mutableStateOf<GmsGoogleMap?>(null) }
    var mapViewSize by remember { mutableStateOf(IntSize.Zero) }
    var mapSnapshot by remember { mutableStateOf<MapSnapshotData?>(null) }
    var isExporting by remember { mutableStateOf(false) }
    val isDarkTheme = LocalPureRunIsDarkTheme.current

    LaunchedEffect(isDarkTheme) {
        mapSnapshot = null
    }

    val chooserTitle = stringResource(R.string.share_chooser_title)
    val savedSuccessMsg = stringResource(R.string.share_saved_gallery_success)
    val savedFailedMsg = stringResource(R.string.share_saved_gallery_failed)
    val shareFailedMsg = stringResource(R.string.share_dispatch_failed)
    val exportGpxSuccessMsg = stringResource(R.string.summary_export_gpx_success)
    val exportTcxSuccessMsg = stringResource(R.string.summary_export_tcx_success)
    val exportTrackFailedMsg = stringResource(R.string.summary_export_failed)
    var activeTrackExport by remember { mutableStateOf<PendingTrackExport?>(null) }

    val handleTrackUriResult: (Uri?) -> Unit = { uri ->
        val pending = activeTrackExport
        activeTrackExport = null
        if (uri != null && pending != null) {
            scope.launch {
                val ok = writeTrackXmlToUri(context, uri, pending.xmlContent)
                val message = when {
                    !ok -> exportTrackFailedMsg
                    pending.format == TrackExportFormat.GPX -> exportGpxSuccessMsg
                    else -> exportTcxSuccessMsg
                }
                snackbarHostState.showSnackbar(message)
            }
        }
    }

    val gpxDocumentLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument(TrackExportFormat.GPX.mimeType),
        onResult = handleTrackUriResult
    )
    val tcxDocumentLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument(TrackExportFormat.TCX.mimeType),
        onResult = handleTrackUriResult
    )

    LaunchedEffect(state.pendingTrackExport) {
        val pending = state.pendingTrackExport ?: return@LaunchedEffect
        activeTrackExport = pending
        viewModel.onTrackExportLaunched()
        when (pending.format) {
            TrackExportFormat.GPX -> gpxDocumentLauncher.launch(pending.suggestedFileName)
            TrackExportFormat.TCX -> tcxDocumentLauncher.launch(pending.suggestedFileName)
        }
    }

    LaunchedEffect(state.isDeleted) {
        if (state.isDeleted) {
            onBack()
        }
    }

    val captureSnapshot = {
        val map = googleMapRef
        if (map != null) {
            captureMapSnapshotWithRouteBounds(
                googleMap = map,
                allPoints = state.allPoints,
                mapViewSize = mapViewSize,
                onCaptured = { captured -> mapSnapshot = captured }
            )
        }
    }

    val openShareSheetWithSnapshot = {
        captureSnapshot()
        viewModel.onOpenShareSheet()
    }

    val exportFileName = "purerun-${state.sessionId.ifBlank { "workout" }}.png"

    SummaryScreen(
        state = state,
        snackbarHostState = snackbarHostState,
        onBack = onBack,
        onOpenShareSheet = openShareSheetWithSnapshot,
        onToggleRunningOnlyFilter = viewModel::onToggleRunningOnlyFilter,
        onExportTrack = viewModel::onExportTrack,
        onRequestDelete = viewModel::onRequestDelete,
        onDismissDeleteDialog = viewModel::onDismissDeleteDialog,
        onConfirmDelete = viewModel::onConfirmDelete,
        onMapReady = { map -> googleMapRef = map },
        onMapSizeChanged = { size -> mapViewSize = size },
        modifier = modifier
    )

    val shareContent = state.shareCardContent
    if (state.isShareSheetVisible && shareContent != null) {
        SharePreviewBottomSheet(
            content = shareContent,
            config = state.shareConfig,
            dateTimeText = state.dateTimeText,
            runningSegmentCount = state.runningSegmentCount,
            mapSnapshot = mapSnapshot,
            isExporting = isExporting,
            onSelectAspectRatio = viewModel::onSelectShareAspectRatio,
            onSelectStyle = { style ->
                if (style == ShareCardStyle.DARK_MAP && mapSnapshot == null) {
                    captureSnapshot()
                }
                viewModel.onSelectShareStyle(style)
            },
            onToggleRunningSplits = viewModel::onToggleShareRunningSplits,
            onShareBitmap = { bitmap ->
                scope.launch {
                    isExporting = true
                    val ok = withContext(Dispatchers.IO) {
                        ShareImageExporter.sharePng(
                            context = context,
                            bitmap = bitmap,
                            fileName = exportFileName,
                            chooserTitle = chooserTitle
                        )
                    }
                    isExporting = false
                    if (!ok) {
                        snackbarHostState.showSnackbar(shareFailedMsg)
                    }
                }
            },
            onSaveBitmap = { bitmap ->
                scope.launch {
                    isExporting = true
                    val saved = withContext(Dispatchers.IO) {
                        ShareImageExporter.savePngToGallery(
                            context = context,
                            bitmap = bitmap,
                            fileName = exportFileName
                        )
                    }
                    isExporting = false
                    viewModel.onDismissShareSheet()
                    snackbarHostState.showSnackbar(if (saved) savedSuccessMsg else savedFailedMsg)
                }
            },
            onDismiss = viewModel::onDismissShareSheet
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
public fun SummaryScreen(
    state: SummaryUiState,
    onBack: () -> Unit,
    onOpenShareSheet: () -> Unit,
    onRequestDelete: () -> Unit,
    onDismissDeleteDialog: () -> Unit,
    onConfirmDelete: () -> Unit,
    modifier: Modifier = Modifier,
    snackbarHostState: SnackbarHostState = remember { SnackbarHostState() },
    onToggleRunningOnlyFilter: () -> Unit = {},
    onExportTrack: (TrackExportFormat) -> Unit = {},
    onMapReady: (GmsGoogleMap) -> Unit = {},
    onMapSizeChanged: (IntSize) -> Unit = {}
) {
    if (state.showDeleteConfirmation) {
        DeleteWorkoutConfirmationDialog(
            onDismiss = onDismissDeleteDialog,
            onConfirm = onConfirmDelete
        )
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(text = stringResource(R.string.summary_title))
                        if (state.dateTimeText.isNotEmpty()) {
                            Text(
                                text = state.dateTimeText,
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Outlined.ArrowBack,
                            contentDescription = stringResource(R.string.history_back)
                        )
                    }
                },
                actions = {
                    if (!state.isLoading && !state.notFound) {
                        IconButton(onClick = onOpenShareSheet) {
                            Icon(
                                imageVector = Icons.Outlined.Share,
                                contentDescription = stringResource(R.string.summary_share_action)
                            )
                        }
                        IconButton(onClick = onRequestDelete) {
                            Icon(
                                imageVector = Icons.Outlined.DeleteOutline,
                                contentDescription = stringResource(R.string.history_delete_action)
                            )
                        }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background,
                    titleContentColor = MaterialTheme.colorScheme.onBackground,
                    navigationIconContentColor = MaterialTheme.colorScheme.onBackground,
                    actionIconContentColor = MaterialTheme.colorScheme.onBackground
                )
            )
        }
    ) { innerPadding ->
        when {
            state.isLoading -> {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
                }
            }

            state.notFound -> {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = stringResource(R.string.summary_not_found),
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            else -> {
                SummaryBody(
                    state = state,
                    onToggleRunningOnlyFilter = onToggleRunningOnlyFilter,
                    onExportTrack = onExportTrack,
                    onMapReady = onMapReady,
                    onMapSizeChanged = onMapSizeChanged,
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                )
            }
        }
    }
}

@Composable
private fun SummaryBody(
    state: SummaryUiState,
    onToggleRunningOnlyFilter: () -> Unit,
    onExportTrack: (TrackExportFormat) -> Unit,
    onMapReady: (GmsGoogleMap) -> Unit,
    onMapSizeChanged: (IntSize) -> Unit,
    modifier: Modifier = Modifier
) {
    val rows = state.segments.map { seg ->
        val isRun = seg.type == SegmentType.RUNNING
        val label = if (isRun) {
            stringResource(R.string.summary_segment_label_running, seg.sequenceNumber)
        } else {
            stringResource(R.string.summary_segment_label_walking, seg.sequenceNumber)
        }
        SegmentRowUiModel(
            id = seg.id,
            isRunning = isRun,
            label = label,
            paceText = seg.paceText,
            distanceText = seg.distanceText,
            durationText = seg.durationText,
            isActive = false
        )
    }

    LazyColumn(
        modifier = modifier,
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item(key = "summary_map") {
            SummaryRouteMapCard(
                polylines = state.polylines,
                allPoints = state.allPoints,
                onMapReady = onMapReady,
                onMapSizeChanged = onMapSizeChanged
            )
        }
        item(key = "summary_kpis") {
            SummaryKpiCard(state = state)
        }
        item(key = "summary_segments_header") {
            SummarySegmentsHeader(
                visibleCount = rows.size,
                totalCount = state.totalSegmentCount,
                segmentFilter = state.segmentFilter,
                showFilterChip = state.showRunningFilterChip,
                onToggleRunningOnlyFilter = onToggleRunningOnlyFilter
            )
        }
        items(items = rows, key = { it.id }) { row ->
            SegmentBreakdownRow(
                item = row,
                modifier = Modifier.animateItem()
            )
        }
        item(key = "summary_track_export") {
            SummaryTrackExportCard(onExportTrack = onExportTrack)
        }
    }
}

@Composable
private fun SummarySegmentsHeader(
    visibleCount: Int,
    totalCount: Int,
    segmentFilter: SegmentFilter,
    showFilterChip: Boolean,
    onToggleRunningOnlyFilter: () -> Unit
) {
    val isRunningOnly = segmentFilter == SegmentFilter.RUNNING_ONLY
    val headerText = if (isRunningOnly) {
        stringResource(R.string.summary_segments_header_filtered, visibleCount, totalCount)
    } else {
        stringResource(R.string.summary_segments_header, totalCount)
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = headerText,
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onBackground
        )
        if (showFilterChip) {
            FilterChip(
                selected = isRunningOnly,
                onClick = onToggleRunningOnlyFilter,
                label = {
                    Text(
                        text = stringResource(R.string.summary_filter_running_only),
                        style = MaterialTheme.typography.labelLarge
                    )
                },
                leadingIcon = if (isRunningOnly) {
                    {
                        Icon(
                            imageVector = Icons.Outlined.Check,
                            contentDescription = null,
                            modifier = Modifier.size(FilterChipDefaults.IconSize)
                        )
                    }
                } else {
                    null
                },
                shape = CircleShape,
                colors = FilterChipDefaults.filterChipColors(
                    containerColor = MaterialTheme.colorScheme.surfaceContainer,
                    labelColor = MaterialTheme.colorScheme.onSurfaceVariant,
                    selectedContainerColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.14f),
                    selectedLabelColor = MaterialTheme.colorScheme.primary,
                    selectedLeadingIconColor = MaterialTheme.colorScheme.primary
                ),
                border = FilterChipDefaults.filterChipBorder(
                    enabled = true,
                    selected = isRunningOnly,
                    borderColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.45f),
                    selectedBorderColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.55f),
                    borderWidth = 1.dp,
                    selectedBorderWidth = 1.dp
                )
            )
        }
    }
}

@Composable
private fun SummaryTrackExportCard(onExportTrack: (TrackExportFormat) -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 6.dp)
            .clip(RoundedCornerShape(20.dp))
            .background(MaterialTheme.colorScheme.surface)
            .padding(18.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text(
            text = stringResource(R.string.summary_export_section_title),
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface
        )
        Text(
            text = stringResource(R.string.summary_export_section_hint),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            OutlinedButton(
                onClick = { onExportTrack(TrackExportFormat.GPX) },
                modifier = Modifier.weight(1f)
            ) {
                Icon(
                    imageVector = Icons.Outlined.Download,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(text = stringResource(R.string.summary_export_gpx))
            }
            OutlinedButton(
                onClick = { onExportTrack(TrackExportFormat.TCX) },
                modifier = Modifier.weight(1f)
            ) {
                Icon(
                    imageVector = Icons.Outlined.Download,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(text = stringResource(R.string.summary_export_tcx))
            }
        }
    }
}

private suspend fun writeTrackXmlToUri(context: Context, uri: Uri, content: String): Boolean =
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

@OptIn(MapsComposeExperimentalApi::class)
@Composable
private fun SummaryRouteMapCard(
    polylines: List<SummaryPolylineUiModel>,
    allPoints: List<SummaryCoordinate>,
    onMapReady: (GmsGoogleMap) -> Unit,
    onMapSizeChanged: (IntSize) -> Unit
) {
    val initialCenter = allPoints.firstOrNull()?.let { LatLng(it.latitude, it.longitude) }
        ?: DefaultSummaryLatLng
    val routeBoundsPaddingPx = with(LocalDensity.current) { ROUTE_BOUNDS_PADDING.roundToPx() }
    val cameraPositionState = rememberCameraPositionState {
        position = CameraPosition.fromLatLngZoom(initialCenter, SINGLE_POINT_ZOOM)
    }
    var isMapLoaded by remember { mutableStateOf(false) }

    LaunchedEffect(isMapLoaded, allPoints, routeBoundsPaddingPx) {
        if (!isMapLoaded || allPoints.isEmpty()) {
            return@LaunchedEffect
        }
        if (allPoints.size == 1) {
            val single = LatLng(allPoints.first().latitude, allPoints.first().longitude)
            runCatching {
                cameraPositionState.move(
                    CameraUpdateFactory.newLatLngZoom(single, SINGLE_POINT_ZOOM)
                )
            }
            return@LaunchedEffect
        }
        val builder = LatLngBounds.Builder()
        allPoints.forEach { builder.include(LatLng(it.latitude, it.longitude)) }
        runCatching {
            cameraPositionState.move(
                CameraUpdateFactory.newLatLngBounds(builder.build(), routeBoundsPaddingPx)
            )
        }
    }

    val isDarkTheme = LocalPureRunIsDarkTheme.current
    val mapStyleJson = if (isDarkTheme) DarkMapStyle.JSON else LightMapStyle.JSON
    val mapProperties = remember(mapStyleJson) {
        MapProperties(mapStyleOptions = MapStyleOptions(mapStyleJson))
    }
    val mapUiSettings = remember {
        MapUiSettings(
            zoomControlsEnabled = false,
            myLocationButtonEnabled = false,
            compassEnabled = false,
            mapToolbarEnabled = false
        )
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(260.dp)
            .onSizeChanged(onMapSizeChanged)
            .clip(RoundedCornerShape(22.dp))
            .background(MaterialTheme.colorScheme.surface),
        contentAlignment = Alignment.Center
    ) {
        if (allPoints.isEmpty()) {
            Text(
                text = stringResource(R.string.summary_no_route_points),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        } else {
            val semantic = LocalPureRunSemanticColors.current
            GoogleMap(
                modifier = Modifier.fillMaxSize(),
                cameraPositionState = cameraPositionState,
                properties = mapProperties,
                uiSettings = mapUiSettings,
                onMapLoaded = { isMapLoaded = true }
            ) {
                MapEffect(Unit) { map ->
                    onMapReady(map)
                }
                for (line in polylines) {
                    val color = when (line.type) {
                        SegmentType.RUNNING -> semantic.runningAccent
                        SegmentType.WALKING -> semantic.walkingAccent
                    }
                    Polyline(
                        points = line.coordinates.map { LatLng(it.latitude, it.longitude) },
                        color = color,
                        width = SUMMARY_POLYLINE_WIDTH_PX,
                        jointType = JointType.ROUND,
                        startCap = RoundCap(),
                        endCap = RoundCap()
                    )
                }
            }
        }
    }
}

@Composable
private fun SummaryKpiCard(state: SummaryUiState) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(22.dp))
            .background(MaterialTheme.colorScheme.surface)
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Column(horizontalAlignment = Alignment.Start) {
            Text(
                text = stringResource(R.string.summary_kpi_running_pace),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = state.overallRunningPaceText,
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.primary
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            SummaryKpiTile(
                label = stringResource(R.string.summary_kpi_total_distance),
                value = state.totalDistanceText,
                modifier = Modifier.weight(1f)
            )
            SummaryKpiTile(
                label = stringResource(R.string.summary_kpi_total_time),
                value = state.totalDurationText,
                modifier = Modifier.weight(1f)
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            SummaryKpiTile(
                label = stringResource(R.string.summary_kpi_running_distance),
                value = state.totalRunningDistanceText,
                modifier = Modifier.weight(1f)
            )
            SummaryKpiTile(
                label = stringResource(R.string.summary_kpi_walking_time),
                value = state.totalWalkingTimeText,
                modifier = Modifier.weight(1f)
            )
        }

        val stepsDisplay = state.totalStepsFormatted?.let { formatted ->
            stringResource(R.string.summary_steps_value, formatted)
        } ?: Cadence.PLACEHOLDER
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            SummaryKpiTile(
                label = stringResource(R.string.summary_kpi_total_steps),
                value = stepsDisplay,
                modifier = Modifier.weight(1f)
            )
            SummaryKpiTile(
                label = stringResource(R.string.summary_kpi_running_cadence),
                value = state.runningCadenceText,
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
private fun SummaryKpiTile(label: String, value: String, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(MaterialTheme.colorScheme.surfaceContainer)
            .padding(horizontal = 14.dp, vertical = 12.dp)
    ) {
        Text(
            text = value,
            style = PureRunNumericStyles.secondaryMetric,
            color = MaterialTheme.colorScheme.onSurface
        )
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

private fun captureMapSnapshotWithRouteBounds(
    googleMap: GmsGoogleMap,
    allPoints: List<SummaryCoordinate>,
    mapViewSize: IntSize,
    onCaptured: (MapSnapshotData) -> Unit
) {
    googleMap.snapshot { captured ->
        if (captured != null) {
            val bounds = projectRouteBoundsToSnapshotPx(
                googleMap = googleMap,
                allPoints = allPoints,
                mapViewSize = mapViewSize,
                snapshotWidth = captured.width,
                snapshotHeight = captured.height
            )
            onCaptured(MapSnapshotData(bitmap = captured, routeBoundsPx = bounds))
        }
    }
}

private fun projectRouteBoundsToSnapshotPx(
    googleMap: GmsGoogleMap,
    allPoints: List<SummaryCoordinate>,
    mapViewSize: IntSize,
    snapshotWidth: Int,
    snapshotHeight: Int
): FloatRect? {
    if (allPoints.size < 2) {
        return null
    }
    return runCatching {
        val projection = googleMap.projection
        val scaleX = if (mapViewSize.width > 0) {
            snapshotWidth.toFloat() / mapViewSize.width.toFloat()
        } else {
            1f
        }
        val scaleY = if (mapViewSize.height > 0) {
            snapshotHeight.toFloat() / mapViewSize.height.toFloat()
        } else {
            1f
        }
        var minX = Float.POSITIVE_INFINITY
        var maxX = Float.NEGATIVE_INFINITY
        var minY = Float.POSITIVE_INFINITY
        var maxY = Float.NEGATIVE_INFINITY
        for (coord in allPoints) {
            val pt = projection.toScreenLocation(LatLng(coord.latitude, coord.longitude))
            val x = pt.x * scaleX
            val y = pt.y * scaleY
            if (x < minX) minX = x
            if (x > maxX) maxX = x
            if (y < minY) minY = y
            if (y > maxY) maxY = y
        }
        FloatRect(left = minX, top = minY, right = maxX, bottom = maxY)
    }.getOrNull()
}
