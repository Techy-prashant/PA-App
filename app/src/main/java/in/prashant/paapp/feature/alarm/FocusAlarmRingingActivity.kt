package `in`.prashant.paapp.feature.alarm

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.text.format.DateFormat
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Snooze
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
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
 * Lock-screen-friendly Focus Alarm ringing screen.
 * Supports optional on-device CameraX + ML Kit face-presence dismissal with immediate
 * camera release and guaranteed safe fallback so users are never locked out.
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
    val context = LocalContext.current
    val requiresCamera = alarm?.requireCameraDismiss ?: false
    var hasCameraPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
                PackageManager.PERMISSION_GRANTED,
        )
    }
    var cameraUnavailableReason by remember { mutableStateOf<String?>(null) }
    var useFallbackDismiss by remember { mutableStateOf(false) }

    val cameraPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { granted ->
        hasCameraPermission = granted
        if (!granted) {
            cameraUnavailableReason = "Camera permission denied — fallback dismissal enabled."
        }
    }

    val showCameraFlow = requiresCamera && !useFallbackDismiss && cameraUnavailableReason == null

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
                verticalArrangement = Arrangement.spacedBy(PAAppTheme.spacing.md),
            ) {
                Surface(
                    modifier = Modifier.size(if (showCameraFlow) 64.dp else 88.dp),
                    shape = CircleShape,
                    color = PAAppTheme.colors.alarmContainer,
                    border = BorderStroke(1.5.dp, PAAppTheme.colors.alarmAccent.copy(alpha = 0.4f)),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Rounded.Alarm,
                            contentDescription = null,
                            tint = PAAppTheme.colors.onAlarmContainer,
                            modifier = Modifier.size(if (showCameraFlow) 30.dp else 40.dp),
                        )
                    }
                }

                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(PAAppTheme.spacing.xxs),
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
                        style = MaterialTheme.typography.headlineSmall,
                        color = MaterialTheme.colorScheme.onBackground,
                        textAlign = TextAlign.Center,
                    )
                    if (alarm?.isRepeating == true) {
                        Spacer(modifier = Modifier.height(2.dp))
                        PAAppBadgePill(
                            text = RecurrenceEngine.formatWeekdaysSummary(alarm.repeatWeekdays),
                            containerColor = PAAppTheme.colors.alarmContainer,
                            contentColor = PAAppTheme.colors.onAlarmContainer,
                        )
                    }
                }

                if (showCameraFlow) {
                    if (hasCameraPermission) {
                        FacePresenceCameraPanel(
                            onFaceVerifiedForDismiss = onDismiss,
                            onCameraUnavailable = { reason -> cameraUnavailableReason = reason },
                        )
                    } else {
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = MaterialTheme.shapes.extraLarge,
                            color = PAAppTheme.colors.cardSurface,
                            border = BorderStroke(1.dp, PAAppTheme.colors.borderSubtle),
                        ) {
                            Column(
                                modifier = Modifier.padding(PAAppTheme.spacing.lg),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(PAAppTheme.spacing.sm),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.CameraAlt,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(30.dp),
                                )
                                Text(
                                    text = "Camera dismissal check",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    textAlign = TextAlign.Center,
                                )
                                Text(
                                    text = "Allow the front camera to check for face presence on-device. No photos or face data are ever saved or sent anywhere.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    textAlign = TextAlign.Center,
                                )
                                Button(
                                    onClick = { cameraPermissionLauncher.launch(Manifest.permission.CAMERA) },
                                    shape = CircleShape,
                                ) {
                                    Text("Allow camera check")
                                }
                            }
                        }
                    }
                } else if (cameraUnavailableReason != null) {
                    PAAppBadgePill(
                        text = cameraUnavailableReason!!,
                        containerColor = PAAppTheme.colors.subtleSurface,
                        contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }

                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(PAAppTheme.spacing.sm),
                ) {
                    val snoozeMinutes = alarm?.snoozeDurationMinutes ?: FocusAlarm.DEFAULT_SNOOZE_MINUTES
                    OutlinedButton(
                        onClick = onSnooze,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp),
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

                    if (!showCameraFlow) {
                        Button(
                            onClick = onDismiss,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(54.dp),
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
                    } else {
                        // Safe non-camera fallback so the user is never locked out of silencing an alarm
                        TextButton(
                            onClick = { useFallbackDismiss = true },
                            modifier = Modifier.align(Alignment.CenterHorizontally),
                        ) {
                            Text(
                                text = "Camera not working? Dismiss without camera",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
        }
    }
}
