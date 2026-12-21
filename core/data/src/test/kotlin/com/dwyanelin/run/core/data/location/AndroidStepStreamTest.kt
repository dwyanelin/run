package com.dwyanelin.run.core.data.location

import android.Manifest
import android.app.Application
import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorManager
import androidx.test.core.app.ApplicationProvider
import com.dwyanelin.run.core.domain.model.StepDelta
import com.dwyanelin.run.core.domain.port.Clock
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.shadows.SensorEventBuilder
import org.robolectric.shadows.ShadowSensor

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
class AndroidStepStreamTest {
    @Test
    fun closesGracefullyWithoutPermissionAndEmitsPositiveDeltasWhenPermitted() = runTest {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val sensorManager = app.getSystemService(Context.SENSOR_SERVICE) as SensorManager
        val shadowSensorManager = shadowOf(sensorManager)
        val stepSensor = ShadowSensor.newInstance(Sensor.TYPE_STEP_COUNTER)
        shadowSensorManager.addSensor(stepSensor)

        var nowMillis = 10_000L
        val stream = AndroidStepStream(app, Clock { nowMillis })

        // Permission initially denied -> graceful close with zero emissions
        assertTrue(stream.isStepSensorAvailable())
        assertFalse(stream.hasStepPermission())
        assertTrue(stream.observeStepDeltas().toList().isEmpty())

        // Grant ACTIVITY_RECOGNITION -> registers sensor and converts cumulative readings to deltas
        shadowOf(app).grantPermissions(Manifest.permission.ACTIVITY_RECOGNITION)
        assertTrue(stream.hasStepPermission())

        val collected = mutableListOf<StepDelta>()
        val collectJob = backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            stream.observeStepDeltas().collect { collected.add(it) }
        }

        // First reading anchors hardware baseline (boot total = 5000)
        shadowSensorManager.sendSensorEventToListeners(buildStepEvent(stepSensor, 5_000f))
        assertTrue(collected.isEmpty())

        // Subsequent readings emit exact positive step deltas
        nowMillis = 12_000L
        shadowSensorManager.sendSensorEventToListeners(buildStepEvent(stepSensor, 5_008f))
        nowMillis = 14_000L
        shadowSensorManager.sendSensorEventToListeners(buildStepEvent(stepSensor, 5_015f))

        assertEquals(
            listOf(StepDelta(8, 12_000L), StepDelta(7, 14_000L)),
            collected
        )
        collectJob.cancel()
    }

    private fun buildStepEvent(sensor: Sensor, cumulativeValue: Float): SensorEvent =
        SensorEventBuilder.newBuilder()
            .setSensor(sensor)
            .setValues(floatArrayOf(cumulativeValue))
            .build()
}
