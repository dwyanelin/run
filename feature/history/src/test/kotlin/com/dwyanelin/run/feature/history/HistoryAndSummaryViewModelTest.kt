package com.dwyanelin.run.feature.history

import androidx.lifecycle.SavedStateHandle
import app.cash.turbine.test
import com.dwyanelin.run.core.domain.model.Distance
import com.dwyanelin.run.core.domain.model.GeoPoint
import com.dwyanelin.run.core.domain.model.SegmentFilter
import com.dwyanelin.run.core.domain.model.SegmentType
import com.dwyanelin.run.core.domain.model.ShareCardAspectRatio
import com.dwyanelin.run.core.domain.model.ShareCardStyle
import com.dwyanelin.run.core.domain.model.TrendGranularity
import com.dwyanelin.run.core.domain.model.WorkoutSegment
import com.dwyanelin.run.core.domain.model.WorkoutSession
import com.dwyanelin.run.core.domain.port.Clock
import com.dwyanelin.run.core.domain.port.WorkoutRepository
import com.dwyanelin.run.core.domain.service.TrackExportFormat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test

@OptIn(ExperimentalCoroutinesApi::class)
class HistoryAndSummaryViewModelTest {
    private val testDispatcher = StandardTestDispatcher()

    private class FakeWorkoutRepository(initialSessions: List<WorkoutSession>) : WorkoutRepository {
        val state = MutableStateFlow(initialSessions.associateBy { it.id })

        override fun observeCompletedSessions(): Flow<List<WorkoutSession>> = state.map { map ->
            map.values
                .filter { !it.isActive }
                .sortedByDescending { it.startTimeMillis }
        }

        override fun observeActiveSession(): Flow<WorkoutSession?> =
            state.map { map -> map.values.firstOrNull { it.isActive } }

        override suspend fun getActiveSession(): WorkoutSession? =
            state.value.values.firstOrNull { it.isActive }

        override suspend fun getSessionById(sessionId: String): WorkoutSession? =
            state.value[sessionId]

        override suspend fun upsertSession(session: WorkoutSession) {
            state.value = state.value + (session.id to session)
        }

        override suspend fun deleteSession(sessionId: String) {
            state.value = state.value - sessionId
        }
    }

    private fun sampleSession(): WorkoutSession {
        val p0 = GeoPoint(25.0330, 121.5654, 4f, 2.5f, 1_700_000_000_000L)
        val p1 = GeoPoint(25.0420, 121.5654, 4f, 2.5f, 1_700_000_390_000L)
        val p2 = GeoPoint(25.0465, 121.5654, 4f, 1.5f, 1_700_000_690_000L)
        val runSeg = WorkoutSegment(
            id = "run-1",
            orderIndex = 0,
            type = SegmentType.RUNNING,
            sequenceNumberForType = 1,
            startTimeMillis = 1_700_000_000_000L,
            endTimeMillis = 1_700_000_390_000L,
            points = listOf(p0, p1),
            distance = Distance.ofKilometers(1.0),
            stepCount = 1_170
        )
        val walkSeg = WorkoutSegment(
            id = "walk-1",
            orderIndex = 1,
            type = SegmentType.WALKING,
            sequenceNumberForType = 1,
            startTimeMillis = 1_700_000_390_000L,
            endTimeMillis = 1_700_000_690_000L,
            points = listOf(p1, p2),
            distance = Distance.ofKilometers(0.5),
            stepCount = 500
        )
        return WorkoutSession(
            id = "session-1",
            startTimeMillis = 1_700_000_000_000L,
            endTimeMillis = 1_700_000_690_000L,
            segments = listOf(runSeg, walkSeg)
        )
    }

    @BeforeEach
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
    }

    @AfterEach
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun `history viewmodel lists workouts and deletes only after explicit confirmation`() =
        runTest {
            val repo = FakeWorkoutRepository(listOf(sampleSession()))
            val fixedClock = Clock { 1_700_000_690_000L }
            val viewModel = HistoryViewModel(repo, fixedClock)

            viewModel.uiState.test {
                awaitItem() // initial loading
                runCurrent()
                val loaded = awaitItem()
                assertFalse(loaded.isLoading)
                assertEquals(HistoryTab.LIST, loaded.selectedTab)
                assertEquals(1, loaded.items.size)
                assertEquals("1.50 km", loaded.items[0].totalDistanceText)
                assertEquals("11:30", loaded.items[0].totalDurationText)
                assertEquals("6'30\"/km", loaded.items[0].runningAveragePaceText)
                assertEquals("1.00 km", loaded.trends?.totalRunningDistanceText)
                assertEquals("6'30\"/km", loaded.trends?.overallAveragePaceText)
                assertEquals(8, loaded.trends?.buckets?.size)

                viewModel.onSelectTab(HistoryTab.TRENDS)
                runCurrent()
                assertEquals(HistoryTab.TRENDS, expectMostRecentItem().selectedTab)

                viewModel.onSelectTrendGranularity(TrendGranularity.MONTHLY)
                runCurrent()
                val monthlyState = expectMostRecentItem()
                assertEquals(TrendGranularity.MONTHLY, monthlyState.trendGranularity)
                assertEquals(6, monthlyState.trends?.buckets?.size)

                viewModel.onSelectTrendBucket(0)
                runCurrent()
                assertEquals(0, expectMostRecentItem().trends?.selectedBucketIndex)

                viewModel.onSelectTab(HistoryTab.LIST)
                runCurrent()
                expectMostRecentItem()

                viewModel.onRequestDelete("session-1")
                runCurrent()
                assertEquals("session-1", awaitItem().pendingDeleteSessionId)

                viewModel.onDismissDeleteDialog()
                runCurrent()
                assertNull(awaitItem().pendingDeleteSessionId)
                assertEquals(1, repo.state.value.size)

                viewModel.onRequestDelete("session-1")
                runCurrent()
                awaitItem()
                viewModel.onConfirmDelete()
                runCurrent()
                val afterDelete = expectMostRecentItem()
                assertTrue(afterDelete.items.isEmpty())
                assertNull(afterDelete.pendingDeleteSessionId)
                cancelAndIgnoreRemainingEvents()
            }
        }

    @Test
    fun `summary viewmodel computes running-only average pace walking time polylines and delete`() =
        runTest {
            val repo = FakeWorkoutRepository(listOf(sampleSession()))
            val handle = SavedStateHandle(mapOf(SummaryViewModel.ARG_SESSION_ID to "session-1"))
            val viewModel = SummaryViewModel(handle, repo)
            runCurrent()

            val state = viewModel.uiState.value
            assertFalse(state.isLoading)
            assertFalse(state.notFound)
            assertEquals("1.50 km", state.totalDistanceText)
            assertEquals("11:30", state.totalDurationText)
            assertEquals("1.00 km", state.totalRunningDistanceText)
            assertEquals("6'30\"/km", state.overallRunningPaceText)
            assertEquals("05:00", state.totalWalkingTimeText)
            assertEquals("1,670", state.totalStepsFormatted)
            assertEquals("180 spm", state.runningCadenceText)
            assertEquals(2, state.polylines.size)
            assertEquals(2, state.segments.size)

            viewModel.onRequestDelete()
            assertTrue(viewModel.uiState.value.showDeleteConfirmation)
            viewModel.onConfirmDelete()
            runCurrent()
            assertTrue(viewModel.uiState.value.isDeleted)
            assertNull(repo.getSessionById("session-1"))

            val missingVm = SummaryViewModel(
                SavedStateHandle(mapOf(SummaryViewModel.ARG_SESSION_ID to "unknown")),
                repo
            )
            runCurrent()
            assertTrue(missingVm.uiState.value.notFound)
        }

    @Test
    fun `summary viewmodel manages share sheet config styles aspect ratios and splits toggle`() =
        runTest {
            val base = sampleSession()
            val run2 = WorkoutSegment(
                id = "run-2",
                orderIndex = 2,
                type = SegmentType.RUNNING,
                sequenceNumberForType = 2,
                startTimeMillis = 1_700_000_690_000L,
                endTimeMillis = 1_700_001_050_000L,
                points = listOf(
                    GeoPoint(25.0465, 121.5654, 4f, 2.8f, 1_700_000_690_000L),
                    GeoPoint(25.0555, 121.5654, 4f, 2.8f, 1_700_001_050_000L)
                ),
                distance = Distance.ofKilometers(1.0),
                stepCount = 1_080
            )
            val intervalSession = WorkoutSession(
                id = "interval-1",
                startTimeMillis = base.startTimeMillis,
                endTimeMillis = 1_700_001_050_000L,
                segments = base.segments + run2
            )
            val repo = FakeWorkoutRepository(listOf(intervalSession))
            val vm = SummaryViewModel(
                SavedStateHandle(mapOf(SummaryViewModel.ARG_SESSION_ID to "interval-1")),
                repo
            )
            runCurrent()

            assertEquals(2, vm.uiState.value.runningSegmentCount)
            assertFalse(vm.uiState.value.isShareSheetVisible)

            vm.onOpenShareSheet()
            val opened = vm.uiState.value
            assertTrue(opened.isShareSheetVisible)
            assertEquals(ShareCardAspectRatio.POST_4_5, opened.shareConfig.aspectRatio)
            assertEquals(ShareCardStyle.PURE_ROUTE, opened.shareConfig.style)
            assertTrue(opened.shareConfig.showRunningSplits)
            assertEquals(2, opened.shareCardContent?.visibleRunningSplits?.size)

            vm.onSelectShareAspectRatio(ShareCardAspectRatio.STORY_9_16)
            assertEquals(ShareCardAspectRatio.STORY_9_16, vm.uiState.value.shareConfig.aspectRatio)

            // Style switching is strictly decoupled from the running splits switch
            vm.onSelectShareStyle(ShareCardStyle.TRANSPARENT_STICKER)
            assertEquals(ShareCardStyle.TRANSPARENT_STICKER, vm.uiState.value.shareConfig.style)
            assertTrue(vm.uiState.value.shareConfig.showRunningSplits)
            assertEquals(2, vm.uiState.value.shareCardContent?.visibleRunningSplits?.size)

            vm.onToggleShareRunningSplits(false)
            assertFalse(vm.uiState.value.shareConfig.showRunningSplits)
            assertTrue(vm.uiState.value.shareCardContent!!.visibleRunningSplits.isEmpty())

            vm.onSelectShareStyle(ShareCardStyle.DARK_MAP)
            assertEquals(ShareCardStyle.DARK_MAP, vm.uiState.value.shareConfig.style)
            assertFalse(vm.uiState.value.shareConfig.showRunningSplits)

            vm.onToggleShareRunningSplits(true)
            assertEquals(2, vm.uiState.value.shareCardContent?.visibleRunningSplits?.size)

            vm.onDismissShareSheet()
            assertFalse(vm.uiState.value.isShareSheetVisible)

            vm.onExportTrack(TrackExportFormat.GPX)
            val gpxExport = vm.uiState.value.pendingTrackExport
            assertEquals(TrackExportFormat.GPX, gpxExport?.format)
            assertEquals("purerun-interval-1.gpx", gpxExport?.suggestedFileName)
            assertTrue(gpxExport?.xmlContent?.contains("<gpx ") == true)
            vm.onTrackExportLaunched()
            assertNull(vm.uiState.value.pendingTrackExport)

            vm.onExportTrack(TrackExportFormat.TCX)
            val tcxExport = vm.uiState.value.pendingTrackExport
            assertEquals(TrackExportFormat.TCX, tcxExport?.format)
            assertEquals("purerun-interval-1.tcx", tcxExport?.suggestedFileName)
            assertTrue(tcxExport?.xmlContent?.contains("<TrainingCenterDatabase") == true)
            vm.onTrackExportLaunched()
            assertNull(vm.uiState.value.pendingTrackExport)
        }

    @Test
    fun `summary viewmodel filters running segments for mixed sessions without altering map`() =
        runTest {
            val base = sampleSession()
            val run2 = WorkoutSegment(
                id = "run-2",
                orderIndex = 2,
                type = SegmentType.RUNNING,
                sequenceNumberForType = 2,
                startTimeMillis = 1_700_000_690_000L,
                endTimeMillis = 1_700_001_050_000L,
                points = listOf(
                    GeoPoint(25.0465, 121.5654, 4f, 2.8f, 1_700_000_690_000L),
                    GeoPoint(25.0555, 121.5654, 4f, 2.8f, 1_700_001_050_000L)
                ),
                distance = Distance.ofKilometers(1.0),
                stepCount = 1_080
            )
            val mixedSession = WorkoutSession(
                id = "mixed-1",
                startTimeMillis = base.startTimeMillis,
                endTimeMillis = 1_700_001_050_000L,
                segments = base.segments + run2
            )
            val repo = FakeWorkoutRepository(listOf(mixedSession))
            val mixedVm = SummaryViewModel(
                SavedStateHandle(mapOf(SummaryViewModel.ARG_SESSION_ID to "mixed-1")),
                repo
            )
            runCurrent()

            assertEquals(SegmentFilter.ALL, mixedVm.uiState.value.segmentFilter)
            assertTrue(mixedVm.uiState.value.showRunningFilterChip)
            assertEquals(3, mixedVm.uiState.value.totalSegmentCount)
            assertEquals(
                listOf("run-1", "walk-1", "run-2"),
                mixedVm.uiState.value.segments.map { it.id }
            )
            assertEquals(3, mixedVm.uiState.value.polylines.size)

            mixedVm.onToggleRunningOnlyFilter()
            assertEquals(SegmentFilter.RUNNING_ONLY, mixedVm.uiState.value.segmentFilter)
            assertEquals(3, mixedVm.uiState.value.totalSegmentCount)
            assertEquals(listOf("run-1", "run-2"), mixedVm.uiState.value.segments.map { it.id })
            assertEquals(listOf(1, 2), mixedVm.uiState.value.segments.map { it.sequenceNumber })
            assertEquals(3, mixedVm.uiState.value.polylines.size)

            mixedVm.onToggleRunningOnlyFilter()
            assertEquals(SegmentFilter.ALL, mixedVm.uiState.value.segmentFilter)
            assertEquals(
                listOf("run-1", "walk-1", "run-2"),
                mixedVm.uiState.value.segments.map { it.id }
            )
        }

    @Test
    fun `summary viewmodel hides running filter chip for single-type workouts`() = runTest {
        val base = sampleSession()
        val runningOnlySession = WorkoutSession(
            id = "run-only-1",
            startTimeMillis = base.startTimeMillis,
            endTimeMillis = 1_700_000_390_000L,
            segments = listOf(base.segments.first())
        )
        val walkingOnlySession = WorkoutSession(
            id = "walk-only-1",
            startTimeMillis = 1_700_000_390_000L,
            endTimeMillis = 1_700_000_690_000L,
            segments = listOf(base.segments.last())
        )
        val repo = FakeWorkoutRepository(listOf(runningOnlySession, walkingOnlySession))

        val runOnlyVm = SummaryViewModel(
            SavedStateHandle(mapOf(SummaryViewModel.ARG_SESSION_ID to "run-only-1")),
            repo
        )
        runCurrent()
        assertFalse(runOnlyVm.uiState.value.showRunningFilterChip)
        runOnlyVm.onToggleRunningOnlyFilter()
        assertEquals(SegmentFilter.ALL, runOnlyVm.uiState.value.segmentFilter)
        assertEquals(1, runOnlyVm.uiState.value.segments.size)

        val walkOnlyVm = SummaryViewModel(
            SavedStateHandle(mapOf(SummaryViewModel.ARG_SESSION_ID to "walk-only-1")),
            repo
        )
        runCurrent()
        assertFalse(walkOnlyVm.uiState.value.showRunningFilterChip)
        walkOnlyVm.onToggleRunningOnlyFilter()
        assertEquals(SegmentFilter.ALL, walkOnlyVm.uiState.value.segmentFilter)
        assertEquals(1, walkOnlyVm.uiState.value.segments.size)
    }
}
