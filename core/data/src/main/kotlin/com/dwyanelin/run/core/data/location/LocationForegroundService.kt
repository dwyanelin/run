package com.dwyanelin.run.core.data.location

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Intent
import android.content.pm.ServiceInfo
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.lifecycle.LifecycleService
import androidx.lifecycle.lifecycleScope
import com.dwyanelin.run.core.data.R
import com.dwyanelin.run.core.domain.model.ActiveRunSnapshot
import com.dwyanelin.run.core.domain.model.DurationFormatter
import com.dwyanelin.run.core.domain.model.Pace
import com.dwyanelin.run.core.domain.model.PowerSaveLocationImpact
import com.dwyanelin.run.core.domain.model.SegmentType
import com.dwyanelin.run.core.domain.port.ActiveRunController
import com.dwyanelin.run.core.domain.port.PowerSaveMonitor
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch

@AndroidEntryPoint
public class LocationForegroundService : LifecycleService() {
    @Inject
    public lateinit var activeRunController: ActiveRunController

    @Inject
    public lateinit var powerSaveMonitor: PowerSaveMonitor

    private var notificationJob: Job? = null

    override fun onCreate() {
        super.onCreate()
        ensureNotificationChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        super.onStartCommand(intent, flags, startId)
        powerSaveMonitor.refresh()
        startForegroundSafely(
            buildNotification(
                snapshot = activeRunController.snapshot.value,
                powerSaveImpact = powerSaveMonitor.locationImpact.value
            )
        )

        if (intent == null || intent.action == ACTION_START_TRACKING) {
            lifecycleScope.launch {
                activeRunController.recoverActiveSessionIfAny()
            }
        }
        observeSnapshotForNotification()
        return START_STICKY
    }

    override fun onDestroy() {
        notificationJob?.cancel()
        notificationJob = null
        super.onDestroy()
    }

    private fun observeSnapshotForNotification() {
        if (notificationJob?.isActive == true) {
            return
        }
        notificationJob = lifecycleScope.launch {
            combine(
                activeRunController.snapshot,
                powerSaveMonitor.locationImpact
            ) { snap, powerSaveImpact ->
                snap to powerSaveImpact
            }.collect { (snap, powerSaveImpact) ->
                if (snap.activeSession != null) {
                    val manager = getSystemService(NotificationManager::class.java)
                    manager?.notify(NOTIFICATION_ID, buildNotification(snap, powerSaveImpact))
                }
            }
        }
    }

    private fun startForegroundSafely(notification: Notification) {
        runCatching {
            ServiceCompat.startForeground(
                this,
                NOTIFICATION_ID,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_LOCATION
            )
        }.onFailure {
            stopSelf()
        }
    }

    private fun ensureNotificationChannel() {
        val manager = getSystemService(NotificationManager::class.java) ?: return
        val channel = NotificationChannel(
            CHANNEL_ID,
            getString(R.string.notification_channel_workout_name),
            NotificationManager.IMPORTANCE_LOW
        ).apply {
            description = getString(R.string.notification_channel_workout_desc)
            setShowBadge(false)
            lockscreenVisibility = Notification.VISIBILITY_PUBLIC
        }
        manager.createNotificationChannel(channel)
    }

    private fun buildNotification(
        snapshot: ActiveRunSnapshot,
        powerSaveImpact: PowerSaveLocationImpact
    ): Notification {
        val metrics = snapshot.liveMetrics
        val title = if (metrics == null) {
            getString(R.string.notification_workout_starting)
        } else {
            val paceText = metrics.primaryRunningPace?.formatWithUnit()
                ?: Pace.PLACEHOLDER_WITH_UNIT
            when (metrics.currentMode) {
                SegmentType.RUNNING ->
                    getString(
                        R.string.notification_title_running,
                        metrics.currentSegmentLabelNumber,
                        paceText
                    )

                SegmentType.WALKING ->
                    getString(
                        R.string.notification_title_walking,
                        metrics.currentSegmentLabelNumber,
                        paceText
                    )
            }
        }
        val content = when {
            metrics == null && powerSaveImpact.requiresWarning ->
                getString(R.string.notification_power_save_warning)

            metrics == null ->
                getString(R.string.notification_channel_workout_desc)

            powerSaveImpact.requiresWarning ->
                getString(
                    R.string.notification_content_metrics_power_save,
                    metrics.totalDistance.formatKilometers(),
                    DurationFormatter.formatElapsed(metrics.totalElapsedMillis)
                )

            else ->
                getString(
                    R.string.notification_content_metrics,
                    metrics.totalDistance.formatKilometers(),
                    DurationFormatter.formatElapsed(metrics.totalElapsedMillis)
                )
        }

        val launchIntent = packageManager.getLaunchIntentForPackage(packageName)?.apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val pendingIntent = launchIntent?.let {
            PendingIntent.getActivity(
                this,
                0,
                it,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
        }

        val builder = NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification_run)
            .setContentTitle(title)
            .setContentText(content)
            .setContentIntent(pendingIntent)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setSilent(true)
            .setCategory(NotificationCompat.CATEGORY_WORKOUT)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setForegroundServiceBehavior(NotificationCompat.FOREGROUND_SERVICE_IMMEDIATE)
        if (powerSaveImpact.requiresWarning) {
            builder.setStyle(NotificationCompat.BigTextStyle().bigText(content))
        }
        return builder.build()
    }

    public companion object {
        public const val ACTION_START_TRACKING: String =
            "com.dwyanelin.run.action.START_TRACKING"
        private const val CHANNEL_ID: String = "purerun_active_workout"
        private const val NOTIFICATION_ID: Int = 1001
    }
}
