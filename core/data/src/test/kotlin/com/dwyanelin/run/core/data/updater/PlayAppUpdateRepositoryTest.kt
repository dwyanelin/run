package com.dwyanelin.run.core.data.updater

import androidx.activity.result.ActivityResultLauncher
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContract
import androidx.core.app.ActivityOptionsCompat
import app.cash.turbine.test
import com.dwyanelin.run.core.domain.model.AppUpdateInstallState
import com.dwyanelin.run.core.domain.model.AppVersion
import com.dwyanelin.run.core.domain.model.UpdateCheckResult
import com.google.android.play.core.install.model.InstallErrorCode
import com.google.android.play.core.install.model.InstallStatus
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class PlayAppUpdateRepositoryTest {
    private class FakePlayAppUpdateClient : PlayAppUpdateClient {
        val installStates = MutableSharedFlow<AppUpdateInstallState>(extraBufferCapacity = 4)
        var nextSnapshot: PlayUpdateInfoSnapshot = PlayUpdateInfoSnapshot.UpToDate
        var startFlowResult: Boolean = true
        var startedRawInfo: Any? = null
        var completeResult: Boolean = true

        override fun observeInstallState(): Flow<AppUpdateInstallState> = installStates

        override suspend fun fetchUpdateInfo(): PlayUpdateInfoSnapshot = nextSnapshot

        override fun startFlexibleUpdate(
            rawInfo: Any,
            launcher: ActivityResultLauncher<IntentSenderRequest>
        ): Boolean {
            startedRawInfo = rawInfo
            return startFlowResult
        }

        override suspend fun completeUpdate(): Boolean = completeResult
    }

    private fun noOpLauncher(): ActivityResultLauncher<IntentSenderRequest> =
        object : ActivityResultLauncher<IntentSenderRequest>() {
            override fun launch(input: IntentSenderRequest, options: ActivityOptionsCompat?) = Unit

            override fun unregister() = Unit

            override val contract: ActivityResultContract<IntentSenderRequest, *>
                get() = throw UnsupportedOperationException("Not used in unit test")
        }

    @Test
    fun `detects newer Play update caches handle and launches flexible flow once`() = runTest {
        val client = FakePlayAppUpdateClient()
        val handle = Any()
        client.nextSnapshot = PlayUpdateInfoSnapshot.FlexibleAvailable(
            availableVersionCode = 110,
            rawInfo = handle
        )
        val repo = PlayAppUpdateRepository(
            installedVersion = AppVersion(108, "1.0.108"),
            playClient = client
        )

        val result = repo.checkForUpdate()
        assertEquals(UpdateCheckResult.UpdateAvailable(110), result)

        assertTrue(repo.launchFlexibleUpdate(noOpLauncher()))
        assertEquals(handle, client.startedRawInfo)
        assertFalse(repo.launchFlexibleUpdate(noOpLauncher()))
    }

    @Test
    fun `treats same or older version code as up to date`() = runTest {
        val client = FakePlayAppUpdateClient()
        client.nextSnapshot = PlayUpdateInfoSnapshot.FlexibleAvailable(
            availableVersionCode = 108,
            rawInfo = Any()
        )
        val repo = PlayAppUpdateRepository(
            installedVersion = AppVersion(108, "1.0.108"),
            playClient = client
        )

        assertEquals(UpdateCheckResult.UpToDate, repo.checkForUpdate())
        assertFalse(repo.launchFlexibleUpdate(noOpLauncher()))
    }

    @Test
    fun `maps downloaded outside-play failed and complete update results`() = runTest {
        val client = FakePlayAppUpdateClient()
        val repo = PlayAppUpdateRepository(
            installedVersion = AppVersion(108, "1.0.108"),
            playClient = client
        )

        client.nextSnapshot = PlayUpdateInfoSnapshot.Downloaded
        assertEquals(UpdateCheckResult.DownloadedReadyToInstall, repo.checkForUpdate())

        client.nextSnapshot = PlayUpdateInfoSnapshot.UnavailableOutsidePlay
        assertEquals(UpdateCheckResult.UnavailableOutsidePlay, repo.checkForUpdate())

        client.nextSnapshot = PlayUpdateInfoSnapshot.Failed("network")
        assertEquals(UpdateCheckResult.Failed("network"), repo.checkForUpdate())

        assertTrue(repo.completeUpdate())
        client.completeResult = false
        assertFalse(repo.completeUpdate())
    }

    @Test
    fun `relays install state stream and maps Play Core status codes`() = runTest {
        val client = FakePlayAppUpdateClient()
        val repo = PlayAppUpdateRepository(
            installedVersion = AppVersion(108, "1.0.108"),
            playClient = client
        )

        repo.observeInstallState().test {
            client.installStates.emit(AppUpdateInstallState.DOWNLOADED)
            assertEquals(AppUpdateInstallState.DOWNLOADED, awaitItem())
            cancelAndIgnoreRemainingEvents()
        }

        assertEquals(
            AppUpdateInstallState.DOWNLOADING,
            GooglePlayAppUpdateClient.mapInstallStatus(InstallStatus.PENDING)
        )
        assertEquals(
            AppUpdateInstallState.DOWNLOADING,
            GooglePlayAppUpdateClient.mapInstallStatus(InstallStatus.DOWNLOADING)
        )
        assertEquals(
            AppUpdateInstallState.DOWNLOADED,
            GooglePlayAppUpdateClient.mapInstallStatus(InstallStatus.DOWNLOADED)
        )
        assertEquals(
            AppUpdateInstallState.INSTALLING,
            GooglePlayAppUpdateClient.mapInstallStatus(InstallStatus.INSTALLING)
        )
        assertEquals(
            AppUpdateInstallState.FAILED,
            GooglePlayAppUpdateClient.mapInstallStatus(InstallStatus.FAILED)
        )
        assertEquals(
            AppUpdateInstallState.IDLE,
            GooglePlayAppUpdateClient.mapInstallStatus(InstallStatus.CANCELED)
        )
        assertTrue(
            GooglePlayAppUpdateClient.isOutsidePlayError(InstallErrorCode.ERROR_APP_NOT_OWNED)
        )
        assertTrue(
            GooglePlayAppUpdateClient.isOutsidePlayError(InstallErrorCode.ERROR_API_NOT_AVAILABLE)
        )
        assertFalse(
            GooglePlayAppUpdateClient.isOutsidePlayError(InstallErrorCode.ERROR_INTERNAL_ERROR)
        )
    }
}
