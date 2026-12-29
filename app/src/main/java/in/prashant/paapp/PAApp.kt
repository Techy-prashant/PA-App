package `in`.prashant.paapp

import android.app.Application
import `in`.prashant.paapp.core.activity.AllDayStepTracker
import `in`.prashant.paapp.core.di.AppContainer
import `in`.prashant.paapp.core.di.DefaultAppContainer
import `in`.prashant.paapp.core.notifications.PAAppNotificationManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

class PAApp : Application() {
    lateinit var appContainer: AppContainer
        private set

    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onCreate() {
        super.onCreate()
        appContainer = DefaultAppContainer(this)
        PAAppNotificationManager.ensureChannels(this)
        appScope.launch {
            runCatching {
                val reminders = appContainer.reminderRepository.getAllRemindersSnapshot()
                val alarms = appContainer.focusAlarmRepository.getAllAlarmsSnapshot()
                appContainer.reminderAlarmScheduler.rescheduleAll(reminders, alarms)
            }
            runCatching {
                val profile = appContainer.userProfileRepository.userProfile.first()
                if (profile.allDayStepTrackingEnabled) {
                    appContainer.allDayStepTracker.startListening()
                    AllDayStepTracker.schedulePeriodicSync(this@PAApp)
                    appContainer.allDayStepTracker.syncOnce()
                }
            }
        }
    }
}
