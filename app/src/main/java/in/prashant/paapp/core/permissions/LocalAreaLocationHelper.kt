package `in`.prashant.paapp.core.permissions

import android.annotation.SuppressLint
import android.content.Context
import android.location.Location
import android.location.LocationManager
import android.os.Build
import `in`.prashant.paapp.core.data.model.GeoPoint
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

data class LocalAnchorResult(
    val anchor: GeoPoint?,
    val areaName: String? = null,
)

/**
 * Privacy-first local anchor lookup: reads only OS last-known coarse/fine location
 * in memory when permission is already granted. Never logs raw coordinates, never resolves
 * reverse-geocoded city/neighborhood labels onto UI, and never starts background GPS polling.
 */
object LocalAreaLocationHelper {

    @SuppressLint("MissingPermission")
    suspend fun readLocalAnchorIfPermitted(context: Context): LocalAnchorResult = withContext(Dispatchers.IO) {
        if (!PermissionStatusHelper.hasLocationPermission(context)) {
            return@withContext LocalAnchorResult(anchor = null)
        }

        val locationManager = context.getSystemService(Context.LOCATION_SERVICE) as? LocationManager
            ?: return@withContext LocalAnchorResult(anchor = null)

        val candidates = buildList {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                add(LocationManager.FUSED_PROVIDER)
            }
            add(LocationManager.NETWORK_PROVIDER)
            add(LocationManager.GPS_PROVIDER)
            add(LocationManager.PASSIVE_PROVIDER)
        }

        var bestLocation: Location? = null
        for (provider in candidates) {
            val loc = runCatching { locationManager.getLastKnownLocation(provider) }.getOrNull()
            if (loc != null && (bestLocation == null || loc.time > bestLocation.time)) {
                bestLocation = loc
            }
        }

        val location = bestLocation ?: return@withContext LocalAnchorResult(anchor = null)
        LocalAnchorResult(anchor = GeoPoint(location.latitude, location.longitude))
    }
}
