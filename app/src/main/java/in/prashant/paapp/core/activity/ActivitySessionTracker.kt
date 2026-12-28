package `in`.prashant.paapp.core.activity

import android.content.Context
import android.content.Intent
import android.location.Location
import android.os.Build
import android.os.SystemClock
import androidx.core.content.ContextCompat
import `in`.prashant.paapp.core.data.model.ActivityMetricsCalculator
import `in`.prashant.paapp.core.data.model.ActivityRoutePoint
import `in`.prashant.paapp.core.data.model.ActivitySession
import `in`.prashant.paapp.core.data.model.ActivitySessionStatus
import `in`.prashant.paapp.core.data.model.ActivityType
import `in`.prashant.paapp.core.data.model.GeoPoint
import `in`.prashant.paapp.core.data.model.LocationFix
import `in`.prashant.paapp.core.data.model.LocationPrecision
import `in`.prashant.paapp.core.data.model.RoutePointDisposition
import `in`.prashant.paapp.core.data.profile.UserProfileRepository
import `in`.prashant.paapp.core.data.repository.ActivityRepository
import `in`.prashant.paapp.core.notifications.PAAppNotificationManager
import `in`.prashant.paapp.core.permissions.PermissionStatusHelper
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.time.Clock

data class LiveActivityTrackingState(
    val activeSession: ActivitySession? = null,
    val liveElapsedMillis: Long = 0L,
    val routePoints: List<ActivityRoutePoint> = emptyList(),
    val stepSensorAvailability: StepSensorAvailability = StepSensorAvailability.HARDWARE_UNAVAILABLE,
    val locationPermissionGranted: Boolean = false,
    val locationServicesEnabled: Boolean = false,
    val isForegroundServiceActive: Boolean = false,
    val trackingNotice: String? = null,
)

interface ActivitySessionController {
    val trackingState: StateFlow<LiveActivityTrackingState>
    fun refreshCapabilities()
    suspend fun startSession(activityType: ActivityType, wantRouteTracking: Boolean): Result<Long>
    suspend fun pauseSession()
    suspend fun resumeSession()
    suspend fun finishSession(notes: String? = null)
    suspend fun appendRouteFix(fix: LocationFix, speedMps: Float? = null)
    suspend fun recordStepIncrement(deltaSteps: Int)
    fun markForegroundServiceRunning(running: Boolean)
}

/**
 * Coordinates user-started Activity sessions across Room persistence, optional hardware step
 * counting, optional foreground GPS route capture, and ActivityTrackingService lifecycle.
 * Never starts background tracking without an explicit user session.
 */
class ActivitySessionTracker(
    private val context: Context,
    private val activityRepository: ActivityRepository,
    private val userProfileRepository: UserProfileRepository,
    private val stepSensorMonitor: StepSensorMonitor,
    private val clock: Clock = Clock.systemDefaultZone(),
    private val startServiceHandler: (Context, Intent) -> Unit = { ctx, intent ->
        ContextCompat.startForegroundService(ctx, intent)
    },
    private val stopServiceHandler: (Context, Intent) -> Unit = { ctx, intent ->
        ctx.stopService(intent)
    },
    private val cancelNotificationHandler: (Context) -> Unit = { ctx ->
        PAAppNotificationManager.cancelActivityNotification(ctx)
    },
) : ActivitySessionController {

    private val appContext = context.applicationContext
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private val _trackingState = MutableStateFlow(LiveActivityTrackingState())
    override val trackingState: StateFlow<LiveActivityTrackingState> = _trackingState.asStateFlow()

    private var timerJob: Job? = null
    private var stepCollectionJob: Job? = null
    private var pendingOutlier: LocationFix? = null
    private var latestPrecision: LocationPrecision = LocationPrecision.NONE

    init {
        refreshCapabilities()
        scope.launch {
            activityRepository.observeInProgressSession().collect { inProgress ->
                onSessionObserved(inProgress)
            }
        }
    }

    override fun refreshCapabilities() {
        val locPerm = PermissionStatusHelper.hasLocationPermission(appContext)
        val locServices = PermissionStatusHelper.isLocationServicesEnabled(appContext)
        val stepAvail = stepSensorMonitor.availability()
        _trackingState.update { state ->
            state.copy(
                locationPermissionGranted = locPerm,
                locationServicesEnabled = locServices,
                stepSensorAvailability = stepAvail,
                trackingNotice = buildNotice(
                    session = state.activeSession,
                    locPerm = locPerm,
                    locServices = locServices,
                    stepAvail = stepAvail,
                ),
            )
        }
    }

    private suspend fun onSessionObserved(session: ActivitySession?) {
        if (session == null) {
            pendingOutlier = null
            latestPrecision = LocationPrecision.NONE
            timerJob?.cancel()
            stepCollectionJob?.cancel()
            _trackingState.update {
                it.copy(
                    activeSession = null,
                    liveElapsedMillis = 0L,
                    routePoints = emptyList(),
                    isForegroundServiceActive = false,
                    trackingNotice = buildNotice(
                        session = null,
                        locPerm = PermissionStatusHelper.hasLocationPermission(appContext),
                        locServices = PermissionStatusHelper.isLocationServicesEnabled(appContext),
                        stepAvail = stepSensorMonitor.availability(),
                    ),
                )
            }
            cancelNotificationHandler(appContext)
            return
        }

        val routePoints = activityRepository.getRoutePoints(session.id)
        if (routePoints.isNotEmpty()) {
            latestPrecision = routePoints.last().precision
        }
        val locPerm = PermissionStatusHelper.hasLocationPermission(appContext)
        val locServices = PermissionStatusHelper.isLocationServicesEnabled(appContext)
        val stepAvail = stepSensorMonitor.availability()
        val elapsed = ActivityMetricsCalculator.currentActiveDurationMillis(session, clock.millis())

        _trackingState.update {
            it.copy(
                activeSession = session,
                liveElapsedMillis = elapsed,
                routePoints = routePoints,
                locationPermissionGranted = locPerm,
                locationServicesEnabled = locServices,
                stepSensorAvailability = stepAvail,
                trackingNotice = buildNotice(session, locPerm, locServices, stepAvail),
            )
        }

        if (session.status == ActivitySessionStatus.ACTIVE) {
            startTickerLoop()
        } else {
            timerJob?.cancel()
        }
    }

    override suspend fun startSession(
        activityType: ActivityType,
        wantRouteTracking: Boolean,
    ): Result<Long> = runCatching {
        refreshCapabilities()
        pendingOutlier = null
        val locGranted = PermissionStatusHelper.hasLocationPermission(appContext)
        val locEnabled = PermissionStatusHelper.isLocationServicesEnabled(appContext)
        val trackRoute = wantRouteTracking && locGranted && locEnabled
        val stepAvail = stepSensorMonitor.availability()
        val stepsAvailable = stepAvail == StepSensorAvailability.AVAILABLE
        val profile = userProfileRepository.userProfile.first()
        latestPrecision = if (trackRoute) PermissionStatusHelper.locationPermissionState(appContext).let {
            if (it.name == "PRECISE_GRANTED") LocationPrecision.PRECISE else LocationPrecision.APPROXIMATE
        } else {
            LocationPrecision.NONE
        }

        val accuracyNote = ActivityMetricsCalculator.buildAccuracyNote(
            routeTrackingEnabled = trackRoute,
            precision = latestPrecision,
            averageAccuracyMeters = null,
            stepsAvailable = stepsAvailable,
            estimatedCaloriesKcal = null,
            weightKg = profile.weightKg,
        )

        val sessionId = activityRepository.startSession(
            activityType = activityType,
            routeTrackingEnabled = trackRoute,
            stepsAvailable = stepsAvailable,
            accuracyNote = accuracyNote,
        )
        startStepCollectorIfPermitted(stepsAvailable)
        syncServiceForActiveSession(trackRoute = trackRoute, stepsAvailable = stepsAvailable)
        sessionId
    }

    override suspend fun pauseSession() {
        val current = activityRepository.getInProgressSession() ?: return
        if (current.status != ActivitySessionStatus.ACTIVE) return
        timerJob?.cancel()
        stepCollectionJob?.cancel()
        activityRepository.pauseSession(current.id)
        stopTrackingService()
        val paused = activityRepository.getSession(current.id)
        if (paused != null && PermissionStatusHelper.hasNotificationsPermission(appContext)) {
            PAAppNotificationManager.showActivityTrackingNotification(appContext, paused)
        }
    }

    override suspend fun resumeSession() {
        val current = activityRepository.getInProgressSession() ?: return
        if (current.status != ActivitySessionStatus.PAUSED) return
        refreshCapabilities()
        val locGranted = PermissionStatusHelper.hasLocationPermission(appContext)
        val locEnabled = PermissionStatusHelper.isLocationServicesEnabled(appContext)
        val profile = userProfileRepository.userProfile.first()
        val trackRoute = (current.routeTrackingEnabled || profile.routeTrackingEnabled) && locGranted && locEnabled
        val stepsAvailable = stepSensorMonitor.availability() == StepSensorAvailability.AVAILABLE

        activityRepository.resumeSession(current.id, routeTrackingEnabled = trackRoute)
        startStepCollectorIfPermitted(stepsAvailable)
        syncServiceForActiveSession(trackRoute = trackRoute, stepsAvailable = stepsAvailable)
    }

    override suspend fun finishSession(notes: String?) {
        val current = activityRepository.getInProgressSession() ?: return
        timerJob?.cancel()
        stepCollectionJob?.cancel()
        stopTrackingService()
        cancelNotificationHandler(appContext)

        val finalDuration = ActivityMetricsCalculator.currentActiveDurationMillis(current, clock.millis())
        val profile = userProfileRepository.userProfile.first()
        val calories = ActivityMetricsCalculator.estimateCaloriesKcal(
            activityType = current.activityType,
            activeDurationMillis = finalDuration,
            distanceKm = current.distanceKm,
            weightKg = profile.weightKg,
        )
        val accuracyNote = ActivityMetricsCalculator.buildAccuracyNote(
            routeTrackingEnabled = current.routeTrackingEnabled,
            precision = latestPrecision,
            averageAccuracyMeters = current.averageAccuracyMeters,
            stepsAvailable = current.stepsAvailable,
            estimatedCaloriesKcal = calories,
            weightKg = profile.weightKg,
        )

        activityRepository.finishSession(
            sessionId = current.id,
            finalStepsCount = current.stepsCount,
            stepsAvailable = current.stepsAvailable,
            finalCaloriesKcal = calories,
            finalAccuracyNote = accuracyNote,
            notes = notes,
        )
        pendingOutlier = null
    }

    override suspend fun appendRouteFix(fix: LocationFix, speedMps: Float?) {
        val session = activityRepository.getInProgressSession() ?: return
        if (session.status != ActivitySessionStatus.ACTIVE || !session.routeTrackingEnabled) return

        val existingPoints = activityRepository.getRoutePoints(session.id)
        val previousPoint = existingPoints.lastOrNull()
        val now = clock.millis()

        val disposition = ActivityMetricsCalculator.evaluateRoutePoint(
            sessionId = session.id,
            previousPoint = previousPoint,
            pendingOutlier = pendingOutlier,
            candidateFix = fix,
            speedMps = speedMps,
            nextSequenceIndex = existingPoints.size,
            nowMillis = now,
        )
        when (disposition) {
            is RoutePointDisposition.Accepted -> {
                pendingOutlier = null
                latestPrecision = disposition.point.precision
                val newDistance = session.distanceKm + disposition.distanceDeltaKm
                val allAcc = existingPoints.map { it.accuracyMeters } + disposition.point.accuracyMeters
                val avgAccuracy = if (allAcc.isEmpty()) null else allAcc.average().toFloat()
                activityRepository.appendRoutePoint(
                    sessionId = session.id,
                    point = disposition.point,
                    newDistanceKm = newDistance,
                    newAverageAccuracyMeters = avgAccuracy,
                )
                refreshEstimatedCalories(session.id, newDistance)
            }
            is RoutePointDisposition.Rejected -> {
                pendingOutlier = disposition.nextPendingOutlier
            }
        }
    }

    suspend fun appendAndroidLocation(location: Location, precision: LocationPrecision) {
        val fixTimestampMillis = run {
            val ageMs = ((SystemClock.elapsedRealtimeNanos() - location.elapsedRealtimeNanos) / 1_000_000L)
                .coerceAtLeast(0L)
            (clock.millis() - ageMs).coerceAtLeast(0L)
        }
        val fix = LocationFix(
            point = GeoPoint(location.latitude, location.longitude),
            accuracyMeters = if (location.hasAccuracy()) location.accuracy else Float.MAX_VALUE,
            timestampMillis = fixTimestampMillis,
            precision = precision,
            isMock = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) location.isMock else false,
        )
        appendRouteFix(fix = fix, speedMps = if (location.hasSpeed()) location.speed else null)
    }

    override suspend fun recordStepIncrement(deltaSteps: Int) {
        if (deltaSteps <= 0) return
        val session = activityRepository.getInProgressSession() ?: return
        if (session.status != ActivitySessionStatus.ACTIVE) return
        val currentSteps = (session.stepsCount ?: 0) + deltaSteps
        val profile = userProfileRepository.userProfile.first()
        val duration = ActivityMetricsCalculator.currentActiveDurationMillis(session, clock.millis())
        val calories = ActivityMetricsCalculator.estimateCaloriesKcal(
            activityType = session.activityType,
            activeDurationMillis = duration,
            distanceKm = session.distanceKm,
            weightKg = profile.weightKg,
        )
        val note = ActivityMetricsCalculator.buildAccuracyNote(
            routeTrackingEnabled = session.routeTrackingEnabled,
            precision = latestPrecision,
            averageAccuracyMeters = session.averageAccuracyMeters,
            stepsAvailable = true,
            estimatedCaloriesKcal = calories,
            weightKg = profile.weightKg,
        )
        activityRepository.updateLiveStepsAndCalories(
            sessionId = session.id,
            stepsCount = currentSteps,
            stepsAvailable = true,
            estimatedCaloriesKcal = calories,
            accuracyNote = note,
        )
    }

    override fun markForegroundServiceRunning(running: Boolean) {
        _trackingState.update { it.copy(isForegroundServiceActive = running) }
    }

    private suspend fun refreshEstimatedCalories(sessionId: Long, distanceKm: Double) {
        val session = activityRepository.getSession(sessionId) ?: return
        val profile = userProfileRepository.userProfile.first()
        val duration = ActivityMetricsCalculator.currentActiveDurationMillis(session, clock.millis())
        val calories = ActivityMetricsCalculator.estimateCaloriesKcal(
            activityType = session.activityType,
            activeDurationMillis = duration,
            distanceKm = distanceKm,
            weightKg = profile.weightKg,
        )
        val note = ActivityMetricsCalculator.buildAccuracyNote(
            routeTrackingEnabled = session.routeTrackingEnabled,
            precision = latestPrecision,
            averageAccuracyMeters = session.averageAccuracyMeters,
            stepsAvailable = session.stepsAvailable,
            estimatedCaloriesKcal = calories,
            weightKg = profile.weightKg,
        )
        activityRepository.updateLiveStepsAndCalories(
            sessionId = sessionId,
            stepsCount = session.stepsCount,
            stepsAvailable = session.stepsAvailable,
            estimatedCaloriesKcal = calories,
            accuracyNote = note,
        )
    }

    private fun startTickerLoop() {
        if (timerJob?.isActive == true) return
        timerJob = scope.launch {
            while (isActive) {
                val active = activityRepository.getInProgressSession()
                if (active == null || active.status != ActivitySessionStatus.ACTIVE) {
                    break
                }
                val elapsed = ActivityMetricsCalculator.currentActiveDurationMillis(active, clock.millis())
                _trackingState.update {
                    it.copy(activeSession = active, liveElapsedMillis = elapsed)
                }
                delay(1_000L)
            }
        }
    }

    private fun startStepCollectorIfPermitted(stepsAvailable: Boolean) {
        stepCollectionJob?.cancel()
        if (!stepsAvailable) return
        stepCollectionJob = scope.launch {
            stepSensorMonitor.observeStepIncrements().collect { delta ->
                recordStepIncrement(delta)
            }
        }
    }

    private fun syncServiceForActiveSession(
        trackRoute: Boolean,
        stepsAvailable: Boolean,
    ) {
        if (!trackRoute && !stepsAvailable) {
            markForegroundServiceRunning(false)
            return
        }
        val intent = Intent(appContext, ActivityTrackingService::class.java).apply {
            action = ActivityTrackingService.ACTION_START_OR_SYNC
        }
        runCatching {
            startServiceHandler(appContext, intent)
        }.onFailure {
            markForegroundServiceRunning(false)
        }
    }

    private fun stopTrackingService() {
        markForegroundServiceRunning(false)
        runCatching {
            stopServiceHandler(appContext, Intent(appContext, ActivityTrackingService::class.java))
        }
    }

    private fun buildNotice(
        session: ActivitySession?,
        locPerm: Boolean,
        locServices: Boolean,
        stepAvail: StepSensorAvailability,
    ): String? {
        return when {
            !locPerm && stepAvail == StepSensorAvailability.HARDWARE_UNAVAILABLE ->
                "Location denied and no step sensor detected. Timer-only mode runs locally."
            !locPerm && session?.status == ActivitySessionStatus.ACTIVE ->
                "Location access is off — tracking elapsed time & steps without GPS route."
            locPerm && !locServices ->
                "Device location services are off — turn on Location to record your route."
            stepAvail == StepSensorAvailability.HARDWARE_UNAVAILABLE ->
                "Hardware step sensor unavailable on this device."
            stepAvail == StepSensorAvailability.PERMISSION_REQUIRED ->
                "Physical activity permission needed to count steps."
            else -> null
        }
    }
}
