package `in`.prashant.paapp.core.voice

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalTime

class VoiceCommandParserTest {

    private val today = LocalDate.of(2026, 12, 29) // Tuesday
    private val nowTime = LocalTime.of(10, 0)

    @Test
    fun englishReminder_createsTaskWithLinkedReminder() {
        val cmd = LocalVoiceCommandParser.parse("Remind me to call Rahul tomorrow at 4 PM.", today, nowTime)
        assertTrue("Got: $cmd", cmd is VoiceCommand.CreateTask)
        val task = cmd as VoiceCommand.CreateTask
        assertEquals(today.plusDays(1), task.scheduledDate)
        assertEquals(LocalTime.of(16, 0), task.scheduledTime)
        assertTrue(task.alsoCreateReminder)
        assertTrue(task.title.contains("Rahul", ignoreCase = true))
    }

    @Test
    fun englishTimeRange_createsCalendarEvent() {
        val cmd = LocalVoiceCommandParser.parse("Tomorrow, study mathematics from 7 to 9 AM.", today, nowTime)
        assertTrue("Got: $cmd", cmd is VoiceCommand.CreateCalendarEvent)
        val evt = cmd as VoiceCommand.CreateCalendarEvent
        assertEquals(today.plusDays(1), evt.startDate)
        assertEquals(LocalTime.of(7, 0), evt.startTime)
        assertEquals(LocalTime.of(9, 0), evt.endTime)
    }

    @Test
    fun englishLoudDholAlarm_selectsDholSound() {
        val cmd = LocalVoiceCommandParser.parse("Wake me up at 6:30 tomorrow morning with the loud Dhol alarm.", today, nowTime)
        assertTrue("Got: $cmd", cmd is VoiceCommand.CreateFocusAlarm)
        val alarm = cmd as VoiceCommand.CreateFocusAlarm
        assertEquals(6, alarm.hour)
        assertEquals(30, alarm.minute)
        assertEquals("pa_raw://pa_alarm_dhol_beat", alarm.soundUri)
    }

    @Test
    fun englishRecurringReminder_parsesWeekdays() {
        val cmd = LocalVoiceCommandParser.parse("Every Monday, Wednesday and Friday, remind me to walk at 7 PM.", today, nowTime)
        assertTrue("Got: $cmd", cmd is VoiceCommand.CreateRecurringEvent)
        val rec = cmd as VoiceCommand.CreateRecurringEvent
        assertEquals(setOf(DayOfWeek.MONDAY, DayOfWeek.WEDNESDAY, DayOfWeek.FRIDAY), rec.repeatWeekdays)
        assertEquals(LocalTime.of(19, 0), rec.startTime)
        assertTrue(rec.asReminder)
    }

    @Test
    fun moveMeeting_requiresConfirmation() {
        val cmd = LocalVoiceCommandParser.parse("Move my meeting to 5 PM.", today, nowTime)
        assertTrue("Got: $cmd", cmd is VoiceCommand.UpdateEvent)
        val upd = cmd as VoiceCommand.UpdateEvent
        assertEquals(LocalTime.of(17, 0), upd.newStartTime)
        assertTrue(upd.requiresExplicitConfirmation)
    }

    @Test
    fun deleteAlarm_requiresExplicitConfirmation() {
        val cmd = LocalVoiceCommandParser.parse("Delete my alarm at 6:30", today, nowTime)
        assertTrue("Got: $cmd", cmd is VoiceCommand.DeleteAlarm)
        assertTrue(cmd.requiresExplicitConfirmation)
    }

    @Test
    fun queries_parseScheduleStepsAndFreeTime() {
        val sched = LocalVoiceCommandParser.parse("What's my schedule tomorrow?", today, nowTime)
        assertTrue(sched is VoiceCommand.QuerySchedule)
        assertEquals(today.plusDays(1), (sched as VoiceCommand.QuerySchedule).targetDate)

        val steps = LocalVoiceCommandParser.parse("How many steps have I walked today?", today, nowTime)
        assertTrue(steps is VoiceCommand.QueryFitness)
        assertEquals(today, (steps as VoiceCommand.QueryFitness).targetDate)

        val free = LocalVoiceCommandParser.parse("How much free time do I have tomorrow?", today, nowTime)
        assertTrue(free is VoiceCommand.FindAvailableTime)
        assertEquals(today.plusDays(1), (free as VoiceCommand.FindAvailableTime).targetDate)
    }

    @Test
    fun locationReminder_parsedHonestly() {
        val cmd = LocalVoiceCommandParser.parse("Remind me to buy groceries when I reach the market.", today, nowTime)
        assertTrue("Got: $cmd", cmd is VoiceCommand.CreateLocationReminder)
        assertTrue(cmd.requiresExplicitConfirmation)
    }

    @Test
    fun ambiguousTime_asksClarificationInsteadOfGuessing() {
        val cmd = LocalVoiceCommandParser.parse("Remind me to read tomorrow at 7", today, nowTime)
        assertTrue("Got: $cmd", cmd is VoiceCommand.ClarificationNeeded)
        val clar = cmd as VoiceCommand.ClarificationNeeded
        assertEquals(2, clar.options.size)
    }

    @Test
    fun hinglishAndHindiCommands_parseCorrectly() {
        val alarm = LocalVoiceCommandParser.parse("Kal subah 6 baje uthana.", today, nowTime)
        assertTrue("Got: $alarm", alarm is VoiceCommand.CreateFocusAlarm)
        assertEquals(6, (alarm as VoiceCommand.CreateFocusAlarm).hour)

        val walkBlock = LocalVoiceCommandParser.parse("Shaam ko 7 baje walk ke liye time block kar do.", today, nowTime)
        assertTrue("Got: $walkBlock", walkBlock is VoiceCommand.CreateCalendarEvent)
        assertEquals(LocalTime.of(19, 0), (walkBlock as VoiceCommand.CreateCalendarEvent).startTime)

        val ambiguousHinglish = LocalVoiceCommandParser.parse("Kal 4 baje Rahul ko call karne ka reminder laga do.", today, nowTime)
        assertTrue("Expected AM/PM clarification, got: $ambiguousHinglish", ambiguousHinglish is VoiceCommand.ClarificationNeeded)

        val devanagari = LocalVoiceCommandParser.parse("कल सुबह 6 बजे अलार्म", today, nowTime)
        assertTrue("Got: $devanagari", devanagari is VoiceCommand.CreateFocusAlarm)
        assertEquals(6, (devanagari as VoiceCommand.CreateFocusAlarm).hour)
    }

    @Test
    fun complexPlanningPrompt_routesToHybridAi() {
        val cmd = LocalVoiceCommandParser.parse("I have an exam next Friday, help me plan revision sessions.", today, nowTime)
        assertTrue(cmd is VoiceCommand.ComplexAiRequest)
    }
}
