package `in`.prashant.paapp.core.data.profile

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import `in`.prashant.paapp.core.data.model.ActivityPreference
import `in`.prashant.paapp.core.data.model.MeasurementSystem
import `in`.prashant.paapp.core.data.model.PersonalGoal
import `in`.prashant.paapp.core.data.model.ProfileAvatar
import `in`.prashant.paapp.core.data.model.UserProfile
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import java.io.IOException
import java.time.DayOfWeek
import java.time.LocalTime

private const val PROFILE_PREFERENCES_NAME = "pa_app_profile"

val Context.userProfileDataStore: DataStore<Preferences> by preferencesDataStore(
    name = PROFILE_PREFERENCES_NAME,
)

interface UserProfileRepository {
    val userProfile: Flow<UserProfile>
    suspend fun saveProfile(profile: UserProfile)
    suspend fun updateProfile(transform: (UserProfile) -> UserProfile)
    suspend fun clearProfileData(keepOnboardingCompleted: Boolean = true)
}

class DataStoreUserProfileRepository(
    private val dataStore: DataStore<Preferences>,
) : UserProfileRepository {

    override val userProfile: Flow<UserProfile> = dataStore.data
        .catch { exception ->
            if (exception is IOException) {
                emit(emptyPreferences())
            } else {
                throw exception
            }
        }
        .map(::mapPreferencesToProfile)

    override suspend fun saveProfile(profile: UserProfile) {
        dataStore.edit { prefs ->
            writeProfileToPreferences(prefs, profile)
        }
    }

    override suspend fun updateProfile(transform: (UserProfile) -> UserProfile) {
        val current = userProfile.first()
        saveProfile(transform(current))
    }

    override suspend fun clearProfileData(keepOnboardingCompleted: Boolean) {
        dataStore.edit { prefs ->
            prefs.clear()
            if (keepOnboardingCompleted) {
                prefs[KEY_ONBOARDING_COMPLETED] = true
            }
        }
    }

    private fun mapPreferencesToProfile(prefs: Preferences): UserProfile {
        val avatar = prefs[KEY_AVATAR]?.let { raw ->
            ProfileAvatar.entries.find { it.name == raw }
        } ?: ProfileAvatar.SUNNY_PIP

        val units = prefs[KEY_MEASUREMENT_SYSTEM]?.let { raw ->
            MeasurementSystem.entries.find { it.name == raw }
        } ?: MeasurementSystem.METRIC

        val activeDays = prefs[KEY_ACTIVE_DAYS]?.mapNotNull { raw ->
            DayOfWeek.entries.find { it.name == raw }
        }?.toSet()?.takeIf { it.isNotEmpty() } ?: UserProfile.DEFAULT_ACTIVE_DAYS

        val goals = prefs[KEY_GOALS]?.mapNotNull { raw ->
            PersonalGoal.entries.find { it.name == raw }
        }?.toSet() ?: emptySet()

        val activities = prefs[KEY_ACTIVITY_PREFS]?.mapNotNull { raw ->
            ActivityPreference.entries.find { it.name == raw }
        }?.toSet() ?: emptySet()

        return UserProfile(
            preferredName = prefs[KEY_PREFERRED_NAME].orEmpty(),
            avatar = avatar,
            age = prefs[KEY_AGE],
            heightCm = prefs[KEY_HEIGHT_CM],
            weightKg = prefs[KEY_WEIGHT_KG],
            measurementSystem = units,
            dailyStepGoal = prefs[KEY_DAILY_STEP_GOAL] ?: UserProfile.DEFAULT_STEP_GOAL,
            wakeUpTime = prefs[KEY_WAKE_TIME_SEC]?.let { LocalTime.ofSecondOfDay(it.toLong()) }
                ?: UserProfile.DEFAULT_WAKE_TIME,
            sleepTime = prefs[KEY_SLEEP_TIME_SEC]?.let { LocalTime.ofSecondOfDay(it.toLong()) }
                ?: UserProfile.DEFAULT_SLEEP_TIME,
            workStartTime = prefs[KEY_WORK_START_SEC]?.let { LocalTime.ofSecondOfDay(it.toLong()) }
                ?: UserProfile.DEFAULT_WORK_START,
            workEndTime = prefs[KEY_WORK_END_SEC]?.let { LocalTime.ofSecondOfDay(it.toLong()) }
                ?: UserProfile.DEFAULT_WORK_END,
            activeWeekDays = activeDays,
            breakFrequencyMinutes = prefs[KEY_BREAK_MINUTES] ?: UserProfile.DEFAULT_BREAK_MINUTES,
            personalGoals = goals,
            activityPreferences = activities,
            routeTrackingEnabled = prefs[KEY_ROUTE_TRACKING] ?: false,
            activityTrackingEnabled = prefs[KEY_ACTIVITY_TRACKING] ?: false,
            notificationsEnabled = prefs[KEY_NOTIFICATIONS] ?: false,
            exactAlarmsEnabled = prefs[KEY_EXACT_ALARMS] ?: false,
            onboardingCompleted = prefs[KEY_ONBOARDING_COMPLETED] ?: false,
        )
    }

    private fun writeProfileToPreferences(
        prefs: androidx.datastore.preferences.core.MutablePreferences,
        profile: UserProfile,
    ) {
        val trimmedName = profile.preferredName.trim()
        if (trimmedName.isEmpty()) {
            prefs.remove(KEY_PREFERRED_NAME)
        } else {
            prefs[KEY_PREFERRED_NAME] = trimmedName
        }

        prefs[KEY_AVATAR] = profile.avatar.name

        if (profile.age == null) prefs.remove(KEY_AGE) else prefs[KEY_AGE] = profile.age
        if (profile.heightCm == null) prefs.remove(KEY_HEIGHT_CM) else prefs[KEY_HEIGHT_CM] = profile.heightCm
        if (profile.weightKg == null) prefs.remove(KEY_WEIGHT_KG) else prefs[KEY_WEIGHT_KG] = profile.weightKg

        prefs[KEY_MEASUREMENT_SYSTEM] = profile.measurementSystem.name
        prefs[KEY_DAILY_STEP_GOAL] = profile.dailyStepGoal
        prefs[KEY_WAKE_TIME_SEC] = profile.wakeUpTime.toSecondOfDay()
        prefs[KEY_SLEEP_TIME_SEC] = profile.sleepTime.toSecondOfDay()
        prefs[KEY_WORK_START_SEC] = profile.workStartTime.toSecondOfDay()
        prefs[KEY_WORK_END_SEC] = profile.workEndTime.toSecondOfDay()
        prefs[KEY_ACTIVE_DAYS] = profile.activeWeekDays.map { it.name }.toSet()
        prefs[KEY_BREAK_MINUTES] = profile.breakFrequencyMinutes
        prefs[KEY_GOALS] = profile.personalGoals.map { it.name }.toSet()
        prefs[KEY_ACTIVITY_PREFS] = profile.activityPreferences.map { it.name }.toSet()
        prefs[KEY_ROUTE_TRACKING] = profile.routeTrackingEnabled
        prefs[KEY_ACTIVITY_TRACKING] = profile.activityTrackingEnabled
        prefs[KEY_NOTIFICATIONS] = profile.notificationsEnabled
        prefs[KEY_EXACT_ALARMS] = profile.exactAlarmsEnabled
        prefs[KEY_ONBOARDING_COMPLETED] = profile.onboardingCompleted
    }

    private companion object {
        val KEY_PREFERRED_NAME = stringPreferencesKey("preferred_name")
        val KEY_AVATAR = stringPreferencesKey("avatar")
        val KEY_AGE = intPreferencesKey("age")
        val KEY_HEIGHT_CM = floatPreferencesKey("height_cm")
        val KEY_WEIGHT_KG = floatPreferencesKey("weight_kg")
        val KEY_MEASUREMENT_SYSTEM = stringPreferencesKey("measurement_system")
        val KEY_DAILY_STEP_GOAL = intPreferencesKey("daily_step_goal")
        val KEY_WAKE_TIME_SEC = intPreferencesKey("wake_time_sec")
        val KEY_SLEEP_TIME_SEC = intPreferencesKey("sleep_time_sec")
        val KEY_WORK_START_SEC = intPreferencesKey("work_start_sec")
        val KEY_WORK_END_SEC = intPreferencesKey("work_end_sec")
        val KEY_ACTIVE_DAYS = stringSetPreferencesKey("active_days")
        val KEY_BREAK_MINUTES = intPreferencesKey("break_minutes")
        val KEY_GOALS = stringSetPreferencesKey("personal_goals")
        val KEY_ACTIVITY_PREFS = stringSetPreferencesKey("activity_prefs")
        val KEY_ROUTE_TRACKING = booleanPreferencesKey("route_tracking_enabled")
        val KEY_ACTIVITY_TRACKING = booleanPreferencesKey("activity_tracking_enabled")
        val KEY_NOTIFICATIONS = booleanPreferencesKey("notifications_enabled")
        val KEY_EXACT_ALARMS = booleanPreferencesKey("exact_alarms_enabled")
        val KEY_ONBOARDING_COMPLETED = booleanPreferencesKey("onboarding_completed")
    }
}
