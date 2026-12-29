package com.dwyanelin.run.feature.run

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.MyLocation
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.dwyanelin.run.core.designsystem.theme.DarkMapStyle
import com.dwyanelin.run.core.designsystem.theme.LightMapStyle
import com.dwyanelin.run.core.designsystem.theme.LocalPureRunIsDarkTheme
import com.dwyanelin.run.core.designsystem.theme.LocalPureRunSemanticColors
import com.dwyanelin.run.core.domain.model.SegmentType
import com.google.android.gms.maps.CameraUpdateFactory
import com.google.android.gms.maps.model.CameraPosition
import com.google.android.gms.maps.model.JointType
import com.google.android.gms.maps.model.LatLng
import com.google.android.gms.maps.model.MapStyleOptions
import com.google.android.gms.maps.model.RoundCap
import com.google.maps.android.compose.CameraMoveStartedReason
import com.google.maps.android.compose.GoogleMap
import com.google.maps.android.compose.MapProperties
import com.google.maps.android.compose.MapUiSettings
import com.google.maps.android.compose.Polyline
import com.google.maps.android.compose.rememberCameraPositionState

private val DefaultTaipeiCenter = LatLng(25.0330, 121.5654)
private val TopOverlayBarClearance = 68.dp
private const val ACTIVE_ZOOM = 17.2f
private const val IDLE_ZOOM = 15.8f
private const val CAMERA_ANIM_DURATION_MS = 450
private const val POLYLINE_WIDTH_PX = 14f

@Composable
internal fun RunMapSection(
    currentLocation: LatLngCoordinate?,
    polylines: List<SegmentPolylineUiModel>,
    isWorkoutActive: Boolean,
    isAutoFollowingUser: Boolean,
    hasLocationPermission: Boolean,
    onMapPannedByGesture: () -> Unit,
    onRecenterClicked: () -> Unit,
    modifier: Modifier = Modifier
) {
    val initialLatLng = currentLocation?.let { LatLng(it.latitude, it.longitude) }
        ?: DefaultTaipeiCenter
    val cameraPositionState = rememberCameraPositionState {
        position = CameraPosition.fromLatLngZoom(initialLatLng, IDLE_ZOOM)
    }
    var hasLockedInitialLocation by remember { mutableStateOf(currentLocation != null) }

    LaunchedEffect(cameraPositionState.isMoving, cameraPositionState.cameraMoveStartedReason) {
        if (cameraPositionState.isMoving &&
            cameraPositionState.cameraMoveStartedReason == CameraMoveStartedReason.GESTURE
        ) {
            onMapPannedByGesture()
        }
    }

    LaunchedEffect(currentLocation, isAutoFollowingUser, isWorkoutActive) {
        if (isAutoFollowingUser && currentLocation != null) {
            val target = LatLng(currentLocation.latitude, currentLocation.longitude)
            val zoom = if (isWorkoutActive) ACTIVE_ZOOM else IDLE_ZOOM
            if (!hasLockedInitialLocation) {
                cameraPositionState.position = CameraPosition.fromLatLngZoom(target, zoom)
                hasLockedInitialLocation = true
            } else if (
                cameraPositionState.position.target != target ||
                cameraPositionState.position.zoom != zoom
            ) {
                runCatching {
                    cameraPositionState.animate(
                        update = CameraUpdateFactory.newLatLngZoom(target, zoom),
                        durationMs = CAMERA_ANIM_DURATION_MS
                    )
                }
            }
        }
    }

    val isDarkTheme = LocalPureRunIsDarkTheme.current
    val mapStyleJson = if (isDarkTheme) DarkMapStyle.JSON else LightMapStyle.JSON
    val topOverlayPadding = WindowInsets.statusBars.asPaddingValues().calculateTopPadding() +
        TopOverlayBarClearance
    val mapContentPadding = remember(topOverlayPadding) {
        PaddingValues(top = topOverlayPadding)
    }
    val mapProperties = remember(hasLocationPermission, mapStyleJson) {
        MapProperties(
            isMyLocationEnabled = hasLocationPermission,
            mapStyleOptions = MapStyleOptions(mapStyleJson)
        )
    }
    val mapUiSettings = remember {
        MapUiSettings(
            zoomControlsEnabled = false,
            myLocationButtonEnabled = false,
            compassEnabled = false,
            mapToolbarEnabled = false
        )
    }

    Box(modifier = modifier.fillMaxSize()) {
        GoogleMap(
            modifier = Modifier.fillMaxSize(),
            cameraPositionState = cameraPositionState,
            properties = mapProperties,
            uiSettings = mapUiSettings,
            contentPadding = mapContentPadding
        ) {
            val semantic = LocalPureRunSemanticColors.current
            for (segmentLine in polylines) {
                val strokeColor = when (segmentLine.type) {
                    SegmentType.RUNNING -> semantic.runningAccent
                    SegmentType.WALKING -> semantic.walkingAccent
                }
                Polyline(
                    points = segmentLine.coordinates.map { LatLng(it.latitude, it.longitude) },
                    color = strokeColor,
                    width = POLYLINE_WIDTH_PX,
                    jointType = JointType.ROUND,
                    startCap = RoundCap(),
                    endCap = RoundCap()
                )
            }
        }

        if (!isAutoFollowingUser && currentLocation != null) {
            FilledTonalButton(
                onClick = onRecenterClicked,
                shape = CircleShape,
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(end = 16.dp, bottom = 16.dp)
            ) {
                Icon(
                    imageVector = Icons.Outlined.MyLocation,
                    contentDescription = null,
                    modifier = Modifier.padding(end = 6.dp)
                )
                Text(
                    text = stringResource(R.string.run_recenter),
                    style = MaterialTheme.typography.labelLarge
                )
            }
        }
    }
}
