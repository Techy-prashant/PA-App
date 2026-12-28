package `in`.prashant.paapp.core.location

import android.annotation.SuppressLint
import android.content.Context
import android.location.Location
import android.location.LocationManager
import android.os.Build
import android.os.CancellationSignal
import android.os.Looper
import android.os.SystemClock
import androidx.core.content.ContextCompat
import androidx.core.location.LocationManagerCompat
import com.google.android.gms.location.CurrentLocationRequest
import com.google.android.gms.location.FusedLocationProviderClient
import com.google.android.gms.location.LocationAvailability
import com.google.android.gms.location.LocationCallback
import com.google.android.gms.location.LocationRequest
import com.google.android.gms.location.LocationResult
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import com.google.android.gms.tasks.CancellationTokenSource
import `in`.prashant.paapp.core.data.model.AdaptiveMapZoomCalculator
import `in`.prashant.paapp.core.data.model.FilterDisposition
import `in`.prashant.paapp.core.data.model.GeoPoint
import `in`.prashant.paapp.core.data.model.LiveLocationState
import `in`.prashant.paapp.core.data.model.LocationAvailabilityState
import `in`.prashant.paapp.core.data.model.LocationFix
import `in`.prashant.paapp.core.data.model.LocationFixFilter
import `in`.prashant.paapp.core.data.model.LocationPermissionState
import `in`.prashant.paapp.core.data.model.LocationPrecision
import `in`.prashant.paapp.core.data.preferences.UserPreferencesRepository
import `in`.prashant.paapp.core.permissions.PermissionStatusHelper
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.Clock

interface LiveLocationRepository {
    val locationState: StateFlow<LiveLocationState>
    fun startForegroundUpdates()
    fun stopForegroundUpdates()
    fun refreshNow()
    fun recalibrateReferenceToCurrent()
    fun resetReferenceLocation()
    fun setAutoFollow(enabled: Boolean)
}

class NoOpLiveLocationRepository(
    initialState: LiveLocationState = LiveLocationState(),
) : LiveLocationRepository {
    private val mutableState = MutableStateFlow(initialState)
    override val locationState: StateFlow<LiveLocationState> = mutableState.asStateFlow()

    override fun startForegroundUpdates() = Unit
    override fun stopForegroundUpdates() = Unit
    override fun refreshNow() = Unit
    override fun recalibrateReferenceToCurrent() = Unit
    override fun resetReferenceLocation() = Unit

    override fun setAutoFollow(enabled: Boolean) {
        mutableState.update { it.copy(isAutoFollowEnabled = enabled) }
    }
}

/**
 * Foreground-only live location tracker backed by Google Play Services FusedLocationProviderClient.
 * Obtains a fresh initial fix via getCurrentLocation(), streams updates only while Home is active,
 * filters inaccurate/outlier GPS jumps, persists the first valid fix locally as home reference,
 * and computes adaptive zoom without ever logging or uploading raw coordinates.
 */
class FusedLiveLocationRepository(
    context: Context,
    private val userPreferencesRepository: UserPreferencesRepository,
    private val clock: Clock = Clock.systemUTC(),
    private val permissionChecker: () -> LocationPermissionState = {
        PermissionStatusHelper.locationPermissionState(context.applicationContext)
    },
    private val servicesEnabledChecker: () -> Boolean = {
        PermissionStatusHelper.isLocationServicesEnabled(context.applicationContext)
    },
    clientFactory: (Context) -> FusedLocationProviderClient = { appCtx ->
        LocationServices.getFusedLocationProviderClient(appCtx)
    },
) : LiveLocationRepository {

    private val appContext = context.applicationContext
    private val fusedClient: FusedLocationProviderClient by lazy { clientFactory(appContext) }
    private val localityResolver by lazy { AndroidLocalityResolver(appContext) }
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private val _locationState = MutableStateFlow(LiveLocationState())
    override val locationState: StateFlow<LiveLocationState> = _locationState.asStateFlow()

    private var activeCallback: LocationCallback? = null
    private var activeCancellationToken: CancellationTokenSource? = null
    private var pendingOutlier: LocationFix? = null
    private var lastAcceptedFix: LocationFix? = null
    private var cachedReferenceLocation: GeoPoint? = null

    init {
        scope.launch {
            userPreferencesRepository.homeReferenceLocation.collect { savedRef ->
                cachedReferenceLocation = savedRef
                recomputeStateFromReference(savedRef)
            }
        }
    }

    override fun startForegroundUpdates() {
        val permState = permissionChecker()
        if (!permState.isGranted) {
            stopInternal()
            lastAcceptedFix = null
            pendingOutlier = null
            _locationState.update {
                it.copy(
                    permissionState = LocationPermissionState.DENIED,
                    availabilityState = LocationAvailabilityState.PERMISSION_REQUIRED,
                    currentLocation = null,
                    isForegroundUpdating = false,
                    errorMessage = null,
                )
            }
            return
        }

        if (!servicesEnabledChecker()) {
            stopInternal()
            _locationState.update {
                it.copy(
                    permissionState = permState,
                    availabilityState = LocationAvailabilityState.SERVICES_DISABLED,
                    isForegroundUpdating = false,
                    errorMessage = null,
                )
            }
            return
        }

        // If already running with matching permission, trigger a fresh fix without duplicate listeners
        val alreadyRunning = activeCallback != null && _locationState.value.permissionState == permState
        _locationState.update { state ->
            state.copy(
                permissionState = permState,
                availabilityState = if (state.currentLocation == null) {
                    LocationAvailabilityState.SEARCHING
                } else if (permState == LocationPermissionState.PRECISE_GRANTED) {
                    LocationAvailabilityState.LIVE_PRECISE
                } else {
                    LocationAvailabilityState.LIVE_APPROXIMATE
                },
                isForegroundUpdating = true,
                errorMessage = null,
            )
        }

        if (!alreadyRunning) {
            stopInternal()
            requestFreshFix(permState)
            registerContinuousUpdates(permState)
        } else if (_locationState.value.currentLocation == null) {
            requestFreshFix(permState)
        }
    }

    override fun stopForegroundUpdates() {
        stopInternal()
        _locationState.update { it.copy(isForegroundUpdating = false) }
    }

    override fun refreshNow() {
        val permState = permissionChecker()
        if (!permState.isGranted || !servicesEnabledChecker()) {
            startForegroundUpdates()
            return
        }
        startForegroundUpdates()
        requestFreshFix(permState)
    }

    override fun recalibrateReferenceToCurrent() {
        val current = _locationState.value.currentLocation ?: return
        cachedReferenceLocation = current.point
        scope.launch(Dispatchers.IO) {
            userPreferencesRepository.setHomeReferenceLocation(current.point)
        }
        val zoom = AdaptiveMapZoomCalculator.calculateZoom(
            reference = current.point,
            current = current.point,
            precision = current.precision,
        )
        _locationState.update {
            it.copy(
                referenceLocation = current.point,
                distanceFromReferenceKm = 0.0,
                targetZoom = zoom,
                isAutoFollowEnabled = true,
            )
        }
    }

    override fun resetReferenceLocation() {
        cachedReferenceLocation = null
        scope.launch(Dispatchers.IO) {
            userPreferencesRepository.clearHomeReferenceLocation()
        }
        recomputeStateFromReference(null)
    }

    override fun setAutoFollow(enabled: Boolean) {
        _locationState.update { it.copy(isAutoFollowEnabled = enabled) }
    }

    @SuppressLint("MissingPermission")
    private fun requestFreshFix(permState: LocationPermissionState) {
        activeCancellationToken?.cancel()
        val tokenSource = CancellationTokenSource()
        activeCancellationToken = tokenSource

        val primaryPriority = if (permState == LocationPermissionState.PRECISE_GRANTED) {
            Priority.PRIORITY_HIGH_ACCURACY
        } else {
            Priority.PRIORITY_BALANCED_POWER_ACCURACY
        }
        val request = CurrentLocationRequest.Builder()
            .setPriority(primaryPriority)
            .setMaxUpdateAgeMillis(20_000L)
            .setDurationMillis(8_000L)
            .build()

        runCatching {
            fusedClient.getCurrentLocation(request, tokenSource.token)
                .addOnSuccessListener { location ->
                    if (location != null) {
                        processCandidateLocation(location, permState)
                    } else if (permState == LocationPermissionState.PRECISE_GRANTED) {
                        // Indoors GNSS can return null before satellite lock; fall back to Wi-Fi/Cell fused fix
                        requestBalancedFallbackFix(permState, tokenSource)
                    } else {
                        requestSystemLocationManagerFallback(permState)
                    }
                }
                .addOnFailureListener {
                    if (permState == LocationPermissionState.PRECISE_GRANTED) {
                        requestBalancedFallbackFix(permState, tokenSource)
                    } else {
                        requestSystemLocationManagerFallback(permState)
                    }
                }
        }.onFailure {
            requestSystemLocationManagerFallback(permState)
        }
    }

    @SuppressLint("MissingPermission")
    private fun requestBalancedFallbackFix(
        permState: LocationPermissionState,
        tokenSource: CancellationTokenSource,
    ) {
        val balancedRequest = CurrentLocationRequest.Builder()
            .setPriority(Priority.PRIORITY_BALANCED_POWER_ACCURACY)
            .setMaxUpdateAgeMillis(30_000L)
            .setDurationMillis(6_000L)
            .build()
        runCatching {
            fusedClient.getCurrentLocation(balancedRequest, tokenSource.token)
                .addOnSuccessListener { location ->
                    if (location != null) {
                        processCandidateLocation(location, permState)
                    } else {
                        requestSystemLocationManagerFallback(permState)
                    }
                }
                .addOnFailureListener {
                    requestSystemLocationManagerFallback(permState)
                }
        }.onFailure {
            requestSystemLocationManagerFallback(permState)
        }
    }

    @SuppressLint("MissingPermission")
    private fun requestSystemLocationManagerFallback(permState: LocationPermissionState) {
        val lm = appContext.getSystemService(Context.LOCATION_SERVICE) as? LocationManager
        if (lm == null) {
            emitProviderUnavailableIfNoFix()
            return
        }
        val provider = when {
            permState == LocationPermissionState.PRECISE_GRANTED &&
                lm.isProviderEnabled(LocationManager.GPS_PROVIDER) -> LocationManager.GPS_PROVIDER
            lm.isProviderEnabled(LocationManager.NETWORK_PROVIDER) -> LocationManager.NETWORK_PROVIDER
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
                lm.isProviderEnabled(LocationManager.FUSED_PROVIDER) -> LocationManager.FUSED_PROVIDER
            else -> null
        }
        if (provider == null) {
            emitProviderUnavailableIfNoFix()
            return
        }
        runCatching {
            LocationManagerCompat.getCurrentLocation(
                lm,
                provider,
                null as CancellationSignal?,
                ContextCompat.getMainExecutor(appContext),
            ) { location ->
                if (location != null) {
                    processCandidateLocation(location, permState)
                } else {
                    emitProviderUnavailableIfNoFix()
                }
            }
        }.onFailure {
            emitProviderUnavailableIfNoFix()
        }
    }

    private fun emitProviderUnavailableIfNoFix() {
        _locationState.update { state ->
            if (state.currentLocation == null) {
                state.copy(
                    availabilityState = if (!servicesEnabledChecker()) {
                        LocationAvailabilityState.SERVICES_DISABLED
                    } else {
                        LocationAvailabilityState.PROVIDER_ERROR
                    },
                    errorMessage = "Unable to obtain a fresh location fix.",
                )
            } else {
                state
            }
        }
    }

    @SuppressLint("MissingPermission")
    private fun registerContinuousUpdates(permState: LocationPermissionState) {
        val priority = if (permState == LocationPermissionState.PRECISE_GRANTED) {
            Priority.PRIORITY_HIGH_ACCURACY
        } else {
            Priority.PRIORITY_BALANCED_POWER_ACCURACY
        }
        val request = LocationRequest.Builder(priority, FOREGROUND_INTERVAL_MS)
            .setMinUpdateIntervalMillis(MIN_UPDATE_INTERVAL_MS)
            .setMinUpdateDistanceMeters(0f)
            .build()

        val callback = object : LocationCallback() {
            override fun onLocationResult(result: LocationResult) {
                val latest = result.lastLocation ?: return
                val currentPerm = permissionChecker()
                if (!currentPerm.isGranted) {
                    startForegroundUpdates()
                    return
                }
                processCandidateLocation(latest, currentPerm)
            }

            override fun onLocationAvailability(availability: LocationAvailability) {
                if (!availability.isLocationAvailable && _locationState.value.currentLocation == null) {
                    val enabled = servicesEnabledChecker()
                    _locationState.update { state ->
                        state.copy(
                            availabilityState = if (!enabled) {
                                LocationAvailabilityState.SERVICES_DISABLED
                            } else {
                                LocationAvailabilityState.SEARCHING
                            },
                        )
                    }
                }
            }
        }

        activeCallback = callback
        runCatching {
            fusedClient.requestLocationUpdates(request, callback, Looper.getMainLooper())
        }.onFailure {
            activeCallback = null
            _locationState.update { state ->
                state.copy(
                    availabilityState = LocationAvailabilityState.PROVIDER_ERROR,
                    errorMessage = "Unable to subscribe to foreground location updates.",
                )
            }
        }
    }

    private fun stopInternal() {
        activeCancellationToken?.cancel()
        activeCancellationToken = null
        activeCallback?.let { cb ->
            runCatching { fusedClient.removeLocationUpdates(cb) }
        }
        activeCallback = null
    }

    private fun processCandidateLocation(
        location: Location,
        permState: LocationPermissionState,
    ) {
        val precision = when (permState) {
            LocationPermissionState.PRECISE_GRANTED -> LocationPrecision.PRECISE
            LocationPermissionState.APPROXIMATE_GRANTED -> LocationPrecision.APPROXIMATE
            LocationPermissionState.DENIED -> LocationPrecision.NONE
        }
        val isMock = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            location.isMock
        } else {
            @Suppress("DEPRECATION")
            location.isFromMockProvider
        }
        val nowMs = clock.millis()
        val elapsedAgeMs = if (location.elapsedRealtimeNanos > 0L) {
            ((SystemClock.elapsedRealtimeNanos() - location.elapsedRealtimeNanos) / 1_000_000L)
                .coerceAtLeast(0L)
        } else {
            null
        }
        val effectiveTimestampMs = when {
            elapsedAgeMs != null -> nowMs - elapsedAgeMs
            location.time > 0L -> location.time
            else -> nowMs
        }
        val candidate = LocationFix(
            point = GeoPoint(location.latitude, location.longitude),
            accuracyMeters = if (location.hasAccuracy() && location.accuracy > 0f) location.accuracy else 25f,
            timestampMillis = effectiveTimestampMs,
            precision = precision,
            isMock = isMock,
        )

        val evaluation = LocationFixFilter.evaluate(
            previous = lastAcceptedFix,
            candidate = candidate,
            pendingOutlier = pendingOutlier,
            nowMillis = nowMs,
        )
        pendingOutlier = evaluation.nextPendingOutlier

        val accepted = when (evaluation.disposition) {
            FilterDisposition.ACCEPT -> evaluation.acceptedFix
            FilterDisposition.IGNORE_JITTER,
            FilterDisposition.REJECT_INVALID,
            FilterDisposition.REJECT_STALE,
            FilterDisposition.REJECT_POOR_ACCURACY,
            FilterDisposition.REJECT_OUTLIER,
            -> return
        } ?: return

        lastAcceptedFix = accepted

        val currentRef = cachedReferenceLocation
        if (currentRef == null) {
            cachedReferenceLocation = accepted.point
            scope.launch(Dispatchers.IO) {
                val persisted = userPreferencesRepository.saveHomeReferenceIfUnset(accepted.point)
                cachedReferenceLocation = persisted
                recomputeStateFromReference(persisted)
            }
        }

        val resolvedRef = cachedReferenceLocation ?: accepted.point
        val distKm = AdaptiveMapZoomCalculator.distanceKm(resolvedRef, accepted.point)
        val zoom = AdaptiveMapZoomCalculator.calculateZoom(resolvedRef, accepted.point, accepted.precision)

        _locationState.update { state ->
            state.copy(
                permissionState = permState,
                availabilityState = if (accepted.precision == LocationPrecision.PRECISE) {
                    LocationAvailabilityState.LIVE_PRECISE
                } else {
                    LocationAvailabilityState.LIVE_APPROXIMATE
                },
                currentLocation = accepted,
                referenceLocation = resolvedRef,
                distanceFromReferenceKm = distKm,
                targetZoom = zoom,
                errorMessage = null,
            )
        }

        // Resolve concise locality label off the main thread only when distance/age cache misses
        scope.launch {
            val resolvedName = localityResolver.resolveIfNeeded(
                point = accepted.point,
                nowMillis = clock.millis(),
            )
            if (!resolvedName.isNullOrBlank() && resolvedName != _locationState.value.localityLabel) {
                _locationState.update { it.copy(localityLabel = resolvedName) }
            }
        }
    }

    private fun recomputeStateFromReference(reference: GeoPoint?) {
        _locationState.update { state ->
            val current = state.currentLocation
            if (current == null) {
                state.copy(
                    referenceLocation = reference,
                    distanceFromReferenceKm = 0.0,
                    targetZoom = AdaptiveMapZoomCalculator.zoomForDistanceKm(0.0, state.permissionState.toPrecision()),
                )
            } else {
                val resolvedRef = reference ?: current.point
                state.copy(
                    referenceLocation = reference,
                    distanceFromReferenceKm = AdaptiveMapZoomCalculator.distanceKm(resolvedRef, current.point),
                    targetZoom = AdaptiveMapZoomCalculator.calculateZoom(
                        reference = resolvedRef,
                        current = current.point,
                        precision = current.precision,
                    ),
                )
            }
        }
    }

    private fun LocationPermissionState.toPrecision(): LocationPrecision = when (this) {
        LocationPermissionState.PRECISE_GRANTED -> LocationPrecision.PRECISE
        LocationPermissionState.APPROXIMATE_GRANTED -> LocationPrecision.APPROXIMATE
        LocationPermissionState.DENIED -> LocationPrecision.NONE
    }

    private companion object {
        const val FOREGROUND_INTERVAL_MS = 5_000L
        const val MIN_UPDATE_INTERVAL_MS = 2_000L
    }
}
