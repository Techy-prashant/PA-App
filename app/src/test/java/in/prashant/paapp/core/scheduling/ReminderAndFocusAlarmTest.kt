package `in`.prashant.paapp.core.scheduling

import `in`.prashant.paapp.core.data.local.FocusAlarmDao
import `in`.prashant.paapp.core.data.local.FocusAlarmEntity
import `in`.prashant.paapp.core.data.local.ReminderDao
import `in`.prashant.paapp.core.data.local.ReminderEntity
import `in`.prashant.paapp.core.data.model.FocusAlarm
import `in`.prashant.paapp.core.data.model.FocusAlarmScheduleCalculator
import `in`.prashant.paapp.core.data.model.PendingIntentIds
import `in`.prashant.paapp.core.data.model.Reminder
import `in`.prashant.paapp.core.data.model.ReminderScheduleAction
import `in`.prashant.paapp.core.data.model.ReminderScheduleCalculator
import `in`.prashant.paapp.core.data.model.ReminderSchedulingMode
import `in`.prashant.paapp.core.data.model.ResolvedSchedulePrecision
import `in`.prashant.paapp.core.data.repository.OfflineFocusAlarmRepository
import `in`.prashant.paapp.core.data.repository.OfflineReminderRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Clock
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime

private class FakeReminderDao : ReminderDao {
    private val items = MutableStateFlow<List<ReminderEntity>>(emptyList())
    private var nextId = 1L

    override fun observeAllReminders(): Flow<List<ReminderEntity>> = items.map { list ->
        list.sortedWith(compareBy({ it.isCompleted }, { it.scheduledDate }, { it.scheduledTime }, { it.id }))
    }

    override suspend fun getAllRemindersSnapshot(): List<ReminderEntity> = items.value

    override suspend fun getReminderById(reminderId: Long): ReminderEntity? =
        items.value.firstOrNull { it.id == reminderId }

    override suspend fun getRemindersForTaskSnapshot(taskId: Long): List<ReminderEntity> =
        items.value.filter { it.linkedTaskId == taskId }

    override suspend fun insertReminder(reminder: ReminderEntity): Long {
        val assigned = if (reminder.id == 0L) nextId++ else reminder.id
        items.value = items.value.filterNot { it.id == assigned } + reminder.copy(id = assigned)
        return assigned
    }

    override suspend fun updateReminder(reminder: ReminderEntity) {
        items.value = items.value.map { if (it.id == reminder.id) reminder else it }
    }

    override suspend fun setReminderCompleted(reminderId: Long, completed: Boolean, updatedAt: Long) {
        items.value = items.value.map {
            if (it.id == reminderId) it.copy(isCompleted = completed, updatedAt = updatedAt) else it
        }
    }

    override suspend fun deleteReminderById(reminderId: Long) {
        items.value = items.value.filterNot { it.id == reminderId }
    }

    override suspend fun deleteCompletedRemindersBefore(cutoffDate: LocalDate): Int {
        val before = items.value.size
        items.value = items.value.filterNot { it.isCompleted && it.scheduledDate.isBefore(cutoffDate) }
        return before - items.value.size
    }

    override suspend fun deleteAllReminders() {
        items.value = emptyList()
    }
}

private class FakeFocusAlarmDao : FocusAlarmDao {
    private val items = MutableStateFlow<List<FocusAlarmEntity>>(emptyList())
    private var nextId = 1L

    override fun observeAllAlarms(): Flow<List<FocusAlarmEntity>> = items.map { list ->
        list.sortedWith(compareByDescending<FocusAlarmEntity> { it.isEnabled }.thenBy { it.hour }.thenBy { it.minute })
    }

    override suspend fun getAllAlarmsSnapshot(): List<FocusAlarmEntity> = items.value

    override suspend fun getAlarmById(alarmId: Long): FocusAlarmEntity? =
        items.value.firstOrNull { it.id == alarmId }

    override suspend fun insertAlarm(alarm: FocusAlarmEntity): Long {
        val assigned = if (alarm.id == 0L) nextId++ else alarm.id
        items.value = items.value.filterNot { it.id == assigned } + alarm.copy(id = assigned)
        return assigned
    }

    override suspend fun updateAlarm(alarm: FocusAlarmEntity) {
        items.value = items.value.map { if (it.id == alarm.id) alarm else it }
    }

    override suspend fun setAlarmEnabled(alarmId: Long, enabled: Boolean, updatedAt: Long) {
        items.value = items.value.map {
            if (it.id == alarmId) {
                it.copy(
                    isEnabled = enabled,
                    snoozedUntilEpochMillis = if (!enabled) null else it.snoozedUntilEpochMillis,
                    ringingStartedAtMillis = if (!enabled) null else it.ringingStartedAtMillis,
                    updatedAt = updatedAt,
                )
            } else {
                it
            }
        }
    }

    override suspend fun markAlarmRinging(alarmId: Long, ringingStartedAtMillis: Long, updatedAt: Long) {
        items.value = items.value.map {
            if (it.id == alarmId) {
                it.copy(ringingStartedAtMillis = ringingStartedAtMillis, snoozedUntilEpochMillis = null, updatedAt = updatedAt)
            } else {
                it
            }
        }
    }

    override suspend fun snoozeAlarm(alarmId: Long, snoozedUntilEpochMillis: Long, updatedAt: Long) {
        items.value = items.value.map {
            if (it.id == alarmId) {
                it.copy(ringingStartedAtMillis = null, snoozedUntilEpochMillis = snoozedUntilEpochMillis, isEnabled = true, updatedAt = updatedAt)
            } else {
                it
            }
        }
    }

    override suspend fun dismissAlarm(alarmId: Long, keepEnabled: Boolean, updatedAt: Long) {
        items.value = items.value.map {
            if (it.id == alarmId) {
                it.copy(ringingStartedAtMillis = null, snoozedUntilEpochMillis = null, isEnabled = keepEnabled, updatedAt = updatedAt)
            } else {
                it
            }
        }
    }

    override suspend fun deleteAlarmById(alarmId: Long) {
        items.value = items.value.filterNot { it.id == alarmId }
    }

    override suspend fun deleteAllAlarms() {
        items.value = emptyList()
    }
}

private class RecordingScheduler(var exactAllowed: Boolean = true) : ReminderAlarmScheduler {
    val scheduledReminders = mutableListOf<Reminder>()
    val cancelledReminderIds = mutableListOf<Long>()
    val scheduledAlarms = mutableListOf<FocusAlarm>()
    val cancelledAlarmIds = mutableListOf<Long>()

    override fun canScheduleExactAlarms(): Boolean = exactAllowed

    override fun scheduleReminder(reminder: Reminder) {
        scheduledReminders += reminder
    }

    override fun cancelReminder(reminderId: Long) {
        cancelledReminderIds += reminderId
    }

    override fun scheduleFocusAlarm(alarm: FocusAlarm) {
        scheduledAlarms += alarm
    }

    override fun cancelFocusAlarm(alarmId: Long) {
        cancelledAlarmIds += alarmId
    }

    override fun rescheduleAll(reminders: List<Reminder>, alarms: List<FocusAlarm>) {
        reminders.forEach { scheduleReminder(it) }
        alarms.forEach { if (it.isEnabled) scheduleFocusAlarm(it) else cancelFocusAlarm(it.id) }
    }
}

class ReminderAndFocusAlarmTest {

    private val zone: ZoneId = ZoneId.of("Asia/Kolkata")
    private val fixedZonedNow: ZonedDateTime = ZonedDateTime.of(2026, 12, 28, 9, 0, 0, 0, zone)
    private var nowMillis = fixedZonedNow.toInstant().toEpochMilli()
    private val mutableClock: Clock = object : Clock() {
        override fun getZone(): ZoneId = zone
        override fun withZone(z: ZoneId?): Clock = this
        override fun instant(): Instant = Instant.ofEpochMilli(nowMillis)
    }

    @Test
    fun reminderRepository_createsEditsCompletesLinksAndCancelsOnDelete() = runTest {
        val dao = FakeReminderDao()
        val scheduler = RecordingScheduler(exactAllowed = true)
        val repo = OfflineReminderRepository(dao, scheduler, mutableClock)

        val standaloneId = repo.createReminder(
            title = "Water plants",
            description = "Balcony pots",
            scheduledDate = LocalDate.of(2026, 12, 28),
            scheduledTime = LocalTime.of(10, 30),
            schedulingMode = ReminderSchedulingMode.FLEXIBLE_WORKMANAGER,
        )
        val linkedId = repo.createReminder(
            title = "Submit assignment",
            scheduledDate = LocalDate.of(2026, 12, 28),
            scheduledTime = LocalTime.of(17, 0),
            linkedTaskId = 42L,
            schedulingMode = ReminderSchedulingMode.EXACT_PREFERRED,
        )

        assertEquals(2, scheduler.scheduledReminders.size)
        val saved = repo.getReminder(linkedId)!!
        assertEquals(42L, saved.linkedTaskId)

        // Edit updates title & re-schedules
        repo.updateReminder(saved.copy(title = "Submit final assignment"))
        assertEquals("Submit final assignment", repo.getReminder(linkedId)?.title)
        assertEquals(3, scheduler.scheduledReminders.size)

        // Complete cancels schedule cleanly
        repo.setReminderCompleted(standaloneId, true)
        assertTrue(scheduler.cancelledReminderIds.contains(standaloneId))
        assertTrue(repo.getReminder(standaloneId)!!.isCompleted)

        // Task unlink/deletion cancels all linked reminder schedules
        repo.cancelScheduledForTask(42L)
        assertTrue(scheduler.cancelledReminderIds.contains(linkedId))

        // Deleting reminder removes row & cancels
        repo.deleteReminder(standaloneId)
        assertNull(repo.getReminder(standaloneId))
        assertEquals(listOf(linkedId), repo.observeAllReminders().first().map { it.id })
    }

    @Test
    fun reminderScheduleCalculator_handlesPastDueExactFallbackAndWorkManagerPlan() {
        val futureReminder = Reminder(
            id = 5L,
            title = "Stretch",
            scheduledDate = LocalDate.of(2026, 12, 28),
            scheduledTime = LocalTime.of(10, 0),
            schedulingMode = ReminderSchedulingMode.FLEXIBLE_WORKMANAGER,
            createdAt = nowMillis,
            updatedAt = nowMillis,
        )

        val workPlan = ReminderScheduleCalculator.evaluateScheduleAction(
            reminder = futureReminder,
            exactAlarmsAllowed = false,
            nowMillis = nowMillis,
            zoneId = zone,
        )
        assertTrue(workPlan is ReminderScheduleAction.ScheduleWorkManager)
        assertEquals(60 * 60_000L, (workPlan as ReminderScheduleAction.ScheduleWorkManager).initialDelayMillis)

        // Exact preferred with permission -> EXACT; without permission -> INEXACT_WINDOW fallback
        val exactRem = futureReminder.copy(schedulingMode = ReminderSchedulingMode.EXACT_PREFERRED)
        val exactAction = ReminderScheduleCalculator.evaluateScheduleAction(exactRem, exactAlarmsAllowed = true, nowMillis = nowMillis, zoneId = zone)
        assertTrue((exactAction as ReminderScheduleAction.ScheduleAlarmManager).useExact)
        assertEquals(ResolvedSchedulePrecision.EXACT, exactAction.precision)

        val fallbackAction = ReminderScheduleCalculator.evaluateScheduleAction(exactRem, exactAlarmsAllowed = false, nowMillis = nowMillis, zoneId = zone)
        assertFalse((fallbackAction as ReminderScheduleAction.ScheduleAlarmManager).useExact)
        assertEquals(ResolvedSchedulePrecision.INEXACT_WINDOW, fallbackAction.precision)

        // Long past-due (> 60s old) -> Cancel (never fires late burst) + PAST_DUE precision
        val oldRem = exactRem.copy(scheduledTime = LocalTime.of(8, 0))
        assertTrue(ReminderScheduleCalculator.isPastDue(oldRem, nowMillis, zone))
        assertEquals(ResolvedSchedulePrecision.PAST_DUE, ReminderScheduleCalculator.resolvePrecision(oldRem, true, nowMillis, zone))
        assertEquals(ReminderScheduleAction.Cancel, ReminderScheduleCalculator.evaluateScheduleAction(oldRem, true, nowMillis, zone))
    }

    @Test
    fun focusAlarmCalculator_computesOneTimeRepeatWeekdaysSnoozeAndDst() {
        // One-time before current time rolls to tomorrow
        val oneTimeEarlier = FocusAlarm(
            id = 1L,
            label = "Morning focus",
            hour = 8,
            minute = 0,
            repeatWeekdays = emptySet(),
            isEnabled = true,
            createdAt = nowMillis,
            updatedAt = nowMillis,
        )
        val nextOneTime = FocusAlarmScheduleCalculator.nextTriggerDateTime(oneTimeEarlier, fixedZonedNow)!!
        assertEquals(LocalDate.of(2026, 12, 29), nextOneTime.toLocalDate())
        assertEquals(LocalTime.of(8, 0), nextOneTime.toLocalTime())

        // Repeating Wed + Fri from Monday 09:00 -> picks Wednesday
        val repeating = oneTimeEarlier.copy(
            hour = 14,
            minute = 30,
            repeatWeekdays = setOf(DayOfWeek.WEDNESDAY, DayOfWeek.FRIDAY),
        )
        val nextRepeat = FocusAlarmScheduleCalculator.nextTriggerDateTime(repeating, fixedZonedNow)!!
        assertEquals(LocalDate.of(2026, 12, 30), nextRepeat.toLocalDate())
        assertEquals(DayOfWeek.WEDNESDAY, nextRepeat.dayOfWeek)

        // Snooze overrides normal recurrence schedule
        val snoozedUntil = FocusAlarmScheduleCalculator.calculateSnoozeUntilMillis(nowMillis, 10)
        val snoozedAlarm = repeating.copy(snoozedUntilEpochMillis = snoozedUntil)
        val nextSnooze = FocusAlarmScheduleCalculator.nextTriggerDateTime(snoozedAlarm, fixedZonedNow)!!
        assertEquals(snoozedUntil, nextSnooze.toInstant().toEpochMilli())

        // Time-zone DST boundary check (US/Eastern spring-forward 2027-03-14 02:30 -> 03:30 EDT)
        val dstZone = ZoneId.of("America/New_York")
        val beforeSpring = ZonedDateTime.of(2027, 3, 14, 1, 0, 0, 0, dstZone)
        val dstAlarm = oneTimeEarlier.copy(hour = 2, minute = 30)
        val dstTrigger = FocusAlarmScheduleCalculator.nextTriggerDateTime(dstAlarm, beforeSpring)!!
        assertEquals(LocalDate.of(2027, 3, 14), dstTrigger.toLocalDate())
        assertTrue(dstTrigger.isAfter(beforeSpring))
    }

    @Test
    fun focusAlarmRepository_snoozesDismissesOneShotVsRepeatingAndRestoresAfterReboot() = runTest {
        val dao = FakeFocusAlarmDao()
        val scheduler = RecordingScheduler(exactAllowed = true)
        val repo = OfflineFocusAlarmRepository(dao, scheduler, mutableClock)

        val oneShotId = repo.createAlarm(label = "Sprint", hour = 11, minute = 0)
        val repeatId = repo.createAlarm(
            label = "Standup",
            hour = 9,
            minute = 30,
            repeatWeekdays = setOf(DayOfWeek.TUESDAY, DayOfWeek.THURSDAY),
        )
        val disabledId = repo.createAlarm(label = "Off alarm", hour = 20, minute = 0, isEnabled = false)

        // Snooze sets future snooze target and reschedules
        val snoozeMs = repo.snoozeAlarm(oneShotId)
        assertNotNull(snoozeMs)
        assertEquals(snoozeMs, repo.getAlarm(oneShotId)?.snoozedUntilEpochMillis)

        // Dismissing one-shot turns isEnabled off & cancels
        repo.dismissAlarm(oneShotId)
        assertFalse(repo.getAlarm(oneShotId)!!.isEnabled)
        assertTrue(scheduler.cancelledAlarmIds.contains(oneShotId))

        // Dismissing repeating keeps enabled & schedules next occurrence
        repo.markAlarmRinging(repeatId)
        repo.dismissAlarm(repeatId)
        val repeatAfter = repo.getAlarm(repeatId)!!
        assertTrue(repeatAfter.isEnabled)
        assertFalse(repeatAfter.isRinging)

        // Reboot restoration schedules only enabled alarms and cancels disabled
        val restoreScheduler = RecordingScheduler(exactAllowed = true)
        restoreScheduler.rescheduleAll(emptyList(), repo.getAllAlarmsSnapshot())
        assertEquals(listOf(repeatId), restoreScheduler.scheduledAlarms.map { it.id })
        assertTrue(restoreScheduler.cancelledAlarmIds.containsAll(listOf(oneShotId, disabledId)))
    }

    @Test
    fun pendingIntentIds_areDistinctAcrossRemindersAlarmsAndNotifications() {
        val remTrigger = PendingIntentIds.reminderTriggerRequestCode(1L)
        val alarmTrigger = PendingIntentIds.alarmTriggerRequestCode(1L)
        val remNotif = PendingIntentIds.reminderNotificationId(1L)
        val alarmNotif = PendingIntentIds.alarmNotificationId(1L)

        assertEquals(4, setOf(remTrigger, alarmTrigger, remNotif, alarmNotif).size)
    }
}
