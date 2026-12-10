package com.dwyanelin.run.updater

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.dwyanelin.run.core.domain.model.AppUpdateInfo
import com.dwyanelin.run.core.domain.model.UpdateCheckResult
import com.dwyanelin.run.core.domain.model.UpdateInstallResult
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
    FAILED
}

public enum class UpdateErrorType {
    CHECKSUM_MISMATCH,
    DOWNLOAD_FAILED
}

public data class AppUpdateUiState(
    val checkStatus: UpdateCheckStatus = UpdateCheckStatus.IDLE,
    val availableUpdate: AppUpdateInfo? = null,
    val showDialog: Boolean = false,
    val isDownloading: Boolean = false,
    val errorType: UpdateErrorType? = null,
    val pendingInstallContentUri: String? = null
)

@HiltViewModel
public class AppUpdateViewModel @Inject constructor(
    private val updateRepository: AppUpdateRepository
) : ViewModel() {
    private val mutableUiState = MutableStateFlow(AppUpdateUiState())
    public val uiState: StateFlow<AppUpdateUiState> = mutableUiState.asStateFlow()

    init {
        checkForUpdate(force = false)
    }

    public fun checkForUpdate(force: Boolean) {
        if (mutableUiState.value.isDownloading) {
            return
        }
        if (force) {
            mutableUiState.update {
                it.copy(
                    checkStatus = UpdateCheckStatus.CHECKING,
                    errorType = null
                )
            }
        }
        viewModelScope.launch {
            when (val result = updateRepository.checkForUpdate(force = force)) {
                is UpdateCheckResult.UpdateAvailable -> {
                    mutableUiState.update {
                        it.copy(
                            checkStatus = UpdateCheckStatus.AVAILABLE,
                            availableUpdate = result.info,
                            showDialog = true,
                            errorType = null
                        )
                    }
                }

                UpdateCheckResult.UpToDate -> {
                    mutableUiState.update {
                        it.copy(
                            checkStatus = if (force) {
                                UpdateCheckStatus.UP_TO_DATE
                            } else {
                                UpdateCheckStatus.IDLE
                            },
                            availableUpdate = null,
                            showDialog = false
                        )
                    }
                }

                is UpdateCheckResult.Failed -> {
                    mutableUiState.update {
                        it.copy(
                            checkStatus = if (force) {
                                UpdateCheckStatus.FAILED
                            } else {
                                UpdateCheckStatus.IDLE
                            }
                        )
                    }
                }
            }
        }
    }

    public fun onConfirmDownloadAndInstall() {
        val info = mutableUiState.value.availableUpdate ?: return
        if (mutableUiState.value.isDownloading) {
            return
        }
        mutableUiState.update {
            it.copy(
                isDownloading = true,
                errorType = null
            )
        }
        viewModelScope.launch {
            when (val result = updateRepository.downloadAndVerifyUpdate(info)) {
                is UpdateInstallResult.ReadyToInstall -> {
                    mutableUiState.update {
                        it.copy(
                            isDownloading = false,
                            showDialog = false,
                            pendingInstallContentUri = result.contentUriString
                        )
                    }
                }

                UpdateInstallResult.ChecksumMismatch -> {
                    mutableUiState.update {
                        it.copy(
                            isDownloading = false,
                            errorType = UpdateErrorType.CHECKSUM_MISMATCH
                        )
                    }
                }

                is UpdateInstallResult.Failed -> {
                    mutableUiState.update {
                        it.copy(
                            isDownloading = false,
                            errorType = UpdateErrorType.DOWNLOAD_FAILED
                        )
                    }
                }
            }
        }
    }

    public fun onDismissDialog() {
        if (!mutableUiState.value.isDownloading) {
            mutableUiState.update { it.copy(showDialog = false, errorType = null) }
        }
    }

    public fun onInstallIntentConsumed() {
        mutableUiState.update { it.copy(pendingInstallContentUri = null) }
    }
}
