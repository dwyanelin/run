package com.dwyanelin.run.core.data.location

import android.content.Context
import android.content.Intent
import androidx.core.content.ContextCompat
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

public interface ForegroundServiceBridge {
    public fun startForegroundTracking()

    public fun stopForegroundTracking()
}

@Singleton
public class AndroidForegroundServiceBridge @Inject constructor(
    @ApplicationContext private val context: Context
) : ForegroundServiceBridge {
    override fun startForegroundTracking() {
        val intent = Intent(context, LocationForegroundService::class.java).apply {
            action = LocationForegroundService.ACTION_START_TRACKING
        }
        ContextCompat.startForegroundService(context, intent)
    }

    override fun stopForegroundTracking() {
        val intent = Intent(context, LocationForegroundService::class.java)
        context.stopService(intent)
    }
}
