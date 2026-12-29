package com.dwyanelin.run

import android.app.Activity
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.res.stringResource
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.dwyanelin.run.core.data.updater.PlayUpdateFlowLauncher
import com.dwyanelin.run.core.designsystem.theme.PureRunTheme
import com.dwyanelin.run.navigation.PureRunNavHost
import com.dwyanelin.run.theme.AppThemeViewModel
import com.dwyanelin.run.updater.AppUpdateUiState
import com.dwyanelin.run.updater.AppUpdateViewModel
import com.dwyanelin.run.updater.UpdateCheckStatus
import com.dwyanelin.run.updater.UpdatePromptDialog
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject

@AndroidEntryPoint
public class MainActivity : ComponentActivity() {
    @Inject
    internal lateinit var playUpdateFlowLauncher: PlayUpdateFlowLauncher

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        setContent {
            val themeViewModel: AppThemeViewModel = hiltViewModel()
            val themeConfig by themeViewModel.themeConfig.collectAsStateWithLifecycle()
            val isDarkTheme = themeConfig.themeMode.resolveDarkTheme(
                isSystemInDarkTheme = isSystemInDarkTheme()
            )

            DisposableEffect(isDarkTheme) {
                val barStyle = if (isDarkTheme) {
                    SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
                } else {
                    SystemBarStyle.light(
                        android.graphics.Color.TRANSPARENT,
                        android.graphics.Color.TRANSPARENT
                    )
                }
                enableEdgeToEdge(
                    statusBarStyle = barStyle,
                    navigationBarStyle = barStyle
                )
                onDispose {}
            }

            PureRunTheme(
                darkTheme = isDarkTheme,
                dynamicColor = themeConfig.dynamicColorEnabled
            ) {
                PureRunAppShell(playUpdateFlowLauncher = playUpdateFlowLauncher)
            }
        }
    }
}

@Composable
private fun PureRunAppShell(
    playUpdateFlowLauncher: PlayUpdateFlowLauncher,
    updateViewModel: AppUpdateViewModel = hiltViewModel()
) {
    val updateState by updateViewModel.uiState.collectAsStateWithLifecycle()
    val lifecycleOwner = LocalLifecycleOwner.current

    val playUpdateLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartIntentSenderForResult()
    ) { result ->
        updateViewModel.onUpdateFlowResult(
            accepted = result.resultCode == Activity.RESULT_OK
        )
    }

    DisposableEffect(lifecycleOwner, updateViewModel) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                updateViewModel.onAppResumed()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    LaunchedEffect(updateState.pendingStartUpdateFlow) {
        if (updateState.pendingStartUpdateFlow) {
            val launched = playUpdateFlowLauncher.launchFlexibleUpdate(playUpdateLauncher)
            updateViewModel.onUpdateFlowLaunchAttempted(launched)
        }
    }

    PureRunNavHost(
        updateStatusText = updateStatusLabel(updateState),
        isCheckingUpdate = isUpdateBusy(updateState.checkStatus),
        onCheckUpdateClicked = { updateViewModel.checkForUpdate(userInitiated = true) }
    )

    if (updateState.showAvailableDialog || updateState.showInstallReadyDialog) {
        UpdatePromptDialog(
            state = updateState,
            onStartUpdate = updateViewModel::onStartUpdateFlow,
            onCompleteUpdate = updateViewModel::onCompleteUpdate,
            onDismiss = updateViewModel::onDismissDialog
        )
    }
}

private fun isUpdateBusy(status: UpdateCheckStatus): Boolean =
    status == UpdateCheckStatus.CHECKING ||
        status == UpdateCheckStatus.DOWNLOADING ||
        status == UpdateCheckStatus.INSTALLING

@Composable
private fun updateStatusLabel(state: AppUpdateUiState): String? = when (state.checkStatus) {
    UpdateCheckStatus.IDLE -> null
    UpdateCheckStatus.CHECKING -> stringResource(R.string.update_status_checking)
    UpdateCheckStatus.UP_TO_DATE -> stringResource(R.string.update_status_up_to_date)
    UpdateCheckStatus.AVAILABLE -> state.availableVersionCode?.let {
        stringResource(R.string.update_status_available, it)
    }

    UpdateCheckStatus.DOWNLOADING -> stringResource(R.string.update_status_downloading)
    UpdateCheckStatus.DOWNLOADED -> stringResource(R.string.update_status_downloaded)
    UpdateCheckStatus.INSTALLING -> stringResource(R.string.update_status_installing)
    UpdateCheckStatus.UNAVAILABLE_OUTSIDE_PLAY ->
        stringResource(R.string.update_status_outside_play)

    UpdateCheckStatus.FAILED -> stringResource(R.string.update_status_failed)
}
