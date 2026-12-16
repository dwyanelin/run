package com.dwyanelin.run.updater

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.dwyanelin.run.core.domain.model.AppUpdateInstallState
import com.dwyanelin.run.core.domain.model.UpdateCheckResult
import com.dwyanelin.run.core.domain.port.AppUpdateRepository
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
    private val updateRepository: AppUpdateRepository
) : ViewModel() {
    private val mutableUiState = MutableStateFlow(AppUpdateUiState())
    public val uiState: StateFlow<AppUpdateUiState> = mutableUiState.asStateFlow()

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

                    AppUpdateInstallState.DOWNLOADED -> mutableUiState.update {
                        it.copy(
                            checkStatus = UpdateCheckStatus.DOWNLOADED,
                            showAvailableDialog = false,
                            showInstallReadyDialog = true
                        )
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

    public fun checkForUpdate(userInitiated: Boolean) {
        if (mutableUiState.value.checkStatus == UpdateCheckStatus.CHECKING) {
            return
        }
        if (userInitiated) {
            mutableUiState.update { it.copy(checkStatus = UpdateCheckStatus.CHECKING) }
        }
        viewModelScope.launch {
            when (val result = updateRepository.checkForUpdate()) {
                is UpdateCheckResult.UpdateAvailable -> mutableUiState.update {
                    it.copy(
                        checkStatus = UpdateCheckStatus.AVAILABLE,
                        availableVersionCode = result.availableVersionCode,
                        showAvailableDialog = true,
                        showInstallReadyDialog = false
                    )
                }

                UpdateCheckResult.DownloadedReadyToInstall -> mutableUiState.update {
                    it.copy(
                        checkStatus = UpdateCheckStatus.DOWNLOADED,
                        showAvailableDialog = false,
                        showInstallReadyDialog = true
                    )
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
    }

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
        mutableUiState.update {
            it.copy(
                showAvailableDialog = false,
                showInstallReadyDialog = false
            )
        }
    }
}
