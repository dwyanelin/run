package com.dwyanelin.run.updater

import com.dwyanelin.run.core.domain.model.AppUpdateInstallState
import com.dwyanelin.run.core.domain.model.AppVersion
import com.dwyanelin.run.core.domain.model.UpdateCheckResult
import com.dwyanelin.run.core.domain.port.AppUpdateRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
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
        var completeResult: Boolean = true
        var completeCalls: Int = 0

        override fun observeInstallState(): Flow<AppUpdateInstallState> = installStates

        override suspend fun checkForUpdate(): UpdateCheckResult = nextCheckResult

        override suspend fun completeUpdate(): Boolean {
            completeCalls++
            return completeResult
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
    fun `silent startup check ignores non-actionable results while surfacing Play updates`() =
        runTest {
            val repo = FakeAppUpdateRepository()
            repo.nextCheckResult = UpdateCheckResult.UnavailableOutsidePlay
            val viewModel = AppUpdateViewModel(repo)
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
        val viewModel = AppUpdateViewModel(repo)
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
        val viewModel = AppUpdateViewModel(repo)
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
}
