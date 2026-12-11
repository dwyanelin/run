package com.dwyanelin.run.updater

import com.dwyanelin.run.core.domain.model.AppUpdateInfo
import com.dwyanelin.run.core.domain.model.AppVersion
import com.dwyanelin.run.core.domain.model.UpdateCheckResult
import com.dwyanelin.run.core.domain.port.AppUpdateRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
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
class AppUpdateViewModelTest {
    private val testDispatcher = StandardTestDispatcher()

    private class FakeAppUpdateRepository : AppUpdateRepository {
        override val installedVersion: AppVersion = AppVersion(106, "1.0.106")
        var nextCheckResult: UpdateCheckResult = UpdateCheckResult.UpToDate

        override suspend fun checkForUpdate(force: Boolean): UpdateCheckResult = nextCheckResult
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
    fun `stays idle on launch and opens github release url only on user confirmation`() = runTest {
        val repo = FakeAppUpdateRepository()
        val viewModel = AppUpdateViewModel(repo)
        runCurrent()
        assertEquals(UpdateCheckStatus.IDLE, viewModel.uiState.value.checkStatus)
        assertFalse(viewModel.uiState.value.showDialog)

        val releaseUrl = "https://github.com/dwyanelin/run/releases/tag/v1.0.107"
        val info = AppUpdateInfo(
            version = AppVersion(107, "1.0.107"),
            releaseNotes = "Play Protect safe release",
            releasePageUrl = releaseUrl,
            apkFileName = "PureRun-v1.0.107-release.apk",
            expectedSha256 = "a".repeat(64)
        )
        repo.nextCheckResult = UpdateCheckResult.UpdateAvailable(info)
        viewModel.checkForUpdate(force = true)
        runCurrent()

        assertEquals(UpdateCheckStatus.AVAILABLE, viewModel.uiState.value.checkStatus)
        assertTrue(viewModel.uiState.value.showDialog)

        viewModel.onOpenReleasePage()
        assertFalse(viewModel.uiState.value.showDialog)
        assertEquals(releaseUrl, viewModel.uiState.value.pendingReleasePageUrl)

        viewModel.onReleasePageLaunched()
        assertNull(viewModel.uiState.value.pendingReleasePageUrl)

        repo.nextCheckResult = UpdateCheckResult.UpToDate
        viewModel.checkForUpdate(force = true)
        runCurrent()
        assertEquals(UpdateCheckStatus.UP_TO_DATE, viewModel.uiState.value.checkStatus)

        repo.nextCheckResult = UpdateCheckResult.Failed("offline")
        viewModel.checkForUpdate(force = true)
        runCurrent()
        assertEquals(UpdateCheckStatus.FAILED, viewModel.uiState.value.checkStatus)
    }
}
