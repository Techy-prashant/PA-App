package `in`.prashant.paapp.core.permissions

import android.annotation.SuppressLint
import android.content.Context
import android.location.Geocoder
import android.location.Location
import android.location.LocationManager
import android.os.Build
import `in`.prashant.paapp.core.data.model.GeoPoint
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import java.util.Locale
import kotlin.coroutines.resume

data class LocalAnchorResult(
    val anchor: GeoPoint?,
    val areaName: String?,
)

/**
 * Privacy-first local area lookup: reads only OS last-known coarse/fine location
 * in memory when permission is already granted. Never logs raw coordinates and never
 * starts continuous background GPS polling.
 */
object LocalAreaLocationHelper {

    @SuppressLint("MissingPermission")
    suspend fun readLocalAnchorIfPermitted(context: Context): LocalAnchorResult = withContext(Dispatchers.IO) {
        if (!PermissionStatusHelper.hasLocationPermission(context)) {
            return@withContext LocalAnchorResult(anchor = null, areaName = null)
        }

        val locationManager = context.getSystemService(Context.LOCATION_SERVICE) as? LocationManager
            ?: return@withContext LocalAnchorResult(anchor = null, areaName = null)

        val candidates = listOf(
            LocationManager.FUSED_PROVIDER,
            LocationManager.NETWORK_PROVIDER,
            LocationManager.GPS_PROVIDER,
            LocationManager.PASSIVE_PROVIDER,
        )

        var bestLocation: Location? = null
        for (provider in candidates) {
            val loc = runCatching { locationManager.getLastKnownLocation(provider) }.getOrNull()
            if (loc != null && (bestLocation == null || loc.time > bestLocation.time)) {
                bestLocation = loc
            }
        }

        val location = bestLocation ?: return@withContext LocalAnchorResult(
            anchor = null,
            areaName = null,
        )

        val point = GeoPoint(location.latitude, location.longitude)
        val locality = resolveLocalityName(context, point)
        LocalAnchorResult(anchor = point, areaName = locality)
    }

    private suspend fun resolveLocalityName(context: Context, point: GeoPoint): String? {
        if (!Geocoder.isPresent()) return null
        val geocoder = Geocoder(context, Locale.getDefault())
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            suspendCancellableCoroutine { cont ->
                runCatching {
                    geocoder.getFromLocation(
                        point.latitude,
                        point.longitude,
                        1,
                    ) { addresses ->
                        val addr = addresses.firstOrNull()
                        val name = addr?.subLocality ?: addr?.locality ?: addr?.adminArea
                        if (cont.isActive) cont.resume(name)
                    }
                }.onFailure {
                    if (cont.isActive) cont.resume(null)
                }
            }
        } else {
            @Suppress("DEPRECATION")
            runCatching {
                val addr = geocoder.getFromLocation(point.latitude, point.longitude, 1)?.firstOrNull()
                addr?.subLocality ?: addr?.locality ?: addr?.adminArea
            }.getOrNull()
        }
    }
}
