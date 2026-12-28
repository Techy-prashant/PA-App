package `in`.prashant.paapp.core.notifications

import android.annotation.SuppressLint
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.media.RingtoneManager
import android.net.Uri
import android.os.Build
import android.text.format.DateFormat
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import `in`.prashant.paapp.MainActivity
import `in`.prashant.paapp.R
import `in`.prashant.paapp.core.activity.ActivityTrackingService
import `in`.prashant.paapp.core.data.model.ActivityMetricsCalculator
import `in`.prashant.paapp.core.data.model.ActivitySession
import `in`.prashant.paapp.core.data.model.ActivitySessionStatus
import `in`.prashant.paapp.core.data.model.CalendarEvent
import `in`.prashant.paapp.core.data.model.FocusAlarm
import `in`.prashant.paapp.core.data.model.FocusAlarmScheduleCalculator
import `in`.prashant.paapp.core.data.model.PendingIntentIds
import `in`.prashant.paapp.core.data.model.PlannerNotificationType
import `in`.prashant.paapp.core.data.model.Reminder
import `in`.prashant.paapp.core.data.model.UserProfile
import `in`.prashant.paapp.core.permissions.PermissionStatusHelper
import `in`.prashant.paapp.core.permissions.RingtonePickerHelper
import `in`.prashant.paapp.core.scheduling.CalendarEventReminderReceiver
import `in`.prashant.paapp.core.scheduling.FocusAlarmReceiver
import `in`.prashant.paapp.core.scheduling.ReminderReceiver
import `in`.prashant.paapp.feature.alarm.FocusAlarmRingingActivity

object PAAppNotificationManager {

    const val REMINDERS_CHANNEL_ID = "paapp_reminders"
    const val FOCUS_ALARMS_CHANNEL_ID = "paapp_focus_alarms"
    const val ACTIVITY_CHANNEL_ID = "paapp_activity"
    const val ACTIVITY_NOTIFICATION_ID = 300_001

    const val EXTRA_OPEN_DESTINATION = "paapp_open_destination"
    const val EXTRA_REMINDER_ID = "paapp_reminder_id"
    const val EXTRA_ALARM_ID = "paapp_alarm_id"
    const val EXTRA_CALENDAR_EVENT_ID = "paapp_calendar_event_id"
    const val DESTINATION_PLANNER = "planner"
    const val DESTINATION_ACTIVITY = "activity"

    fun ensureChannels(context: Context) {
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return

        val remindersChannel = NotificationChannel(
            REMINDERS_CHANNEL_ID,
            "Gentle Reminders",
            NotificationManager.IMPORTANCE_HIGH,
        ).apply {
            description = "Scheduled task and standalone reminders"
            enableVibration(true)
        }

        val alarmsChannel = NotificationChannel(
            FOCUS_ALARMS_CHANNEL_ID,
            "Focus Alarms",
            NotificationManager.IMPORTANCE_HIGH,
        ).apply {
            description = "Time-specific focus alarms with snooze and dismiss controls"
            lockscreenVisibility = NotificationCompat.VISIBILITY_PUBLIC
            enableVibration(true)
            // Alarm playback is handled gently by FocusAlarmRingingService according to user prefs
            setSound(null, null)
        }

        val activityChannel = NotificationChannel(
            ACTIVITY_CHANNEL_ID,
            "Active Movement Tracking",
            NotificationManager.IMPORTANCE_LOW,
        ).apply {
            description = "Shown only while a user-initiated walking, running, or travel session is active"
            setSound(null, null)
            enableVibration(false)
        }

        manager.createNotificationChannels(listOf(remindersChannel, alarmsChannel, activityChannel))
    }

    @SuppressLint("MissingPermission")
    fun showReminderNotification(
        context: Context,
        reminder: Reminder,
        userProfile: UserProfile,
    ) {
        if (!PermissionStatusHelper.hasNotificationsPermission(context)) return
        if (!userProfile.notificationsEnabled || !userProfile.plannerNotificationsEnabled) return
        ensureChannels(context)

        val openIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
            putExtra(EXTRA_OPEN_DESTINATION, DESTINATION_PLANNER)
            putExtra(EXTRA_REMINDER_ID, reminder.id)
        }
        val contentPi = PendingIntent.getActivity(
            context,
            PendingIntentIds.reminderTriggerRequestCode(reminder.id),
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val completeIntent = Intent(context, ReminderReceiver::class.java).apply {
            action = ReminderReceiver.ACTION_COMPLETE
            data = Uri.parse("paapp://reminder/${reminder.id}/complete")
            putExtra(EXTRA_REMINDER_ID, reminder.id)
        }
        val completePi = PendingIntent.getBroadcast(
            context,
            PendingIntentIds.reminderActionRequestCode(reminder.id, 1),
            completeIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val dismissIntent = Intent(context, ReminderReceiver::class.java).apply {
            action = ReminderReceiver.ACTION_DISMISS
            data = Uri.parse("paapp://reminder/${reminder.id}/dismiss")
            putExtra(EXTRA_REMINDER_ID, reminder.id)
        }
        val dismissPi = PendingIntent.getBroadcast(
            context,
            PendingIntentIds.reminderActionRequestCode(reminder.id, 2),
            dismissIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val isSilent = userProfile.plannerNotificationType == PlannerNotificationType.QUIET_BADGE ||
            userProfile.plannerNotificationSoundUri == RingtonePickerHelper.SILENT_SENTINEL

        val priority = when (userProfile.plannerNotificationType) {
            PlannerNotificationType.PRIORITY_PING -> NotificationCompat.PRIORITY_HIGH
            PlannerNotificationType.GENTLE_BANNER -> NotificationCompat.PRIORITY_DEFAULT
            PlannerNotificationType.QUIET_BADGE -> NotificationCompat.PRIORITY_LOW
        }

        val is24Hour = userProfile.timeFormatPreference.resolveIs24Hour(DateFormat.is24HourFormat(context))
        val timeFormatted = FocusAlarmScheduleCalculator.formatAlarmTime(
            reminder.scheduledTime.hour,
            reminder.scheduledTime.minute,
            is24Hour = is24Hour,
        )
        val contentText = reminder.description?.takeIf { it.isNotBlank() }
            ?: "Scheduled for $timeFormatted"

        val builder = NotificationCompat.Builder(context, REMINDERS_CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_paapp)
            .setContentTitle(reminder.title)
            .setContentText(contentText)
            .setStyle(NotificationCompat.BigTextStyle().bigText(contentText))
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setVisibility(NotificationCompat.VISIBILITY_PRIVATE)
            .setPriority(priority)
            .setAutoCancel(true)
            .setSilent(isSilent)
            .setContentIntent(contentPi)
            .addAction(0, "Mark done", completePi)
            .addAction(0, "Dismiss", dismissPi)

        if (!isSilent && !userProfile.plannerNotificationSoundUri.isNullOrBlank()) {
            RingtonePickerHelper.resolvePlaybackUri(
                context = context,
                uriString = userProfile.plannerNotificationSoundUri,
                fallbackType = RingtoneManager.TYPE_NOTIFICATION,
            )?.let { uri ->
                builder.setSound(uri)
            }
        }

        runCatching {
            NotificationManagerCompat.from(context)
                .notify(PendingIntentIds.reminderNotificationId(reminder.id), builder.build())
        }
    }

    fun buildFocusAlarmNotification(
        context: Context,
        alarm: FocusAlarm,
        is24Hour: Boolean = DateFormat.is24HourFormat(context),
    ): android.app.Notification {
        ensureChannels(context)

        val fullScreenIntent = Intent(context, FocusAlarmRingingActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
            data = Uri.parse("paapp://alarm/${alarm.id}/ringing")
            putExtra(EXTRA_ALARM_ID, alarm.id)
        }
        val fullScreenPi = PendingIntent.getActivity(
            context,
            PendingIntentIds.alarmTriggerRequestCode(alarm.id),
            fullScreenIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val snoozeIntent = Intent(context, FocusAlarmReceiver::class.java).apply {
            action = FocusAlarmReceiver.ACTION_SNOOZE
            data = Uri.parse("paapp://alarm/${alarm.id}/snooze")
            putExtra(EXTRA_ALARM_ID, alarm.id)
        }
        val snoozePi = PendingIntent.getBroadcast(
            context,
            PendingIntentIds.alarmActionRequestCode(alarm.id, 1),
            snoozeIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val dismissIntent = Intent(context, FocusAlarmReceiver::class.java).apply {
            action = FocusAlarmReceiver.ACTION_DISMISS
            data = Uri.parse("paapp://alarm/${alarm.id}/dismiss")
            putExtra(EXTRA_ALARM_ID, alarm.id)
        }
        val dismissPi = PendingIntent.getBroadcast(
            context,
            PendingIntentIds.alarmActionRequestCode(alarm.id, 2),
            dismissIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val timeText = FocusAlarmScheduleCalculator.formatAlarmTime(
            hour = alarm.hour,
            minute = alarm.minute,
            is24Hour = is24Hour,
        )
        val builder = NotificationCompat.Builder(context, FOCUS_ALARMS_CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_paapp)
            .setContentTitle(alarm.label)
            .setContentText("Focus alarm · $timeText")
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setPriority(NotificationCompat.PRIORITY_MAX)
            .setOngoing(true)
            .setAutoCancel(false)
            .setOnlyAlertOnce(true)
            .setContentIntent(fullScreenPi)
            .addAction(0, "Snooze ${alarm.snoozeDurationMinutes}m", snoozePi)
            .addAction(0, "Dismiss", dismissPi)

        val canFullScreen = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            runCatching {
                (context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager)
                    ?.canUseFullScreenIntent() == true
            }.getOrDefault(false)
        } else {
            true
        }
        if (canFullScreen) {
            builder.setFullScreenIntent(fullScreenPi, true)
        }

        return builder.build()
    }

    @SuppressLint("MissingPermission")
    fun showFocusAlarmNotification(
        context: Context,
        alarm: FocusAlarm,
        is24Hour: Boolean = DateFormat.is24HourFormat(context),
    ) {
        if (!PermissionStatusHelper.hasNotificationsPermission(context)) return
        runCatching {
            NotificationManagerCompat.from(context)
                .notify(
                    PendingIntentIds.alarmNotificationId(alarm.id),
                    buildFocusAlarmNotification(context, alarm, is24Hour),
                )
        }
    }

    fun cancelReminderNotification(context: Context, reminderId: Long) {
        NotificationManagerCompat.from(context).cancel(PendingIntentIds.reminderNotificationId(reminderId))
    }

    fun cancelAlarmNotification(context: Context, alarmId: Long) {
        NotificationManagerCompat.from(context).cancel(PendingIntentIds.alarmNotificationId(alarmId))
    }

    @SuppressLint("MissingPermission")
    fun showCalendarEventReminderNotification(
        context: Context,
        event: CalendarEvent,
        userProfile: UserProfile,
    ) {
        if (!PermissionStatusHelper.hasNotificationsPermission(context)) return
        if (!userProfile.notificationsEnabled || !userProfile.plannerNotificationsEnabled) return
        ensureChannels(context)

        val openIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
            putExtra(EXTRA_OPEN_DESTINATION, DESTINATION_PLANNER)
            putExtra(EXTRA_CALENDAR_EVENT_ID, event.id)
        }
        val contentPi = PendingIntent.getActivity(
            context,
            PendingIntentIds.calendarEventTriggerRequestCode(event.id),
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val dismissIntent = Intent(context, CalendarEventReminderReceiver::class.java).apply {
            action = CalendarEventReminderReceiver.ACTION_DISMISS
            data = Uri.parse("paapp://calendar-event/${event.id}/dismiss")
            putExtra(EXTRA_CALENDAR_EVENT_ID, event.id)
        }
        val dismissPi = PendingIntent.getBroadcast(
            context,
            PendingIntentIds.calendarEventTriggerRequestCode(event.id) xor 0x01,
            dismissIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val is24Hour = userProfile.timeFormatPreference.resolveIs24Hour(DateFormat.is24HourFormat(context))
        val startText = FocusAlarmScheduleCalculator.formatAlarmTime(
            event.startTime.hour,
            event.startTime.minute,
            is24Hour = is24Hour,
        )
        val endText = FocusAlarmScheduleCalculator.formatAlarmTime(
            event.endTime.hour,
            event.endTime.minute,
            is24Hour = is24Hour,
        )
        val contentText = buildString {
            append("${event.category.label} · $startText–$endText")
            if (!event.description.isNullOrBlank()) {
                append(" · ${event.description}")
            }
        }

        val isSilent = userProfile.plannerNotificationType == PlannerNotificationType.QUIET_BADGE ||
            userProfile.plannerNotificationSoundUri == RingtonePickerHelper.SILENT_SENTINEL

        val builder = NotificationCompat.Builder(context, REMINDERS_CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_paapp)
            .setContentTitle(event.title)
            .setContentText(contentText)
            .setStyle(NotificationCompat.BigTextStyle().bigText(contentText))
            .setCategory(NotificationCompat.CATEGORY_EVENT)
            .setVisibility(NotificationCompat.VISIBILITY_PRIVATE)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setAutoCancel(true)
            .setSilent(isSilent)
            .setContentIntent(contentPi)
            .addAction(0, "Dismiss", dismissPi)

        if (!isSilent && !userProfile.plannerNotificationSoundUri.isNullOrBlank()) {
            RingtonePickerHelper.resolvePlaybackUri(
                context = context,
                uriString = userProfile.plannerNotificationSoundUri,
                fallbackType = RingtoneManager.TYPE_NOTIFICATION,
            )?.let { uri ->
                builder.setSound(uri)
            }
        }

        runCatching {
            NotificationManagerCompat.from(context)
                .notify(PendingIntentIds.calendarEventNotificationId(event.id), builder.build())
        }
    }

    fun cancelCalendarEventNotification(context: Context, eventId: Long) {
        NotificationManagerCompat.from(context).cancel(PendingIntentIds.calendarEventNotificationId(eventId))
    }

    fun buildActivityTrackingNotification(
        context: Context,
        session: ActivitySession,
    ): android.app.Notification {
        ensureChannels(context)

        val openIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
            putExtra(EXTRA_OPEN_DESTINATION, DESTINATION_ACTIVITY)
        }
        val contentPi = PendingIntent.getActivity(
            context,
            0x5000_0001,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val isPaused = session.status == ActivitySessionStatus.PAUSED
        val toggleActionIntent = Intent(context, ActivityTrackingService::class.java).apply {
            action = if (isPaused) ActivityTrackingService.ACTION_RESUME else ActivityTrackingService.ACTION_PAUSE
        }
        val togglePi = PendingIntent.getService(
            context,
            0x5000_0002,
            toggleActionIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val finishIntent = Intent(context, ActivityTrackingService::class.java).apply {
            action = ActivityTrackingService.ACTION_FINISH
        }
        val finishPi = PendingIntent.getService(
            context,
            0x5000_0003,
            finishIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val kmLabel = "%.2f km".format(session.distanceKm)
        val statusText = if (isPaused) {
            "Paused · $kmLabel"
        } else {
            val dur = ActivityMetricsCalculator.formatDuration(
                ActivityMetricsCalculator.currentActiveDurationMillis(session, System.currentTimeMillis()),
            )
            "$dur · $kmLabel" + if (session.routeTrackingEnabled) " · Route GPS on" else ""
        }

        return NotificationCompat.Builder(context, ACTIVITY_CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_paapp)
            .setContentTitle("${session.activityType.label} session active")
            .setContentText(statusText)
            .setOngoing(!isPaused)
            .setOnlyAlertOnce(true)
            .setSilent(true)
            .setCategory(NotificationCompat.CATEGORY_WORKOUT)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setContentIntent(contentPi)
            .addAction(0, if (isPaused) "Resume" else "Pause", togglePi)
            .addAction(0, "Finish", finishPi)
            .build()
    }

    @SuppressLint("MissingPermission")
    fun showActivityTrackingNotification(
        context: Context,
        session: ActivitySession,
    ) {
        if (!PermissionStatusHelper.hasNotificationsPermission(context)) return
        runCatching {
            NotificationManagerCompat.from(context)
                .notify(ACTIVITY_NOTIFICATION_ID, buildActivityTrackingNotification(context, session))
        }
    }

    fun cancelActivityNotification(context: Context) {
        NotificationManagerCompat.from(context).cancel(ACTIVITY_NOTIFICATION_ID)
    }
}
