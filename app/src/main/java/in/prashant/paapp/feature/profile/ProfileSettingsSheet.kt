package `in`.prashant.paapp.feature.profile

import android.Manifest
import android.app.Activity
import android.media.Ringtone
import android.media.RingtoneManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Alarm
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.Storage
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import `in`.prashant.paapp.core.data.model.DailyGoalType
import `in`.prashant.paapp.core.data.model.LocalDataRetention
import `in`.prashant.paapp.core.data.model.PlannerNotificationType
import `in`.prashant.paapp.core.data.model.ProfileAvatar
import `in`.prashant.paapp.core.data.model.UserProfile
import `in`.prashant.paapp.core.data.profile.ProfilePhotoStorage
import `in`.prashant.paapp.core.design.AvatarGalleryDialog
import `in`.prashant.paapp.core.design.PAAppBadgePill
import `in`.prashant.paapp.core.design.PAAppPrimaryButton
import `in`.prashant.paapp.core.design.PAAppTheme
import `in`.prashant.paapp.core.design.ProfileAvatarBadge
import `in`.prashant.paapp.core.design.ThemeMode
import `in`.prashant.paapp.core.design.UserAvatarView
import `in`.prashant.paapp.core.design.tabularNumbers
import `in`.prashant.paapp.core.permissions.PermissionStatusHelper
import `in`.prashant.paapp.core.permissions.RingtonePickerHelper
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

private enum class SettingsStudioTab(val label: String) {
    PROFILE("You & Goals"),
    ALERTS("Alerts & Sound"),
    DATA("Access & Data"),
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProfileSettingsSheet(
    userProfile: UserProfile,
    currentThemeMode: ThemeMode,
    onThemeModeSelected: (ThemeMode) -> Unit,
    onSaveProfileEdits: (UserProfile) -> Unit,
    onReplayOnboarding: () -> Unit,
    onDeleteProfileData: () -> Unit,
    onDismiss: () -> Unit,
    hasHomeReferenceSaved: Boolean = false,
    hasCurrentFixForRecalibration: Boolean = false,
    onRecalibrateHomeReference: () -> Unit = {},
    onResetHomeReference: () -> Unit = {},
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val context = LocalContext.current
    val haptics = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()

    var activeTab by rememberSaveable { mutableStateOf(SettingsStudioTab.PROFILE) }

    // Identity & Body state (Metric cm/kg & km only)
    var editedName by remember(userProfile) { mutableStateOf(userProfile.preferredName) }
    var editedAvatar by remember(userProfile) { mutableStateOf(userProfile.avatar) }
    var editedPhotoPath by remember(userProfile) { mutableStateOf(userProfile.profilePhotoPath) }
    var editedHeightCm by remember(userProfile) {
        mutableFloatStateOf(userProfile.heightCm ?: UserProfile.DEFAULT_HEIGHT_CM)
    }
    var hasHeightSet by remember(userProfile) { mutableStateOf(userProfile.heightCm != null) }
    var editedWeightKg by remember(userProfile) {
        mutableFloatStateOf(userProfile.weightKg ?: UserProfile.DEFAULT_WEIGHT_KG)
    }
    var hasWeightSet by remember(userProfile) { mutableStateOf(userProfile.weightKg != null) }

    // Target state (Steps OR Distance in km)
    var editedGoalType by remember(userProfile) { mutableStateOf(userProfile.dailyGoalType) }
    var editedStepGoal by remember(userProfile) { mutableIntStateOf(userProfile.dailyStepGoal) }
    var editedDistanceGoalKm by remember(userProfile) {
        mutableFloatStateOf(userProfile.dailyDistanceGoalKm)
    }

    // Visual saved micro-feedback
    var justSaved by remember { mutableStateOf(false) }
    var showDeleteConfirmation by remember { mutableStateOf(false) }
    var showAvatarGallery by rememberSaveable { mutableStateOf(false) }
    var activePreviewRingtone by remember { mutableStateOf<Ringtone?>(null) }

    DisposableEffect(Unit) {
        onDispose {
            runCatching { activePreviewRingtone?.stop() }
        }
    }

    var permissionsSnapshot by remember {
        mutableStateOf(PermissionStatusHelper.snapshot(context))
    }

    fun persistMergedProfile(transform: (UserProfile) -> UserProfile) {
        val base = userProfile.copy(
            preferredName = editedName.trim(),
            avatar = editedAvatar,
            profilePhotoPath = editedPhotoPath,
            heightCm = if (hasHeightSet) editedHeightCm.roundToInt().toFloat() else null,
            weightKg = if (hasWeightSet) ((editedWeightKg * 10f).roundToInt() / 10f) else null,
            dailyGoalType = editedGoalType,
            dailyStepGoal = editedStepGoal,
            dailyDistanceGoalKm = ((editedDistanceGoalKm * 10f).roundToInt() / 10f),
        )
        onSaveProfileEdits(transform(base))
    }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.PickVisualMedia(),
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val savedPath = ProfilePhotoStorage.savePickedPhoto(
                    context = context,
                    sourceUri = uri,
                    previousPath = editedPhotoPath,
                )
                if (savedPath != null) {
                    editedPhotoPath = savedPath
                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                    persistMergedProfile { it.copy(profilePhotoPath = savedPath) }
                }
            }
        }
    }

    val notificationsLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { granted ->
        permissionsSnapshot = PermissionStatusHelper.snapshot(context)
        persistMergedProfile { it.copy(notificationsEnabled = granted) }
    }

    val activityLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { granted ->
        permissionsSnapshot = PermissionStatusHelper.snapshot(context)
        persistMergedProfile { it.copy(activityTrackingEnabled = granted) }
    }

    val locationLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions(),
    ) { grants ->
        permissionsSnapshot = PermissionStatusHelper.snapshot(context)
        val granted = grants.values.any { it }
        persistMergedProfile { it.copy(routeTrackingEnabled = granted) }
    }

    val plannerRingtoneLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult(),
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            val picked = RingtonePickerHelper.extractPickedUri(result.data)
            val title = RingtonePickerHelper.resolveTitle(
                context = context,
                uri = picked,
                fallbackTitle = UserProfile.DEFAULT_NOTIFICATION_SOUND_TITLE,
            )
            persistMergedProfile {
                it.copy(
                    plannerNotificationSoundUri = picked?.toString() ?: RingtonePickerHelper.SILENT_SENTINEL,
                    plannerNotificationSoundTitle = title,
                )
            }
        }
    }

    val alarmRingtoneLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult(),
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            val picked = RingtonePickerHelper.extractPickedUri(result.data)
            val title = RingtonePickerHelper.resolveTitle(
                context = context,
                uri = picked,
                fallbackTitle = UserProfile.DEFAULT_ALARM_SOUND_TITLE,
            )
            persistMergedProfile {
                it.copy(
                    alarmSoundUri = picked?.toString() ?: RingtonePickerHelper.SILENT_SENTINEL,
                    alarmSoundTitle = title,
                )
            }
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = PAAppTheme.colors.cardSurface,
        shape = MaterialTheme.shapes.extraLarge,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .imePadding()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(
                    start = PAAppTheme.spacing.screenHorizontal,
                    end = PAAppTheme.spacing.screenHorizontal,
                    bottom = PAAppTheme.spacing.lg,
                ),
            verticalArrangement = Arrangement.spacedBy(PAAppTheme.spacing.md),
        ) {
            // Creative Identity Studio Header (always anchored cleanly at top)
            ProfileStudioHeader(
                displayName = editedName.ifBlank { "Companion" },
                avatar = editedAvatar,
                profilePhotoPath = editedPhotoPath,
                currentThemeMode = currentThemeMode,
                onThemeModeSelected = { mode ->
                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onThemeModeSelected(mode)
                },
                onPickPhotoClick = {
                    photoPickerLauncher.launch(
                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly),
                    )
                },
            )

            // Snappy 3-tab Switcher (eliminates endless slow scrolling)
            SettingsStudioTabBar(
                activeTab = activeTab,
                onTabSelected = { tab ->
                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    activeTab = tab
                },
            )

            AnimatedContent(
                targetState = activeTab,
                transitionSpec = { fadeIn(tween(180)) togetherWith fadeOut(tween(140)) },
                label = "settings_studio_tabs",
            ) { tab ->
                when (tab) {
                    SettingsStudioTab.PROFILE -> ProfileAndGoalsPane(
                        editedName = editedName,
                        onNameChange = { editedName = it },
                        editedAvatar = editedAvatar,
                        onAvatarSelected = {
                            editedAvatar = it
                            if (editedPhotoPath != null) {
                                val old = editedPhotoPath
                                editedPhotoPath = null
                                scope.launch { ProfilePhotoStorage.deletePhoto(old) }
                            }
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        },
                        hasCustomPhoto = editedPhotoPath != null,
                        onOpenGallery = { showAvatarGallery = true },
                        onRemovePhoto = {
                            val old = editedPhotoPath
                            editedPhotoPath = null
                            scope.launch { ProfilePhotoStorage.deletePhoto(old) }
                            persistMergedProfile { it.copy(profilePhotoPath = null) }
                        },
                        heightCm = editedHeightCm,
                        hasHeightSet = hasHeightSet,
                        onHeightChange = {
                            hasHeightSet = true
                            editedHeightCm = it
                        },
                        weightKg = editedWeightKg,
                        hasWeightSet = hasWeightSet,
                        onWeightChange = {
                            hasWeightSet = true
                            editedWeightKg = it
                        },
                        goalType = editedGoalType,
                        onGoalTypeChange = {
                            editedGoalType = it
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        },
                        stepGoal = editedStepGoal,
                        onStepGoalChange = { editedStepGoal = it },
                        distanceGoalKm = editedDistanceGoalKm,
                        onDistanceGoalChange = { editedDistanceGoalKm = it },
                        justSaved = justSaved,
                        onUpdateProfile = {
                            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                            persistMergedProfile { it }
                            justSaved = true
                            scope.launch {
                                delay(1_600)
                                justSaved = false
                            }
                        },
                    )

                    SettingsStudioTab.ALERTS -> AlertsAndSoundsPane(
                        userProfile = userProfile,
                        notificationsPermissionGranted = permissionsSnapshot.notificationsGranted,
                        exactAlarmsPermissionGranted = permissionsSnapshot.exactAlarmsGranted,
                        onMasterNotificationsToggle = { enable ->
                            if (enable && !permissionsSnapshot.notificationsGranted) {
                                val perm = PermissionStatusHelper.notificationsPermissionNameOrNull()
                                if (perm != null) {
                                    notificationsLauncher.launch(perm)
                                    return@AlertsAndSoundsPane
                                }
                            }
                            persistMergedProfile { it.copy(notificationsEnabled = enable) }
                        },
                        onPlannerToggle = { enabled ->
                            persistMergedProfile { it.copy(plannerNotificationsEnabled = enabled) }
                        },
                        onPlannerTypeSelected = { type ->
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            persistMergedProfile { it.copy(plannerNotificationType = type) }
                        },
                        onPickPlannerSound = {
                            plannerRingtoneLauncher.launch(
                                RingtonePickerHelper.createPickerIntent(
                                    type = RingtoneManager.TYPE_NOTIFICATION,
                                    title = "Planner notification sound",
                                    existingUriString = userProfile.plannerNotificationSoundUri,
                                ),
                            )
                        },
                        onPreviewPlannerSound = {
                            runCatching { activePreviewRingtone?.stop() }
                            activePreviewRingtone = RingtonePickerHelper.playPreview(
                                context = context,
                                uriString = userProfile.plannerNotificationSoundUri,
                                type = RingtoneManager.TYPE_NOTIFICATION,
                            )
                        },
                        onAlarmToggle = { enabled ->
                            persistMergedProfile { it.copy(alarmNotificationsEnabled = enabled) }
                        },
                        onPickAlarmSound = {
                            alarmRingtoneLauncher.launch(
                                RingtonePickerHelper.createPickerIntent(
                                    type = RingtoneManager.TYPE_ALARM,
                                    title = "Alarm sound",
                                    existingUriString = userProfile.alarmSoundUri,
                                ),
                            )
                        },
                        onPreviewAlarmSound = {
                            runCatching { activePreviewRingtone?.stop() }
                            activePreviewRingtone = RingtonePickerHelper.playPreview(
                                context = context,
                                uriString = userProfile.alarmSoundUri,
                                type = RingtoneManager.TYPE_ALARM,
                            )
                        },
                        onOpenExactAlarmSettings = {
                            runCatching {
                                context.startActivity(PermissionStatusHelper.exactAlarmSettingsIntent(context))
                            }
                        },
                    )

                    SettingsStudioTab.DATA -> AccessAndRetentionPane(
                        userProfile = userProfile,
                        notificationsGranted = permissionsSnapshot.notificationsGranted,
                        activityGranted = permissionsSnapshot.activityRecognitionGranted,
                        locationGranted = permissionsSnapshot.locationGranted,
                        onToggleNotifications = { enable ->
                            if (enable && !permissionsSnapshot.notificationsGranted) {
                                val perm = PermissionStatusHelper.notificationsPermissionNameOrNull()
                                if (perm != null) notificationsLauncher.launch(perm)
                            } else {
                                persistMergedProfile { it.copy(notificationsEnabled = enable) }
                            }
                        },
                        onToggleActivityRecognition = { enable ->
                            if (enable && !permissionsSnapshot.activityRecognitionGranted) {
                                val perm = PermissionStatusHelper.activityPermissionNameOrNull()
                                if (perm != null) activityLauncher.launch(perm)
                            } else {
                                persistMergedProfile { it.copy(activityTrackingEnabled = enable) }
                            }
                        },
                        onToggleLocation = { enable ->
                            if (enable && !permissionsSnapshot.locationGranted) {
                                locationLauncher.launch(
                                    arrayOf(
                                        Manifest.permission.ACCESS_FINE_LOCATION,
                                        Manifest.permission.ACCESS_COARSE_LOCATION,
                                    ),
                                )
                            } else {
                                persistMergedProfile { it.copy(routeTrackingEnabled = enable) }
                            }
                        },
                        onOpenAppSettings = {
                            runCatching {
                                context.startActivity(PermissionStatusHelper.appSettingsIntent(context))
                            }
                        },
                        onRetentionSelected = { retention ->
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            persistMergedProfile { it.copy(localDataRetention = retention) }
                        },
                        hasHomeReferenceSaved = hasHomeReferenceSaved,
                        hasCurrentFixForRecalibration = hasCurrentFixForRecalibration,
                        onRecalibrateHomeReference = {
                            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                            onRecalibrateHomeReference()
                        },
                        onResetHomeReference = {
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onResetHomeReference()
                        },
                    )
                }
            }

            HorizontalDivider(color = PAAppTheme.colors.borderSubtle)

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                TextButton(
                    onClick = {
                        onDismiss()
                        onReplayOnboarding()
                    },
                ) {
                    Text("Replay welcome")
                }
                TextButton(onClick = { showDeleteConfirmation = true }) {
                    Icon(
                        imageVector = Icons.Rounded.DeleteOutline,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.error,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = "Delete profile",
                        color = MaterialTheme.colorScheme.error,
                    )
                }
            }
        }
    }

    if (showDeleteConfirmation) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirmation = false },
            title = { Text("Delete personal profile?") },
            text = {
                Text(
                    "Removes your stored photo, username, body metrics, alert sounds, and preferences from this device. Your tasks stay safe.",
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showDeleteConfirmation = false
                        onDeleteProfileData()
                        onDismiss()
                    },
                ) {
                    Text("Delete", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteConfirmation = false }) {
                    Text("Cancel")
                }
            },
        )
    }

    if (showAvatarGallery) {
        AvatarGalleryDialog(
            selectedAvatar = editedAvatar,
            hasCustomPhoto = editedPhotoPath != null,
            onSelectAvatar = { avatar ->
                editedAvatar = avatar
                if (editedPhotoPath != null) {
                    val old = editedPhotoPath
                    editedPhotoPath = null
                    scope.launch { ProfilePhotoStorage.deletePhoto(old) }
                }
            },
            onUploadCustomPhoto = {
                photoPickerLauncher.launch(
                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly),
                )
            },
            onDismiss = { showAvatarGallery = false },
        )
    }
}

@Composable
private fun ProfileStudioHeader(
    displayName: String,
    avatar: ProfileAvatar,
    profilePhotoPath: String?,
    currentThemeMode: ThemeMode,
    onThemeModeSelected: (ThemeMode) -> Unit,
    onPickPhotoClick: () -> Unit,
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.extraLarge,
        color = PAAppTheme.colors.heroBanner,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(PAAppTheme.spacing.md),
            verticalArrangement = Arrangement.spacedBy(PAAppTheme.spacing.sm),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(PAAppTheme.spacing.md),
            ) {
                Box(
                    modifier = Modifier
                        .size(66.dp)
                        .clickable(onClick = onPickPhotoClick),
                    contentAlignment = Alignment.Center,
                ) {
                    UserAvatarView(
                        avatar = avatar,
                        profilePhotoPath = profilePhotoPath,
                        size = 64.dp,
                    )
                    Surface(
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .size(24.dp),
                        shape = CircleShape,
                        color = PAAppTheme.colors.highlight,
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Rounded.CameraAlt,
                                contentDescription = "Change profile photo",
                                tint = PAAppTheme.colors.onHighlight,
                                modifier = Modifier.size(13.dp),
                            )
                        }
                    }
                }

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = displayName,
                        style = MaterialTheme.typography.headlineSmall,
                        color = PAAppTheme.colors.onHeroBanner,
                        modifier = Modifier.semantics { heading() },
                    )
                    Text(
                        text = "Tap PFP to upload photo · Local only",
                        style = MaterialTheme.typography.bodySmall,
                        color = PAAppTheme.colors.onHeroBanner.copy(alpha = 0.72f),
                    )
                }
            }

            // Fast theme pills directly inside studio header
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                ThemeMode.entries.forEach { mode ->
                    val selected = mode == currentThemeMode
                    Surface(
                        modifier = Modifier
                            .weight(1f)
                            .clip(CircleShape)
                            .clickable { onThemeModeSelected(mode) },
                        shape = CircleShape,
                        color = if (selected) {
                            PAAppTheme.colors.highlight
                        } else {
                            PAAppTheme.colors.onHeroBanner.copy(alpha = 0.12f)
                        },
                    ) {
                        Text(
                            text = mode.label,
                            style = MaterialTheme.typography.labelMedium,
                            color = if (selected) PAAppTheme.colors.onHighlight else PAAppTheme.colors.onHeroBanner,
                            modifier = Modifier
                                .padding(vertical = 7.dp)
                                .fillMaxWidth(),
                            textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SettingsStudioTabBar(
    activeTab: SettingsStudioTab,
    onTabSelected: (SettingsStudioTab) -> Unit,
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = CircleShape,
        color = PAAppTheme.colors.subtleSurface,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(4.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            SettingsStudioTab.entries.forEach { tab ->
                val selected = tab == activeTab
                val bg by animateColorAsState(
                    targetValue = if (selected) PAAppTheme.colors.cardSurface else PAAppTheme.colors.subtleSurface,
                    label = "settings_tab_bg",
                )
                Surface(
                    modifier = Modifier
                        .weight(1f)
                        .clip(CircleShape)
                        .clickable { onTabSelected(tab) },
                    shape = CircleShape,
                    color = bg,
                    border = if (selected) BorderStroke(1.dp, PAAppTheme.colors.borderSubtle) else null,
                ) {
                    Text(
                        text = tab.label,
                        style = MaterialTheme.typography.labelMedium,
                        color = if (selected) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                        modifier = Modifier.padding(vertical = 9.dp, horizontal = 6.dp),
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ProfileAndGoalsPane(
    editedName: String,
    onNameChange: (String) -> Unit,
    editedAvatar: ProfileAvatar,
    onAvatarSelected: (ProfileAvatar) -> Unit,
    hasCustomPhoto: Boolean,
    onOpenGallery: () -> Unit,
    onRemovePhoto: () -> Unit,
    heightCm: Float,
    hasHeightSet: Boolean,
    onHeightChange: (Float) -> Unit,
    weightKg: Float,
    hasWeightSet: Boolean,
    onWeightChange: (Float) -> Unit,
    goalType: DailyGoalType,
    onGoalTypeChange: (DailyGoalType) -> Unit,
    stepGoal: Int,
    onStepGoalChange: (Int) -> Unit,
    distanceGoalKm: Float,
    onDistanceGoalChange: (Float) -> Unit,
    justSaved: Boolean,
    onUpdateProfile: () -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(PAAppTheme.spacing.md)) {
        OutlinedTextField(
            value = editedName,
            onValueChange = onNameChange,
            modifier = Modifier.fillMaxWidth(),
            label = { Text("Username") },
            placeholder = { Text("How PA-App greets you") },
            singleLine = true,
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
            shape = MaterialTheme.shapes.medium,
        )

        // PFP quick gallery carousel + full 18-avatar gallery drawer
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "Avatar gallery",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (hasCustomPhoto) {
                    TextButton(onClick = onRemovePhoto) {
                        Text("Remove photo", color = MaterialTheme.colorScheme.error)
                    }
                }
                Surface(
                    modifier = Modifier
                        .clip(CircleShape)
                        .clickable(onClick = onOpenGallery),
                    shape = CircleShape,
                    color = PAAppTheme.colors.reminderContainer,
                ) {
                    Text(
                        text = "Browse (${ProfileAvatar.entries.size})",
                        style = MaterialTheme.typography.labelSmall,
                        color = PAAppTheme.colors.onReminderContainer,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                    )
                }
            }
        }

        LazyRow(
            horizontalArrangement = Arrangement.spacedBy(PAAppTheme.spacing.xs),
        ) {
            items(
                items = ProfileAvatar.entries,
                key = { it.name },
            ) { avatar ->
                val selected = !hasCustomPhoto && avatar == editedAvatar
                Surface(
                    modifier = Modifier
                        .clip(MaterialTheme.shapes.medium)
                        .clickable { onAvatarSelected(avatar) },
                    shape = MaterialTheme.shapes.medium,
                    color = if (selected) PAAppTheme.colors.highlight.copy(alpha = 0.45f) else PAAppTheme.colors.subtleSurface,
                    border = BorderStroke(
                        width = if (selected) 1.5.dp else 1.dp,
                        color = if (selected) MaterialTheme.colorScheme.primary else PAAppTheme.colors.borderSubtle,
                    ),
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        ProfileAvatarBadge(avatar = avatar, size = 44.dp)
                        Text(
                            text = avatar.label,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                }
            }
        }

        // Fast interactive Height (cm) & Weight (kg) sliders
        InteractiveMetricSliderCard(
            label = "Height",
            valueDisplay = if (hasHeightSet) "${heightCm.roundToInt()} cm" else "Set (${heightCm.roundToInt()} cm)",
            value = heightCm,
            valueRange = 120f..220f,
            onValueChange = onHeightChange,
            onStep = { delta -> onHeightChange((heightCm + delta).coerceIn(120f, 220f)) },
        )

        InteractiveMetricSliderCard(
            label = "Weight",
            valueDisplay = if (hasWeightSet) "${((weightKg * 10f).roundToInt() / 10f)} kg" else "Set (${weightKg.roundToInt()} kg)",
            value = weightKg,
            valueRange = 35f..150f,
            onValueChange = onWeightChange,
            onStep = { delta -> onWeightChange((weightKg + delta).coerceIn(35f, 150f)) },
        )

        // Daily Target: Steps OR Distance (km only!)
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = MaterialTheme.shapes.large,
            color = PAAppTheme.colors.subtleSurface,
        ) {
            Column(
                modifier = Modifier.padding(PAAppTheme.spacing.md),
                verticalArrangement = Arrangement.spacedBy(PAAppTheme.spacing.sm),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column {
                        Text(
                            text = "Daily movement target",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            text = "Kilometer metric only (km)",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        DailyGoalType.entries.forEach { type ->
                            val selected = type == goalType
                            Surface(
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .clickable { onGoalTypeChange(type) },
                                shape = CircleShape,
                                color = if (selected) PAAppTheme.colors.highlight else PAAppTheme.colors.cardSurface,
                            ) {
                                Text(
                                    text = type.label,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (selected) PAAppTheme.colors.onHighlight else MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                )
                            }
                        }
                    }
                }

                if (goalType == DailyGoalType.STEPS) {
                    Text(
                        text = "%,d steps".format(stepGoal),
                        style = MaterialTheme.typography.headlineSmall.tabularNumbers(),
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Slider(
                        value = stepGoal.toFloat(),
                        onValueChange = { onStepGoalChange((it / 500f).roundToInt() * 500) },
                        valueRange = 2_000f..20_000f,
                        colors = SliderDefaults.colors(
                            thumbColor = MaterialTheme.colorScheme.primary,
                            activeTrackColor = MaterialTheme.colorScheme.primary,
                        ),
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        listOf(4_000, 6_000, 8_000, 10_000, 12_000).forEach { preset ->
                            PresetChip(
                                label = "${preset / 1000}k",
                                selected = stepGoal == preset,
                                onClick = { onStepGoalChange(preset) },
                            )
                        }
                    }
                } else {
                    val snappedKm = ((distanceGoalKm * 2f).roundToInt() / 2f)
                    Text(
                        text = "%.1f km".format(snappedKm),
                        style = MaterialTheme.typography.headlineSmall.tabularNumbers(),
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Slider(
                        value = snappedKm,
                        onValueChange = { onDistanceGoalChange((it * 2f).roundToInt() / 2f) },
                        valueRange = 1f..20f,
                        colors = SliderDefaults.colors(
                            thumbColor = MaterialTheme.colorScheme.secondary,
                            activeTrackColor = MaterialTheme.colorScheme.secondary,
                        ),
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        listOf(2f, 4f, 5f, 8f, 10f, 15f).forEach { presetKm ->
                            PresetChip(
                                label = "${presetKm.roundToInt()} km",
                                selected = snappedKm == presetKm,
                                onClick = { onDistanceGoalChange(presetKm) },
                            )
                        }
                    }
                }
            }
        }

        PAAppPrimaryButton(
            text = if (justSaved) "Profile updated" else "Update profile",
            onClick = onUpdateProfile,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AlertsAndSoundsPane(
    userProfile: UserProfile,
    notificationsPermissionGranted: Boolean,
    exactAlarmsPermissionGranted: Boolean,
    onMasterNotificationsToggle: (Boolean) -> Unit,
    onPlannerToggle: (Boolean) -> Unit,
    onPlannerTypeSelected: (PlannerNotificationType) -> Unit,
    onPickPlannerSound: () -> Unit,
    onPreviewPlannerSound: () -> Unit,
    onAlarmToggle: (Boolean) -> Unit,
    onPickAlarmSound: () -> Unit,
    onPreviewAlarmSound: () -> Unit,
    onOpenExactAlarmSettings: () -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(PAAppTheme.spacing.md)) {
        // Master Notifications Switch
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = MaterialTheme.shapes.large,
            color = PAAppTheme.colors.reminderContainer,
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(PAAppTheme.spacing.md),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(PAAppTheme.spacing.sm),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.NotificationsActive,
                        contentDescription = null,
                        tint = PAAppTheme.colors.onReminderContainer,
                    )
                    Column {
                        Text(
                            text = "Overall notifications",
                            style = MaterialTheme.typography.titleSmall,
                            color = PAAppTheme.colors.onReminderContainer,
                        )
                        Text(
                            text = if (notificationsPermissionGranted) "OS permission active" else "Tap switch to allow OS notifications",
                            style = MaterialTheme.typography.bodySmall,
                            color = PAAppTheme.colors.onReminderContainer.copy(alpha = 0.8f),
                        )
                    }
                }
                Switch(
                    checked = userProfile.notificationsEnabled && notificationsPermissionGranted,
                    onCheckedChange = onMasterNotificationsToggle,
                )
            }
        }

        // Planner Notifications + Type + Sound
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = MaterialTheme.shapes.large,
            color = PAAppTheme.colors.subtleSurface,
        ) {
            Column(
                modifier = Modifier.padding(PAAppTheme.spacing.md),
                verticalArrangement = Arrangement.spacedBy(PAAppTheme.spacing.sm),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(PAAppTheme.spacing.xs),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Tune,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp),
                        )
                        Text(
                            text = "Planner notification",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                    Switch(
                        checked = userProfile.plannerNotificationsEnabled,
                        onCheckedChange = onPlannerToggle,
                    )
                }

                AnimatedVisibility(visible = userProfile.plannerNotificationsEnabled) {
                    Column(verticalArrangement = Arrangement.spacedBy(PAAppTheme.spacing.sm)) {
                        Text(
                            text = "Notification type",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            PlannerNotificationType.entries.forEach { type ->
                                val selected = type == userProfile.plannerNotificationType
                                PresetChip(
                                    label = type.label,
                                    selected = selected,
                                    onClick = { onPlannerTypeSelected(type) },
                                )
                            }
                        }

                        SoundPickerRow(
                            label = "Planner sound",
                            soundTitle = userProfile.plannerNotificationSoundTitle,
                            onPickSound = onPickPlannerSound,
                            onPreviewSound = onPreviewPlannerSound,
                        )
                    }
                }
            }
        }

        // Alarm Notification + Alarm Sound
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = MaterialTheme.shapes.large,
            color = PAAppTheme.colors.alarmContainer,
        ) {
            Column(
                modifier = Modifier.padding(PAAppTheme.spacing.md),
                verticalArrangement = Arrangement.spacedBy(PAAppTheme.spacing.sm),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(PAAppTheme.spacing.xs),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Alarm,
                            contentDescription = null,
                            tint = PAAppTheme.colors.onAlarmContainer,
                            modifier = Modifier.size(18.dp),
                        )
                        Column {
                            Text(
                                text = "Alarm notification",
                                style = MaterialTheme.typography.titleSmall,
                                color = PAAppTheme.colors.onAlarmContainer,
                            )
                            Text(
                                text = if (exactAlarmsPermissionGranted) "Exact alarm ready" else "Exact alarm access recommended",
                                style = MaterialTheme.typography.bodySmall,
                                color = PAAppTheme.colors.onAlarmContainer.copy(alpha = 0.8f),
                            )
                        }
                    }
                    Switch(
                        checked = userProfile.alarmNotificationsEnabled,
                        onCheckedChange = onAlarmToggle,
                    )
                }

                AnimatedVisibility(visible = userProfile.alarmNotificationsEnabled) {
                    Column(verticalArrangement = Arrangement.spacedBy(PAAppTheme.spacing.xs)) {
                        SoundPickerRow(
                            label = "Alarm sound",
                            soundTitle = userProfile.alarmSoundTitle,
                            onPickSound = onPickAlarmSound,
                            onPreviewSound = onPreviewAlarmSound,
                        )
                        if (!exactAlarmsPermissionGranted) {
                            TextButton(onClick = onOpenExactAlarmSettings) {
                                Text("Review Android exact alarm access")
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AccessAndRetentionPane(
    userProfile: UserProfile,
    notificationsGranted: Boolean,
    activityGranted: Boolean,
    locationGranted: Boolean,
    onToggleNotifications: (Boolean) -> Unit,
    onToggleActivityRecognition: (Boolean) -> Unit,
    onToggleLocation: (Boolean) -> Unit,
    onOpenAppSettings: () -> Unit,
    onRetentionSelected: (LocalDataRetention) -> Unit,
    hasHomeReferenceSaved: Boolean,
    hasCurrentFixForRecalibration: Boolean,
    onRecalibrateHomeReference: () -> Unit,
    onResetHomeReference: () -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(PAAppTheme.spacing.md)) {
        // Permissions Card
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = MaterialTheme.shapes.large,
            color = PAAppTheme.colors.subtleSurface,
        ) {
            Column(
                modifier = Modifier.padding(PAAppTheme.spacing.md),
                verticalArrangement = Arrangement.spacedBy(PAAppTheme.spacing.xs),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "Permissions",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    TextButton(onClick = onOpenAppSettings) {
                        Text("OS settings")
                    }
                }

                PermissionSwitchRow(
                    label = "Overall notifications",
                    subtitle = if (notificationsGranted) "Granted" else "Not granted",
                    checked = notificationsGranted && userProfile.notificationsEnabled,
                    onCheckedChange = onToggleNotifications,
                )
                PermissionSwitchRow(
                    label = "Activity recognition",
                    subtitle = if (activityGranted) "Step sensor ready" else "Required for step counting",
                    checked = activityGranted && userProfile.activityTrackingEnabled,
                    onCheckedChange = onToggleActivityRecognition,
                )
                PermissionSwitchRow(
                    label = "Location (local 2D map)",
                    subtitle = if (locationGranted) {
                        "Local streets & adaptive zoom enabled"
                    } else {
                        "Off until you opt in (precise mode recommended)"
                    },
                    checked = locationGranted && userProfile.routeTrackingEnabled,
                    onCheckedChange = onToggleLocation,
                )

                if (locationGranted || hasHomeReferenceSaved) {
                    HorizontalDivider(
                        modifier = Modifier.padding(vertical = 4.dp),
                        color = PAAppTheme.colors.borderSubtle,
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Home map reference",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Text(
                                text = if (hasHomeReferenceSaved) {
                                    "Saved locally for distance-based zoom"
                                } else {
                                    "Locks automatically on your first location fix"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            if (hasCurrentFixForRecalibration) {
                                TextButton(onClick = onRecalibrateHomeReference) {
                                    Text("Recalibrate")
                                }
                            } else if (hasHomeReferenceSaved) {
                                TextButton(onClick = onResetHomeReference) {
                                    Text("Reset")
                                }
                            }
                        }
                    }
                }
            }
        }

        // Data & Usage Local Retention Card
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = MaterialTheme.shapes.large,
            color = PAAppTheme.colors.cardSurface,
            border = BorderStroke(1.dp, PAAppTheme.colors.borderSubtle),
        ) {
            Column(
                modifier = Modifier.padding(PAAppTheme.spacing.md),
                verticalArrangement = Arrangement.spacedBy(PAAppTheme.spacing.sm),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(PAAppTheme.spacing.xs),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Storage,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.secondary,
                        modifier = Modifier.size(18.dp),
                    )
                    Column {
                        Text(
                            text = "Data & usage (Local storage)",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            text = "How long history stays on this device",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    LocalDataRetention.entries.forEach { option ->
                        val selected = option == userProfile.localDataRetention
                        Surface(
                            modifier = Modifier
                                .heightIn(min = 40.dp)
                                .clip(MaterialTheme.shapes.medium)
                                .clickable { onRetentionSelected(option) },
                            shape = MaterialTheme.shapes.medium,
                            color = if (selected) PAAppTheme.colors.highlight else PAAppTheme.colors.subtleSurface,
                            border = BorderStroke(
                                width = 1.dp,
                                color = if (selected) PAAppTheme.colors.illustrationInk else PAAppTheme.colors.borderSubtle,
                            ),
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                if (selected) {
                                    Icon(
                                        imageVector = Icons.Rounded.Check,
                                        contentDescription = null,
                                        tint = PAAppTheme.colors.onHighlight,
                                        modifier = Modifier.size(14.dp),
                                    )
                                }
                                Text(
                                    text = option.label,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (selected) PAAppTheme.colors.onHighlight else MaterialTheme.colorScheme.onSurface,
                                )
                            }
                        }
                    }
                }

                PAAppBadgePill(
                    text = "Keeping ${userProfile.localDataRetention.label} · ${userProfile.localDataRetention.footprintHint} footprint",
                    containerColor = PAAppTheme.colors.activityContainer,
                    contentColor = PAAppTheme.colors.onActivityContainer,
                )
            }
        }
    }
}

@Composable
private fun InteractiveMetricSliderCard(
    label: String,
    valueDisplay: String,
    value: Float,
    valueRange: ClosedFloatingPointRange<Float>,
    onValueChange: (Float) -> Unit,
    onStep: (Float) -> Unit,
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.medium,
        color = PAAppTheme.colors.subtleSurface,
    ) {
        Column(
            modifier = Modifier.padding(horizontal = PAAppTheme.spacing.md, vertical = PAAppTheme.spacing.xs),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    IconButton(
                        onClick = { onStep(-1f) },
                        modifier = Modifier.size(32.dp),
                    ) {
                        Icon(Icons.Rounded.Remove, contentDescription = "Decrease $label", modifier = Modifier.size(16.dp))
                    }
                    Text(
                        text = valueDisplay,
                        style = MaterialTheme.typography.titleSmall.tabularNumbers(),
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    IconButton(
                        onClick = { onStep(1f) },
                        modifier = Modifier.size(32.dp),
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = "Increase $label", modifier = Modifier.size(16.dp))
                    }
                }
            }
            Slider(
                value = value.coerceIn(valueRange.start, valueRange.endInclusive),
                onValueChange = onValueChange,
                valueRange = valueRange,
                colors = SliderDefaults.colors(
                    thumbColor = MaterialTheme.colorScheme.primary,
                    activeTrackColor = MaterialTheme.colorScheme.primary,
                ),
            )
        }
    }
}

@Composable
private fun SoundPickerRow(
    label: String,
    soundTitle: String,
    onPickSound: () -> Unit,
    onPreviewSound: () -> Unit,
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.medium)
            .clickable(onClick = onPickSound),
        shape = MaterialTheme.shapes.medium,
        color = PAAppTheme.colors.cardSurface,
        border = BorderStroke(1.dp, PAAppTheme.colors.borderSubtle),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = PAAppTheme.spacing.sm, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(
                modifier = Modifier.weight(1f),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(PAAppTheme.spacing.xs),
            ) {
                Icon(
                    imageVector = Icons.Rounded.MusicNote,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(18.dp),
                )
                Column {
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(
                        text = soundTitle,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onPreviewSound, modifier = Modifier.size(36.dp)) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.VolumeUp,
                        contentDescription = "Preview $label",
                        tint = MaterialTheme.colorScheme.secondary,
                        modifier = Modifier.size(18.dp),
                    )
                }
                Icon(
                    imageVector = Icons.Rounded.GraphicEq,
                    contentDescription = "Change sound",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(18.dp),
                )
            }
        }
    }
}

@Composable
private fun PermissionSwitchRow(
    label: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = label,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

@Composable
private fun PresetChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    Surface(
        modifier = Modifier
            .clip(CircleShape)
            .clickable(onClick = onClick),
        shape = CircleShape,
        color = if (selected) PAAppTheme.colors.highlight else PAAppTheme.colors.cardSurface,
        border = BorderStroke(
            1.dp,
            if (selected) PAAppTheme.colors.illustrationInk else PAAppTheme.colors.borderSubtle,
        ),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = if (selected) PAAppTheme.colors.onHighlight else MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
        )
    }
}
