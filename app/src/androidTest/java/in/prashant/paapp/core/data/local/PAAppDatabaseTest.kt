package `in`.prashant.paapp.core.data.local

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import `in`.prashant.paapp.core.data.model.ActivityRoutePoint
import `in`.prashant.paapp.core.data.model.ActivityType
import `in`.prashant.paapp.core.data.model.CalendarEvent
import `in`.prashant.paapp.core.data.model.CalendarEventCategory
import `in`.prashant.paapp.core.data.model.CalendarEventColor
import `in`.prashant.paapp.core.data.model.LocationPrecision
import `in`.prashant.paapp.core.data.model.OccurrenceStatus
import `in`.prashant.paapp.core.data.model.ReminderSchedulingMode
import `in`.prashant.paapp.core.data.model.RepeatType
import `in`.prashant.paapp.core.data.repository.OfflineActivityRepository
import `in`.prashant.paapp.core.data.repository.OfflineCalendarEventRepository
import `in`.prashant.paapp.core.data.repository.OfflineFocusAlarmRepository
import `in`.prashant.paapp.core.data.repository.OfflineReminderRepository
import `in`.prashant.paapp.core.data.repository.OfflineTaskRepository
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.time.Clock
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneOffset

@RunWith(AndroidJUnit4::class)
class PAAppDatabaseTest {

    private lateinit var database: PAAppDatabase
    private lateinit var repository: OfflineTaskRepository
    private var currentMillis = 1_766_850_000_000L

    private val mutableClock = object : Clock() {
        override fun getZone() = ZoneOffset.UTC
        override fun withZone(zone: java.time.ZoneId?) = this
        override fun instant(): Instant = Instant.ofEpochMilli(currentMillis)
    }

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        database = Room.inMemoryDatabaseBuilder(context, PAAppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        repository = OfflineTaskRepository(
            taskDao = database.taskDao(),
            taskOccurrenceDao = database.taskOccurrenceDao(),
            clock = mutableClock,
        )
    }

    @After
    fun tearDown() {
        database.close()
    }

    @Test
    fun migration1To2_preservesExistingOneTimeTasksAndValidatesV2Schema() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val dbName = "migration_test_v1_v2.db"
        context.deleteDatabase(dbName)

        // Create an authentic v1 database matching app/schemas/.../1.json and seed a legacy task
        val v1Helper = object : SQLiteOpenHelper(context, dbName, null, 1) {
            override fun onCreate(db: SQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS tasks (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        title TEXT NOT NULL,
                        description TEXT,
                        scheduled_date TEXT NOT NULL,
                        scheduled_time INTEGER,
                        is_completed INTEGER NOT NULL,
                        created_at INTEGER NOT NULL,
                        updated_at INTEGER NOT NULL
                    )
                    """.trimIndent(),
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS index_tasks_scheduled_date_scheduled_time ON tasks(scheduled_date, scheduled_time)",
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS index_tasks_is_completed ON tasks(is_completed)",
                )
                db.execSQL(
                    """
                    INSERT INTO tasks (id, title, description, scheduled_date, scheduled_time, is_completed, created_at, updated_at)
                    VALUES (1, 'Legacy v1 task', 'Important notes', '2026-12-27', 32400, 1, 1000, 2000)
                    """.trimIndent(),
                )
            }

            override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit
        }
        v1Helper.writableDatabase.close()

        // Opening with Room executes MIGRATION_1_2 + MIGRATION_2_3 + MIGRATION_3_4 and validates v4 schema
        val migratedDb = Room.databaseBuilder(context, PAAppDatabase::class.java, dbName)
            .addMigrations(
                PAAppDatabase.MIGRATION_1_2,
                PAAppDatabase.MIGRATION_2_3,
                PAAppDatabase.MIGRATION_3_4,
                PAAppDatabase.MIGRATION_4_5,
                PAAppDatabase.MIGRATION_5_6,
            )
            .allowMainThreadQueries()
            .build()
        try {
            val migratedRepo = OfflineTaskRepository(
                taskDao = migratedDb.taskDao(),
                taskOccurrenceDao = migratedDb.taskOccurrenceDao(),
            )
            val legacy = migratedRepo.getTask(1L)
            assertNotNull(legacy)
            assertEquals("Legacy v1 task", legacy?.title)
            assertEquals("Important notes", legacy?.description)
            assertEquals(LocalDate.of(2026, 12, 27), legacy?.scheduledDate)
            assertEquals(LocalTime.of(9, 0), legacy?.scheduledTime)
            assertTrue(legacy!!.isCompleted)
            assertEquals(RepeatType.NONE, legacy.repeatType)

            // Verify new v2/v3 recurring, reminder, and focus alarm tables function cleanly post-migration
            val recurringId = migratedRepo.createRecurringTask(
                title = "Post-migration series",
                startDate = LocalDate.of(2026, 12, 28),
                weekdays = setOf(DayOfWeek.MONDAY),
            )
            assertTrue(recurringId > 1L)
            assertTrue(
                migratedRepo.setOccurrenceStatus(
                    recurringId,
                    LocalDate.of(2026, 12, 28),
                    OccurrenceStatus.COMPLETED,
                ),
            )

            val remRepo = OfflineReminderRepository(migratedDb.reminderDao())
            val remId = remRepo.createReminder(
                title = "Task reminder",
                scheduledDate = LocalDate.of(2026, 12, 28),
                scheduledTime = LocalTime.of(11, 0),
                linkedTaskId = 1L,
                schedulingMode = ReminderSchedulingMode.EXACT_PREFERRED,
            )
            assertNotNull(remRepo.getReminder(remId))

            val alarmRepo = OfflineFocusAlarmRepository(migratedDb.focusAlarmDao())
            val alarmId = alarmRepo.createAlarm(
                label = "Post-migration alarm",
                hour = 7,
                minute = 30,
                repeatWeekdays = setOf(DayOfWeek.MONDAY, DayOfWeek.WEDNESDAY),
            )
            assertNotNull(alarmRepo.getAlarm(alarmId))
        } finally {
            migratedDb.close()
            context.deleteDatabase(dbName)
        }
    }

    @Test
    fun migration2To3_preservesRecurringTasksAndOccurrencesAndAddsRemindersAndAlarms() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val dbName = "migration_test_v2_v3.db"
        context.deleteDatabase(dbName)

        val v2Helper = object : SQLiteOpenHelper(context, dbName, null, 2) {
            override fun onCreate(db: SQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS tasks (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        title TEXT NOT NULL,
                        description TEXT,
                        scheduled_date TEXT NOT NULL,
                        scheduled_time INTEGER,
                        is_completed INTEGER NOT NULL,
                        created_at INTEGER NOT NULL,
                        updated_at INTEGER NOT NULL,
                        repeat_type TEXT NOT NULL DEFAULT 'NONE',
                        recurrence_weekdays INTEGER NOT NULL DEFAULT 0,
                        recurrence_start_date TEXT,
                        recurrence_end_date TEXT
                    )
                    """.trimIndent(),
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS index_tasks_scheduled_date_scheduled_time ON tasks(scheduled_date, scheduled_time)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_tasks_is_completed ON tasks(is_completed)")
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS task_occurrences (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        task_id INTEGER NOT NULL,
                        original_date TEXT NOT NULL,
                        status TEXT NOT NULL DEFAULT 'PENDING',
                        rescheduled_date TEXT,
                        rescheduled_time INTEGER,
                        updated_at INTEGER NOT NULL,
                        FOREIGN KEY(task_id) REFERENCES tasks(id) ON DELETE CASCADE
                    )
                    """.trimIndent(),
                )
                db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS index_task_occurrences_task_id_original_date ON task_occurrences(task_id, original_date)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_task_occurrences_rescheduled_date ON task_occurrences(rescheduled_date)")
                db.execSQL(
                    """
                    INSERT INTO tasks (id, title, description, scheduled_date, scheduled_time, is_completed, created_at, updated_at, repeat_type, recurrence_weekdays, recurrence_start_date, recurrence_end_date)
                    VALUES (5, 'Legacy v2 recurring', NULL, '2026-12-28', 28800, 0, 1000, 1000, 'WEEKLY', 1, '2026-12-28', NULL)
                    """.trimIndent(),
                )
                db.execSQL(
                    """
                    INSERT INTO task_occurrences (id, task_id, original_date, status, rescheduled_date, rescheduled_time, updated_at)
                    VALUES (9, 5, '2026-12-28', 'COMPLETED', NULL, NULL, 2000)
                    """.trimIndent(),
                )
            }

            override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit
        }
        v2Helper.writableDatabase.close()

        val migratedDb = Room.databaseBuilder(context, PAAppDatabase::class.java, dbName)
            .addMigrations(PAAppDatabase.MIGRATION_2_3, PAAppDatabase.MIGRATION_3_4, PAAppDatabase.MIGRATION_4_5, PAAppDatabase.MIGRATION_5_6)
            .allowMainThreadQueries()
            .build()
        try {
            val task = migratedDb.taskDao().getTaskById(5L)
            assertNotNull(task)
            assertEquals("Legacy v2 recurring", task?.title)
            val occurrences = migratedDb.taskOccurrenceDao().observeAllOccurrences().first()
            assertEquals(1, occurrences.size)
            assertEquals(OccurrenceStatus.COMPLETED, occurrences.first().status)
        } finally {
            migratedDb.close()
            context.deleteDatabase(dbName)
        }
    }

    @Test
    fun remindersCascadeDeleteWhenLinkedTaskDeleted() = runTest {
        val taskId = repository.createTask(title = "Dentist checkup", scheduledDate = LocalDate.of(2026, 12, 29))
        val remRepo = OfflineReminderRepository(database.reminderDao(), clock = mutableClock)
        val remId = remRepo.createReminder(
            title = "Bring dental card",
            scheduledDate = LocalDate.of(2026, 12, 29),
            scheduledTime = LocalTime.of(8, 30),
            linkedTaskId = taskId,
        )
        assertNotNull(remRepo.getReminder(remId))
        repository.deleteTask(taskId)
        assertNull(remRepo.getReminder(remId))
    }

    @Test
    fun migration3To4_preservesV3DataAndSupportsActivityRoutesWithCascadeDelete() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val dbName = "migration_test_v3_v4.db"
        context.deleteDatabase(dbName)

        val v3Helper = object : SQLiteOpenHelper(context, dbName, null, 3) {
            override fun onCreate(db: SQLiteDatabase) {
                db.execSQL("CREATE TABLE IF NOT EXISTS tasks (id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, title TEXT NOT NULL, description TEXT, scheduled_date TEXT NOT NULL, scheduled_time INTEGER, is_completed INTEGER NOT NULL, created_at INTEGER NOT NULL, updated_at INTEGER NOT NULL, repeat_type TEXT NOT NULL DEFAULT 'NONE', recurrence_weekdays INTEGER NOT NULL DEFAULT 0, recurrence_start_date TEXT, recurrence_end_date TEXT)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_tasks_scheduled_date_scheduled_time ON tasks(scheduled_date, scheduled_time)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_tasks_is_completed ON tasks(is_completed)")
                db.execSQL("CREATE TABLE IF NOT EXISTS task_occurrences (id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, task_id INTEGER NOT NULL, original_date TEXT NOT NULL, status TEXT NOT NULL DEFAULT 'PENDING', rescheduled_date TEXT, rescheduled_time INTEGER, updated_at INTEGER NOT NULL, FOREIGN KEY(task_id) REFERENCES tasks(id) ON DELETE CASCADE)")
                db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS index_task_occurrences_task_id_original_date ON task_occurrences(task_id, original_date)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_task_occurrences_rescheduled_date ON task_occurrences(rescheduled_date)")
                db.execSQL("CREATE TABLE IF NOT EXISTS reminders (id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, title TEXT NOT NULL, description TEXT, scheduled_date TEXT NOT NULL, scheduled_time INTEGER NOT NULL, linked_task_id INTEGER, is_completed INTEGER NOT NULL DEFAULT 0, scheduling_mode TEXT NOT NULL DEFAULT 'FLEXIBLE_WORKMANAGER', created_at INTEGER NOT NULL, updated_at INTEGER NOT NULL, FOREIGN KEY(linked_task_id) REFERENCES tasks(id) ON DELETE CASCADE)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_reminders_scheduled_date_scheduled_time ON reminders(scheduled_date, scheduled_time)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_reminders_linked_task_id ON reminders(linked_task_id)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_reminders_is_completed ON reminders(is_completed)")
                db.execSQL("CREATE TABLE IF NOT EXISTS focus_alarms (id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, label TEXT NOT NULL, hour INTEGER NOT NULL, minute INTEGER NOT NULL, repeat_weekdays INTEGER NOT NULL DEFAULT 0, is_enabled INTEGER NOT NULL DEFAULT 1, snooze_duration_minutes INTEGER NOT NULL DEFAULT 10, snoozed_until_epoch_millis INTEGER, ringing_started_at_millis INTEGER, created_at INTEGER NOT NULL, updated_at INTEGER NOT NULL)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_focus_alarms_is_enabled_hour_minute ON focus_alarms(is_enabled, hour, minute)")
                db.execSQL("INSERT INTO focus_alarms (id, label, hour, minute, repeat_weekdays, is_enabled, snooze_duration_minutes, snoozed_until_epoch_millis, ringing_started_at_millis, created_at, updated_at) VALUES (3, 'Morning study', 6, 45, 0, 1, 10, NULL, NULL, 1000, 1000)")
            }

            override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit
        }
        v3Helper.writableDatabase.close()

        val migratedDb = Room.databaseBuilder(context, PAAppDatabase::class.java, dbName)
            .addMigrations(PAAppDatabase.MIGRATION_3_4, PAAppDatabase.MIGRATION_4_5, PAAppDatabase.MIGRATION_5_6)
            .allowMainThreadQueries()
            .build()
        try {
            assertEquals("Morning study", migratedDb.focusAlarmDao().getAlarmById(3L)?.label)
            val actRepo = OfflineActivityRepository(migratedDb.activitySessionDao(), clock = mutableClock)
            val sid = actRepo.startSession(
                activityType = ActivityType.WALKING,
                routeTrackingEnabled = true,
                stepsAvailable = false,
                accuracyNote = "GPS route",
            )
            actRepo.appendRoutePoint(
                sessionId = sid,
                point = ActivityRoutePoint(
                    sessionId = sid,
                    latitude = 28.6315,
                    longitude = 77.2167,
                    accuracyMeters = 10f,
                    timestampMillis = currentMillis,
                    precision = LocationPrecision.PRECISE,
                    sequenceIndex = 0,
                ),
                newDistanceKm = 0.0,
                newAverageAccuracyMeters = 10f,
            )
            assertEquals(1, actRepo.getRoutePoints(sid).size)
            actRepo.deleteSession(sid)
            assertNull(actRepo.getSession(sid))
            assertTrue(actRepo.getRoutePoints(sid).isEmpty())
        } finally {
            migratedDb.close()
            context.deleteDatabase(dbName)
        }
    }

    @Test
    fun insertAndRetrieveTask_persistsAllFieldsAndChronologicalOrder() = runTest {
        val date = LocalDate.of(2026, 12, 27)
        val untimedId = repository.createTask(
            title = "  Review notes  ",
            description = "  Evening summary ",
            scheduledDate = date,
            scheduledTime = null,
        )
        val morningId = repository.createTask(
            title = "Morning walk",
            description = null,
            scheduledDate = date,
            scheduledTime = LocalTime.of(7, 30),
        )

        val retrieved = repository.getTask(morningId)
        assertNotNull(retrieved)
        assertEquals("Morning walk", retrieved?.title)
        assertNull(retrieved?.description)
        assertEquals(date, retrieved?.scheduledDate)
        assertEquals(LocalTime.of(7, 30), retrieved?.scheduledTime)
        assertFalse(retrieved!!.isCompleted)

        val allTasks = repository.observeAllTasks().first()
        assertEquals(2, allTasks.size)
        assertEquals(morningId, allTasks[0].id)
        assertEquals(untimedId, allTasks[1].id)
        assertEquals("Review notes", allTasks[1].title)
        assertEquals("Evening summary", allTasks[1].description)
    }

    @Test
    fun updateTask_updatesFieldsAndTimestampWithoutChangingCreatedAt() = runTest {
        val date = LocalDate.of(2026, 12, 28)
        val taskId = repository.createTask(
            title = "Initial title",
            description = "Initial desc",
            scheduledDate = date,
            scheduledTime = LocalTime.of(9, 0),
        )
        val original = repository.getTask(taskId)!!

        currentMillis += 60_000L
        val updatedSuccess = repository.updateTask(
            original.copy(
                title = "Updated title",
                description = "Updated desc",
                scheduledTime = LocalTime.of(10, 15),
            ),
        )

        assertTrue(updatedSuccess)
        val reloaded = repository.getTask(taskId)!!
        assertEquals("Updated title", reloaded.title)
        assertEquals("Updated desc", reloaded.description)
        assertEquals(LocalTime.of(10, 15), reloaded.scheduledTime)
        assertEquals(original.createdAt, reloaded.createdAt)
        assertEquals(original.createdAt + 60_000L, reloaded.updatedAt)
    }

    @Test
    fun setTaskCompleted_togglesCompletionAndUpdatesTimestamp() = runTest {
        val date = LocalDate.of(2026, 12, 27)
        val taskId = repository.createTask(
            title = "Read 20 pages",
            scheduledDate = date,
        )

        currentMillis += 5_000L
        assertTrue(repository.setTaskCompleted(taskId, true))
        val completed = repository.getTask(taskId)!!
        assertTrue(completed.isCompleted)
        assertEquals(completed.createdAt + 5_000L, completed.updatedAt)

        currentMillis += 5_000L
        assertTrue(repository.setTaskCompleted(taskId, false))
        val reopened = repository.getTask(taskId)!!
        assertFalse(reopened.isCompleted)
    }

    @Test
    fun deleteTask_removesOnlyTargetTask() = runTest {
        val date = LocalDate.of(2026, 12, 27)
        val firstId = repository.createTask(title = "Task one", scheduledDate = date)
        val secondId = repository.createTask(title = "Task two", scheduledDate = date)

        assertTrue(repository.deleteTask(firstId))
        assertNull(repository.getTask(firstId))
        assertNotNull(repository.getTask(secondId))

        val remaining = repository.observeAllTasks().first()
        assertEquals(listOf(secondId), remaining.map { it.id })
    }

    @Test
    fun observeTasksForDate_filtersStrictlyByScheduledDate() = runTest {
        val dec27 = LocalDate.of(2026, 12, 27)
        val dec28 = LocalDate.of(2026, 12, 28)

        repository.createTask(title = "Sunday task", scheduledDate = dec27, scheduledTime = LocalTime.of(8, 0))
        repository.createTask(title = "Monday task", scheduledDate = dec28, scheduledTime = LocalTime.of(9, 0))

        val dec27Tasks = repository.observeTasksForDate(dec27).first()
        val dec28Tasks = repository.observeTasksForDate(dec28).first()

        assertEquals(listOf("Sunday task"), dec27Tasks.map { it.title })
        assertEquals(listOf("Monday task"), dec28Tasks.map { it.title })
    }

    @Test
    fun recurringSeries_completeTwoOccurrencesSkipRescheduleStopAndCascadeDelete() = runTest {
        val start = LocalDate.of(2026, 12, 28)
        val wed = LocalDate.of(2026, 12, 30)
        val fri = LocalDate.of(2027, 1, 1)
        val monNext = LocalDate.of(2027, 1, 4)

        val unrelatedId = repository.createTask(title = "Unrelated task", scheduledDate = start)
        val seriesId = repository.createRecurringTask(
            title = "Run club",
            description = "5 km easy pace",
            startDate = start,
            scheduledTime = LocalTime.of(7, 0),
            weekdays = setOf(DayOfWeek.MONDAY, DayOfWeek.WEDNESDAY, DayOfWeek.FRIDAY),
        )

        assertTrue(repository.setOccurrenceStatus(seriesId, start, OccurrenceStatus.COMPLETED))
        assertTrue(repository.setOccurrenceStatus(seriesId, wed, OccurrenceStatus.COMPLETED))
        assertTrue(repository.setOccurrenceStatus(seriesId, fri, OccurrenceStatus.SKIPPED))
        assertTrue(repository.rescheduleOccurrence(seriesId, monNext, LocalDate.of(2027, 1, 5), LocalTime.of(8, 30)))

        val schedule = repository.observeScheduleInRange(start, LocalDate.of(2027, 1, 6)).first()
        assertEquals(OccurrenceStatus.COMPLETED, schedule.first { it.originalDate == start && it.seriesId == seriesId }.status)
        assertEquals(OccurrenceStatus.COMPLETED, schedule.first { it.originalDate == wed && it.seriesId == seriesId }.status)
        assertEquals(OccurrenceStatus.SKIPPED, schedule.first { it.originalDate == fri && it.seriesId == seriesId }.status)
        val movedMon = schedule.first { it.originalDate == monNext && it.seriesId == seriesId }
        assertEquals(LocalDate.of(2027, 1, 5), movedMon.effectiveDate)
        assertEquals(LocalTime.of(8, 30), movedMon.effectiveTime)
        assertEquals(OccurrenceStatus.PENDING, movedMon.status)

        assertTrue(repository.stopFutureOccurrences(seriesId, wed))
        val afterStop = repository.observeTask(seriesId).first()!!
        assertEquals(wed, afterStop.recurrenceEndDate)

        assertTrue(repository.deleteTask(seriesId))
        assertTrue(repository.observeAllOccurrences().first().isEmpty())
        assertNotNull(repository.getTask(unrelatedId))
    }

    @Test
    fun migration4To5_preservesAlarmsAndSupportsOverlappingCalendarEvents() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val dbName = "migration_test_v4_v5.db"
        context.deleteDatabase(dbName)

        val v4Helper = object : SQLiteOpenHelper(context, dbName, null, 4) {
            override fun onCreate(db: SQLiteDatabase) {
                db.execSQL("CREATE TABLE IF NOT EXISTS tasks (id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, title TEXT NOT NULL, description TEXT, scheduled_date TEXT NOT NULL, scheduled_time INTEGER, is_completed INTEGER NOT NULL, created_at INTEGER NOT NULL, updated_at INTEGER NOT NULL, repeat_type TEXT NOT NULL DEFAULT 'NONE', recurrence_weekdays INTEGER NOT NULL DEFAULT 0, recurrence_start_date TEXT, recurrence_end_date TEXT)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_tasks_scheduled_date_scheduled_time ON tasks(scheduled_date, scheduled_time)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_tasks_is_completed ON tasks(is_completed)")
                db.execSQL("CREATE TABLE IF NOT EXISTS task_occurrences (id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, task_id INTEGER NOT NULL, original_date TEXT NOT NULL, status TEXT NOT NULL DEFAULT 'PENDING', rescheduled_date TEXT, rescheduled_time INTEGER, updated_at INTEGER NOT NULL, FOREIGN KEY(task_id) REFERENCES tasks(id) ON DELETE CASCADE)")
                db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS index_task_occurrences_task_id_original_date ON task_occurrences(task_id, original_date)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_task_occurrences_rescheduled_date ON task_occurrences(rescheduled_date)")
                db.execSQL("CREATE TABLE IF NOT EXISTS reminders (id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, title TEXT NOT NULL, description TEXT, scheduled_date TEXT NOT NULL, scheduled_time INTEGER NOT NULL, linked_task_id INTEGER, is_completed INTEGER NOT NULL DEFAULT 0, scheduling_mode TEXT NOT NULL DEFAULT 'FLEXIBLE_WORKMANAGER', created_at INTEGER NOT NULL, updated_at INTEGER NOT NULL, FOREIGN KEY(linked_task_id) REFERENCES tasks(id) ON DELETE CASCADE)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_reminders_scheduled_date_scheduled_time ON reminders(scheduled_date, scheduled_time)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_reminders_linked_task_id ON reminders(linked_task_id)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_reminders_is_completed ON reminders(is_completed)")
                db.execSQL("CREATE TABLE IF NOT EXISTS focus_alarms (id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, label TEXT NOT NULL, hour INTEGER NOT NULL, minute INTEGER NOT NULL, repeat_weekdays INTEGER NOT NULL DEFAULT 0, is_enabled INTEGER NOT NULL DEFAULT 1, snooze_duration_minutes INTEGER NOT NULL DEFAULT 10, snoozed_until_epoch_millis INTEGER, ringing_started_at_millis INTEGER, created_at INTEGER NOT NULL, updated_at INTEGER NOT NULL)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_focus_alarms_is_enabled_hour_minute ON focus_alarms(is_enabled, hour, minute)")
                db.execSQL("CREATE TABLE IF NOT EXISTS activity_sessions (id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, activity_type TEXT NOT NULL, status TEXT NOT NULL, local_date TEXT NOT NULL, started_at_millis INTEGER NOT NULL, ended_at_millis INTEGER, active_duration_millis INTEGER NOT NULL DEFAULT 0, last_resumed_at_millis INTEGER, distance_km REAL NOT NULL DEFAULT 0.0, steps_count INTEGER, steps_available INTEGER NOT NULL DEFAULT 0, estimated_calories_kcal INTEGER, route_tracking_enabled INTEGER NOT NULL DEFAULT 0, average_accuracy_meters REAL, accuracy_note TEXT NOT NULL DEFAULT '', notes TEXT, created_at INTEGER NOT NULL, updated_at INTEGER NOT NULL)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_activity_sessions_local_date ON activity_sessions(local_date)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_activity_sessions_status ON activity_sessions(status)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_activity_sessions_started_at_millis ON activity_sessions(started_at_millis)")
                db.execSQL("CREATE TABLE IF NOT EXISTS activity_route_points (id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, session_id INTEGER NOT NULL, latitude REAL NOT NULL, longitude REAL NOT NULL, accuracy_meters REAL NOT NULL, timestamp_millis INTEGER NOT NULL, precision TEXT NOT NULL, speed_mps REAL, sequence_index INTEGER NOT NULL, FOREIGN KEY(session_id) REFERENCES activity_sessions(id) ON DELETE CASCADE)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_activity_route_points_session_id_sequence_index ON activity_route_points(session_id, sequence_index)")
                db.execSQL("INSERT INTO focus_alarms (id, label, hour, minute, repeat_weekdays, is_enabled, snooze_duration_minutes, snoozed_until_epoch_millis, ringing_started_at_millis, created_at, updated_at) VALUES (7, 'Wake up', 6, 30, 0, 1, 10, NULL, NULL, 1000, 1000)")
            }

            override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit
        }
        v4Helper.writableDatabase.close()

        val migratedDb = Room.databaseBuilder(context, PAAppDatabase::class.java, dbName)
            .addMigrations(PAAppDatabase.MIGRATION_4_5, PAAppDatabase.MIGRATION_5_6)
            .allowMainThreadQueries()
            .build()
        try {
            val migratedAlarm = migratedDb.focusAlarmDao().getAlarmById(7L)
            assertNotNull(migratedAlarm)
            assertEquals("Wake up", migratedAlarm?.label)
            assertTrue(migratedAlarm!!.requireCameraDismiss)

            val eventRepo = OfflineCalendarEventRepository(migratedDb.calendarEventDao(), clock = mutableClock)
            val date = LocalDate.of(2026, 12, 28)
            val id1 = eventRepo.createEvent(
                CalendarEvent(
                    title = "Walking",
                    startDate = date,
                    startTime = LocalTime.of(19, 0),
                    endDate = date,
                    endTime = LocalTime.of(20, 0),
                    category = CalendarEventCategory.FITNESS,
                    color = CalendarEventColor.TEAL,
                ),
            )
            val id2 = eventRepo.createEvent(
                CalendarEvent(
                    title = "Studying",
                    startDate = date,
                    startTime = LocalTime.of(19, 30),
                    endDate = date,
                    endTime = LocalTime.of(20, 30),
                    category = CalendarEventCategory.STUDY,
                    color = CalendarEventColor.PERIWINKLE,
                    reminderEnabled = true,
                    reminderMinutesBefore = 10,
                ),
            )
            val events = eventRepo.getAllEventsSnapshot()
            assertEquals(2, events.size)
            assertEquals(listOf(id1, id2), events.map { it.id })
            assertEquals("Walking", events[0].title)
            assertEquals("Studying", events[1].title)
        } finally {
            migratedDb.close()
            context.deleteDatabase(dbName)
        }
    }

    @Test
    fun fitnessTransaction_habitsAndFocusSession_persistCleanly() = runTest {
        val stepRepo = `in`.prashant.paapp.core.data.repository.OfflineDailyStepRepository(database.fitnessDao())
        val prodRepo = `in`.prashant.paapp.core.data.repository.OfflineProductivityRepository(database.productivityDao(), mutableClock)
        val zone = java.time.ZoneId.of("Asia/Kolkata")
        val day = LocalDate.of(2026, 12, 29)
        val wall = java.time.ZonedDateTime.of(2026, 12, 29, 10, 0, 0, 0, zone).toInstant().toEpochMilli()

        // First reading establishes baseline (0 delta)
        val first = stepRepo.recordCumulativeReading(5_000L, 1_000_000L, wall, 10L, zone)
        assertEquals(0, first.deltaStepsToAdd)
        // Duplicate reading yields 0 delta
        val dup = stepRepo.recordCumulativeReading(5_000L, 1_005_000L, wall + 5_000L, 10L, zone)
        assertEquals(0, dup.deltaStepsToAdd)
        // Increment adds delta cleanly
        val inc = stepRepo.recordCumulativeReading(5_250L, 1_060_000L, wall + 60_000L, 20L, zone)
        assertEquals(250, inc.deltaStepsToAdd)
        assertEquals(250, stepRepo.getAggregateForDate(day)?.totalSteps)

        // Habits & Focus sessions
        val habitId = prodRepo.createHabit("Evening walk")
        assertTrue(prodRepo.toggleHabitCompletion(habitId, day))
        assertEquals(1, prodRepo.getAllHabitCompletionsSnapshot().size)

        val focusId = prodRepo.startFocusSession("Math revision", 25)
        assertTrue(prodRepo.finishFocusSession(focusId, true))
        assertEquals(1, prodRepo.getAllFocusSessionsSnapshot().size)
    }
}
