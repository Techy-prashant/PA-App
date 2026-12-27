package `in`.prashant.paapp.core.data.local

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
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
            clock = mutableClock,
        )
    }

    @After
    fun tearDown() {
        database.close()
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
        // Timed task sorts before untimed task on the same date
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
}
