package com.dwyanelin.run

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.dwyanelin.run.core.designsystem.theme.PureRunTheme
import com.dwyanelin.run.navigation.PureRunNavHost
import com.dwyanelin.run.updater.ApkInstaller
import com.dwyanelin.run.updater.AppUpdateViewModel
import com.dwyanelin.run.updater.UpdateCheckStatus
import com.dwyanelin.run.updater.UpdatePromptDialog
import dagger.hilt.android.AndroidEntryPoint

@AndroidEntryPoint
public class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
        )
        super.onCreate(savedInstanceState)
        setContent {
            PureRunTheme {
                val context = LocalContext.current
                val updateViewModel: AppUpdateViewModel = hiltViewModel()
                val updateState by updateViewModel.uiState.collectAsStateWithLifecycle()

                LaunchedEffect(updateState.pendingInstallContentUri) {
                    val uri = updateState.pendingInstallContentUri
                    if (uri != null) {
                        updateViewModel.onInstallIntentConsumed()
                        ApkInstaller.launchSystemInstaller(context, uri)
                    }
                }

                val statusText = when (updateState.checkStatus) {
                    UpdateCheckStatus.IDLE -> null
                    UpdateCheckStatus.CHECKING -> stringResource(R.string.update_status_checking)
                    UpdateCheckStatus.UP_TO_DATE ->
                        stringResource(R.string.update_status_up_to_date)

                    UpdateCheckStatus.AVAILABLE ->
                        updateState.availableUpdate?.let {
                            stringResource(R.string.update_status_available, it.version.name)
                        }

                    UpdateCheckStatus.FAILED -> stringResource(R.string.update_status_failed)
                }

                PureRunNavHost(
                    updateStatusText = statusText,
                    isCheckingUpdate = updateState.checkStatus == UpdateCheckStatus.CHECKING,
                    onCheckUpdateClicked = { updateViewModel.checkForUpdate(force = true) }
                )

                if (updateState.showDialog) {
                    UpdatePromptDialog(
                        state = updateState,
                        onConfirmUpdate = updateViewModel::onConfirmDownloadAndInstall,
                        onDismiss = updateViewModel::onDismissDialog
                    )
                }
            }
        }
    }
}
