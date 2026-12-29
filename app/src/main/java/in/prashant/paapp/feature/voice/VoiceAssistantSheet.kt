package `in`.prashant.paapp.feature.voice

import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLocale
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import `in`.prashant.paapp.core.design.PAAppBadgePill
import `in`.prashant.paapp.core.design.PAAppTheme
import `in`.prashant.paapp.core.intelligence.HybridIntelligenceRouter
import `in`.prashant.paapp.core.intelligence.HybridRoutingOutcome
import `in`.prashant.paapp.core.permissions.PermissionStatusHelper
import `in`.prashant.paapp.core.voice.AndroidVoiceRecognizer
import `in`.prashant.paapp.core.voice.ClarificationOption
import `in`.prashant.paapp.core.voice.VoiceCommand
import `in`.prashant.paapp.core.voice.VoiceCommandExecutor
import `in`.prashant.paapp.core.voice.VoiceExecutionResult
import `in`.prashant.paapp.core.voice.VoiceLanguageOption
import kotlinx.coroutines.launch
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun VoiceAssistantSheet(
    router: HybridIntelligenceRouter,
    executor: VoiceCommandExecutor,
    quickSaveEnabled: Boolean,
    onActionFeedback: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val recognizer = remember(context) { AndroidVoiceRecognizer(context) }
    val recState by recognizer.state.collectAsStateWithLifecycle()

    var selectedLang by rememberSaveable { mutableStateOf(VoiceLanguageOption.AUTO) }
    var transcript by rememberSaveable { mutableStateOf("") }
    var hasMicPerm by remember { mutableStateOf(PermissionStatusHelper.hasRecordAudioPermission(context)) }
    var isProcessing by remember { mutableStateOf(false) }
    var pendingCommand by remember { mutableStateOf<VoiceCommand?>(null) }
    var fallbackMessage by remember { mutableStateOf<String?>(null) }
    var executionResult by remember { mutableStateOf<VoiceExecutionResult?>(null) }

    val activeLocale = LocalLocale.current.platformLocale
    val timeFmt = remember(activeLocale) { DateTimeFormatter.ofPattern("h:mm a", activeLocale) }

    fun evaluateTranscript(text: String) {
        val clean = text.trim()
        if (clean.isEmpty()) return
        scope.launch {
            isProcessing = true
            fallbackMessage = null
            executionResult = null
            pendingCommand = null
            when (val outcome = router.route(clean)) {
                is HybridRoutingOutcome.HandledLocally -> {
                    val cmd = outcome.command
                    val isQuery = cmd is VoiceCommand.QuerySchedule ||
                        cmd is VoiceCommand.QueryFitness ||
                        cmd is VoiceCommand.FindAvailableTime
                    val canAutoExecute = isQuery ||
                        (quickSaveEnabled && !cmd.requiresExplicitConfirmation && cmd !is VoiceCommand.ClarificationNeeded && cmd !is VoiceCommand.CreateLocationReminder)
                    if (canAutoExecute) {
                        val res = executor.execute(cmd)
                        executionResult = res
                        if (res is VoiceExecutionResult.ActionCompleted) {
                            onActionFeedback(res.title + ": " + res.message)
                        }
                    } else {
                        pendingCommand = cmd
                    }
                }
                is HybridRoutingOutcome.FallbackNotice -> {
                    fallbackMessage = outcome.message
                    pendingCommand = null
                }
                is HybridRoutingOutcome.CloudResult -> {
                    fallbackMessage = outcome.replySummary
                }
            }
            isProcessing = false
        }
    }

    val micPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { granted ->
        hasMicPerm = granted
        if (granted) {
            recognizer.startListening(selectedLang) { final ->
                transcript = final
                evaluateTranscript(final)
            }
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            recognizer.stopAndRelease()
        }
    }

    LaunchedEffect(recState.partialTranscript) {
        if (recState.partialTranscript.isNotBlank()) {
            transcript = recState.partialTranscript
        }
    }

    val infiniteTransition = rememberInfiniteTransition(label = "micPulse")
    val pulseScale by infiniteTransition.animateFloat(
        initialValue = 1f,
        targetValue = if (recState.isListening) 1.18f else 1f,
        animationSpec = infiniteRepeatable(tween(650), RepeatMode.Reverse),
        label = "pulseScale",
    )

    ModalBottomSheet(
        onDismissRequest = {
            recognizer.stopAndRelease()
            onDismiss()
        },
        sheetState = sheetState,
        containerColor = PAAppTheme.colors.cardSurface,
        shape = MaterialTheme.shapes.extraLarge,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = PAAppTheme.spacing.screenHorizontal, vertical = PAAppTheme.spacing.sm),
            verticalArrangement = Arrangement.spacedBy(PAAppTheme.spacing.md),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = "Voice Assistant",
                        style = MaterialTheme.typography.headlineSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.semantics { heading() },
                    )
                    Text(
                        text = when {
                            recState.isListening -> "Listening…"
                            isProcessing -> "Understanding your request…"
                            recState.isOnDevice -> "On-device speech ready · Local actions offline"
                            else -> "Speech uses device service · Local actions offline"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                IconButton(onClick = {
                    recognizer.stopAndRelease()
                    onDismiss()
                }) {
                    Icon(Icons.Rounded.Close, contentDescription = "Close assistant")
                }
            }

            // Language selector chips
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                VoiceLanguageOption.entries.forEach { lang ->
                    val selected = lang == selectedLang
                    Surface(
                        shape = CircleShape,
                        color = if (selected) PAAppTheme.colors.highlight else PAAppTheme.colors.subtleSurface,
                        border = BorderStroke(1.dp, if (selected) PAAppTheme.colors.highlight else PAAppTheme.colors.borderSubtle),
                        modifier = Modifier
                            .clip(CircleShape)
                            .clickable { selectedLang = lang },
                    ) {
                        Text(
                            text = lang.label,
                            style = MaterialTheme.typography.labelLarge,
                            color = if (selected) PAAppTheme.colors.onHighlight else MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                        )
                    }
                }
            }

            // Central Microphone Trigger
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 4.dp),
                contentAlignment = Alignment.Center,
            ) {
                Box(
                    modifier = Modifier
                        .size(86.dp)
                        .scale(pulseScale)
                        .clip(CircleShape)
                        .background(
                            if (recState.isListening) {
                                PAAppTheme.colors.alarmAccent.copy(alpha = 0.22f)
                            } else {
                                MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)
                            },
                        ),
                )
                Surface(
                    modifier = Modifier
                        .size(66.dp)
                        .clip(CircleShape)
                        .semantics {
                            contentDescription = if (recState.isListening) "Stop listening" else "Start voice command"
                        }
                        .clickable {
                            if (recState.isListening) {
                                recognizer.stopAndRelease()
                            } else if (!hasMicPerm) {
                                micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                            } else {
                                recognizer.startListening(selectedLang) { final ->
                                    transcript = final
                                    evaluateTranscript(final)
                                }
                            }
                        },
                    shape = CircleShape,
                    color = if (recState.isListening) PAAppTheme.colors.alarmAccent else MaterialTheme.colorScheme.primary,
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = if (recState.isListening) Icons.Rounded.Stop else Icons.Rounded.Mic,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onPrimary,
                            modifier = Modifier.size(30.dp),
                        )
                    }
                }
            }

            recState.errorMessage?.let { err ->
                Surface(
                    shape = MaterialTheme.shapes.medium,
                    color = PAAppTheme.colors.alarmContainer,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = err,
                        style = MaterialTheme.typography.bodySmall,
                        color = PAAppTheme.colors.onAlarmContainer,
                        modifier = Modifier.padding(PAAppTheme.spacing.sm),
                    )
                }
            }

            // Editable transcription box before saving
            OutlinedTextField(
                value = transcript,
                onValueChange = { transcript = it },
                modifier = Modifier.fillMaxWidth(),
                label = { Text("Speak or edit command") },
                placeholder = { Text("e.g., Wake me up at 6:30 tomorrow with Dhol alarm") },
                singleLine = false,
                maxLines = 3,
                shape = MaterialTheme.shapes.medium,
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                OutlinedButton(
                    onClick = {
                        transcript = ""
                        pendingCommand = null
                        executionResult = null
                        fallbackMessage = null
                        recognizer.clearError()
                    },
                    modifier = Modifier.weight(1f),
                    shape = CircleShape,
                ) {
                    Text("Clear")
                }
                Button(
                    onClick = { evaluateTranscript(transcript) },
                    enabled = transcript.isNotBlank() && !isProcessing,
                    modifier = Modifier.weight(1f),
                    shape = CircleShape,
                ) {
                    Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Understand")
                }
            }

            // Quick example chips when empty
            AnimatedVisibility(visible = transcript.isBlank() && pendingCommand == null && executionResult == null) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "Try saying",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        listOf(
                            "How many steps have I walked today?",
                            "What's my schedule tomorrow?",
                            "Kal subah 6 baje uthana",
                            "Remind me to call Rahul tomorrow at 4 PM",
                            "Tomorrow, study math from 7 to 9 AM",
                        ).forEach { sample ->
                            Surface(
                                shape = CircleShape,
                                color = PAAppTheme.colors.subtleSurface,
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .clickable {
                                        transcript = sample
                                        evaluateTranscript(sample)
                                    },
                            ) {
                                Text(
                                    text = sample,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                )
                            }
                        }
                    }
                }
            }

            // Pending Action Preview & Confirmation Card
            pendingCommand?.let { cmd ->
                when (cmd) {
                    is VoiceCommand.ClarificationNeeded -> {
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = MaterialTheme.shapes.large,
                            color = PAAppTheme.colors.reminderContainer,
                        ) {
                            Column(
                                modifier = Modifier.padding(PAAppTheme.spacing.md),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Text(
                                    text = cmd.question,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = PAAppTheme.colors.onReminderContainer,
                                )
                                if (cmd.options.isNotEmpty()) {
                                    FlowRow(
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        verticalArrangement = Arrangement.spacedBy(6.dp),
                                    ) {
                                        cmd.options.forEach { opt: ClarificationOption ->
                                            Button(
                                                onClick = {
                                                    transcript = opt.resolvedTranscript
                                                    evaluateTranscript(opt.resolvedTranscript)
                                                },
                                                shape = CircleShape,
                                                colors = ButtonDefaults.buttonColors(
                                                    containerColor = PAAppTheme.colors.highlight,
                                                    contentColor = PAAppTheme.colors.onHighlight,
                                                ),
                                            ) {
                                                Text(opt.label)
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    else -> {
                        val (badge, title, detail, isDestructive) = describeCommandPreview(cmd, timeFmt)
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = MaterialTheme.shapes.large,
                            color = if (isDestructive) PAAppTheme.colors.alarmContainer else PAAppTheme.colors.subtleSurface,
                            border = BorderStroke(1.dp, if (isDestructive) PAAppTheme.colors.alarmAccent else PAAppTheme.colors.borderSubtle),
                        ) {
                            Column(
                                modifier = Modifier.padding(PAAppTheme.spacing.md),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                PAAppBadgePill(
                                    text = badge,
                                    containerColor = PAAppTheme.colors.highlight,
                                    contentColor = PAAppTheme.colors.onHighlight,
                                )
                                Text(
                                    text = title,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                                Text(
                                    text = detail,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    OutlinedButton(
                                        onClick = { pendingCommand = null },
                                        modifier = Modifier.weight(1f),
                                        shape = CircleShape,
                                    ) {
                                        Text("Cancel")
                                    }
                                    Button(
                                        onClick = {
                                            scope.launch {
                                                isProcessing = true
                                                val res = executor.execute(cmd)
                                                executionResult = res
                                                pendingCommand = null
                                                isProcessing = false
                                                if (res is VoiceExecutionResult.ActionCompleted) {
                                                    onActionFeedback("${res.title}: ${res.message}")
                                                }
                                            }
                                        },
                                        modifier = Modifier.weight(1f),
                                        shape = CircleShape,
                                        colors = if (isDestructive) {
                                            ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                                        } else {
                                            ButtonDefaults.buttonColors()
                                        },
                                    ) {
                                        Icon(Icons.Rounded.Check, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text(if (isDestructive) "Confirm delete" else "Confirm & save")
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Hybrid AI / Offline fallback notice
            fallbackMessage?.let { msg ->
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = MaterialTheme.shapes.large,
                    color = PAAppTheme.colors.reminderContainer,
                ) {
                    Column(
                        modifier = Modifier.padding(PAAppTheme.spacing.md),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        PAAppBadgePill(
                            text = "Offline fallback",
                            containerColor = PAAppTheme.colors.cardSurface,
                            contentColor = PAAppTheme.colors.onReminderContainer,
                        )
                        Text(
                            text = msg,
                            style = MaterialTheme.typography.bodySmall,
                            color = PAAppTheme.colors.onReminderContainer,
                        )
                    }
                }
            }

            // Query / Execution Result Card
            executionResult?.let { res ->
                when (res) {
                    is VoiceExecutionResult.ActionCompleted -> {
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = MaterialTheme.shapes.large,
                            color = PAAppTheme.colors.activityContainer,
                        ) {
                            Column(
                                modifier = Modifier.padding(PAAppTheme.spacing.md),
                                verticalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                Text(res.title, style = MaterialTheme.typography.titleMedium, color = PAAppTheme.colors.onActivityContainer)
                                Text(res.message, style = MaterialTheme.typography.bodyMedium, color = PAAppTheme.colors.onActivityContainer)
                            }
                        }
                    }
                    is VoiceExecutionResult.QueryAnswered -> {
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = MaterialTheme.shapes.large,
                            color = PAAppTheme.colors.activityContainer,
                        ) {
                            Column(
                                modifier = Modifier.padding(PAAppTheme.spacing.md),
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Text(res.title, style = MaterialTheme.typography.titleMedium, color = PAAppTheme.colors.onActivityContainer)
                                Text(res.summary, style = MaterialTheme.typography.bodyMedium, color = PAAppTheme.colors.onActivityContainer)
                                res.detailLines.forEach { line ->
                                    Text("• $line", style = MaterialTheme.typography.bodySmall, color = PAAppTheme.colors.onActivityContainer.copy(alpha = 0.85f))
                                }
                            }
                        }
                    }
                    is VoiceExecutionResult.Notice -> {
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = MaterialTheme.shapes.large,
                            color = PAAppTheme.colors.subtleSurface,
                        ) {
                            Column(modifier = Modifier.padding(PAAppTheme.spacing.md)) {
                                Text(res.title, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurface)
                                Text(res.message, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                    is VoiceExecutionResult.NeedsClarification -> {
                        Text(res.question, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.error)
                    }
                    is VoiceExecutionResult.Failure -> {
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = MaterialTheme.shapes.large,
                            color = PAAppTheme.colors.alarmContainer,
                        ) {
                            Text(
                                text = res.message,
                                style = MaterialTheme.typography.bodyMedium,
                                color = PAAppTheme.colors.onAlarmContainer,
                                modifier = Modifier.padding(PAAppTheme.spacing.md),
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(PAAppTheme.spacing.sm))
        }
    }
}

private data class CommandPreviewMeta(
    val badge: String,
    val title: String,
    val detail: String,
    val isDestructive: Boolean = false,
)

private fun describeCommandPreview(
    cmd: VoiceCommand,
    timeFmt: DateTimeFormatter,
): CommandPreviewMeta = when (cmd) {
    is VoiceCommand.CreateTask -> CommandPreviewMeta(
        badge = if (cmd.alsoCreateReminder) "Task + Reminder" else "Task",
        title = cmd.title,
        detail = "${cmd.scheduledDate} · ${cmd.scheduledTime?.format(timeFmt) ?: "Untimed"}",
    )
    is VoiceCommand.CreateReminder -> CommandPreviewMeta(
        badge = "Reminder",
        title = cmd.title,
        detail = "${cmd.scheduledDate} · ${cmd.scheduledTime.format(timeFmt)}",
    )
    is VoiceCommand.CreateCalendarEvent -> CommandPreviewMeta(
        badge = "Calendar Event",
        title = cmd.title,
        detail = "${cmd.startDate} · ${cmd.startTime.format(timeFmt)} – ${cmd.endTime.format(timeFmt)}",
    )
    is VoiceCommand.CreateRecurringEvent -> CommandPreviewMeta(
        badge = if (cmd.asReminder) "Recurring Reminder" else "Recurring Schedule",
        title = cmd.title,
        detail = "${cmd.repeatWeekdays.joinToString(", ") { it.name.take(3).lowercase().replaceFirstChar(Char::titlecase) }} · ${cmd.startTime.format(timeFmt)}",
    )
    is VoiceCommand.CreateFocusAlarm -> CommandPreviewMeta(
        badge = "Focus Alarm",
        title = cmd.label,
        detail = "${LocalTime.of(cmd.hour, cmd.minute).format(timeFmt)}${cmd.soundTitle?.let { " · Sound: $it" }.orEmpty()}",
    )
    is VoiceCommand.UpdateTask -> CommandPreviewMeta(
        badge = "Update Task",
        title = "Move \"${cmd.searchKeyword}\"",
        detail = "${cmd.newDate ?: "Same date"} · ${cmd.newTime?.format(timeFmt) ?: "Same time"}",
    )
    is VoiceCommand.UpdateEvent -> CommandPreviewMeta(
        badge = "Move Event",
        title = "Reschedule \"${cmd.searchKeyword.ifBlank { "event" }}\"",
        detail = "${cmd.newDate ?: "Same date"} · ${cmd.newStartTime?.format(timeFmt) ?: "New time"}",
    )
    is VoiceCommand.UpdateReminder -> CommandPreviewMeta(
        badge = "Move Reminder",
        title = "Reschedule \"${cmd.searchKeyword}\"",
        detail = "${cmd.newDate ?: "Same date"} · ${cmd.newTime?.format(timeFmt) ?: "Same time"}",
    )
    is VoiceCommand.DeleteTask -> CommandPreviewMeta("Delete Task", "Remove \"${cmd.searchKeyword}\"?", "This cannot be undone.", true)
    is VoiceCommand.DeleteEvent -> CommandPreviewMeta("Delete Event", "Remove \"${cmd.searchKeyword}\"?", "This cannot be undone.", true)
    is VoiceCommand.DeleteAlarm -> CommandPreviewMeta("Delete Alarm", "Remove alarm ${cmd.targetHour?.let { "%02d:%02d".format(it, cmd.targetMinute ?: 0) } ?: cmd.searchKeyword}?", "This cannot be undone.", true)
    is VoiceCommand.CreateLocationReminder -> CommandPreviewMeta(
        badge = "Location Reminder",
        title = cmd.title,
        detail = "Near ${cmd.locationLabel} (requires geofencing opt-in & background location)",
    )
    else -> CommandPreviewMeta("Assistant", cmd.rawTranscript, "")
}
