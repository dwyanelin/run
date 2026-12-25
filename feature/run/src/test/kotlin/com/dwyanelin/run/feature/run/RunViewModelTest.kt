package com.dwyanelin.run.feature.run

import app.cash.turbine.test
import com.dwyanelin.run.core.domain.model.ActiveRunSnapshot
import com.dwyanelin.run.core.domain.model.Distance
import com.dwyanelin.run.core.domain.model.GeoPoint
import com.dwyanelin.run.core.domain.model.GpsReadiness
import com.dwyanelin.run.core.domain.model.LiveRunMetrics
import com.dwyanelin.run.core.domain.model.Pace
import com.dwyanelin.run.core.domain.model.PowerSaveLocationImpact
import com.dwyanelin.run.core.domain.model.SegmentType
import com.dwyanelin.run.core.domain.model.WorkoutSegment
import com.dwyanelin.run.core.domain.model.WorkoutSession
import com.dwyanelin.run.core.domain.port.ActiveRunController
import com.dwyanelin.run.core.domain.port.Clock
import com.dwyanelin.run.core.domain.port.PowerSaveMonitor
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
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
class RunViewModelTest {
    private val testDispatcher = StandardTestDispatcher()

    private class FakeActiveRunController : ActiveRunController {
        val mutableSnapshot = MutableStateFlow(
            ActiveRunSnapshot.idle(GpsReadiness.PERMISSION_REQUIRED, null)
        )
        override val snapshot: StateFlow<ActiveRunSnapshot> = mutableSnapshot

        var recoverCount: Int = 0
        var startCount: Int = 0
        var manualSplitCount: Int = 0
        var stopReturnId: String? = "completed-session-99"

        override fun onPermissionsChanged(granted: Boolean) {
            val readiness =
                if (granted) GpsReadiness.READY else GpsReadiness.PERMISSION_REQUIRED
            mutableSnapshot.value = ActiveRunSnapshot.idle(
                gpsReadiness = readiness,
                latestLocation = mutableSnapshot.value.latestLocation
            )
        }

        override suspend fun recoverActiveSessionIfAny() {
            recoverCount += 1
        }

        override suspend fun startRun() {
            startCount += 1
        }

        override suspend fun manualNextSegment(): Boolean {
            manualSplitCount += 1
            return true
        }

        override suspend fun stopRun(): String? {
            mutableSnapshot.value = ActiveRunSnapshot.idle(GpsReadiness.READY, null)
            return stopReturnId
        }
    }

    private class FakePowerSaveMonitor : PowerSaveMonitor {
        val mutableImpact = MutableStateFlow(PowerSaveLocationImpact.NONE)
        override val locationImpact: StateFlow<PowerSaveLocationImpact> = mutableImpact
        var refreshCount: Int = 0

        override fun refresh() {
            refreshCount += 1
        }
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
    fun `handles runtime permissions rationale and auto-start on grant`() = runTest {
        val controller = FakeActiveRunController()
        val powerSaveMonitor = FakePowerSaveMonitor()
        val viewModel = RunViewModel(controller, powerSaveMonitor, Clock { 61_000L })
        runCurrent()
        assertEquals(1, controller.recoverCount)

        viewModel.uiState.test {
            val initial = awaitItem()
            assertFalse(initial.isWorkoutActive)
            assertEquals(GpsReadiness.PERMISSION_REQUIRED, initial.gpsReadiness)

            viewModel.onIntent(
                RunUiIntent.OnPermissionRequestResult(
                    locationGranted = false,
                    startAfterGrant = true
                )
            )
            runCurrent()
            val rationaleState = awaitItem()
            assertTrue(rationaleState.showPermissionRationale)
            assertEquals(0, controller.startCount)

            viewModel.onIntent(
                RunUiIntent.OnPermissionRequestResult(
                    locationGranted = true,
                    startAfterGrant = true
                )
            )
            runCurrent()
            val readyState = expectMostRecentItem()
            assertFalse(readyState.showPermissionRationale)
            assertEquals(GpsReadiness.READY, readyState.gpsReadiness)
            assertEquals(1, controller.startCount)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `maps active walking freeze polylines map recenter and stop navigation`() = runTest {
        val controller = FakeActiveRunController()
        val viewModel = RunViewModel(controller, FakePowerSaveMonitor(), Clock { 61_000L })
        runCurrent()

        viewModel.uiState.test {
            awaitItem()
            val p0 = GeoPoint(25.0330, 121.5654, 4f, 2.5f, 1_000L)
            val p1 = GeoPoint(25.0340, 121.5654, 4f, 2.5f, 41_000L)
            val p2 = GeoPoint(25.0342, 121.5654, 4f, 1.5f, 61_000L)
            val runSeg = WorkoutSegment(
                id = "r1",
                orderIndex = 0,
                type = SegmentType.RUNNING,
                sequenceNumberForType = 1,
                startTimeMillis = 1_000L,
                endTimeMillis = 41_000L,
                points = listOf(p0, p1),
                distance = Distance.ofMeters(111.0)
            )
            val walkSeg = WorkoutSegment(
                id = "w1",
                orderIndex = 1,
                type = SegmentType.WALKING,
                sequenceNumberForType = 1,
                startTimeMillis = 41_000L,
                endTimeMillis = null,
                points = listOf(p1, p2),
                distance = Distance.ofMeters(22.0)
            )
            val session = WorkoutSession("s1", 1_000L, null, listOf(runSeg, walkSeg))
            val metrics = LiveRunMetrics(
                currentMode = SegmentType.WALKING,
                currentSegmentLabelNumber = 1,
                primaryRunningPace = Pace(360),
                instantRollingPace = null,
                totalDistance = Distance.ofMeters(133.0),
                totalElapsedMillis = 60_000L,
                totalSteps = 3_420
            )
            controller.mutableSnapshot.value =
                ActiveRunSnapshot(GpsReadiness.READY, p2, session, metrics)
            runCurrent()

            val active = awaitItem()
            assertTrue(active.isWorkoutActive)
            assertTrue(active.isPrimaryPaceFrozenForWalking)
            assertEquals("6'00\"", active.primaryPaceDisplay)
            assertEquals("--'--\"/km", active.instantRollingPaceDisplay)
            assertEquals("0.13", active.totalDistanceKilometersDisplay)
            assertEquals("01:00", active.totalElapsedDisplay)
            assertEquals("3,420", active.totalStepsDisplay)
            assertEquals(2, active.polylines.size)
            assertEquals(2, active.segments.size)

            viewModel.onIntent(RunUiIntent.OnMapPannedByGesture)
            viewModel.onIntent(RunUiIntent.OnToggleSegmentSheet)
            runCurrent()
            val panned = expectMostRecentItem()
            assertFalse(panned.isAutoFollowingUser)
            assertTrue(panned.isSegmentSheetExpanded)

            viewModel.onIntent(RunUiIntent.OnRecenterMapClicked)
            runCurrent()
            assertTrue(awaitItem().isAutoFollowingUser)

            viewModel.onIntent(RunUiIntent.OnLongPressStopConfirmed)
            runCurrent()
            val stopped = expectMostRecentItem()
            assertFalse(stopped.isWorkoutActive)
            assertEquals("completed-session-99", stopped.completedSessionIdToNavigate)

            viewModel.onIntent(RunUiIntent.OnSummaryNavigationConsumed)
            runCurrent()
            assertNull(awaitItem().completedSessionIdToNavigate)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `triggers manual next segment and clears visual cooldown after two seconds`() = runTest {
        val controller = FakeActiveRunController()
        val viewModel = RunViewModel(controller, FakePowerSaveMonitor(), Clock { 61_000L })
        runCurrent()

        viewModel.uiState.test {
            awaitItem()
            val p0 = GeoPoint(25.0330, 121.5654, 4f, 2.5f, 1_000L)
            val seg = WorkoutSegment(
                id = "r1",
                orderIndex = 0,
                type = SegmentType.RUNNING,
                sequenceNumberForType = 1,
                startTimeMillis = 1_000L,
                endTimeMillis = null,
                points = listOf(p0),
                distance = Distance.ofMeters(100.0)
            )
            val session = WorkoutSession("s1", 1_000L, null, listOf(seg))
            val metrics = LiveRunMetrics(
                currentMode = SegmentType.RUNNING,
                currentSegmentLabelNumber = 1,
                primaryRunningPace = Pace(360),
                instantRollingPace = Pace(355),
                totalDistance = Distance.ofMeters(100.0),
                totalElapsedMillis = 36_000L,
                totalSteps = null
            )
            controller.mutableSnapshot.value =
                ActiveRunSnapshot(GpsReadiness.READY, p0, session, metrics)
            runCurrent()

            val active = awaitItem()
            assertNull(active.totalStepsDisplay)
            assertFalse(active.isNextSegmentOnCooldown)

            viewModel.onIntent(RunUiIntent.OnNextSegmentClicked)
            runCurrent()
            assertEquals(1, controller.manualSplitCount)
            assertTrue(expectMostRecentItem().isNextSegmentOnCooldown)

            advanceTimeBy(2_100L)
            runCurrent()
            assertFalse(expectMostRecentItem().isNextSegmentOnCooldown)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `surfaces non-blocking battery saver warning dynamically and refreshes on resume`() =
        runTest {
            val controller = FakeActiveRunController()
            val powerSaveMonitor = FakePowerSaveMonitor()
            val viewModel = RunViewModel(controller, powerSaveMonitor, Clock { 61_000L })
            runCurrent()

            viewModel.uiState.test {
                assertFalse(awaitItem().showBatterySaverWarning)

                powerSaveMonitor.mutableImpact.value = PowerSaveLocationImpact.SCREEN_OFF_RESTRICTED
                runCurrent()
                assertTrue(expectMostRecentItem().showBatterySaverWarning)

                viewModel.onIntent(RunUiIntent.OnPermissionsEvaluated(locationGranted = true))
                runCurrent()
                assertEquals(1, powerSaveMonitor.refreshCount)

                powerSaveMonitor.mutableImpact.value = PowerSaveLocationImpact.NONE
                runCurrent()
                assertFalse(expectMostRecentItem().showBatterySaverWarning)
                cancelAndIgnoreRemainingEvents()
            }
        }
}
