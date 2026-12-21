package com.dwyanelin.run.feature.history

import com.dwyanelin.run.core.domain.model.Cadence
import com.dwyanelin.run.core.domain.model.SegmentType
import com.dwyanelin.run.core.domain.model.ShareCardConfig
import com.dwyanelin.run.core.domain.model.ShareCardContent
import com.dwyanelin.run.core.domain.service.TrackExportFormat

public data class HistoryListItemUiModel(
    val sessionId: String,
    val dateTimeText: String,
    val totalDistanceText: String,
    val totalDurationText: String,
    val runningAveragePaceText: String
)

public data class HistoryUiState(
    val isLoading: Boolean = true,
    val items: List<HistoryListItemUiModel> = emptyList(),
    val pendingDeleteSessionId: String? = null
)

public data class SummaryCoordinate(val latitude: Double, val longitude: Double)

public data class SummaryPolylineUiModel(
    val id: String,
    val type: SegmentType,
    val coordinates: List<SummaryCoordinate>
)

public data class SummarySegmentUiModel(
    val id: String,
    val type: SegmentType,
    val sequenceNumber: Int,
    val paceText: String,
    val distanceText: String,
    val durationText: String
)

public data class PendingTrackExport(
    val format: TrackExportFormat,
    val suggestedFileName: String,
    val xmlContent: String
)

public data class SummaryUiState(
    val isLoading: Boolean = true,
    val notFound: Boolean = false,
    val sessionId: String = "",
    val dateTimeText: String = "",
    val totalDistanceText: String = "0.00 km",
    val totalDurationText: String = "00:00",
    val totalRunningDistanceText: String = "0.00 km",
    val overallRunningPaceText: String = "--'--\"/km",
    val totalWalkingTimeText: String = "00:00",
    val totalStepsFormatted: String? = null,
    val runningCadenceText: String = Cadence.PLACEHOLDER,
    val polylines: List<SummaryPolylineUiModel> = emptyList(),
    val allPoints: List<SummaryCoordinate> = emptyList(),
    val segments: List<SummarySegmentUiModel> = emptyList(),
    val runningSegmentCount: Int = 0,
    val isShareSheetVisible: Boolean = false,
    val shareConfig: ShareCardConfig = ShareCardConfig.defaultFor(0),
    val shareCardContent: ShareCardContent? = null,
    val pendingTrackExport: PendingTrackExport? = null,
    val showDeleteConfirmation: Boolean = false,
    val isDeleted: Boolean = false
)
