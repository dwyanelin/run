package com.dwyanelin.run.feature.run

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle

@Composable
public fun RunRoute(
    onNavigateToHistory: () -> Unit,
    onNavigateToSettings: () -> Unit,
    onNavigateToSummary: (String) -> Unit,
    modifier: Modifier = Modifier,
    viewModel: RunViewModel = hiltViewModel()
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    var pendingStartAfterGrant by remember { mutableStateOf(false) }
    var hasPromptedStepPermission by remember { mutableStateOf(false) }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) {
        val locationGranted = hasLocationPermission(context)
        viewModel.onIntent(
            RunUiIntent.OnPermissionRequestResult(
                locationGranted = locationGranted,
                startAfterGrant = pendingStartAfterGrant
            )
        )
        pendingStartAfterGrant = false
    }

    val stepPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            viewModel.onIntent(RunUiIntent.OnPermissionsEvaluated(hasLocationPermission(context)))
        } else {
            openAppSystemSettings(context)
        }
    }

    LaunchedEffect(Unit) {
        viewModel.onIntent(RunUiIntent.OnPermissionsEvaluated(hasLocationPermission(context)))
    }

    DisposableEffect(lifecycleOwner, context) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                viewModel.onIntent(
                    RunUiIntent.OnPermissionsEvaluated(hasLocationPermission(context))
                )
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    LaunchedEffect(state.completedSessionIdToNavigate) {
        val sessionId = state.completedSessionIdToNavigate
        if (sessionId != null) {
            viewModel.onIntent(RunUiIntent.OnSummaryNavigationConsumed)
            onNavigateToSummary(sessionId)
        }
    }

    val requestPermissionsForStart = {
        val locationGrantedNow = hasLocationPermission(context)
        val stepGrantedNow = hasActivityRecognitionPermission(context)
        when {
            !locationGrantedNow -> {
                hasPromptedStepPermission = true
                pendingStartAfterGrant = true
                permissionLauncher.launch(requiredRuntimePermissions())
            }

            !stepGrantedNow && !hasPromptedStepPermission -> {
                hasPromptedStepPermission = true
                pendingStartAfterGrant = true
                permissionLauncher.launch(arrayOf(Manifest.permission.ACTIVITY_RECOGNITION))
            }

            else -> {
                viewModel.onIntent(RunUiIntent.OnStartRunClicked(locationGranted = true))
            }
        }
    }

    val handleDegradedStepPillClicked = {
        if (!hasActivityRecognitionPermission(context)) {
            hasPromptedStepPermission = true
            stepPermissionLauncher.launch(Manifest.permission.ACTIVITY_RECOGNITION)
        }
    }

    RunDashboardScreen(
        state = state,
        hasLocationPermission = hasLocationPermission(context),
        onStartClicked = requestPermissionsForStart,
        onRetryPermissionClicked = requestPermissionsForStart,
        onOpenSystemSettingsClicked = { openAppSystemSettings(context) },
        onOpenBatterySaverSettingsClicked = { openBatterySaverSettings(context) },
        onNavigateToHistory = onNavigateToHistory,
        onNavigateToSettings = onNavigateToSettings,
        onStepPillClicked = handleDegradedStepPillClicked,
        onToggleSegmentSheet = { viewModel.onIntent(RunUiIntent.OnToggleSegmentSheet) },
        onMapPannedByGesture = { viewModel.onIntent(RunUiIntent.OnMapPannedByGesture) },
        onRecenterClicked = { viewModel.onIntent(RunUiIntent.OnRecenterMapClicked) },
        onNextSegmentClicked = { viewModel.onIntent(RunUiIntent.OnNextSegmentClicked) },
        onLongPressStopConfirmed = { viewModel.onIntent(RunUiIntent.OnLongPressStopConfirmed) },
        modifier = modifier
    )
}

@Composable
public fun RunDashboardScreen(
    state: RunUiState,
    hasLocationPermission: Boolean,
    onStartClicked: () -> Unit,
    onRetryPermissionClicked: () -> Unit,
    onOpenSystemSettingsClicked: () -> Unit,
    onNavigateToHistory: () -> Unit,
    onNavigateToSettings: () -> Unit,
    onToggleSegmentSheet: () -> Unit,
    onMapPannedByGesture: () -> Unit,
    onRecenterClicked: () -> Unit,
    onNextSegmentClicked: () -> Unit,
    onLongPressStopConfirmed: () -> Unit,
    modifier: Modifier = Modifier,
    onStepPillClicked: () -> Unit = {},
    onOpenBatterySaverSettingsClicked: () -> Unit = {}
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
        ) {
            RunMapSection(
                currentLocation = state.currentLocation,
                polylines = state.polylines,
                isWorkoutActive = state.isWorkoutActive,
                isAutoFollowingUser = state.isAutoFollowingUser,
                hasLocationPermission = hasLocationPermission,
                onMapPannedByGesture = onMapPannedByGesture,
                onRecenterClicked = onRecenterClicked
            )

            Column(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .fillMaxWidth()
            ) {
                RunTopOverlayBar(
                    gpsReadiness = state.gpsReadiness,
                    isWorkoutActive = state.isWorkoutActive,
                    totalStepsDisplay = state.totalStepsDisplay,
                    onNavigateToHistory = onNavigateToHistory,
                    onNavigateToSettings = onNavigateToSettings,
                    onStepPillClicked = onStepPillClicked
                )
                AnimatedVisibility(visible = state.showBatterySaverWarning) {
                    BatterySaverWarningBanner(
                        onOpenBatterySaverSettings = onOpenBatterySaverSettingsClicked
                    )
                }
            }
        }

        if (state.isWorkoutActive) {
            ActiveWorkoutBottomPanel(
                state = state,
                onToggleSegmentSheet = onToggleSegmentSheet,
                onNextSegmentClicked = onNextSegmentClicked,
                onLongPressStopConfirmed = onLongPressStopConfirmed
            )
        } else {
            ReadyToRunBottomPanel(
                showPermissionRationale = state.showPermissionRationale,
                onStartClicked = onStartClicked,
                onRetryPermissionClicked = onRetryPermissionClicked,
                onOpenSystemSettingsClicked = onOpenSystemSettingsClicked
            )
        }
    }
}

private fun hasLocationPermission(context: Context): Boolean = ContextCompat.checkSelfPermission(
    context,
    Manifest.permission.ACCESS_FINE_LOCATION
) == PackageManager.PERMISSION_GRANTED ||
    ContextCompat.checkSelfPermission(
        context,
        Manifest.permission.ACCESS_COARSE_LOCATION
    ) == PackageManager.PERMISSION_GRANTED

private fun hasActivityRecognitionPermission(context: Context): Boolean =
    ContextCompat.checkSelfPermission(
        context,
        Manifest.permission.ACTIVITY_RECOGNITION
    ) == PackageManager.PERMISSION_GRANTED

private fun requiredRuntimePermissions(): Array<String> =
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        arrayOf(
            Manifest.permission.ACCESS_FINE_LOCATION,
            Manifest.permission.ACCESS_COARSE_LOCATION,
            Manifest.permission.POST_NOTIFICATIONS,
            Manifest.permission.ACTIVITY_RECOGNITION
        )
    } else {
        arrayOf(
            Manifest.permission.ACCESS_FINE_LOCATION,
            Manifest.permission.ACCESS_COARSE_LOCATION,
            Manifest.permission.ACTIVITY_RECOGNITION
        )
    }

private fun openAppSystemSettings(context: Context) {
    val intent = Intent(
        Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
        Uri.fromParts("package", context.packageName, null)
    ).apply {
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
    context.startActivity(intent)
}

private fun openBatterySaverSettings(context: Context) {
    val candidates = listOf(
        Intent(Settings.ACTION_BATTERY_SAVER_SETTINGS),
        Intent(Intent.ACTION_POWER_USAGE_SUMMARY),
        Intent(Settings.ACTION_SETTINGS)
    )
    for (candidate in candidates) {
        candidate.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        val launched = runCatching { context.startActivity(candidate) }.isSuccess
        if (launched) {
            return
        }
    }
}
