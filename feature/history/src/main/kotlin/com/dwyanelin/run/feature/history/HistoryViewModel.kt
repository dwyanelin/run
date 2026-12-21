package com.dwyanelin.run.feature.history

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.dwyanelin.run.core.domain.model.DurationFormatter
import com.dwyanelin.run.core.domain.model.Pace
import com.dwyanelin.run.core.domain.model.TrendBucket
import com.dwyanelin.run.core.domain.model.TrendGranularity
import com.dwyanelin.run.core.domain.model.WorkoutSession
import com.dwyanelin.run.core.domain.port.Clock
import com.dwyanelin.run.core.domain.port.WorkoutRepository
import com.dwyanelin.run.core.domain.service.WorkoutTrendCalculator
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

@HiltViewModel
public class HistoryViewModel @Inject constructor(
    private val workoutRepository: WorkoutRepository,
    private val clock: Clock
) : ViewModel() {
    private data class HistoryViewControls(
        val selectedTab: HistoryTab = HistoryTab.LIST,
        val granularity: TrendGranularity = TrendGranularity.WEEKLY,
        val selectedBucketIndex: Int? = null,
        val pendingDeleteId: String? = null
    )

    private val trendCalculator: WorkoutTrendCalculator = WorkoutTrendCalculator()
    private val controls = MutableStateFlow(HistoryViewControls())

    public val uiState: StateFlow<HistoryUiState> = combine(
        workoutRepository.observeCompletedSessions(),
        controls
    ) { sessions, ctrl ->
        HistoryUiState(
            isLoading = false,
            selectedTab = ctrl.selectedTab,
            trendGranularity = ctrl.granularity,
            items = sessions.map(::toListItem),
            trends = buildTrendsUiModel(sessions, ctrl.granularity, ctrl.selectedBucketIndex),
            pendingDeleteSessionId = ctrl.pendingDeleteId
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
        initialValue = HistoryUiState(isLoading = true)
    )

    public fun onSelectTab(tab: HistoryTab) {
        controls.update { it.copy(selectedTab = tab) }
    }

    public fun onSelectTrendGranularity(granularity: TrendGranularity) {
        controls.update { it.copy(granularity = granularity, selectedBucketIndex = null) }
    }

    public fun onSelectTrendBucket(index: Int) {
        controls.update { it.copy(selectedBucketIndex = index) }
    }

    public fun onRequestDelete(sessionId: String) {
        controls.update { it.copy(pendingDeleteId = sessionId) }
    }

    public fun onDismissDeleteDialog() {
        controls.update { it.copy(pendingDeleteId = null) }
    }

    public fun onConfirmDelete() {
        val targetId = controls.value.pendingDeleteId ?: return
        controls.update { it.copy(pendingDeleteId = null) }
        viewModelScope.launch {
            workoutRepository.deleteSession(targetId)
        }
    }

    private fun buildTrendsUiModel(
        sessions: List<WorkoutSession>,
        granularity: TrendGranularity,
        requestedIndex: Int?
    ): HistoryTrendsUiModel {
        val nowMillis = clock.currentTimeMillis()
        val zoneOffsetMinutes = ZoneId.systemDefault()
            .rules
            .getOffset(Instant.ofEpochMilli(nowMillis))
            .totalSeconds / SECONDS_PER_MINUTE
        val summary = trendCalculator.calculate(
            sessions = sessions,
            granularity = granularity,
            nowMillis = nowMillis,
            zoneOffsetMinutes = zoneOffsetMinutes
        )
        val bucketModels = summary.buckets.map { bucket ->
            TrendBucketUiModel(
                label = formatBucketLabel(bucket, granularity),
                runningDistanceKm = bucket.runningDistance.kilometers,
                runningDistanceKmText = bucket.runningDistance.formatKilometers(),
                averagePaceSeconds = bucket.averageRunningPace?.secondsPerKilometer,
                averagePaceText = bucket.averageRunningPace?.formatWithUnit()
                    ?: Pace.PLACEHOLDER_WITH_UNIT,
                workoutCount = bucket.workoutCount
            )
        }
        val resolvedSelectedIndex = when {
            requestedIndex != null && requestedIndex in bucketModels.indices -> requestedIndex
            else -> bucketModels.indexOfLast { it.workoutCount > 0 }.takeIf { it >= 0 }
        }
        return HistoryTrendsUiModel(
            granularity = granularity,
            buckets = bucketModels,
            totalRunningDistanceText = "${summary.totalRunningDistance.formatKilometers()} km",
            overallAveragePaceText = summary.overallAverageRunningPace?.formatWithUnit()
                ?: Pace.PLACEHOLDER_WITH_UNIT,
            overallAveragePaceSeconds = summary.overallAverageRunningPace?.secondsPerKilometer,
            totalWorkouts = summary.totalWorkouts,
            selectedBucketIndex = resolvedSelectedIndex
        )
    }

    private fun formatBucketLabel(bucket: TrendBucket, granularity: TrendGranularity): String =
        when (granularity) {
            TrendGranularity.WEEKLY -> "${bucket.month}/${bucket.dayOfMonth}"
            TrendGranularity.MONTHLY -> "${bucket.month}月"
        }

    private fun toListItem(session: WorkoutSession): HistoryListItemUiModel {
        val referenceEnd = session.endTimeMillis ?: session.startTimeMillis
        return HistoryListItemUiModel(
            sessionId = session.id,
            dateTimeText = formatSessionDateTime(session.startTimeMillis),
            totalDistanceText = "${session.totalDistance.formatKilometers()} km",
            totalDurationText = DurationFormatter.formatElapsed(
                session.totalDurationMillis(referenceEnd)
            ),
            runningAveragePaceText = session.overallRunningAveragePace(referenceEnd)
                ?.formatWithUnit()
                ?: Pace.PLACEHOLDER_WITH_UNIT
        )
    }

    internal companion object {
        private const val STOP_TIMEOUT_MILLIS: Long = 5_000L
        private const val SECONDS_PER_MINUTE: Int = 60
        private val DATE_FORMATTER: DateTimeFormatter =
            DateTimeFormatter.ofPattern("yyyy/MM/dd HH:mm", Locale.US)

        fun formatSessionDateTime(epochMillis: Long): String = Instant.ofEpochMilli(epochMillis)
            .atZone(ZoneId.systemDefault())
            .format(DATE_FORMATTER)
    }
}
