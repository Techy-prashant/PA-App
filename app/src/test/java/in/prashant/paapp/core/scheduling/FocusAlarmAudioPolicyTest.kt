package `in`.prashant.paapp.core.scheduling

import android.app.NotificationManager
import `in`.prashant.paapp.core.data.model.FocusAlarm
import `in`.prashant.paapp.core.data.model.FocusAlarmScheduleCalculator
import `in`.prashant.paapp.core.data.model.TimeFormatPreference
import `in`.prashant.paapp.core.permissions.RingtonePickerHelper
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.ZoneId
import java.time.ZonedDateTime

class FocusAlarmAudioPolicyTest {

    @Test
    fun totalSilenceDnd_suppressesBothSoundAndVibration() {
        val decision = FocusAlarmAudioPolicy.evaluate(
            notificationsEnabled = true,
            alarmNotificationsEnabled = true,
            soundUriString = RingtonePickerHelper.builtInTones.first().uriString,
            volumePercent = 90,
            vibrationEnabled = true,
            interruptionFilter = NotificationManager.INTERRUPTION_FILTER_NONE,
            priorityPolicyAllowsAlarms = true,
            alarmStreamVolume = 5,
        )

        assertFalse(decision.shouldPlaySound)
        assertFalse(decision.shouldVibrate)
        assertEquals(0f, decision.effectiveGain, 0.001f)
        assertNotNull(decision.suppressionReason)
    }

    @Test
    fun priorityDnd_respectsPriorityCategoryAlarmsFlag() {
        val blocked = FocusAlarmAudioPolicy.evaluate(
            notificationsEnabled = true,
            alarmNotificationsEnabled = true,
            soundUriString = null,
            volumePercent = 80,
            vibrationEnabled = true,
            interruptionFilter = NotificationManager.INTERRUPTION_FILTER_PRIORITY,
            priorityPolicyAllowsAlarms = false,
            alarmStreamVolume = 4,
        )
        assertFalse(blocked.shouldPlaySound)
        assertFalse(blocked.shouldVibrate)

        val allowed = FocusAlarmAudioPolicy.evaluate(
            notificationsEnabled = true,
            alarmNotificationsEnabled = true,
            soundUriString = null,
            volumePercent = 75,
            vibrationEnabled = true,
            interruptionFilter = NotificationManager.INTERRUPTION_FILTER_PRIORITY,
            priorityPolicyAllowsAlarms = true,
            alarmStreamVolume = 4,
        )
        assertTrue(allowed.shouldPlaySound)
        assertTrue(allowed.shouldVibrate)
        assertEquals(0.75f, allowed.effectiveGain, 0.001f)
    }

    @Test
    fun mutedAlarmStream_andSilentTone_preserveVibrationToggleWithoutBypassingMute() {
        val mutedStream = FocusAlarmAudioPolicy.evaluate(
            notificationsEnabled = true,
            alarmNotificationsEnabled = true,
            soundUriString = null,
            volumePercent = 100,
            vibrationEnabled = true,
            interruptionFilter = NotificationManager.INTERRUPTION_FILTER_ALL,
            priorityPolicyAllowsAlarms = true,
            alarmStreamVolume = 0,
        )
        assertFalse(mutedStream.shouldPlaySound)
        assertTrue(mutedStream.shouldVibrate)

        val silentToneNoVib = FocusAlarmAudioPolicy.evaluate(
            notificationsEnabled = true,
            alarmNotificationsEnabled = true,
            soundUriString = RingtonePickerHelper.SILENT_SENTINEL,
            volumePercent = 80,
            vibrationEnabled = false,
            interruptionFilter = NotificationManager.INTERRUPTION_FILTER_ALL,
            priorityPolicyAllowsAlarms = true,
            alarmStreamVolume = 6,
        )
        assertFalse(silentToneNoVib.shouldPlaySound)
        assertFalse(silentToneNoVib.shouldVibrate)
    }

    @Test
    fun timeFormatPreference_andAlarmFormatting_respectExplicit12hAnd24h() {
        assertFalse(TimeFormatPreference.HOUR_12.resolveIs24Hour(systemIs24Hour = true))
        assertTrue(TimeFormatPreference.HOUR_24.resolveIs24Hour(systemIs24Hour = false))
        assertTrue(TimeFormatPreference.SYSTEM.resolveIs24Hour(systemIs24Hour = true))
        assertFalse(TimeFormatPreference.SYSTEM.resolveIs24Hour(systemIs24Hour = false))

        assertEquals("21:05", FocusAlarmScheduleCalculator.formatAlarmTime(21, 5, is24Hour = true))
        assertTrue(FocusAlarmScheduleCalculator.formatAlarmTime(21, 5, is24Hour = false).contains("9:05"))

        val alarm = FocusAlarm(
            id = 1L,
            label = "Evening wrap",
            hour = 21,
            minute = 30,
            createdAt = 0L,
            updatedAt = 0L,
        )
        val now = ZonedDateTime.of(2026, 12, 28, 10, 0, 0, 0, ZoneId.of("UTC"))
        val next24 = FocusAlarmScheduleCalculator.formatNextOccurrence(alarm, now, is24Hour = true)
        assertTrue(next24.contains("21:30"))
    }
}
