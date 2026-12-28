package `in`.prashant.paapp.core.activity

import android.annotation.SuppressLint
import android.app.Service
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import android.os.Looper
import androidx.core.app.ServiceCompat
import com.google.android.gms.location.FusedLocationProviderClient
import com.google.android.gms.location.LocationCallback
import com.google.android.gms.location.LocationRequest
import com.google.android.gms.location.LocationResult
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import `in`.prashant.paapp.PAApp
import `in`.prashant.paapp.core.data.model.ActivitySessionStatus
import `in`.prashant.paapp.core.data.model.LocationPrecision
import `in`.prashant.paapp.core.notifications.PAAppNotificationManager
import `in`.prashant.paapp.core.permissions.PermissionStatusHelper
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

/**
 * Foreground service active strictly while a user-initiated Activity session is ACTIVE
 * and hardware route/step signals are permitted. Never records GPS after Pause or Finish.
 */
class ActivityTrackingService : Service() {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private lateinit var fusedClient: FusedLocationProviderClient
    private var locationCallback: LocationCallback? = null

    override fun onCreate() {
        super.onCreate()
        fusedClient = LocationServices.getFusedLocationProviderClient(this)
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val app = applicationContext as? PAApp
        if (app == null) {
            stopSelf()
            return START_NOT_STICKY
        }

        val container = app.appContainer
        val tracker = container.activitySessionTracker

        when (intent?.action) {
            ACTION_PAUSE -> {
                scope.launch {
                    tracker.pauseSession()
                    stopLocationStream()
                    stopSelf()
                }
                return START_NOT_STICKY
            }
            ACTION_RESUME -> {
                scope.launch {
                    tracker.resumeSession()
                }
                return START_STICKY
            }
            ACTION_FINISH -> {
                scope.launch {
                    tracker.finishSession()
                    stopLocationStream()
                    stopSelf()
                }
                return START_NOT_STICKY
            }
        }

        scope.launch {
            val session = container.activityRepository.getInProgressSession()
            if (session == null || session.status != ActivitySessionStatus.ACTIVE) {
                stopLocationStream()
                tracker.markForegroundServiceRunning(false)
                stopSelf()
                return@launch
            }

            val hasLocPerm = PermissionStatusHelper.hasLocationPermission(this@ActivityTrackingService)
            val locEnabled = PermissionStatusHelper.isLocationServicesEnabled(this@ActivityTrackingService)
            val trackRoute = session.routeTrackingEnabled && hasLocPerm && locEnabled
            val hasStepHealth = container.stepSensorMonitor.availability() == StepSensorAvailability.AVAILABLE

            val fgsMask = computePermittedForegroundTypes(
                trackRoute = trackRoute,
                hasStepHealth = hasStepHealth,
            )
            if (fgsMask == 0) {
                stopLocationStream()
                tracker.markForegroundServiceRunning(false)
                stopSelf()
                return@launch
            }

            PAAppNotificationManager.ensureChannels(this@ActivityTrackingService)
            val notification = PAAppNotificationManager.buildActivityTrackingNotification(
                context = this@ActivityTrackingService,
                session = session,
            )

            val started = runCatching {
                ServiceCompat.startForeground(
                    this@ActivityTrackingService,
                    PAAppNotificationManager.ACTIVITY_NOTIFICATION_ID,
                    notification,
                    fgsMask,
                )
            }.isSuccess

            if (!started) {
                stopLocationStream()
                tracker.markForegroundServiceRunning(false)
                stopSelf()
                return@launch
            }

            tracker.markForegroundServiceRunning(true)
            if (trackRoute) {
                startLocationStream(tracker)
            } else {
                stopLocationStream()
            }
        }

        return START_STICKY
    }

    @SuppressLint("MissingPermission")
    private fun startLocationStream(tracker: ActivitySessionTracker) {
        if (locationCallback != null) return
        val hasFine = PermissionStatusHelper.hasPreciseLocationPermission(this)
        val priority = if (hasFine) {
            Priority.PRIORITY_HIGH_ACCURACY
        } else {
            Priority.PRIORITY_BALANCED_POWER_ACCURACY
        }
        val precision = if (hasFine) LocationPrecision.PRECISE else LocationPrecision.APPROXIMATE
        val request = LocationRequest.Builder(priority, 4_000L)
            .setMinUpdateIntervalMillis(2_500L)
            .setMinUpdateDistanceMeters(3f)
            .setMaxUpdateDelayMillis(6_000L)
            .build()

        val callback = object : LocationCallback() {
            override fun onLocationResult(result: LocationResult) {
                val loc = result.lastLocation ?: return
                scope.launch {
                    tracker.appendAndroidLocation(loc, precision)
                }
            }
        }
        locationCallback = callback
        runCatching {
            fusedClient.requestLocationUpdates(request, callback, Looper.getMainLooper())
        }
    }

    private fun stopLocationStream() {
        val cb = locationCallback ?: return
        locationCallback = null
        runCatching { fusedClient.removeLocationUpdates(cb) }
    }

    private fun computePermittedForegroundTypes(
        trackRoute: Boolean,
        hasStepHealth: Boolean,
    ): Int {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return 0
        var mask = 0
        if (trackRoute && Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            mask = mask or ServiceInfo.FOREGROUND_SERVICE_TYPE_LOCATION
        }
        if (hasStepHealth && Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            mask = mask or ServiceInfo.FOREGROUND_SERVICE_TYPE_HEALTH
        }
        return mask
    }

    override fun onDestroy() {
        stopLocationStream()
        scope.cancel()
        super.onDestroy()
    }

    companion object {
        const val ACTION_START_OR_SYNC = "in.prashant.paapp.ACTION_ACTIVITY_START_OR_SYNC"
        const val ACTION_PAUSE = "in.prashant.paapp.ACTION_ACTIVITY_PAUSE"
        const val ACTION_RESUME = "in.prashant.paapp.ACTION_ACTIVITY_RESUME"
        const val ACTION_FINISH = "in.prashant.paapp.ACTION_ACTIVITY_FINISH"
    }
}
