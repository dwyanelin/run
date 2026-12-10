package com.dwyanelin.run.core.domain.port

import com.dwyanelin.run.core.domain.model.GeoPoint
import kotlinx.coroutines.flow.Flow

public interface LocationStream {
    public fun hasLocationPermission(): Boolean

    public suspend fun getLastKnownLocation(): GeoPoint?

    public fun observeLocations(): Flow<GeoPoint>
}
