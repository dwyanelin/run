package com.dwyanelin.run.core.data.updater

import androidx.activity.result.ActivityResultLauncher
import androidx.activity.result.IntentSenderRequest
import com.dwyanelin.run.core.domain.model.AppUpdateInstallState
import com.dwyanelin.run.core.domain.model.AppVersion
import com.dwyanelin.run.core.domain.model.UpdateCheckResult
import com.dwyanelin.run.core.domain.port.AppUpdateRepository
import java.util.concurrent.atomic.AtomicReference
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.Flow

@Singleton
public class PlayAppUpdateRepository @Inject constructor(
    override val installedVersion: AppVersion,
    private val playClient: PlayAppUpdateClient
) : AppUpdateRepository,
    PlayUpdateFlowLauncher {
    private val pendingUpdateHandle = AtomicReference<Any?>(null)

    override fun observeInstallState(): Flow<AppUpdateInstallState> =
        playClient.observeInstallState()

    override suspend fun checkForUpdate(): UpdateCheckResult =
        when (val snapshot = playClient.fetchUpdateInfo()) {
            PlayUpdateInfoSnapshot.UpToDate -> {
                pendingUpdateHandle.set(null)
                UpdateCheckResult.UpToDate
            }

            is PlayUpdateInfoSnapshot.FlexibleAvailable -> {
                if (snapshot.availableVersionCode > installedVersion.code) {
                    pendingUpdateHandle.set(snapshot.rawInfo)
                    UpdateCheckResult.UpdateAvailable(snapshot.availableVersionCode)
                } else {
                    pendingUpdateHandle.set(null)
                    UpdateCheckResult.UpToDate
                }
            }

            PlayUpdateInfoSnapshot.Downloaded -> {
                pendingUpdateHandle.set(null)
                UpdateCheckResult.DownloadedReadyToInstall
            }

            PlayUpdateInfoSnapshot.UnavailableOutsidePlay -> {
                pendingUpdateHandle.set(null)
                UpdateCheckResult.UnavailableOutsidePlay
            }

            is PlayUpdateInfoSnapshot.Failed -> {
                pendingUpdateHandle.set(null)
                UpdateCheckResult.Failed(snapshot.reason)
            }
        }

    override fun launchFlexibleUpdate(
        launcher: ActivityResultLauncher<IntentSenderRequest>
    ): Boolean {
        val handle = pendingUpdateHandle.getAndSet(null) ?: return false
        return playClient.startFlexibleUpdate(handle, launcher)
    }

    override suspend fun completeUpdate(): Boolean = playClient.completeUpdate()
}
