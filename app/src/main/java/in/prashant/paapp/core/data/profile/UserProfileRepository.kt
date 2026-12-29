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
import `in`.prashant.paapp.core.data.model.DailyGoalType
import `in`.prashant.paapp.core.data.model.LocalDataRetention
import `in`.prashant.paapp.core.data.model.MeasurementSystem
import `in`.prashant.paapp.core.data.model.PersonalGoal
import `in`.prashant.paapp.core.data.model.PlannerNotificationType
import `in`.prashant.paapp.core.data.model.ProfileAvatar
import `in`.prashant.paapp.core.data.model.TimeFormatPreference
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

        val goalType = prefs[KEY_DAILY_GOAL_TYPE]?.let { raw ->
            DailyGoalType.entries.find { it.name == raw }
        } ?: DailyGoalType.STEPS

        val activeDays = prefs[KEY_ACTIVE_DAYS]?.mapNotNull { raw ->
            DayOfWeek.entries.find { it.name == raw }
        }?.toSet()?.takeIf { it.isNotEmpty() } ?: UserProfile.DEFAULT_ACTIVE_DAYS

        val goals = prefs[KEY_GOALS]?.mapNotNull { raw ->
            PersonalGoal.entries.find { it.name == raw }
        }?.toSet() ?: emptySet()

        val activities = prefs[KEY_ACTIVITY_PREFS]?.mapNotNull { raw ->
            ActivityPreference.entries.find { it.name == raw }
        }?.toSet() ?: emptySet()

        val plannerType = prefs[KEY_PLANNER_NOTIF_TYPE]?.let { raw ->
            PlannerNotificationType.entries.find { it.name == raw }
        } ?: PlannerNotificationType.GENTLE_BANNER

        val retention = prefs[KEY_DATA_RETENTION]?.let { raw ->
            LocalDataRetention.entries.find { it.name == raw }
        } ?: LocalDataRetention.ONE_YEAR

        val timeFormat = prefs[KEY_TIME_FORMAT]?.let { raw ->
            TimeFormatPreference.entries.find { it.name == raw }
        } ?: TimeFormatPreference.SYSTEM

        val alarmVolume = (prefs[KEY_ALARM_VOLUME_PERCENT] ?: UserProfile.DEFAULT_ALARM_VOLUME_PERCENT)
            .coerceIn(UserProfile.MIN_ALARM_VOLUME_PERCENT, UserProfile.MAX_ALARM_VOLUME_PERCENT)

        return UserProfile(
            preferredName = prefs[KEY_PREFERRED_NAME].orEmpty(),
            avatar = avatar,
            profilePhotoPath = prefs[KEY_PROFILE_PHOTO_PATH],
            age = prefs[KEY_AGE],
            heightCm = prefs[KEY_HEIGHT_CM],
            weightKg = prefs[KEY_WEIGHT_KG],
            measurementSystem = MeasurementSystem.METRIC,
            dailyGoalType = goalType,
            dailyStepGoal = prefs[KEY_DAILY_STEP_GOAL] ?: UserProfile.DEFAULT_STEP_GOAL,
            dailyDistanceGoalKm = prefs[KEY_DAILY_DISTANCE_GOAL_KM] ?: UserProfile.DEFAULT_DISTANCE_GOAL_KM,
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
            plannerNotificationsEnabled = prefs[KEY_PLANNER_NOTIFS_ENABLED] ?: true,
            plannerNotificationType = plannerType,
            plannerNotificationSoundUri = prefs[KEY_PLANNER_SOUND_URI],
            plannerNotificationSoundTitle = prefs[KEY_PLANNER_SOUND_TITLE]
                ?: UserProfile.DEFAULT_NOTIFICATION_SOUND_TITLE,
            alarmNotificationsEnabled = prefs[KEY_ALARM_NOTIFS_ENABLED] ?: true,
            alarmSoundUri = prefs[KEY_ALARM_SOUND_URI],
            alarmSoundTitle = prefs[KEY_ALARM_SOUND_TITLE] ?: UserProfile.DEFAULT_ALARM_SOUND_TITLE,
            alarmVolumePercent = alarmVolume,
            alarmVibrationEnabled = prefs[KEY_ALARM_VIBRATION_ENABLED] ?: true,
            timeFormatPreference = timeFormat,
            localDataRetention = retention,
            strideLengthMeters = prefs[KEY_STRIDE_LENGTH_METERS],
            allDayStepTrackingEnabled = prefs[KEY_ALL_DAY_STEP_TRACKING] ?: true,
            voiceQuickSaveEnabled = prefs[KEY_VOICE_QUICK_SAVE] ?: false,
            focusDndConsentEnabled = prefs[KEY_FOCUS_DND_CONSENT] ?: false,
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

        if (profile.profilePhotoPath.isNullOrBlank()) {
            prefs.remove(KEY_PROFILE_PHOTO_PATH)
        } else {
            prefs[KEY_PROFILE_PHOTO_PATH] = profile.profilePhotoPath
        }

        if (profile.age == null) prefs.remove(KEY_AGE) else prefs[KEY_AGE] = profile.age
        if (profile.heightCm == null) prefs.remove(KEY_HEIGHT_CM) else prefs[KEY_HEIGHT_CM] = profile.heightCm
        if (profile.weightKg == null) prefs.remove(KEY_WEIGHT_KG) else prefs[KEY_WEIGHT_KG] = profile.weightKg

        prefs[KEY_MEASUREMENT_SYSTEM] = MeasurementSystem.METRIC.name
        prefs[KEY_DAILY_GOAL_TYPE] = profile.dailyGoalType.name
        prefs[KEY_DAILY_STEP_GOAL] = profile.dailyStepGoal
        prefs[KEY_DAILY_DISTANCE_GOAL_KM] = profile.dailyDistanceGoalKm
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
        prefs[KEY_PLANNER_NOTIFS_ENABLED] = profile.plannerNotificationsEnabled
        prefs[KEY_PLANNER_NOTIF_TYPE] = profile.plannerNotificationType.name

        if (profile.plannerNotificationSoundUri.isNullOrBlank()) {
            prefs.remove(KEY_PLANNER_SOUND_URI)
        } else {
            prefs[KEY_PLANNER_SOUND_URI] = profile.plannerNotificationSoundUri
        }
        prefs[KEY_PLANNER_SOUND_TITLE] = profile.plannerNotificationSoundTitle

        prefs[KEY_ALARM_NOTIFS_ENABLED] = profile.alarmNotificationsEnabled
        if (profile.alarmSoundUri.isNullOrBlank()) {
            prefs.remove(KEY_ALARM_SOUND_URI)
        } else {
            prefs[KEY_ALARM_SOUND_URI] = profile.alarmSoundUri
        }
        prefs[KEY_ALARM_SOUND_TITLE] = profile.alarmSoundTitle
        prefs[KEY_ALARM_VOLUME_PERCENT] = profile.alarmVolumePercent.coerceIn(
            UserProfile.MIN_ALARM_VOLUME_PERCENT,
            UserProfile.MAX_ALARM_VOLUME_PERCENT,
        )
        prefs[KEY_ALARM_VIBRATION_ENABLED] = profile.alarmVibrationEnabled
        prefs[KEY_TIME_FORMAT] = profile.timeFormatPreference.name
        prefs[KEY_DATA_RETENTION] = profile.localDataRetention.name
        if (profile.strideLengthMeters == null) {
            prefs.remove(KEY_STRIDE_LENGTH_METERS)
        } else {
            prefs[KEY_STRIDE_LENGTH_METERS] = profile.strideLengthMeters
        }
        prefs[KEY_ALL_DAY_STEP_TRACKING] = profile.allDayStepTrackingEnabled
        prefs[KEY_VOICE_QUICK_SAVE] = profile.voiceQuickSaveEnabled
        prefs[KEY_FOCUS_DND_CONSENT] = profile.focusDndConsentEnabled
        prefs[KEY_ONBOARDING_COMPLETED] = profile.onboardingCompleted
    }

    private companion object {
        val KEY_PREFERRED_NAME = stringPreferencesKey("preferred_name")
        val KEY_AVATAR = stringPreferencesKey("avatar")
        val KEY_PROFILE_PHOTO_PATH = stringPreferencesKey("profile_photo_path")
        val KEY_AGE = intPreferencesKey("age")
        val KEY_HEIGHT_CM = floatPreferencesKey("height_cm")
        val KEY_WEIGHT_KG = floatPreferencesKey("weight_kg")
        val KEY_MEASUREMENT_SYSTEM = stringPreferencesKey("measurement_system")
        val KEY_DAILY_GOAL_TYPE = stringPreferencesKey("daily_goal_type")
        val KEY_DAILY_STEP_GOAL = intPreferencesKey("daily_step_goal")
        val KEY_DAILY_DISTANCE_GOAL_KM = floatPreferencesKey("daily_distance_goal_km")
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
        val KEY_PLANNER_NOTIFS_ENABLED = booleanPreferencesKey("planner_notifs_enabled")
        val KEY_PLANNER_NOTIF_TYPE = stringPreferencesKey("planner_notif_type")
        val KEY_PLANNER_SOUND_URI = stringPreferencesKey("planner_sound_uri")
        val KEY_PLANNER_SOUND_TITLE = stringPreferencesKey("planner_sound_title")
        val KEY_ALARM_NOTIFS_ENABLED = booleanPreferencesKey("alarm_notifs_enabled")
        val KEY_ALARM_SOUND_URI = stringPreferencesKey("alarm_sound_uri")
        val KEY_ALARM_SOUND_TITLE = stringPreferencesKey("alarm_sound_title")
        val KEY_ALARM_VOLUME_PERCENT = intPreferencesKey("alarm_volume_percent")
        val KEY_ALARM_VIBRATION_ENABLED = booleanPreferencesKey("alarm_vibration_enabled")
        val KEY_TIME_FORMAT = stringPreferencesKey("time_format_preference")
        val KEY_DATA_RETENTION = stringPreferencesKey("local_data_retention")
        val KEY_STRIDE_LENGTH_METERS = floatPreferencesKey("stride_length_meters")
        val KEY_ALL_DAY_STEP_TRACKING = booleanPreferencesKey("all_day_step_tracking_enabled")
        val KEY_VOICE_QUICK_SAVE = booleanPreferencesKey("voice_quick_save_enabled")
        val KEY_FOCUS_DND_CONSENT = booleanPreferencesKey("focus_dnd_consent_enabled")
        val KEY_ONBOARDING_COMPLETED = booleanPreferencesKey("onboarding_completed")
    }
}
