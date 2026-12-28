package `in`.prashant.paapp.core.scheduling

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import `in`.prashant.paapp.PAApp
import `in`.prashant.paapp.core.notifications.PAAppNotificationManager
import kotlinx.coroutines.flow.first

class ReminderWorker(
    appContext: Context,
    params: WorkerParameters,
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val reminderId = inputData.getLong(PAAppNotificationManager.EXTRA_REMINDER_ID, -1L)
        if (reminderId <= 0L) return Result.success()

        val container = (applicationContext as? PAApp)?.appContainer ?: return Result.retry()
        val reminder = container.reminderRepository.getReminder(reminderId) ?: return Result.success()
        if (reminder.isCompleted) return Result.success()

        val profile = container.userProfileRepository.userProfile.first()
        PAAppNotificationManager.showReminderNotification(
            context = applicationContext,
            reminder = reminder,
            userProfile = profile,
        )
        return Result.success()
    }
}
