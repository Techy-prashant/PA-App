package `in`.prashant.paapp.feature.alarm

import android.os.Build
import android.os.Bundle
import android.text.format.DateFormat
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Alarm
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Snooze
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import `in`.prashant.paapp.PAApp
import `in`.prashant.paapp.core.data.model.FocusAlarm
import `in`.prashant.paapp.core.data.model.FocusAlarmScheduleCalculator
import `in`.prashant.paapp.core.data.model.RecurrenceEngine
import `in`.prashant.paapp.core.data.model.UserProfile
import `in`.prashant.paapp.core.design.PAAppBadgePill
import `in`.prashant.paapp.core.design.PAAppTheme
import `in`.prashant.paapp.core.design.ThemeMode
import `in`.prashant.paapp.core.design.WarmEditorialBackdrop
import `in`.prashant.paapp.core.design.editorialEyebrow
import `in`.prashant.paapp.core.design.tabularNumbers
import `in`.prashant.paapp.core.notifications.PAAppNotificationManager
import `in`.prashant.paapp.core.scheduling.FocusAlarmRingingService
import kotlinx.coroutines.launch

/**
 * Lock-screen-friendly Focus Alarm ringing screen launched when an alarm rings or is tapped.
 * Provides accessible, high-contrast Snooze and Dismiss controls inside PA-App's visual language.
 */
class FocusAlarmRingingActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
            setShowWhenLocked(true)
            setTurnScreenOn(true)
        }
        enableEdgeToEdge()

        val alarmId = intent?.getLongExtra(PAAppNotificationManager.EXTRA_ALARM_ID, -1L) ?: -1L
        val container = (application as PAApp).appContainer

        setContent {
            val themeMode by container.userPreferencesRepository.themeMode
                .collectAsStateWithLifecycle(initialValue = ThemeMode.SYSTEM)
            val userProfile by container.userProfileRepository.userProfile
                .collectAsStateWithLifecycle(initialValue = UserProfile())
            val allAlarms by container.focusAlarmRepository.observeAllAlarms()
                .collectAsStateWithLifecycle(initialValue = emptyList())
            val alarm = allAlarms.firstOrNull { it.id == alarmId }
            val scope = rememberCoroutineScope()
            val context = LocalContext.current
            val is24Hour = userProfile.timeFormatPreference.resolveIs24Hour(
                DateFormat.is24HourFormat(context),
            )

            LaunchedEffect(allAlarms, alarmId) {
                if (alarmId <= 0L) finish()
            }

            PAAppTheme(themeMode = themeMode) {
                FocusAlarmRingingScreen(
                    alarm = alarm,
                    is24Hour = is24Hour,
                    onSnooze = {
                        scope.launch {
                            FocusAlarmRingingService.stop(this@FocusAlarmRingingActivity)
                            PAAppNotificationManager.cancelAlarmNotification(
                                this@FocusAlarmRingingActivity,
                                alarmId,
                            )
                            container.focusAlarmRepository.snoozeAlarm(alarmId)
                            finish()
                        }
                    },
                    onDismiss = {
                        scope.launch {
                            FocusAlarmRingingService.stop(this@FocusAlarmRingingActivity)
                            PAAppNotificationManager.cancelAlarmNotification(
                                this@FocusAlarmRingingActivity,
                                alarmId,
                            )
                            container.focusAlarmRepository.dismissAlarm(alarmId)
                            finish()
                        }
                    },
                )
            }
        }
    }
}

@Composable
fun FocusAlarmRingingScreen(
    alarm: FocusAlarm?,
    onSnooze: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    is24Hour: Boolean = false,
) {
    WarmEditorialBackdrop(modifier = modifier) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(PAAppTheme.spacing.screenHorizontal),
            contentAlignment = Alignment.Center,
        ) {
            Column(
                modifier = Modifier
                    .widthIn(max = 520.dp)
                    .fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(PAAppTheme.spacing.lg),
            ) {
                Surface(
                    modifier = Modifier.size(88.dp),
                    shape = CircleShape,
                    color = PAAppTheme.colors.alarmContainer,
                    border = BorderStroke(1.5.dp, PAAppTheme.colors.alarmAccent.copy(alpha = 0.4f)),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Rounded.Alarm,
                            contentDescription = null,
                            tint = PAAppTheme.colors.onAlarmContainer,
                            modifier = Modifier.size(40.dp),
                        )
                    }
                }

                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(PAAppTheme.spacing.xs),
                ) {
                    Text(
                        text = "FOCUS ALARM",
                        style = MaterialTheme.typography.labelSmall.editorialEyebrow(),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(
                        text = alarm?.let {
                            FocusAlarmScheduleCalculator.formatAlarmTime(
                                hour = it.hour,
                                minute = it.minute,
                                is24Hour = is24Hour,
                            )
                        } ?: "Focus time",
                        style = MaterialTheme.typography.displayMedium.tabularNumbers(),
                        color = MaterialTheme.colorScheme.onBackground,
                    )
                    Text(
                        text = alarm?.label ?: "Focus session",
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onBackground,
                        textAlign = TextAlign.Center,
                    )
                    if (alarm?.isRepeating == true) {
                        Spacer(modifier = Modifier.height(4.dp))
                        PAAppBadgePill(
                            text = RecurrenceEngine.formatWeekdaysSummary(alarm.repeatWeekdays),
                            containerColor = PAAppTheme.colors.alarmContainer,
                            contentColor = PAAppTheme.colors.onAlarmContainer,
                        )
                    }
                }

                Spacer(modifier = Modifier.height(PAAppTheme.spacing.md))

                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(PAAppTheme.spacing.sm),
                ) {
                    val snoozeMinutes = alarm?.snoozeDurationMinutes ?: FocusAlarm.DEFAULT_SNOOZE_MINUTES
                    OutlinedButton(
                        onClick = onSnooze,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(54.dp),
                        shape = MaterialTheme.shapes.large,
                        border = BorderStroke(1.5.dp, PAAppTheme.colors.borderSubtle),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Icon(imageVector = Icons.Rounded.Snooze, contentDescription = null)
                            Text(
                                text = "Snooze $snoozeMinutes min",
                                style = MaterialTheme.typography.labelLarge,
                            )
                        }
                    }

                    Button(
                        onClick = onDismiss,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(56.dp),
                        shape = MaterialTheme.shapes.large,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = PAAppTheme.colors.alarmAccent,
                            contentColor = PAAppTheme.colors.onAlarmAccent,
                        ),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Icon(imageVector = Icons.Rounded.Check, contentDescription = null)
                            Text(
                                text = "Dismiss alarm",
                                style = MaterialTheme.typography.labelLarge,
                            )
                        }
                    }
                }
            }
        }
    }
}
