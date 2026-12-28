package `in`.prashant.paapp.core.data.preferences

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.doublePreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import `in`.prashant.paapp.core.data.model.GeoPoint
import `in`.prashant.paapp.core.design.ThemeMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import java.io.IOException

private const val USER_PREFERENCES_NAME = "pa_app_preferences"

val Context.userPreferencesDataStore: DataStore<Preferences> by preferencesDataStore(
    name = USER_PREFERENCES_NAME,
)

interface UserPreferencesRepository {
    val themeMode: Flow<ThemeMode>
    val homeReferenceLocation: Flow<GeoPoint?>
    val notificationRationaleDismissed: Flow<Boolean>
    suspend fun setThemeMode(mode: ThemeMode)
    suspend fun saveHomeReferenceIfUnset(point: GeoPoint): GeoPoint
    suspend fun setHomeReferenceLocation(point: GeoPoint)
    suspend fun clearHomeReferenceLocation()
    suspend fun setNotificationRationaleDismissed(dismissed: Boolean)
}

class DataStoreUserPreferencesRepository(
    private val dataStore: DataStore<Preferences>,
) : UserPreferencesRepository {

    override val themeMode: Flow<ThemeMode> = dataStore.data
        .catch { exception ->
            if (exception is IOException) {
                emit(emptyPreferences())
            } else {
                throw exception
            }
        }
        .map { preferences ->
            val stored = preferences[THEME_MODE_KEY]
            ThemeMode.entries.find { it.name == stored } ?: ThemeMode.SYSTEM
        }

    override val homeReferenceLocation: Flow<GeoPoint?> = dataStore.data
        .catch { exception ->
            if (exception is IOException) {
                emit(emptyPreferences())
            } else {
                throw exception
            }
        }
        .map { preferences ->
            val lat = preferences[HOME_REF_LAT_KEY]
            val lon = preferences[HOME_REF_LON_KEY]
            if (lat != null && lon != null) GeoPoint(lat, lon) else null
        }

    override val notificationRationaleDismissed: Flow<Boolean> = dataStore.data
        .catch { exception ->
            if (exception is IOException) {
                emit(emptyPreferences())
            } else {
                throw exception
            }
        }
        .map { preferences ->
            preferences[NOTIFICATION_RATIONALE_DISMISSED_KEY] ?: false
        }

    override suspend fun setThemeMode(mode: ThemeMode) {
        dataStore.edit { preferences ->
            preferences[THEME_MODE_KEY] = mode.name
        }
    }

    override suspend fun saveHomeReferenceIfUnset(point: GeoPoint): GeoPoint {
        var resolved = point
        dataStore.edit { preferences ->
            val existingLat = preferences[HOME_REF_LAT_KEY]
            val existingLon = preferences[HOME_REF_LON_KEY]
            if (existingLat != null && existingLon != null) {
                resolved = GeoPoint(existingLat, existingLon)
            } else {
                preferences[HOME_REF_LAT_KEY] = point.latitude
                preferences[HOME_REF_LON_KEY] = point.longitude
            }
        }
        return resolved
    }

    override suspend fun setHomeReferenceLocation(point: GeoPoint) {
        dataStore.edit { preferences ->
            preferences[HOME_REF_LAT_KEY] = point.latitude
            preferences[HOME_REF_LON_KEY] = point.longitude
        }
    }

    override suspend fun clearHomeReferenceLocation() {
        dataStore.edit { preferences ->
            preferences.remove(HOME_REF_LAT_KEY)
            preferences.remove(HOME_REF_LON_KEY)
        }
    }

    override suspend fun setNotificationRationaleDismissed(dismissed: Boolean) {
        dataStore.edit { preferences ->
            preferences[NOTIFICATION_RATIONALE_DISMISSED_KEY] = dismissed
        }
    }

    private companion object {
        val THEME_MODE_KEY = stringPreferencesKey("theme_mode")
        val HOME_REF_LAT_KEY = doublePreferencesKey("home_ref_lat")
        val HOME_REF_LON_KEY = doublePreferencesKey("home_ref_lon")
        val NOTIFICATION_RATIONALE_DISMISSED_KEY = booleanPreferencesKey("notif_rationale_dismissed")
    }
}
