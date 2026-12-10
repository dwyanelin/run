package com.dwyanelin.run.feature.history

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.dwyanelin.run.core.domain.model.DurationFormatter
import com.dwyanelin.run.core.domain.model.Pace
import com.dwyanelin.run.core.domain.model.WorkoutSession
import com.dwyanelin.run.core.domain.port.WorkoutRepository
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
import kotlinx.coroutines.launch

@HiltViewModel
public class HistoryViewModel @Inject constructor(
    private val workoutRepository: WorkoutRepository
) : ViewModel() {
    private val pendingDeleteId = MutableStateFlow<String?>(null)

    public val uiState: StateFlow<HistoryUiState> = combine(
        workoutRepository.observeCompletedSessions(),
        pendingDeleteId
    ) { sessions, deleteId ->
        HistoryUiState(
            isLoading = false,
            items = sessions.map(::toListItem),
            pendingDeleteSessionId = deleteId
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
        initialValue = HistoryUiState(isLoading = true)
    )

    public fun onRequestDelete(sessionId: String) {
        pendingDeleteId.value = sessionId
    }

    public fun onDismissDeleteDialog() {
        pendingDeleteId.value = null
    }

    public fun onConfirmDelete() {
        val targetId = pendingDeleteId.value ?: return
        pendingDeleteId.value = null
        viewModelScope.launch {
            workoutRepository.deleteSession(targetId)
        }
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
        private val DATE_FORMATTER: DateTimeFormatter =
            DateTimeFormatter.ofPattern("yyyy/MM/dd HH:mm", Locale.US)

        fun formatSessionDateTime(epochMillis: Long): String = Instant.ofEpochMilli(epochMillis)
            .atZone(ZoneId.systemDefault())
            .format(DATE_FORMATTER)
    }
}
