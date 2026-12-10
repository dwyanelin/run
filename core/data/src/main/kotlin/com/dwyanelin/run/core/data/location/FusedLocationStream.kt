package com.dwyanelin.run.core.data.location

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.location.Location
import android.os.Looper
import androidx.core.content.ContextCompat
import com.dwyanelin.run.core.domain.model.GeoPoint
import com.dwyanelin.run.core.domain.port.Clock
import com.dwyanelin.run.core.domain.port.LocationStream
import com.google.android.gms.location.FusedLocationProviderClient
import com.google.android.gms.location.LocationCallback
import com.google.android.gms.location.LocationRequest
import com.google.android.gms.location.LocationResult
import com.google.android.gms.location.Priority
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await

@Singleton
public class FusedLocationStream @Inject constructor(
    @ApplicationContext private val context: Context,
    private val fusedClient: FusedLocationProviderClient,
    private val clock: Clock
) : LocationStream {
    override fun hasLocationPermission(): Boolean = ContextCompat.checkSelfPermission(
        context,
        Manifest.permission.ACCESS_FINE_LOCATION
    ) == PackageManager.PERMISSION_GRANTED ||
        ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_COARSE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED

    // Unavoidable: permission is explicitly verified via hasLocationPermission() right before call.
    @SuppressLint("MissingPermission")
    override suspend fun getLastKnownLocation(): GeoPoint? {
        if (!hasLocationPermission()) {
            return null
        }
        return runCatching { fusedClient.lastLocation.await() }
            .getOrNull()
            ?.let(::toGeoPointOrNull)
    }

    // Unavoidable: permission is explicitly verified via hasLocationPermission() right before call.
    @SuppressLint("MissingPermission")
    override fun observeLocations(): Flow<GeoPoint> = callbackFlow {
        if (!hasLocationPermission()) {
            close()
            return@callbackFlow
        }
        val request = LocationRequest.Builder(Priority.PRIORITY_HIGH_ACCURACY, UPDATE_INTERVAL_MS)
            .setMinUpdateIntervalMillis(MIN_UPDATE_INTERVAL_MS)
            .setMaxUpdateDelayMillis(0L)
            .setWaitForAccurateLocation(false)
            .build()

        val callback = object : LocationCallback() {
            override fun onLocationResult(result: LocationResult) {
                for (location in result.locations) {
                    toGeoPointOrNull(location)?.let { trySend(it) }
                }
            }
        }

        fusedClient.requestLocationUpdates(request, callback, Looper.getMainLooper())
        awaitClose {
            fusedClient.removeLocationUpdates(callback)
        }
    }

    private fun toGeoPointOrNull(location: Location): GeoPoint? {
        val timestamp = if (location.time > 0L) location.time else clock.currentTimeMillis()
        val accuracy = if (location.hasAccuracy()) location.accuracy.coerceAtLeast(0f) else 0f
        val speed = if (location.hasSpeed()) location.speed.coerceAtLeast(0f) else null
        return runCatching {
            GeoPoint(
                latitude = location.latitude,
                longitude = location.longitude,
                accuracyMeters = accuracy,
                speedMps = speed,
                timestampMillis = timestamp
            )
        }.getOrNull()
    }

    private companion object {
        private const val UPDATE_INTERVAL_MS: Long = 1_500L
        private const val MIN_UPDATE_INTERVAL_MS: Long = 1_000L
    }
}
