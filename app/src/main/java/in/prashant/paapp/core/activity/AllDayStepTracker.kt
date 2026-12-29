package `in`.prashant.paapp.core.activity

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.os.SystemClock
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import `in`.prashant.paapp.PAApp
import `in`.prashant.paapp.core.data.model.MovementPeriod
import `in`.prashant.paapp.core.data.model.MovementPeriodType
import `in`.prashant.paapp.core.data.repository.DailyStepRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeoutOrNull
import java.time.Clock
import java.time.Instant
import java.util.concurrent.TimeUnit
import kotlin.coroutines.resume

data class HardwareStepSensorInfo(
    val availability: StepSensorAvailability,
    val hasStepCounter: Boolean,
    val hasStepDetector: Boolean,
    val counterVendor: String? = null,
    val counterName: String? = null,
    val maxBatchReportLatencyUs: Int = 0,
    val fifoMaxEventCount: Int = 0,
) {
    val activeSensorLabel: String
        get() = when {
            availability == StepSensorAvailability.HARDWARE_UNAVAILABLE -> "No hardware step sensor"
            availability == StepSensorAvailability.PERMISSION_REQUIRED -> "Activity recognition permission needed"
            hasStepCounter -> "Hardware TYPE_STEP_COUNTER" + (counterVendor?.let { " · $it" } ?: "")
            hasStepDetector -> "Hardware TYPE_STEP_DETECTOR"
            else -> "Unavailable"
        }
}

/**
 * Automatic all-day hardware step tracker that operates WITHOUT requiring the Activity screen
 * to be open, WITHOUT continuous GPS, and WITHOUT a permanent foreground service.
 *
 * Strategy:
 * 1. When the app process is alive, registers Android's hardware TYPE_STEP_COUNTER with
 *    60-second sensor batching (low power, coalesces hardware FIFO events).
 * 2. Registers a periodic WorkManager job (15 min minimum platform interval) to read the
 *    cumulative hardware counter after idle/doze periods and after process death.
 * 3. Persists baseline & delta inside a Room transaction so duplicate reads, reboots,
 *    sensor resets, midnight rollovers, and timezone shifts cannot double-count steps.
 */
class AllDayStepTracker(
    context: Context,
    private val dailyStepRepository: DailyStepRepository,
    private val stepSensorMonitor: StepSensorMonitor,
    private val clock: Clock = Clock.systemDefaultZone(),
) {
    private val appContext = context.applicationContext
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val _sensorInfo = MutableStateFlow(inspectHardwareSensors())
    val sensorInfo: StateFlow<HardwareStepSensorInfo> = _sensorInfo.asStateFlow()

    private val _lastSyncAtMillis = MutableStateFlow<Long?>(null)
    val lastSyncAtMillis: StateFlow<Long?> = _lastSyncAtMillis.asStateFlow()

    private var activeListener: SensorEventListener? = null
    private var lastMovementWindowStartMs: Long = 0L
    private var accumulatedWindowSteps: Int = 0

    fun inspectHardwareSensors(): HardwareStepSensorInfo {
        val manager = appContext.getSystemService(Context.SENSOR_SERVICE) as? SensorManager
        val counter = manager?.getDefaultSensor(Sensor.TYPE_STEP_COUNTER)
        val detector = manager?.getDefaultSensor(Sensor.TYPE_STEP_DETECTOR)
        return HardwareStepSensorInfo(
            availability = stepSensorMonitor.availability(),
            hasStepCounter = counter != null,
            hasStepDetector = detector != null,
            counterVendor = counter?.vendor,
            counterName = counter?.name,
            maxBatchReportLatencyUs = if (counter != null) BATCH_LATENCY_US else 0,
            fifoMaxEventCount = counter?.fifoMaxEventCount ?: 0,
        )
    }

    fun refreshSensorInfo() {
        _sensorInfo.value = inspectHardwareSensors()
    }

    /**
     * Starts batched foreground/process-lifetime listening. Safe to call repeatedly.
     */
    fun startListening() {
        refreshSensorInfo()
        val info = _sensorInfo.value
        if (info.availability != StepSensorAvailability.AVAILABLE) {
            stopListening()
            return
        }
        if (activeListener != null) return

        val manager = appContext.getSystemService(Context.SENSOR_SERVICE) as? SensorManager ?: return
        val sensor = manager.getDefaultSensor(Sensor.TYPE_STEP_COUNTER)
            ?: manager.getDefaultSensor(Sensor.TYPE_STEP_DETECTOR)
            ?: return

        val listener = object : SensorEventListener {
            override fun onSensorChanged(event: SensorEvent?) {
                val values = event?.values ?: return
                if (values.isEmpty()) return
                val wallNow = clock.millis()
                val elapsedNow = SystemClock.elapsedRealtime()
                val zone = clock.zone
                scope.launch {
                    if (event.sensor.type == Sensor.TYPE_STEP_COUNTER) {
                        val cumulative = values[0].toLong().coerceAtLeast(0L)
                        val result = dailyStepRepository.recordCumulativeReading(
                            cumulativeSteps = cumulative,
                            elapsedRealtimeMs = elapsedNow,
                            wallTimeMillis = wallNow,
                            eventTimestampNanos = event.timestamp,
                            zoneId = zone,
                            sourceNote = "Hardware TYPE_STEP_COUNTER",
                        )
                        _lastSyncAtMillis.value = wallNow
                        trackInferredMovementPeriod(result.deltaStepsToAdd, wallNow)
                    } else if (event.sensor.type == Sensor.TYPE_STEP_DETECTOR) {
                        val inc = values[0].toInt().coerceAtLeast(1)
                        val result = dailyStepRepository.recordDetectorIncrement(
                            incrementSteps = inc,
                            elapsedRealtimeMs = elapsedNow,
                            wallTimeMillis = wallNow,
                            zoneId = zone,
                            sourceNote = "Hardware TYPE_STEP_DETECTOR",
                        )
                        _lastSyncAtMillis.value = wallNow
                        trackInferredMovementPeriod(result.deltaStepsToAdd, wallNow)
                    }
                }
            }

            override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
        }

        val registered = runCatching {
            manager.registerListener(
                listener,
                sensor,
                SensorManager.SENSOR_DELAY_NORMAL,
                if (sensor.type == Sensor.TYPE_STEP_COUNTER) BATCH_LATENCY_US else 0,
            )
        }.getOrDefault(false)

        if (registered) {
            activeListener = listener
            schedulePeriodicSync(appContext)
        }
    }

    fun flushAndStopListening() {
        val manager = appContext.getSystemService(Context.SENSOR_SERVICE) as? SensorManager
        activeListener?.let { listener ->
            runCatching {
                manager?.flush(listener)
                manager?.unregisterListener(listener)
            }
        }
        activeListener = null
    }

    fun stopListening() {
        val manager = appContext.getSystemService(Context.SENSOR_SERVICE) as? SensorManager
        activeListener?.let { listener ->
            runCatching { manager?.unregisterListener(listener) }
        }
        activeListener = null
    }

    /**
     * Performs a single short-lived hardware counter snapshot read. Safe from WorkManager,
     * boot receiver, or app startup so cumulative hardware steps accumulated while screen-off
     * or process-dead are captured cleanly into Room.
     */
    suspend fun syncOnce(): Boolean {
        refreshSensorInfo()
        val info = _sensorInfo.value
        if (info.availability != StepSensorAvailability.AVAILABLE || !info.hasStepCounter) {
            return false
        }
        val manager = appContext.getSystemService(Context.SENSOR_SERVICE) as? SensorManager ?: return false
        val counter = manager.getDefaultSensor(Sensor.TYPE_STEP_COUNTER) ?: return false

        val reading = withTimeoutOrNull(SINGLE_READ_TIMEOUT_MS) {
            suspendCancellableCoroutine<Pair<Long, Long>?> { cont ->
                var delivered = false
                val oneShotListener = object : SensorEventListener {
                    override fun onSensorChanged(event: SensorEvent?) {
                        if (delivered) return
                        val values = event?.values ?: return
                        if (values.isEmpty()) return
                        delivered = true
                        runCatching { manager.unregisterListener(this) }
                        if (cont.isActive) {
                            cont.resume(values[0].toLong().coerceAtLeast(0L) to event.timestamp)
                        }
                    }

                    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
                }
                val ok = runCatching {
                    manager.registerListener(oneShotListener, counter, SensorManager.SENSOR_DELAY_FASTEST)
                }.getOrDefault(false)
                if (!ok && cont.isActive) {
                    cont.resume(null)
                }
                cont.invokeOnCancellation {
                    runCatching { manager.unregisterListener(oneShotListener) }
                }
            }
        } ?: return false

        val wallNow = clock.millis()
        val elapsedNow = SystemClock.elapsedRealtime()
        dailyStepRepository.recordCumulativeReading(
            cumulativeSteps = reading.first,
            elapsedRealtimeMs = elapsedNow,
            wallTimeMillis = wallNow,
            eventTimestampNanos = reading.second,
            zoneId = clock.zone,
            sourceNote = "Hardware TYPE_STEP_COUNTER (sync)",
        )
        _lastSyncAtMillis.value = wallNow
        return true
    }

    private suspend fun trackInferredMovementPeriod(deltaSteps: Int, wallNow: Long) {
        if (deltaSteps <= 0) return
        if (lastMovementWindowStartMs == 0L || wallNow - lastMovementWindowStartMs > 10 * 60_000L) {
            lastMovementWindowStartMs = wallNow
            accumulatedWindowSteps = deltaSteps
            return
        }
        accumulatedWindowSteps += deltaSteps
        val elapsedMin = (wallNow - lastMovementWindowStartMs) / 60_000.0
        if (elapsedMin >= 3.0 && accumulatedWindowSteps >= 150) {
            val cadence = accumulatedWindowSteps / elapsedMin
            val type = if (cadence >= 145.0) {
                MovementPeriodType.INFERRED_RUN
            } else {
                MovementPeriodType.INFERRED_WALK
            }
            val date = Instant.ofEpochMilli(wallNow).atZone(clock.zone).toLocalDate()
            dailyStepRepository.insertMovementPeriod(
                MovementPeriod(
                    localDate = date,
                    periodType = type,
                    startedAtMillis = lastMovementWindowStartMs,
                    endedAtMillis = wallNow,
                    estimatedSteps = accumulatedWindowSteps,
                    isEstimated = true,
                ),
            )
            lastMovementWindowStartMs = wallNow
            accumulatedWindowSteps = 0
        }
    }

    companion object {
        private const val BATCH_LATENCY_US = 60_000_000 // 60 seconds hardware batching
        private const val SINGLE_READ_TIMEOUT_MS = 4_500L
        private const val PERIODIC_WORK_NAME = "pa_app_daily_step_sync"
        private const val IMMEDIATE_WORK_NAME = "pa_app_immediate_step_sync"

        fun schedulePeriodicSync(context: Context) {
            val request = PeriodicWorkRequestBuilder<DailyStepSyncWorker>(15, TimeUnit.MINUTES)
                .build()
            runCatching {
                WorkManager.getInstance(context.applicationContext).enqueueUniquePeriodicWork(
                    PERIODIC_WORK_NAME,
                    ExistingPeriodicWorkPolicy.KEEP,
                    request,
                )
            }
        }

        fun enqueueImmediateSync(context: Context) {
            val request = OneTimeWorkRequestBuilder<DailyStepSyncWorker>().build()
            runCatching {
                WorkManager.getInstance(context.applicationContext).enqueueUniqueWork(
                    IMMEDIATE_WORK_NAME,
                    ExistingWorkPolicy.REPLACE,
                    request,
                )
            }
        }
    }
}

class DailyStepSyncWorker(
    appContext: Context,
    params: WorkerParameters,
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val app = applicationContext as? PAApp ?: return Result.success()
        runCatching {
            val profile = app.appContainer.userProfileRepository.userProfile.first()
            if (profile.allDayStepTrackingEnabled) {
                app.appContainer.allDayStepTracker.syncOnce()
            }
        }
        return Result.success()
    }
}
