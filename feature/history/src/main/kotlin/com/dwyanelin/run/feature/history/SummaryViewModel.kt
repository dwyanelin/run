package com.dwyanelin.run.feature.history

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.dwyanelin.run.core.domain.model.Cadence
import com.dwyanelin.run.core.domain.model.DurationFormatter
import com.dwyanelin.run.core.domain.model.Pace
import com.dwyanelin.run.core.domain.model.SegmentFilter
import com.dwyanelin.run.core.domain.model.SegmentType
import com.dwyanelin.run.core.domain.model.ShareCardAspectRatio
import com.dwyanelin.run.core.domain.model.ShareCardConfig
import com.dwyanelin.run.core.domain.model.ShareCardStyle
import com.dwyanelin.run.core.domain.model.StepCountFormatter
import com.dwyanelin.run.core.domain.model.WorkoutSession
import com.dwyanelin.run.core.domain.port.WorkoutRepository
import com.dwyanelin.run.core.domain.service.ShareCardContentBuilder
import com.dwyanelin.run.core.domain.service.TrackExportFormat
import com.dwyanelin.run.core.domain.service.WorkoutTrackExporter
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

@HiltViewModel
public class SummaryViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val workoutRepository: WorkoutRepository
) : ViewModel() {
    private val sessionId: String = savedStateHandle[ARG_SESSION_ID] ?: ""
    private val shareCardContentBuilder: ShareCardContentBuilder = ShareCardContentBuilder()
    private val trackExporter: WorkoutTrackExporter = WorkoutTrackExporter()
    private var loadedSession: WorkoutSession? = null

    private val mutableUiState = MutableStateFlow(SummaryUiState(isLoading = true))
    public val uiState: StateFlow<SummaryUiState> = mutableUiState.asStateFlow()

    init {
        loadSession()
    }

    public fun onOpenShareSheet() {
        val session = loadedSession ?: return
        val runningCount = session.segments.count { it.type == SegmentType.RUNNING }
        val defaultConfig = ShareCardConfig.defaultFor(runningCount)
        val referenceEnd = session.endTimeMillis ?: session.startTimeMillis
        val content = shareCardContentBuilder.build(session, defaultConfig, referenceEnd)
        mutableUiState.update {
            it.copy(
                isShareSheetVisible = true,
                shareConfig = defaultConfig,
                shareCardContent = content
            )
        }
    }

    public fun onDismissShareSheet() {
        mutableUiState.update { it.copy(isShareSheetVisible = false) }
    }

    public fun onSelectShareAspectRatio(aspectRatio: ShareCardAspectRatio) {
        val current = mutableUiState.value.shareConfig
        updateShareConfig(
            ShareCardConfig(
                aspectRatio = aspectRatio,
                style = current.style,
                showRunningSplits = current.showRunningSplits
            )
        )
    }

    public fun onSelectShareStyle(style: ShareCardStyle) {
        val current = mutableUiState.value.shareConfig
        updateShareConfig(
            ShareCardConfig(
                aspectRatio = current.aspectRatio,
                style = style,
                showRunningSplits = current.showRunningSplits
            )
        )
    }

    public fun onToggleShareRunningSplits(show: Boolean) {
        val current = mutableUiState.value.shareConfig
        updateShareConfig(
            ShareCardConfig(
                aspectRatio = current.aspectRatio,
                style = current.style,
                showRunningSplits = show
            )
        )
    }

    private fun updateShareConfig(nextConfig: ShareCardConfig) {
        val session = loadedSession ?: return
        val referenceEnd = session.endTimeMillis ?: session.startTimeMillis
        val content = shareCardContentBuilder.build(session, nextConfig, referenceEnd)
        mutableUiState.update {
            it.copy(
                shareConfig = nextConfig,
                shareCardContent = content
            )
        }
    }

    public fun onToggleRunningOnlyFilter() {
        val session = loadedSession ?: return
        if (!session.supportsRunningSegmentFilter) {
            return
        }
        val nextFilter = mutableUiState.value.segmentFilter.toggle()
        val referenceEnd = session.endTimeMillis ?: session.startTimeMillis
        mutableUiState.update { state ->
            state.copy(
                segmentFilter = nextFilter,
                segments = mapSegmentRows(session, nextFilter, referenceEnd)
            )
        }
    }

    public fun onExportTrack(format: TrackExportFormat) {
        val session = loadedSession ?: return
        val xmlContent = trackExporter.export(session, format)
        val fileName = trackExporter.suggestedFileName(session, format)
        mutableUiState.update {
            it.copy(
                pendingTrackExport = PendingTrackExport(
                    format = format,
                    suggestedFileName = fileName,
                    xmlContent = xmlContent
                )
            )
        }
    }

    public fun onTrackExportLaunched() {
        mutableUiState.update { it.copy(pendingTrackExport = null) }
    }

    public fun onRequestDelete() {
        mutableUiState.update { it.copy(showDeleteConfirmation = true) }
    }

    public fun onDismissDeleteDialog() {
        mutableUiState.update { it.copy(showDeleteConfirmation = false) }
    }

    public fun onConfirmDelete() {
        if (sessionId.isBlank()) {
            return
        }
        viewModelScope.launch {
            workoutRepository.deleteSession(sessionId)
            mutableUiState.update {
                it.copy(
                    showDeleteConfirmation = false,
                    isDeleted = true
                )
            }
        }
    }

    private fun loadSession() {
        if (sessionId.isBlank()) {
            mutableUiState.value = SummaryUiState(isLoading = false, notFound = true)
            return
        }
        viewModelScope.launch {
            val loaded = workoutRepository.getSessionById(sessionId)
            if (loaded == null) {
                loadedSession = null
                mutableUiState.value = SummaryUiState(isLoading = false, notFound = true)
            } else {
                loadedSession = loaded
                mutableUiState.value = mapSessionToSummary(loaded)
            }
        }
    }

    private fun mapSessionToSummary(session: WorkoutSession): SummaryUiState {
        val referenceEnd = session.endTimeMillis ?: session.startTimeMillis
        val polylines = session.segments
            .filter { it.points.size >= 2 }
            .map { seg ->
                SummaryPolylineUiModel(
                    id = seg.id,
                    type = seg.type,
                    coordinates = seg.points.map { pt ->
                        SummaryCoordinate(pt.latitude, pt.longitude)
                    }
                )
            }
        val allPoints = session.segments.flatMap { seg ->
            seg.points.map { pt -> SummaryCoordinate(pt.latitude, pt.longitude) }
        }
        val segmentRows = mapSegmentRows(session, SegmentFilter.ALL, referenceEnd)
        return SummaryUiState(
            isLoading = false,
            notFound = false,
            sessionId = session.id,
            dateTimeText = HistoryViewModel.formatSessionDateTime(session.startTimeMillis),
            totalDistanceText = "${session.totalDistance.formatKilometers()} km",
            totalDurationText = DurationFormatter.formatElapsed(
                session.totalDurationMillis(referenceEnd)
            ),
            totalRunningDistanceText = "${session.totalRunningDistance.formatKilometers()} km",
            overallRunningPaceText = session.overallRunningAveragePace(referenceEnd)
                ?.formatWithUnit()
                ?: Pace.PLACEHOLDER_WITH_UNIT,
            totalWalkingTimeText = DurationFormatter.formatElapsed(
                session.totalWalkingDurationMillis(referenceEnd)
            ),
            totalStepsFormatted = if (session.totalSteps > 0) {
                StepCountFormatter.format(session.totalSteps)
            } else {
                null
            },
            runningCadenceText = session.overallRunningCadence(referenceEnd)?.format()
                ?: Cadence.PLACEHOLDER,
            polylines = polylines,
            allPoints = allPoints,
            segments = segmentRows,
            totalSegmentCount = session.segments.size,
            segmentFilter = SegmentFilter.ALL,
            showRunningFilterChip = session.supportsRunningSegmentFilter,
            runningSegmentCount = session.segmentsFor(SegmentFilter.RUNNING_ONLY).size
        )
    }

    private fun mapSegmentRows(
        session: WorkoutSession,
        filter: SegmentFilter,
        referenceEnd: Long
    ): List<SummarySegmentUiModel> = session.segmentsFor(filter).map { seg ->
        SummarySegmentUiModel(
            id = seg.id,
            type = seg.type,
            sequenceNumber = seg.sequenceNumberForType,
            paceText = seg.averagePace(referenceEnd)?.formatWithUnit()
                ?: Pace.PLACEHOLDER_WITH_UNIT,
            distanceText = "${seg.distance.formatKilometers()} km",
            durationText = DurationFormatter.formatElapsed(seg.durationMillis(referenceEnd))
        )
    }

    public companion object {
        public const val ARG_SESSION_ID: String = "sessionId"
    }
}
