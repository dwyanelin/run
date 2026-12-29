package com.dwyanelin.run.updater

import com.dwyanelin.run.core.domain.model.ActiveRunSnapshot
import com.dwyanelin.run.core.domain.model.AppUpdateInstallState
import com.dwyanelin.run.core.domain.model.AppVersion
import com.dwyanelin.run.core.domain.model.Distance
import com.dwyanelin.run.core.domain.model.GpsReadiness
import com.dwyanelin.run.core.domain.model.LiveRunMetrics
import com.dwyanelin.run.core.domain.model.SegmentType
import com.dwyanelin.run.core.domain.model.UpdateCheckResult
import com.dwyanelin.run.core.domain.model.WorkoutSegment
import com.dwyanelin.run.core.domain.model.WorkoutSession
import com.dwyanelin.run.core.domain.port.ActiveRunController
import com.dwyanelin.run.core.domain.port.AppUpdateRepository
import com.dwyanelin.run.core.domain.port.Clock
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test

@OptIn(ExperimentalCoroutinesApi::class)
class AppUpdateViewModelTest {
    private val testDispatcher = StandardTestDispatcher()

    private class FakeAppUpdateRepository : AppUpdateRepository {
        override val installedVersion: AppVersion = AppVersion(108, "1.0.108")
        val installStates = MutableSharedFlow<AppUpdateInstallState>(extraBufferCapacity = 4)
        var nextCheckResult: UpdateCheckResult = UpdateCheckResult.UpToDate
        var checkCalls: Int = 0
        var completeResult: Boolean = true
        var completeCalls: Int = 0

        override fun observeInstallState(): Flow<AppUpdateInstallState> = installStates

        override suspend fun checkForUpdate(): UpdateCheckResult {
            checkCalls++
            return nextCheckResult
        }

        override suspend fun completeUpdate(): Boolean {
            completeCalls++
            return completeResult
        }
    }

    private class FakeActiveRunController : ActiveRunController {
        val mutableSnapshot = MutableStateFlow(ActiveRunSnapshot.idle(GpsReadiness.READY, null))
        override val snapshot: StateFlow<ActiveRunSnapshot> = mutableSnapshot

        fun setWorkoutActive(active: Boolean) {
            if (!active) {
                mutableSnapshot.value = ActiveRunSnapshot.idle(GpsReadiness.READY, null)
                return
            }
            val seg = WorkoutSegment(
                id = "seg-1",
                orderIndex = 0,
                type = SegmentType.RUNNING,
                sequenceNumberForType = 1,
                startTimeMillis = 1_000L,
                endTimeMillis = null,
                points = emptyList(),
                distance = Distance.ZERO
            )
            val session = WorkoutSession("s1", 1_000L, null, listOf(seg))
            val metrics = LiveRunMetrics(
                currentMode = SegmentType.RUNNING,
                currentSegmentLabelNumber = 1,
                primaryRunningPace = null,
                instantRollingPace = null,
                totalDistance = Distance.ZERO,
                totalElapsedMillis = 5_000L
            )
            mutableSnapshot.value = ActiveRunSnapshot(GpsReadiness.READY, null, session, metrics)
        }

        override fun onPermissionsChanged(granted: Boolean) = Unit

        override suspend fun recoverActiveSessionIfAny() = Unit

        override suspend fun startRun() = Unit

        override suspend fun manualNextSegment(): Boolean = false

        override suspend fun stopRun(): String? = null
    }

    private class MutableClock(var nowMillis: Long = 10_000L) : Clock {
        override fun currentTimeMillis(): Long = nowMillis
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
    fun `silent startup check ignores non-actionable results while surfacing Play updates`() =
        runTest {
            val repo = FakeAppUpdateRepository()
            repo.nextCheckResult = UpdateCheckResult.UnavailableOutsidePlay
            val viewModel = AppUpdateViewModel(repo, FakeActiveRunController(), MutableClock())
            viewModel.checkForUpdate(userInitiated = false)
            runCurrent()
            assertEquals(UpdateCheckStatus.IDLE, viewModel.uiState.value.checkStatus)
            assertFalse(viewModel.uiState.value.showAvailableDialog)

            repo.nextCheckResult = UpdateCheckResult.UpdateAvailable(109)
            viewModel.checkForUpdate(userInitiated = false)
            runCurrent()
            assertEquals(UpdateCheckStatus.AVAILABLE, viewModel.uiState.value.checkStatus)
            assertEquals(109, viewModel.uiState.value.availableVersionCode)
            assertTrue(viewModel.uiState.value.showAvailableDialog)
        }

    @Test
    fun `drives Play flexible update flow through download to restart install`() = runTest {
        val repo = FakeAppUpdateRepository()
        val viewModel = AppUpdateViewModel(repo, FakeActiveRunController(), MutableClock())
        runCurrent()

        repo.nextCheckResult = UpdateCheckResult.UpdateAvailable(110)
        viewModel.checkForUpdate(userInitiated = true)
        runCurrent()
        assertEquals(UpdateCheckStatus.AVAILABLE, viewModel.uiState.value.checkStatus)
        assertTrue(viewModel.uiState.value.showAvailableDialog)

        viewModel.onStartUpdateFlow()
        assertTrue(viewModel.uiState.value.pendingStartUpdateFlow)
        assertFalse(viewModel.uiState.value.showAvailableDialog)

        viewModel.onUpdateFlowLaunchAttempted(launched = true)
        assertFalse(viewModel.uiState.value.pendingStartUpdateFlow)

        viewModel.onUpdateFlowResult(accepted = true)
        assertEquals(UpdateCheckStatus.DOWNLOADING, viewModel.uiState.value.checkStatus)

        repo.installStates.emit(AppUpdateInstallState.DOWNLOADED)
        runCurrent()
        assertEquals(UpdateCheckStatus.DOWNLOADED, viewModel.uiState.value.checkStatus)
        assertTrue(viewModel.uiState.value.showInstallReadyDialog)

        viewModel.onCompleteUpdate()
        runCurrent()
        assertEquals(1, repo.completeCalls)
        assertEquals(UpdateCheckStatus.INSTALLING, viewModel.uiState.value.checkStatus)
        assertFalse(viewModel.uiState.value.showInstallReadyDialog)
    }

    @Test
    fun `reports manual check states including outside-play and failures`() = runTest {
        val repo = FakeAppUpdateRepository()
        val viewModel = AppUpdateViewModel(repo, FakeActiveRunController(), MutableClock())
        runCurrent()

        repo.nextCheckResult = UpdateCheckResult.UpToDate
        viewModel.checkForUpdate(userInitiated = true)
        runCurrent()
        assertEquals(UpdateCheckStatus.UP_TO_DATE, viewModel.uiState.value.checkStatus)

        repo.nextCheckResult = UpdateCheckResult.UnavailableOutsidePlay
        viewModel.checkForUpdate(userInitiated = true)
        runCurrent()
        assertEquals(
            UpdateCheckStatus.UNAVAILABLE_OUTSIDE_PLAY,
            viewModel.uiState.value.checkStatus
        )

        repo.nextCheckResult = UpdateCheckResult.Failed("offline")
        viewModel.checkForUpdate(userInitiated = true)
        runCurrent()
        assertEquals(UpdateCheckStatus.FAILED, viewModel.uiState.value.checkStatus)

        repo.nextCheckResult = UpdateCheckResult.DownloadedReadyToInstall
        viewModel.checkForUpdate(userInitiated = true)
        runCurrent()
        assertEquals(UpdateCheckStatus.DOWNLOADED, viewModel.uiState.value.checkStatus)
        assertTrue(viewModel.uiState.value.showInstallReadyDialog)

        viewModel.onDismissDialog()
        assertFalse(viewModel.uiState.value.showInstallReadyDialog)
    }

    @Test
    fun `checks on resume with cooldown and suppresses dismissed version until newer or manual`() =
        runTest {
            val repo = FakeAppUpdateRepository()
            val clock = MutableClock(nowMillis = 1_000_000L)
            val viewModel = AppUpdateViewModel(repo, FakeActiveRunController(), clock)
            runCurrent()

            repo.nextCheckResult = UpdateCheckResult.UpdateAvailable(136)
            viewModel.onAppResumed()
            runCurrent()
            assertEquals(1, repo.checkCalls)
            assertTrue(viewModel.uiState.value.showAvailableDialog)

            viewModel.onDismissDialog()
            assertFalse(viewModel.uiState.value.showAvailableDialog)

            // Resume within 2-minute cooldown is throttled
            clock.nowMillis += 60_000L
            viewModel.onAppResumed()
            runCurrent()
            assertEquals(1, repo.checkCalls)

            // Resume after cooldown re-checks but does NOT re-prompt dismissed version 136
            clock.nowMillis += AppUpdateViewModel.AUTO_CHECK_COOLDOWN_MILLIS
            viewModel.onAppResumed()
            runCurrent()
            assertEquals(2, repo.checkCalls)
            assertFalse(viewModel.uiState.value.showAvailableDialog)

            // Newer version 137 prompts immediately after cooldown
            repo.nextCheckResult = UpdateCheckResult.UpdateAvailable(137)
            clock.nowMillis += AppUpdateViewModel.AUTO_CHECK_COOLDOWN_MILLIS
            viewModel.onAppResumed()
            runCurrent()
            assertEquals(3, repo.checkCalls)
            assertTrue(viewModel.uiState.value.showAvailableDialog)
            assertEquals(137, viewModel.uiState.value.availableVersionCode)

            // Dismissing 137 still allows manual check in Settings to re-open dialog
            viewModel.onDismissDialog()
            assertFalse(viewModel.uiState.value.showAvailableDialog)
            viewModel.checkForUpdate(userInitiated = true)
            runCurrent()
            assertTrue(viewModel.uiState.value.showAvailableDialog)
        }

    @Test
    fun `bypasses cooldown on resume when download is in progress to catch ready install`() =
        runTest {
            val repo = FakeAppUpdateRepository()
            val clock = MutableClock(nowMillis = 1_000_000L)
            val viewModel = AppUpdateViewModel(repo, FakeActiveRunController(), clock)
            runCurrent()

            repo.nextCheckResult = UpdateCheckResult.UpdateAvailable(136)
            viewModel.onAppResumed()
            runCurrent()
            viewModel.onStartUpdateFlow()
            viewModel.onUpdateFlowLaunchAttempted(launched = true)
            viewModel.onUpdateFlowResult(accepted = true)
            assertEquals(UpdateCheckStatus.DOWNLOADING, viewModel.uiState.value.checkStatus)

            // User switches back 10 seconds later after Play finished downloading in background
            repo.nextCheckResult = UpdateCheckResult.DownloadedReadyToInstall
            clock.nowMillis += 10_000L
            viewModel.onAppResumed()
            runCurrent()
            assertEquals(2, repo.checkCalls)
            assertEquals(UpdateCheckStatus.DOWNLOADED, viewModel.uiState.value.checkStatus)
            assertTrue(viewModel.uiState.value.showInstallReadyDialog)
        }

    @Test
    fun `defers auto check and suppresses dialogs while a workout is actively running`() = runTest {
        val repo = FakeAppUpdateRepository()
        val runController = FakeActiveRunController()
        val clock = MutableClock(nowMillis = 1_000_000L)
        val viewModel = AppUpdateViewModel(repo, runController, clock)
        runCurrent()

        runController.setWorkoutActive(true)
        repo.nextCheckResult = UpdateCheckResult.UpdateAvailable(136)

        // Resuming mid-workout skips automatic update checks completely
        viewModel.onAppResumed()
        runCurrent()
        assertEquals(0, repo.checkCalls)
        assertFalse(viewModel.uiState.value.showAvailableDialog)

        // Background download finishing mid-workout records status without interrupting runner
        repo.installStates.emit(AppUpdateInstallState.DOWNLOADED)
        runCurrent()
        assertEquals(UpdateCheckStatus.DOWNLOADED, viewModel.uiState.value.checkStatus)
        assertFalse(viewModel.uiState.value.showInstallReadyDialog)

        // Once workout stops, next resume checks immediately and prompts cleanly
        runController.setWorkoutActive(false)
        repo.nextCheckResult = UpdateCheckResult.DownloadedReadyToInstall
        viewModel.onAppResumed()
        runCurrent()
        assertEquals(1, repo.checkCalls)
        assertTrue(viewModel.uiState.value.showInstallReadyDialog)
    }
}
