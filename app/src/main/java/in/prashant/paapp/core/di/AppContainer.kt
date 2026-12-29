package `in`.prashant.paapp.core.di

import android.content.Context
import `in`.prashant.paapp.core.activity.ActivitySessionController
import `in`.prashant.paapp.core.activity.ActivitySessionTracker
import `in`.prashant.paapp.core.activity.AllDayStepTracker
import `in`.prashant.paapp.core.activity.AndroidStepSensorMonitor
import `in`.prashant.paapp.core.activity.StepSensorMonitor
import `in`.prashant.paapp.core.data.FoundationShellRepository
import `in`.prashant.paapp.core.data.local.PAAppDatabase
import `in`.prashant.paapp.core.data.preferences.DataStoreUserPreferencesRepository
import `in`.prashant.paapp.core.data.preferences.UserPreferencesRepository
import `in`.prashant.paapp.core.data.preferences.userPreferencesDataStore
import `in`.prashant.paapp.core.data.profile.DataStoreUserProfileRepository
import `in`.prashant.paapp.core.data.profile.UserProfileRepository
import `in`.prashant.paapp.core.data.profile.userProfileDataStore
import `in`.prashant.paapp.core.data.repository.ActivityRepository
import `in`.prashant.paapp.core.data.repository.CalendarEventRepository
import `in`.prashant.paapp.core.data.repository.DailyStepRepository
import `in`.prashant.paapp.core.data.repository.FocusAlarmRepository
import `in`.prashant.paapp.core.data.repository.OfflineActivityRepository
import `in`.prashant.paapp.core.data.repository.OfflineCalendarEventRepository
import `in`.prashant.paapp.core.data.repository.OfflineDailyStepRepository
import `in`.prashant.paapp.core.data.repository.OfflineFocusAlarmRepository
import `in`.prashant.paapp.core.data.repository.OfflineProductivityRepository
import `in`.prashant.paapp.core.data.repository.OfflineReminderRepository
import `in`.prashant.paapp.core.data.repository.OfflineTaskRepository
import `in`.prashant.paapp.core.data.repository.ProductivityRepository
import `in`.prashant.paapp.core.data.repository.ReminderRepository
import `in`.prashant.paapp.core.data.repository.TaskRepository
import `in`.prashant.paapp.core.intelligence.HybridIntelligenceRouter
import `in`.prashant.paapp.core.location.FusedLiveLocationRepository
import `in`.prashant.paapp.core.location.LiveLocationRepository
import `in`.prashant.paapp.core.privacy.PAAppBackupDataManager
import `in`.prashant.paapp.core.scheduling.AndroidReminderAlarmScheduler
import `in`.prashant.paapp.core.scheduling.ReminderAlarmScheduler
import `in`.prashant.paapp.core.voice.VoiceCommandExecutor

interface AppContainer {
    val taskRepository: TaskRepository
    val reminderRepository: ReminderRepository
    val calendarEventRepository: CalendarEventRepository
    val focusAlarmRepository: FocusAlarmRepository
    val activityRepository: ActivityRepository
    val dailyStepRepository: DailyStepRepository
    val productivityRepository: ProductivityRepository
    val stepSensorMonitor: StepSensorMonitor
    val allDayStepTracker: AllDayStepTracker
    val activitySessionTracker: ActivitySessionTracker
    val reminderAlarmScheduler: ReminderAlarmScheduler
    val userPreferencesRepository: UserPreferencesRepository
    val userProfileRepository: UserProfileRepository
    val foundationShellRepository: FoundationShellRepository
    val liveLocationRepository: LiveLocationRepository
    val backupDataManager: PAAppBackupDataManager
    val hybridIntelligenceRouter: HybridIntelligenceRouter
    val voiceCommandExecutor: VoiceCommandExecutor
}

class DefaultAppContainer(
    context: Context,
) : AppContainer {

    private val appContext = context.applicationContext

    private val database: PAAppDatabase by lazy {
        PAAppDatabase.create(appContext)
    }

    override val reminderAlarmScheduler: ReminderAlarmScheduler by lazy {
        AndroidReminderAlarmScheduler(appContext)
    }

    override val reminderRepository: ReminderRepository by lazy {
        OfflineReminderRepository(
            reminderDao = database.reminderDao(),
            scheduler = reminderAlarmScheduler,
        )
    }

    override val calendarEventRepository: CalendarEventRepository by lazy {
        OfflineCalendarEventRepository(
            calendarEventDao = database.calendarEventDao(),
            scheduler = reminderAlarmScheduler,
        )
    }

    override val focusAlarmRepository: FocusAlarmRepository by lazy {
        OfflineFocusAlarmRepository(
            focusAlarmDao = database.focusAlarmDao(),
            scheduler = reminderAlarmScheduler,
        )
    }

    override val taskRepository: TaskRepository by lazy {
        OfflineTaskRepository(
            taskDao = database.taskDao(),
            taskOccurrenceDao = database.taskOccurrenceDao(),
            onBeforeDeleteTask = { taskId ->
                reminderRepository.cancelScheduledForTask(taskId)
            },
        )
    }

    override val userPreferencesRepository: UserPreferencesRepository by lazy {
        DataStoreUserPreferencesRepository(dataStore = appContext.userPreferencesDataStore)
    }

    override val userProfileRepository: UserProfileRepository by lazy {
        DataStoreUserProfileRepository(dataStore = appContext.userProfileDataStore)
    }

    override val foundationShellRepository: FoundationShellRepository by lazy {
        FoundationShellRepository()
    }

    override val liveLocationRepository: LiveLocationRepository by lazy {
        FusedLiveLocationRepository(
            context = appContext,
            userPreferencesRepository = userPreferencesRepository,
        )
    }

    override val activityRepository: ActivityRepository by lazy {
        OfflineActivityRepository(
            dao = database.activitySessionDao(),
        )
    }

    override val stepSensorMonitor: StepSensorMonitor by lazy {
        AndroidStepSensorMonitor(appContext)
    }

    override val dailyStepRepository: DailyStepRepository by lazy {
        OfflineDailyStepRepository(database.fitnessDao())
    }

    override val productivityRepository: ProductivityRepository by lazy {
        OfflineProductivityRepository(database.productivityDao())
    }

    override val allDayStepTracker: AllDayStepTracker by lazy {
        AllDayStepTracker(
            context = appContext,
            dailyStepRepository = dailyStepRepository,
            stepSensorMonitor = stepSensorMonitor,
        )
    }

    override val hybridIntelligenceRouter: HybridIntelligenceRouter by lazy {
        HybridIntelligenceRouter()
    }

    override val voiceCommandExecutor: VoiceCommandExecutor by lazy {
        VoiceCommandExecutor(
            taskRepository = taskRepository,
            reminderRepository = reminderRepository,
            calendarEventRepository = calendarEventRepository,
            focusAlarmRepository = focusAlarmRepository,
            dailyStepRepository = dailyStepRepository,
            userProfileRepository = userProfileRepository,
        )
    }

    override val activitySessionTracker: ActivitySessionTracker by lazy {
        ActivitySessionTracker(
            context = appContext,
            activityRepository = activityRepository,
            userProfileRepository = userProfileRepository,
            stepSensorMonitor = stepSensorMonitor,
        )
    }

    override val backupDataManager: PAAppBackupDataManager by lazy {
        PAAppBackupDataManager(
            taskRepository = taskRepository,
            reminderRepository = reminderRepository,
            focusAlarmRepository = focusAlarmRepository,
            activityRepository = activityRepository,
            userProfileRepository = userProfileRepository,
            userPreferencesRepository = userPreferencesRepository,
            liveLocationRepository = liveLocationRepository,
            sessionController = activitySessionTracker,
            calendarEventRepository = calendarEventRepository,
            dailyStepRepository = dailyStepRepository,
            productivityRepository = productivityRepository,
        )
    }
}
