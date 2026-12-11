package com.dwyanelin.run.updater

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.dwyanelin.run.core.domain.model.AppUpdateInfo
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
    FAILED
}

public data class AppUpdateUiState(
    val checkStatus: UpdateCheckStatus = UpdateCheckStatus.IDLE,
    val availableUpdate: AppUpdateInfo? = null,
    val showDialog: Boolean = false,
    val pendingReleasePageUrl: String? = null
)

@HiltViewModel
public class AppUpdateViewModel @Inject constructor(
    private val updateRepository: AppUpdateRepository
) : ViewModel() {
    private val mutableUiState = MutableStateFlow(AppUpdateUiState())
    public val uiState: StateFlow<AppUpdateUiState> = mutableUiState.asStateFlow()

    public fun checkForUpdate(force: Boolean) {
        if (mutableUiState.value.checkStatus == UpdateCheckStatus.CHECKING) {
            return
        }
        mutableUiState.update { it.copy(checkStatus = UpdateCheckStatus.CHECKING) }
        viewModelScope.launch {
            when (val result = updateRepository.checkForUpdate(force = force)) {
                is UpdateCheckResult.UpdateAvailable -> {
                    mutableUiState.update {
                        it.copy(
                            checkStatus = UpdateCheckStatus.AVAILABLE,
                            availableUpdate = result.info,
                            showDialog = true
                        )
                    }
                }

                UpdateCheckResult.UpToDate -> {
                    mutableUiState.update {
                        it.copy(
                            checkStatus = UpdateCheckStatus.UP_TO_DATE,
                            availableUpdate = null,
                            showDialog = false
                        )
                    }
                }

                is UpdateCheckResult.Failed -> {
                    mutableUiState.update {
                        it.copy(checkStatus = UpdateCheckStatus.FAILED)
                    }
                }
            }
        }
    }

    public fun onOpenReleasePage() {
        val info = mutableUiState.value.availableUpdate ?: return
        mutableUiState.update {
            it.copy(
                showDialog = false,
                pendingReleasePageUrl = info.releasePageUrl
            )
        }
    }

    public fun onDismissDialog() {
        mutableUiState.update { it.copy(showDialog = false) }
    }

    public fun onReleasePageLaunched() {
        mutableUiState.update { it.copy(pendingReleasePageUrl = null) }
    }
}
