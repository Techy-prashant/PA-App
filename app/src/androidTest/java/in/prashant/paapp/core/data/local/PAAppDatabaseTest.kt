package `in`.prashant.paapp.core.data.local

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import `in`.prashant.paapp.core.data.model.OccurrenceStatus
import `in`.prashant.paapp.core.data.model.RepeatType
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

        // Opening with Room executes MIGRATION_1_2 and Room's generated v2 schema validator
        val migratedDb = Room.databaseBuilder(context, PAAppDatabase::class.java, dbName)
            .addMigrations(PAAppDatabase.MIGRATION_1_2)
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

            // Verify new v2 recurring & occurrence tables function cleanly post-migration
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
}
