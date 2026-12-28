package `in`.prashant.paapp.core.privacy

import android.content.Context
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import `in`.prashant.paapp.core.data.local.PAAppDatabase
import android.media.MediaPlayer
import android.media.RingtoneManager
import `in`.prashant.paapp.core.data.model.ActivityPreference
import `in`.prashant.paapp.core.data.model.ActivityRoutePoint
import `in`.prashant.paapp.core.data.model.ActivityType
import `in`.prashant.paapp.core.data.model.GeoPoint
import `in`.prashant.paapp.core.data.model.LocalDataRetention
import `in`.prashant.paapp.core.data.model.LocationPrecision
import `in`.prashant.paapp.core.data.model.ReminderSchedulingMode
import `in`.prashant.paapp.core.data.model.TimeFormatPreference
import `in`.prashant.paapp.core.data.model.UserProfile
import `in`.prashant.paapp.core.permissions.RingtonePickerHelper
import `in`.prashant.paapp.core.data.preferences.DataStoreUserPreferencesRepository
import `in`.prashant.paapp.core.data.profile.DataStoreUserProfileRepository
import `in`.prashant.paapp.core.data.repository.OfflineActivityRepository
import `in`.prashant.paapp.core.data.repository.OfflineFocusAlarmRepository
import `in`.prashant.paapp.core.data.repository.OfflineReminderRepository
import `in`.prashant.paapp.core.data.repository.OfflineTaskRepository
import `in`.prashant.paapp.core.design.ThemeMode
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import java.time.Clock
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneOffset

class PAAppBackupDataManagerTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    private lateinit var database: PAAppDatabase
    private lateinit var scope: CoroutineScope
    private lateinit var prefsRepo: DataStoreUserPreferencesRepository
    private lateinit var profileRepo: DataStoreUserProfileRepository
    private lateinit var taskRepo: OfflineTaskRepository
    private lateinit var reminderRepo: OfflineReminderRepository
    private lateinit var alarmRepo: OfflineFocusAlarmRepository
    private lateinit var activityRepo: OfflineActivityRepository
    private lateinit var backupManager: PAAppBackupDataManager

    private val fixedClock = Clock.fixed(Instant.parse("2026-12-28T08:00:00Z"), ZoneOffset.UTC)

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        database = Room.inMemoryDatabaseBuilder(context, PAAppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        scope = CoroutineScope(Dispatchers.IO + SupervisorJob())
        val dir = tempFolder.newFolder("backup_test")
        prefsRepo = DataStoreUserPreferencesRepository(
            PreferenceDataStoreFactory.create(scope = scope) { File(dir, "prefs.preferences_pb") },
        )
        profileRepo = DataStoreUserProfileRepository(
            PreferenceDataStoreFactory.create(scope = scope) { File(dir, "profile.preferences_pb") },
        )
        taskRepo = OfflineTaskRepository(database.taskDao(), database.taskOccurrenceDao(), clock = fixedClock)
        reminderRepo = OfflineReminderRepository(database.reminderDao(), clock = fixedClock)
        alarmRepo = OfflineFocusAlarmRepository(database.focusAlarmDao(), clock = fixedClock)
        activityRepo = OfflineActivityRepository(database.activitySessionDao(), clock = fixedClock)
        backupManager = PAAppBackupDataManager(
            taskRepository = taskRepo,
            reminderRepository = reminderRepo,
            focusAlarmRepository = alarmRepo,
            activityRepository = activityRepo,
            userProfileRepository = profileRepo,
            userPreferencesRepository = prefsRepo,
            clock = fixedClock,
        )
    }

    @After
    fun tearDown() {
        database.close()
        scope.cancel()
    }

    @Test
    fun exportAndValidatedRestore_roundTripsTasksRemindersAlarmsRoutesAndPreferences() = runBlocking {
        val bellTone = RingtonePickerHelper.builtInTones[1]
        profileRepo.saveProfile(
            UserProfile(
                preferredName = "Prashant",
                weightKg = 72f,
                activityPreferences = setOf(ActivityPreference.RUNNING),
                alarmSoundUri = bellTone.uriString,
                alarmSoundTitle = bellTone.title,
                alarmVolumePercent = 65,
                alarmVibrationEnabled = false,
                timeFormatPreference = TimeFormatPreference.HOUR_24,
                onboardingCompleted = true,
            ),
        )
        prefsRepo.setThemeMode(ThemeMode.DARK)
        prefsRepo.setHomeReferenceLocation(GeoPoint(28.6315, 77.2167))

        val taskId = taskRepo.createTask(
            title = "Prepare release",
            scheduledDate = LocalDate.of(2026, 12, 28),
            scheduledTime = LocalTime.of(10, 0),
        )
        reminderRepo.createReminder(
            title = "Check battery",
            scheduledDate = LocalDate.of(2026, 12, 28),
            scheduledTime = LocalTime.of(9, 45),
            linkedTaskId = taskId,
            schedulingMode = ReminderSchedulingMode.EXACT_PREFERRED,
        )
        alarmRepo.createAlarm("Deep focus", 7, 30, repeatWeekdays = setOf(DayOfWeek.MONDAY))
        val sessionId = activityRepo.startSession(ActivityType.WALKING, true, false, "GPS route")
        activityRepo.appendRoutePoint(
            sessionId,
            ActivityRoutePoint(
                sessionId = sessionId,
                latitude = 28.6315,
                longitude = 77.2167,
                accuracyMeters = 8f,
                timestampMillis = 1_766_900_000_000L,
                precision = LocationPrecision.PRECISE,
                sequenceIndex = 0,
            ),
            newDistanceKm = 0.0,
            newAverageAccuracyMeters = 8f,
        )
        activityRepo.finishSession(sessionId, null, false, 120, "GPS route")

        // Export omitting home reference first
        val jsonNoHome = backupManager.exportToJson(includeHomeReference = false).getOrThrow()
        assertFalse(jsonNoHome.contains("homeReferenceLocation"))

        // Export including home reference and restore into wiped state
        val jsonFull = backupManager.exportToJson(includeHomeReference = true).getOrThrow()
        val parseResult = backupManager.parseAndValidateBackup(jsonFull)
        assertTrue(parseResult is BackupParseResult.Success)
        val parsed = (parseResult as BackupParseResult.Success).backup

        backupManager.wipeAllLocalData(resetToFirstLaunchOnboarding = true)
        assertFalse(profileRepo.userProfile.first().onboardingCompleted)
        assertNull(prefsRepo.homeReferenceLocation.first())
        assertTrue(taskRepo.observeAllTasks().first().isEmpty())

        backupManager.restoreFromBackup(parsed).getOrThrow()
        val restoredProfile = profileRepo.userProfile.first()
        assertEquals("Prashant", restoredProfile.preferredName)
        assertEquals(TimeFormatPreference.HOUR_24, restoredProfile.timeFormatPreference)
        assertEquals(65, restoredProfile.alarmVolumePercent)
        assertFalse(restoredProfile.alarmVibrationEnabled)
        assertEquals(RingtonePickerHelper.builtInTones[1].uriString, restoredProfile.alarmSoundUri)
        assertEquals(setOf(ActivityPreference.RUNNING), restoredProfile.activityPreferences)
        assertEquals(ThemeMode.DARK, prefsRepo.themeMode.first())
        assertEquals(28.6315, prefsRepo.homeReferenceLocation.first()!!.latitude, 0.0001)
        assertEquals(1, taskRepo.observeAllTasks().first().size)
        assertEquals(1, reminderRepo.getAllRemindersSnapshot().size)
        assertEquals(1, alarmRepo.getAllAlarmsSnapshot().size)
        val restoredSessions = activityRepo.observeAllSessions().first()
        assertEquals(1, restoredSessions.size)
        assertEquals(1, activityRepo.getRoutePoints(restoredSessions.first().id).size)
    }

    @Test
    fun parseAndValidateBackup_rejectsMalformedAndUnsupportedSchemasWithoutCorruptingDb() = runBlocking {
        taskRepo.createTask("Existing safe task", scheduledDate = LocalDate.of(2026, 12, 28))

        val wrongFormat = backupManager.parseAndValidateBackup("""{"format":"other","schemaVersion":1}""")
        assertTrue(wrongFormat is BackupParseResult.Error)

        val futureSchema = backupManager.parseAndValidateBackup("""{"format":"pa_app_backup","schemaVersion":99}""")
        assertTrue(futureSchema is BackupParseResult.Error)

        val invalidJson = backupManager.parseAndValidateBackup("{not-json")
        assertTrue(invalidJson is BackupParseResult.Error)

        // Existing task unaffected
        assertEquals(1, taskRepo.observeAllTasks().first().size)
    }

    @Test
    fun retentionCleanup_andSelectiveDeletionsPreserveActiveRecurringSchedules() = runBlocking {
        val oldDate = LocalDate.of(2026, 10, 1)
        val oldTask = taskRepo.createTask("Old completed", scheduledDate = oldDate)
        taskRepo.setTaskCompleted(oldTask, true)
        val recurringId = taskRepo.createRecurringTask(
            title = "Weekly sync",
            startDate = oldDate,
            weekdays = setOf(DayOfWeek.THURSDAY),
        )

        val summary = backupManager.countRetentionEligibleItems(LocalDataRetention.ONE_MONTH)
        assertEquals(1, summary.completedTasksCount)

        val removed = backupManager.applyRetentionCleanup(LocalDataRetention.ONE_MONTH)
        assertEquals(1, removed)
        // Active recurring task from October must NEVER be wiped
        val remainingTasks = taskRepo.observeAllTasks().first()
        assertEquals(listOf(recurringId), remainingTasks.map { it.id })

        // Selective planner clear leaves profile intact
        profileRepo.saveProfile(UserProfile(preferredName = "Prashant", onboardingCompleted = true))
        backupManager.clearPlannerDataOnly()
        assertTrue(taskRepo.observeAllTasks().first().isEmpty())
        assertTrue(profileRepo.userProfile.first().onboardingCompleted)
    }

    @Test
    fun builtInAlarmChimes_resolveAndPrepareInAndroidMediaPlayer() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        RingtonePickerHelper.builtInTones.forEach { tone ->
            val uri = RingtonePickerHelper.resolvePlaybackUri(
                context = context,
                uriString = tone.uriString,
                fallbackType = RingtoneManager.TYPE_ALARM,
            )
            assertTrue(uri != null)
            val player = MediaPlayer()
            try {
                player.setDataSource(context, uri!!)
                player.prepare()
                assertTrue(player.duration > 1_000)
            } finally {
                player.release()
            }
        }
    }
}
