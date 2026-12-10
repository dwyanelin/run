package com.dwyanelin.run.updater

import com.dwyanelin.run.core.domain.model.AppUpdateInfo
import com.dwyanelin.run.core.domain.model.AppVersion
import com.dwyanelin.run.core.domain.model.UpdateCheckResult
import com.dwyanelin.run.core.domain.model.UpdateInstallResult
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
        override val installedVersion: AppVersion = AppVersion(105, "1.0.105")
        var nextCheckResult: UpdateCheckResult = UpdateCheckResult.UpToDate
        var nextInstallResult: UpdateInstallResult =
            UpdateInstallResult.ReadyToInstall("content://purerun/PureRun-v1.0.106-release.apk")

        override suspend fun checkForUpdate(force: Boolean): UpdateCheckResult = nextCheckResult

        override suspend fun downloadAndVerifyUpdate(info: AppUpdateInfo): UpdateInstallResult =
            nextInstallResult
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
    fun `silent launch check stays idle when offline and manual check prompts update install`() =
        runTest {
            val repo = FakeAppUpdateRepository()
            repo.nextCheckResult = UpdateCheckResult.Failed("offline")

            val viewModel = AppUpdateViewModel(repo)
            runCurrent()
            assertEquals(UpdateCheckStatus.IDLE, viewModel.uiState.value.checkStatus)
            assertFalse(viewModel.uiState.value.showDialog)

            val dlBase = "https://github.com/dwyanelin/run/releases/download/v1.0.106"
            val info = AppUpdateInfo(
                version = AppVersion(106, "1.0.106"),
                releaseNotes = "New v1 release",
                apkDownloadUrl = "$dlBase/a.apk",
                checksumsDownloadUrl = "$dlBase/checksums.txt",
                apkFileName = "a.apk"
            )
            repo.nextCheckResult = UpdateCheckResult.UpdateAvailable(info)
            viewModel.checkForUpdate(force = true)
            runCurrent()

            assertEquals(UpdateCheckStatus.AVAILABLE, viewModel.uiState.value.checkStatus)
            assertTrue(viewModel.uiState.value.showDialog)

            // Checksum mismatch surfaces error cleanly without emitting install URI
            repo.nextInstallResult = UpdateInstallResult.ChecksumMismatch
            viewModel.onConfirmDownloadAndInstall()
            runCurrent()
            assertEquals(UpdateErrorType.CHECKSUM_MISMATCH, viewModel.uiState.value.errorType)
            assertNull(viewModel.uiState.value.pendingInstallContentUri)

            // Valid download emits install URI and closes dialog
            repo.nextInstallResult = UpdateInstallResult.ReadyToInstall("content://purerun/a.apk")
            viewModel.onConfirmDownloadAndInstall()
            runCurrent()
            assertFalse(viewModel.uiState.value.showDialog)
            assertEquals(
                "content://purerun/a.apk",
                viewModel.uiState.value.pendingInstallContentUri
            )

            viewModel.onInstallIntentConsumed()
            assertNull(viewModel.uiState.value.pendingInstallContentUri)
        }
}
