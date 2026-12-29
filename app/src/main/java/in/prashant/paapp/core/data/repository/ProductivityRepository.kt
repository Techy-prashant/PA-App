package `in`.prashant.paapp.core.data.repository

import `in`.prashant.paapp.core.data.local.HabitCompletionEntity
import `in`.prashant.paapp.core.data.local.ProductivityDao
import `in`.prashant.paapp.core.data.local.toEntity
import `in`.prashant.paapp.core.data.local.toModel
import `in`.prashant.paapp.core.data.model.CalendarEventColor
import `in`.prashant.paapp.core.data.model.FocusSession
import `in`.prashant.paapp.core.data.model.FocusSessionStatus
import `in`.prashant.paapp.core.data.model.Habit
import `in`.prashant.paapp.core.data.model.HabitCategory
import `in`.prashant.paapp.core.data.model.HabitCompletion
import `in`.prashant.paapp.core.data.model.HabitFrequency
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.time.Clock
import java.time.DayOfWeek
import java.time.LocalDate

interface ProductivityRepository {
    // Habits
    fun observeActiveHabits(): Flow<List<Habit>>
    fun observeAllHabits(): Flow<List<Habit>>
    fun observeAllHabitCompletions(): Flow<List<HabitCompletion>>
    suspend fun getAllHabitsSnapshot(): List<Habit>
    suspend fun getAllHabitCompletionsSnapshot(): List<HabitCompletion>
    suspend fun createHabit(
        title: String,
        category: HabitCategory = HabitCategory.CUSTOM,
        frequency: HabitFrequency = HabitFrequency.DAILY,
        targetWeekdays: Set<DayOfWeek> = DayOfWeek.entries.toSet(),
        targetPerWeek: Int = 7,
        colorKey: CalendarEventColor = CalendarEventColor.TEAL,
    ): Long
    suspend fun toggleHabitCompletion(habitId: Long, date: LocalDate): Boolean
    suspend fun deleteHabit(habitId: Long): Boolean
    suspend fun restoreHabitsAndCompletions(
        habits: List<Habit>,
        completions: List<HabitCompletion>,
    )

    // Focus sessions
    fun observeAllFocusSessions(): Flow<List<FocusSession>>
    fun observeActiveFocusSession(): Flow<FocusSession?>
    suspend fun getAllFocusSessionsSnapshot(): List<FocusSession>
    suspend fun startFocusSession(
        label: String,
        targetDurationMinutes: Int,
        linkedEventId: Long? = null,
    ): Long
    suspend fun finishFocusSession(sessionId: Long, completed: Boolean): Boolean
    suspend fun restoreFocusSessions(sessions: List<FocusSession>)
    suspend fun deleteAll()
}

class OfflineProductivityRepository(
    private val dao: ProductivityDao,
    private val clock: Clock = Clock.systemDefaultZone(),
) : ProductivityRepository {

    override fun observeActiveHabits(): Flow<List<Habit>> =
        dao.observeActiveHabits().map { list -> list.map { it.toModel() } }

    override fun observeAllHabits(): Flow<List<Habit>> =
        dao.observeAllHabits().map { list -> list.map { it.toModel() } }

    override fun observeAllHabitCompletions(): Flow<List<HabitCompletion>> =
        dao.observeAllCompletions().map { list -> list.map { it.toModel() } }

    override suspend fun getAllHabitsSnapshot(): List<Habit> =
        dao.getAllHabitsSnapshot().map { it.toModel() }

    override suspend fun getAllHabitCompletionsSnapshot(): List<HabitCompletion> =
        dao.getAllCompletionsSnapshot().map { it.toModel() }

    override suspend fun createHabit(
        title: String,
        category: HabitCategory,
        frequency: HabitFrequency,
        targetWeekdays: Set<DayOfWeek>,
        targetPerWeek: Int,
        colorKey: CalendarEventColor,
    ): Long {
        val now = clock.millis()
        val habit = Habit(
            title = title.trim(),
            category = category,
            frequency = frequency,
            targetWeekdays = targetWeekdays.ifEmpty { DayOfWeek.entries.toSet() },
            targetPerWeek = targetPerWeek.coerceIn(1, 7),
            colorKey = colorKey,
            createdAt = now,
            updatedAt = now,
        )
        return dao.insertHabit(habit.toEntity())
    }

    override suspend fun toggleHabitCompletion(habitId: Long, date: LocalDate): Boolean {
        val existing = dao.getCompletion(habitId, date)
        return if (existing != null) {
            dao.deleteCompletion(habitId, date)
            false
        } else {
            dao.insertCompletion(
                HabitCompletionEntity(
                    habitId = habitId,
                    localDate = date,
                    completedAt = clock.millis(),
                ),
            )
            true
        }
    }

    override suspend fun deleteHabit(habitId: Long): Boolean = dao.deleteHabit(habitId) > 0

    override suspend fun restoreHabitsAndCompletions(
        habits: List<Habit>,
        completions: List<HabitCompletion>,
    ) {
        val idMap = mutableMapOf<Long, Long>()
        habits.forEach { h ->
            val newId = dao.insertHabit(h.copy(id = 0L).toEntity())
            idMap[h.id] = newId
        }
        completions.forEach { c ->
            val mappedId = idMap[c.habitId] ?: return@forEach
            dao.insertCompletion(c.copy(id = 0L, habitId = mappedId).toEntity())
        }
    }

    override fun observeAllFocusSessions(): Flow<List<FocusSession>> =
        dao.observeAllFocusSessions().map { list -> list.map { it.toModel() } }

    override fun observeActiveFocusSession(): Flow<FocusSession?> =
        dao.observeActiveFocusSession().map { it?.toModel() }

    override suspend fun getAllFocusSessionsSnapshot(): List<FocusSession> =
        dao.getAllFocusSessionsSnapshot().map { it.toModel() }

    override suspend fun startFocusSession(
        label: String,
        targetDurationMinutes: Int,
        linkedEventId: Long?,
    ): Long {
        val now = clock.millis()
        val session = FocusSession(
            label = label.trim().ifBlank { "Focus session" },
            targetDurationMinutes = targetDurationMinutes.coerceIn(1, 240),
            actualDurationMillis = 0L,
            linkedEventId = linkedEventId,
            startedAtMillis = now,
            endedAtMillis = null,
            localDate = LocalDate.now(clock),
            status = FocusSessionStatus.ACTIVE,
        )
        return dao.insertFocusSession(session.toEntity())
    }

    override suspend fun finishFocusSession(sessionId: Long, completed: Boolean): Boolean {
        val existing = dao.getFocusSessionById(sessionId) ?: return false
        val now = clock.millis()
        val elapsed = (now - existing.startedAtMillis).coerceAtLeast(0L)
        dao.updateFocusSession(
            existing.copy(
                actualDurationMillis = elapsed,
                endedAtMillis = now,
                status = if (completed) FocusSessionStatus.COMPLETED.name else FocusSessionStatus.CANCELLED.name,
            ),
        )
        return true
    }

    override suspend fun restoreFocusSessions(sessions: List<FocusSession>) {
        sessions.forEach { dao.insertFocusSession(it.copy(id = 0L).toEntity()) }
    }

    override suspend fun deleteAll() {
        dao.deleteAllHabits()
        dao.deleteAllFocusSessions()
    }
}
