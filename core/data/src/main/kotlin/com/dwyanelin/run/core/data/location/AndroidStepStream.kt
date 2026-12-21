package com.dwyanelin.run.core.data.location

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import androidx.core.content.ContextCompat
import com.dwyanelin.run.core.domain.model.StepDelta
import com.dwyanelin.run.core.domain.port.Clock
import com.dwyanelin.run.core.domain.port.StepStream
import com.dwyanelin.run.core.domain.service.StepCounterBaseline
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow

@Singleton
public class AndroidStepStream @Inject constructor(
    @ApplicationContext private val context: Context,
    private val clock: Clock
) : StepStream {
    private val sensorManager: SensorManager?
        get() = context.getSystemService(SensorManager::class.java)

    override fun hasStepPermission(): Boolean = ContextCompat.checkSelfPermission(
        context,
        Manifest.permission.ACTIVITY_RECOGNITION
    ) == PackageManager.PERMISSION_GRANTED

    override fun isStepSensorAvailable(): Boolean =
        sensorManager?.getDefaultSensor(Sensor.TYPE_STEP_COUNTER) != null

    override fun observeStepDeltas(): Flow<StepDelta> = callbackFlow {
        val manager = sensorManager
        val stepSensor = manager?.getDefaultSensor(Sensor.TYPE_STEP_COUNTER)
        if (manager == null || stepSensor == null || !hasStepPermission()) {
            close()
            return@callbackFlow
        }

        val baseline = StepCounterBaseline()
        val listener = object : SensorEventListener {
            override fun onSensorChanged(event: SensorEvent) {
                val rawValue = event.values.firstOrNull() ?: return
                val cumulative = rawValue.toLong().coerceAtLeast(0L)
                val delta = baseline.onCumulativeReading(
                    cumulativeSteps = cumulative,
                    timestampMillis = clock.currentTimeMillis()
                )
                if (delta != null) {
                    trySend(delta)
                }
            }

            override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
        }

        val registered = manager.registerListener(
            listener,
            stepSensor,
            SensorManager.SENSOR_DELAY_UI,
            0
        )
        if (!registered) {
            close()
            return@callbackFlow
        }

        awaitClose {
            manager.unregisterListener(listener)
        }
    }
}
