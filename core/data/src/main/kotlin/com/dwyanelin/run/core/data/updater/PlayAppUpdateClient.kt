package com.dwyanelin.run.core.data.updater

import androidx.activity.result.ActivityResultLauncher
import androidx.activity.result.IntentSenderRequest
import com.dwyanelin.run.core.domain.model.AppUpdateInstallState
import com.google.android.play.core.appupdate.AppUpdateInfo
import com.google.android.play.core.appupdate.AppUpdateManager
import com.google.android.play.core.appupdate.AppUpdateOptions
import com.google.android.play.core.install.InstallException
import com.google.android.play.core.install.InstallStateUpdatedListener
import com.google.android.play.core.install.model.AppUpdateType
import com.google.android.play.core.install.model.InstallErrorCode
import com.google.android.play.core.install.model.InstallStatus
import com.google.android.play.core.install.model.UpdateAvailability
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await

public sealed interface PlayUpdateInfoSnapshot {
    public object UpToDate : PlayUpdateInfoSnapshot

    public data class FlexibleAvailable(
        val availableVersionCode: Int,
        val rawInfo: Any
    ) : PlayUpdateInfoSnapshot

    public object Downloaded : PlayUpdateInfoSnapshot

    public object UnavailableOutsidePlay : PlayUpdateInfoSnapshot

    public data class Failed(
        val reason: String
    ) : PlayUpdateInfoSnapshot
}

public interface PlayAppUpdateClient {
    public fun observeInstallState(): Flow<AppUpdateInstallState>

    public suspend fun fetchUpdateInfo(): PlayUpdateInfoSnapshot

    public fun startFlexibleUpdate(
        rawInfo: Any,
        launcher: ActivityResultLauncher<IntentSenderRequest>
    ): Boolean

    public suspend fun completeUpdate(): Boolean
}

@Singleton
public class GooglePlayAppUpdateClient @Inject constructor(
    private val appUpdateManager: AppUpdateManager
) : PlayAppUpdateClient {
    override fun observeInstallState(): Flow<AppUpdateInstallState> = callbackFlow {
        val listener = InstallStateUpdatedListener { state ->
            trySend(mapInstallStatus(state.installStatus()))
        }
        appUpdateManager.registerListener(listener)
        awaitClose {
            appUpdateManager.unregisterListener(listener)
        }
    }

    @Suppress("TooGenericExceptionCaught")
    // Unavoidable: Play Core Tasks can throw runtime/binder exceptions on uncertified builds.
    override suspend fun fetchUpdateInfo(): PlayUpdateInfoSnapshot = try {
        val info = appUpdateManager.appUpdateInfo.await()
        mapAppUpdateInfo(info)
    } catch (e: InstallException) {
        if (isOutsidePlayError(e.errorCode)) {
            PlayUpdateInfoSnapshot.UnavailableOutsidePlay
        } else {
            PlayUpdateInfoSnapshot.Failed(e.message ?: "Play Core error ${e.errorCode}")
        }
    } catch (e: Exception) {
        PlayUpdateInfoSnapshot.Failed(e.message ?: "Unexpected Play update error")
    }

    override fun startFlexibleUpdate(
        rawInfo: Any,
        launcher: ActivityResultLauncher<IntentSenderRequest>
    ): Boolean {
        val info = rawInfo as? AppUpdateInfo ?: return false
        val options = AppUpdateOptions.defaultOptions(AppUpdateType.FLEXIBLE)
        return appUpdateManager.startUpdateFlowForResult(info, launcher, options)
    }

    @Suppress("TooGenericExceptionCaught")
    // Unavoidable: Play Core completeUpdate task can fail across binder/IPC boundaries.
    override suspend fun completeUpdate(): Boolean = try {
        appUpdateManager.completeUpdate().await()
        true
    } catch (_: Exception) {
        false
    }

    internal companion object {
        internal fun mapAppUpdateInfo(info: AppUpdateInfo): PlayUpdateInfoSnapshot = when {
            info.installStatus() == InstallStatus.DOWNLOADED -> PlayUpdateInfoSnapshot.Downloaded
            info.updateAvailability() == UpdateAvailability.UPDATE_AVAILABLE &&
                info.isUpdateTypeAllowed(AppUpdateType.FLEXIBLE) ->
                PlayUpdateInfoSnapshot.FlexibleAvailable(
                    availableVersionCode = info.availableVersionCode(),
                    rawInfo = info
                )

            else -> PlayUpdateInfoSnapshot.UpToDate
        }

        internal fun mapInstallStatus(installStatus: Int): AppUpdateInstallState =
            when (installStatus) {
                InstallStatus.PENDING,
                InstallStatus.DOWNLOADING -> AppUpdateInstallState.DOWNLOADING

                InstallStatus.DOWNLOADED -> AppUpdateInstallState.DOWNLOADED
                InstallStatus.INSTALLING -> AppUpdateInstallState.INSTALLING
                InstallStatus.FAILED -> AppUpdateInstallState.FAILED
                else -> AppUpdateInstallState.IDLE
            }

        internal fun isOutsidePlayError(errorCode: Int): Boolean =
            errorCode == InstallErrorCode.ERROR_APP_NOT_OWNED ||
                errorCode == InstallErrorCode.ERROR_INSTALL_NOT_ALLOWED ||
                errorCode == InstallErrorCode.ERROR_API_NOT_AVAILABLE
    }
}
