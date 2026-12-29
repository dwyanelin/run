package com.dwyanelin.run.updater

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.dwyanelin.run.core.domain.model.AppUpdateInstallState
import com.dwyanelin.run.core.domain.model.UpdateCheckResult
import com.dwyanelin.run.core.domain.port.ActiveRunController
import com.dwyanelin.run.core.domain.port.AppUpdateRepository
import com.dwyanelin.run.core.domain.port.Clock
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

public enum class UpdateCheckStatus {
    IDLE,
    CHECKING,
    UP_TO_DATE,
    AVAILABLE,
    DOWNLOADING,
    DOWNLOADED,
    INSTALLING,
    UNAVAILABLE_OUTSIDE_PLAY,
    FAILED
}

public data class AppUpdateUiState(
    val checkStatus: UpdateCheckStatus = UpdateCheckStatus.IDLE,
    val availableVersionCode: Int? = null,
    val showAvailableDialog: Boolean = false,
    val showInstallReadyDialog: Boolean = false,
    val pendingStartUpdateFlow: Boolean = false
)

@HiltViewModel
public class AppUpdateViewModel @Inject constructor(
    private val updateRepository: AppUpdateRepository,
    private val activeRunController: ActiveRunController,
    private val clock: Clock
) : ViewModel() {
    private val mutableUiState = MutableStateFlow(AppUpdateUiState())
    public val uiState: StateFlow<AppUpdateUiState> = mutableUiState.asStateFlow()

    private var lastAutoCheckTimeMillis: Long? = null
    private var dismissedAvailableVersionCode: Int? = null
    private var dismissedInstallReady: Boolean = false

    init {
        observeInstallState()
    }

    private fun observeInstallState() {
        viewModelScope.launch {
            updateRepository.observeInstallState().collect { installState ->
                when (installState) {
                    AppUpdateInstallState.DOWNLOADING -> mutableUiState.update {
                        it.copy(
                            checkStatus = UpdateCheckStatus.DOWNLOADING,
                            showAvailableDialog = false
                        )
                    }

                    AppUpdateInstallState.DOWNLOADED -> {
                        dismissedInstallReady = false
                        val showDialog = !isWorkoutActive()
                        mutableUiState.update {
                            it.copy(
                                checkStatus = UpdateCheckStatus.DOWNLOADED,
                                showAvailableDialog = false,
                                showInstallReadyDialog = showDialog
                            )
                        }
                    }

                    AppUpdateInstallState.INSTALLING -> mutableUiState.update {
                        it.copy(
                            checkStatus = UpdateCheckStatus.INSTALLING,
                            showInstallReadyDialog = false
                        )
                    }

                    AppUpdateInstallState.FAILED -> mutableUiState.update {
                        it.copy(
                            checkStatus = UpdateCheckStatus.FAILED,
                            showAvailableDialog = false,
                            showInstallReadyDialog = false
                        )
                    }

                    AppUpdateInstallState.IDLE -> Unit
                }
            }
        }
    }

    public fun onAppResumed() {
        if (!shouldRunResumeCheck()) {
            return
        }
        lastAutoCheckTimeMillis = clock.currentTimeMillis()
        checkForUpdate(userInitiated = false)
    }

    public fun checkForUpdate(userInitiated: Boolean) {
        val currentStatus = mutableUiState.value.checkStatus
        if (currentStatus == UpdateCheckStatus.CHECKING ||
            currentStatus == UpdateCheckStatus.INSTALLING
        ) {
            return
        }
        if (userInitiated) {
            dismissedAvailableVersionCode = null
            dismissedInstallReady = false
            mutableUiState.update { it.copy(checkStatus = UpdateCheckStatus.CHECKING) }
        } else {
            lastAutoCheckTimeMillis = clock.currentTimeMillis()
        }
        viewModelScope.launch {
            val result = updateRepository.checkForUpdate()
            applyCheckResult(result, userInitiated)
        }
    }

    private fun shouldRunResumeCheck(): Boolean {
        val status = mutableUiState.value.checkStatus
        val lastCheck = lastAutoCheckTimeMillis
        return when {
            isWorkoutActive() -> false
            status == UpdateCheckStatus.CHECKING || status == UpdateCheckStatus.INSTALLING -> false
            status == UpdateCheckStatus.DOWNLOADING -> true
            lastCheck == null -> true
            else -> clock.currentTimeMillis() - lastCheck >= AUTO_CHECK_COOLDOWN_MILLIS
        }
    }

    private fun applyCheckResult(result: UpdateCheckResult, userInitiated: Boolean) {
        when (result) {
            is UpdateCheckResult.UpdateAvailable -> {
                val shouldPrompt = userInitiated ||
                    (
                        !isWorkoutActive() &&
                            dismissedAvailableVersionCode != result.availableVersionCode
                        )
                mutableUiState.update {
                    it.copy(
                        checkStatus = UpdateCheckStatus.AVAILABLE,
                        availableVersionCode = result.availableVersionCode,
                        showAvailableDialog = shouldPrompt,
                        showInstallReadyDialog = false
                    )
                }
            }

            UpdateCheckResult.DownloadedReadyToInstall -> {
                val shouldPrompt = userInitiated ||
                    (!isWorkoutActive() && !dismissedInstallReady)
                mutableUiState.update {
                    it.copy(
                        checkStatus = UpdateCheckStatus.DOWNLOADED,
                        showAvailableDialog = false,
                        showInstallReadyDialog = shouldPrompt
                    )
                }
            }

            UpdateCheckResult.UpToDate -> {
                if (userInitiated) {
                    mutableUiState.update {
                        it.copy(
                            checkStatus = UpdateCheckStatus.UP_TO_DATE,
                            availableVersionCode = null,
                            showAvailableDialog = false
                        )
                    }
                }
            }

            UpdateCheckResult.UnavailableOutsidePlay -> {
                if (userInitiated) {
                    mutableUiState.update {
                        it.copy(
                            checkStatus = UpdateCheckStatus.UNAVAILABLE_OUTSIDE_PLAY,
                            availableVersionCode = null,
                            showAvailableDialog = false
                        )
                    }
                }
            }

            is UpdateCheckResult.Failed -> {
                if (userInitiated) {
                    mutableUiState.update {
                        it.copy(checkStatus = UpdateCheckStatus.FAILED)
                    }
                }
            }
        }
    }

    private fun isWorkoutActive(): Boolean =
        activeRunController.snapshot.value.activeSession != null

    public fun onStartUpdateFlow() {
        mutableUiState.update {
            it.copy(
                showAvailableDialog = false,
                pendingStartUpdateFlow = true
            )
        }
    }

    public fun onUpdateFlowLaunchAttempted(launched: Boolean) {
        mutableUiState.update { state ->
            state.copy(
                pendingStartUpdateFlow = false,
                checkStatus = if (launched) state.checkStatus else UpdateCheckStatus.FAILED
            )
        }
    }

    public fun onUpdateFlowResult(accepted: Boolean) {
        if (accepted) {
            mutableUiState.update { it.copy(checkStatus = UpdateCheckStatus.DOWNLOADING) }
        }
    }

    public fun onCompleteUpdate() {
        mutableUiState.update {
            it.copy(
                showInstallReadyDialog = false,
                checkStatus = UpdateCheckStatus.INSTALLING
            )
        }
        viewModelScope.launch {
            val completed = updateRepository.completeUpdate()
            if (!completed) {
                mutableUiState.update { it.copy(checkStatus = UpdateCheckStatus.FAILED) }
            }
        }
    }

    public fun onDismissDialog() {
        val current = mutableUiState.value
        if (current.showAvailableDialog) {
            dismissedAvailableVersionCode = current.availableVersionCode
        }
        if (current.showInstallReadyDialog) {
            dismissedInstallReady = true
        }
        mutableUiState.update {
            it.copy(
                showAvailableDialog = false,
                showInstallReadyDialog = false
            )
        }
    }

    public companion object {
        public const val AUTO_CHECK_COOLDOWN_MILLIS: Long = 2 * 60 * 1_000L
    }
}
