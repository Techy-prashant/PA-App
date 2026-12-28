package `in`.prashant.paapp.core.activity

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import `in`.prashant.paapp.core.permissions.PermissionStatusHelper
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.emptyFlow

enum class StepSensorAvailability {
    AVAILABLE,
    PERMISSION_REQUIRED,
    HARDWARE_UNAVAILABLE,
}

interface StepSensorMonitor {
    fun availability(): StepSensorAvailability
    fun observeStepIncrements(): Flow<Int>
}

class AndroidStepSensorMonitor(
    context: Context,
) : StepSensorMonitor {

    private val appContext = context.applicationContext

    private fun sensorManager(): SensorManager? =
        appContext.getSystemService(Context.SENSOR_SERVICE) as? SensorManager

    override fun availability(): StepSensorAvailability {
        val manager = sensorManager()
        val hasSensor = manager?.getDefaultSensor(Sensor.TYPE_STEP_COUNTER) != null ||
            manager?.getDefaultSensor(Sensor.TYPE_STEP_DETECTOR) != null
        if (!hasSensor) {
            return StepSensorAvailability.HARDWARE_UNAVAILABLE
        }
        return if (PermissionStatusHelper.hasActivityRecognitionPermission(appContext)) {
            StepSensorAvailability.AVAILABLE
        } else {
            StepSensorAvailability.PERMISSION_REQUIRED
        }
    }

    override fun observeStepIncrements(): Flow<Int> {
        if (availability() != StepSensorAvailability.AVAILABLE) {
            return emptyFlow()
        }
        val manager = sensorManager() ?: return emptyFlow()
        val counterSensor = manager.getDefaultSensor(Sensor.TYPE_STEP_COUNTER)
        val detectorSensor = manager.getDefaultSensor(Sensor.TYPE_STEP_DETECTOR)
        val activeSensor = counterSensor ?: detectorSensor ?: return emptyFlow()

        return callbackFlow {
            var lastCumulativeCount: Int? = null
            val listener = object : SensorEventListener {
                override fun onSensorChanged(event: SensorEvent?) {
                    val values = event?.values ?: return
                    if (values.isEmpty()) return
                    if (event.sensor.type == Sensor.TYPE_STEP_COUNTER) {
                        val cumulative = values[0].toInt()
                        val prev = lastCumulativeCount
                        lastCumulativeCount = cumulative
                        if (prev != null) {
                            val delta = (cumulative - prev).coerceAtLeast(0)
                            if (delta > 0) {
                                trySend(delta)
                            }
                        }
                    } else if (event.sensor.type == Sensor.TYPE_STEP_DETECTOR) {
                        val count = values[0].toInt().coerceAtLeast(1)
                        trySend(count)
                    }
                }

                override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
            }

            val registered = runCatching {
                manager.registerListener(listener, activeSensor, SensorManager.SENSOR_DELAY_NORMAL)
            }.getOrDefault(false)

            if (!registered) {
                close()
                return@callbackFlow
            }

            awaitClose {
                runCatching { manager.unregisterListener(listener) }
            }
        }
    }
}

class NoOpStepSensorMonitor(
    private val fixedAvailability: StepSensorAvailability = StepSensorAvailability.HARDWARE_UNAVAILABLE,
) : StepSensorMonitor {
    override fun availability(): StepSensorAvailability = fixedAvailability
    override fun observeStepIncrements(): Flow<Int> = emptyFlow()
}
