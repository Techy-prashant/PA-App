package `in`.prashant.paapp.core.location

import android.content.Context
import android.location.Address
import android.location.Geocoder
import android.os.Build
import `in`.prashant.paapp.core.data.model.AdaptiveMapZoomCalculator
import `in`.prashant.paapp.core.data.model.GeoPoint
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import java.util.Locale
import kotlin.coroutines.resume

/**
 * Pure cache policy & formatting helper for reverse-geocoded locality names.
 * Avoids calling Geocoder on every GPS tick and never hardcodes city names.
 */
object LocalityCachePolicy {
    const val MIN_REFRESH_DISTANCE_KM = 0.5
    const val MAX_CACHE_AGE_MILLIS = 30 * 60_000L

    fun shouldRefresh(
        cachedPoint: GeoPoint?,
        cachedAtMillis: Long,
        newPoint: GeoPoint,
        nowMillis: Long,
    ): Boolean {
        if (cachedPoint == null) return true
        if (nowMillis - cachedAtMillis >= MAX_CACHE_AGE_MILLIS) return true
        return AdaptiveMapZoomCalculator.distanceKm(cachedPoint, newPoint) >= MIN_REFRESH_DISTANCE_KM
    }

    fun pickConciseName(
        locality: String?,
        subAdminArea: String?,
        adminArea: String?,
        countryName: String?,
    ): String? {
        return sequenceOf(locality, subAdminArea, adminArea, countryName)
            .mapNotNull { it?.trim()?.takeIf(String::isNotEmpty) }
            .firstOrNull()
    }
}

/**
 * Thread-safe, cached Android Geocoder wrapper running strictly off the main thread.
 * Never logs raw coordinates. Returns null cleanly when offline or Geocoder is absent.
 */
class AndroidLocalityResolver(
    context: Context,
) {
    private val appContext = context.applicationContext
    @Volatile private var cachedPoint: GeoPoint? = null
    @Volatile private var cachedLabel: String? = null
    @Volatile private var cachedAtMillis: Long = 0L

    suspend fun resolveIfNeeded(
        point: GeoPoint,
        nowMillis: Long = System.currentTimeMillis(),
    ): String? {
        if (!LocalityCachePolicy.shouldRefresh(cachedPoint, cachedAtMillis, point, nowMillis)) {
            return cachedLabel
        }
        if (!Geocoder.isPresent()) {
            return cachedLabel
        }
        val label = withContext(Dispatchers.IO) {
            fetchAddressLabel(point)
        }
        if (label != null) {
            cachedPoint = point
            cachedLabel = label
            cachedAtMillis = nowMillis
        }
        return label ?: cachedLabel
    }

    private suspend fun fetchAddressLabel(point: GeoPoint): String? = runCatching {
        val geocoder = Geocoder(appContext, Locale.getDefault())
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            suspendCancellableCoroutine<Address?> { cont ->
                geocoder.getFromLocation(
                    point.latitude,
                    point.longitude,
                    1,
                    object : Geocoder.GeocodeListener {
                        override fun onGeocode(addresses: MutableList<Address>) {
                            if (cont.isActive) cont.resume(addresses.firstOrNull())
                        }

                        override fun onError(errorMessage: String?) {
                            if (cont.isActive) cont.resume(null)
                        }
                    },
                )
            }
        } else {
            @Suppress("DEPRECATION")
            geocoder.getFromLocation(point.latitude, point.longitude, 1)?.firstOrNull()
        }?.let { addr ->
            LocalityCachePolicy.pickConciseName(
                locality = addr.locality,
                subAdminArea = addr.subAdminArea,
                adminArea = addr.adminArea,
                countryName = addr.countryName,
            )
        }
    }.getOrNull()
}
