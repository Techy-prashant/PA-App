package `in`.prashant.paapp.core.navigation

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.DirectionsWalk
import androidx.compose.material.icons.rounded.Alarm
import androidx.compose.material.icons.rounded.CheckCircleOutline
import androidx.compose.material.icons.rounded.NotificationsNone
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import `in`.prashant.paapp.core.common.QuickCreateOption
import `in`.prashant.paapp.core.data.model.ScheduledTaskItem
import `in`.prashant.paapp.core.design.PAAppBadgePill
import `in`.prashant.paapp.core.design.PAAppTheme
import `in`.prashant.paapp.core.design.ThemeMode
import `in`.prashant.paapp.core.di.AppContainer
import `in`.prashant.paapp.feature.activity.ActivityScreen
import `in`.prashant.paapp.feature.activity.ActivityViewModel
import `in`.prashant.paapp.feature.home.HomeScreen
import `in`.prashant.paapp.feature.home.HomeViewModel
import `in`.prashant.paapp.feature.planner.PlannerScreen
import `in`.prashant.paapp.feature.planner.PlannerViewModel
import `in`.prashant.paapp.feature.planner.RecurringOccurrenceSheet
import `in`.prashant.paapp.feature.planner.TaskEditorBottomSheet
import `in`.prashant.paapp.feature.planner.TaskEditorViewModel
import kotlinx.coroutines.launch
import java.time.LocalDate

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PAAppShell(
    appContainer: AppContainer,
    currentThemeMode: ThemeMode,
    onThemeModeSelected: (ThemeMode) -> Unit,
    onReplayOnboarding: () -> Unit,
    modifier: Modifier = Modifier,
    navController: NavHostController = rememberNavController(),
) {
    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentDestination = navBackStackEntry?.destination
    val selectedTopLevel = TopLevelDestination.entries.firstOrNull { dest ->
        currentDestination?.hierarchy?.any { it.route == dest.route } == true
    } ?: TopLevelDestination.HOME

    var showCreateSheet by rememberSaveable { mutableStateOf(false) }
    var showTaskEditor by rememberSaveable { mutableStateOf(false) }
    var selectedOccurrenceItem by remember { mutableStateOf<ScheduledTaskItem?>(null) }
    val snackbarHostState = remember { SnackbarHostState() }
    val coroutineScope = rememberCoroutineScope()

    val homeViewModel: HomeViewModel = viewModel(
        factory = HomeViewModel.provideFactory(
            taskRepository = appContainer.taskRepository,
            userProfileRepository = appContainer.userProfileRepository,
            shellRepository = appContainer.foundationShellRepository,
            liveLocationRepository = appContainer.liveLocationRepository,
        ),
    )
    val plannerViewModel: PlannerViewModel = viewModel(
        factory = PlannerViewModel.provideFactory(
            taskRepository = appContainer.taskRepository,
            shellRepository = appContainer.foundationShellRepository,
        ),
    )
    val activityViewModel: ActivityViewModel = viewModel(
        factory = ActivityViewModel.provideFactory(
            shellRepository = appContainer.foundationShellRepository,
            userProfileRepository = appContainer.userProfileRepository,
        ),
    )
    val taskEditorViewModel: TaskEditorViewModel = viewModel(
        factory = TaskEditorViewModel.provideFactory(
            taskRepository = appContainer.taskRepository,
        ),
    )

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
        bottomBar = {
            SignatureBottomDock(
                destinations = TopLevelDestination.entries,
                selectedDestination = selectedTopLevel,
                onNavigate = { destination ->
                    navController.navigateToTopLevel(destination)
                },
                onQuickCreateClick = { showCreateSheet = true },
            )
        },
    ) { innerPadding ->
        val bottomClearance = innerPadding.calculateBottomPadding()
        NavHost(
            navController = navController,
            startDestination = TopLevelDestination.HOME.route,
            modifier = Modifier.fillMaxSize(),
        ) {
            composable(TopLevelDestination.HOME.route) {
                val homeUiState by homeViewModel.uiState.collectAsStateWithLifecycle()
                val context = LocalContext.current
                HomeScreen(
                    uiState = homeUiState,
                    currentThemeMode = currentThemeMode,
                    onThemeModeSelected = onThemeModeSelected,
                    onSaveProfileEdits = homeViewModel::updateProfile,
                    onRefreshLocalContext = { homeViewModel.refreshLocalContext(context) },
                    onStartLocationUpdates = homeViewModel::startLocationUpdates,
                    onStopLocationUpdates = homeViewModel::stopLocationUpdates,
                    onSetMapAutoFollow = homeViewModel::setMapAutoFollow,
                    onRecalibrateHomeReference = homeViewModel::recalibrateHomeReference,
                    onResetHomeReference = homeViewModel::resetHomeReference,
                    onReplayOnboarding = onReplayOnboarding,
                    onDeleteProfileData = homeViewModel::deleteProfileData,
                    onToggleTaskCompletion = homeViewModel::toggleItemCompletion,
                    onTaskClick = { item ->
                        if (item.isRecurring) {
                            selectedOccurrenceItem = item
                        } else {
                            taskEditorViewModel.startEdit(item.sourceTask)
                            showTaskEditor = true
                        }
                    },
                    onQuickAddTask = {
                        taskEditorViewModel.startCreate(homeUiState.referenceDate)
                        showTaskEditor = true
                    },
                    onNavigateToPlanner = {
                        navController.navigateToTopLevel(TopLevelDestination.PLANNER)
                    },
                    onNavigateToActivity = {
                        navController.navigateToTopLevel(TopLevelDestination.ACTIVITY)
                    },
                    bottomContentPadding = bottomClearance,
                )
            }
            composable(TopLevelDestination.PLANNER.route) {
                val plannerUiState by plannerViewModel.uiState.collectAsStateWithLifecycle()
                PlannerScreen(
                    uiState = plannerUiState,
                    onSelectAllFilter = plannerViewModel::selectAllFilter,
                    onSelectDateFilter = plannerViewModel::selectDateFilter,
                    onPreviousWeek = plannerViewModel::previousWeek,
                    onNextWeek = plannerViewModel::nextWeek,
                    onItemClick = { item ->
                        if (item.isRecurring) {
                            selectedOccurrenceItem = item
                        } else {
                            taskEditorViewModel.startEdit(item.sourceTask)
                            showTaskEditor = true
                        }
                    },
                    onToggleItemCompletion = plannerViewModel::toggleItemCompletion,
                    bottomContentPadding = bottomClearance,
                )
            }
            composable(TopLevelDestination.ACTIVITY.route) {
                val activityUiState by activityViewModel.uiState.collectAsStateWithLifecycle()
                ActivityScreen(
                    uiState = activityUiState,
                    onHistoryDateSelected = activityViewModel::selectHistoryDate,
                    bottomContentPadding = bottomClearance,
                )
            }
        }
    }

    if (showCreateSheet) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { showCreateSheet = false },
            sheetState = sheetState,
            containerColor = PAAppTheme.colors.cardSurface,
            shape = MaterialTheme.shapes.extraLarge,
        ) {
            QuickCreateSheetContent(
                onOptionSelected = { option ->
                    showCreateSheet = false
                    when (option) {
                        QuickCreateOption.TASK -> {
                            taskEditorViewModel.startCreate()
                            showTaskEditor = true
                        }
                        QuickCreateOption.REMINDER,
                        QuickCreateOption.ALARM,
                        QuickCreateOption.ACTIVITY,
                        -> {
                            coroutineScope.launch {
                                snackbarHostState.showSnackbar(
                                    message = "${option.title} will be implemented in a future phase.",
                                )
                            }
                        }
                    }
                },
            )
        }
    }

    val occurrenceForSheet = selectedOccurrenceItem
    if (occurrenceForSheet != null) {
        RecurringOccurrenceSheet(
            item = occurrenceForSheet,
            referenceDate = remember { LocalDate.now() },
            onToggleComplete = { plannerViewModel.toggleItemCompletion(occurrenceForSheet) },
            onToggleSkip = { plannerViewModel.skipOccurrence(occurrenceForSheet) },
            onReschedule = { newDate, newTime ->
                plannerViewModel.rescheduleOccurrence(occurrenceForSheet, newDate, newTime)
            },
            onEditSeries = {
                taskEditorViewModel.startEdit(occurrenceForSheet.sourceTask)
                showTaskEditor = true
            },
            onStopFuture = { plannerViewModel.stopFutureOccurrences(occurrenceForSheet) },
            onDeleteSeries = { plannerViewModel.deleteSeries(occurrenceForSheet.seriesId) },
            onDismiss = { selectedOccurrenceItem = null },
        )
    }

    if (showTaskEditor) {
        val editorState by taskEditorViewModel.uiState.collectAsStateWithLifecycle()
        TaskEditorBottomSheet(
            uiState = editorState,
            onTitleChanged = taskEditorViewModel::onTitleChanged,
            onDescriptionChanged = taskEditorViewModel::onDescriptionChanged,
            onDateSelected = taskEditorViewModel::onDateSelected,
            onTimeSelected = taskEditorViewModel::onTimeSelected,
            onRepeatTypeSelected = taskEditorViewModel::onRepeatTypeSelected,
            onToggleRecurrenceWeekday = taskEditorViewModel::onToggleRecurrenceWeekday,
            onRecurrenceEndDateSelected = taskEditorViewModel::onRecurrenceEndDateSelected,
            onCompletionChanged = taskEditorViewModel::onCompletionChanged,
            onSaveClick = taskEditorViewModel::saveTask,
            onRequestStopFuture = taskEditorViewModel::requestStopFutureConfirmation,
            onDismissStopFutureConfirmation = taskEditorViewModel::dismissStopFutureConfirmation,
            onConfirmStopFuture = taskEditorViewModel::confirmStopFutureOccurrences,
            onRequestDelete = taskEditorViewModel::requestDeleteConfirmation,
            onDismissDeleteConfirmation = taskEditorViewModel::dismissDeleteConfirmation,
            onConfirmDelete = taskEditorViewModel::confirmDeleteTask,
            onDismiss = { showTaskEditor = false },
        )
    }
}

fun NavHostController.navigateToTopLevel(destination: TopLevelDestination) {
    navigate(destination.route) {
        popUpTo(graph.findStartDestination().id) {
            saveState = true
        }
        launchSingleTop = true
        restoreState = true
    }
}

@Composable
private fun QuickCreateSheetContent(
    onOptionSelected: (QuickCreateOption) -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(
                start = PAAppTheme.spacing.screenHorizontal,
                end = PAAppTheme.spacing.screenHorizontal,
                bottom = PAAppTheme.spacing.xxl,
            ),
        verticalArrangement = Arrangement.spacedBy(PAAppTheme.spacing.sm),
    ) {
        Text(
            text = "Quick create",
            style = MaterialTheme.typography.headlineSmall,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.semantics { heading() },
        )
        Text(
            text = "Create a local task now, or preview upcoming creation types.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(modifier = Modifier.size(PAAppTheme.spacing.xxs))

        QuickCreateOption.entries.forEach { option ->
            QuickCreateOptionRow(
                option = option,
                onClick = { onOptionSelected(option) },
            )
        }
    }
}

@Composable
private fun QuickCreateOptionRow(
    option: QuickCreateOption,
    onClick: () -> Unit,
) {
    val isReady = option == QuickCreateOption.TASK
    val (icon, containerColor, contentColor) = when (option) {
        QuickCreateOption.TASK -> Triple(
            Icons.Rounded.CheckCircleOutline,
            PAAppTheme.colors.highlight,
            PAAppTheme.colors.onHighlight,
        )
        QuickCreateOption.REMINDER -> Triple(
            Icons.Rounded.NotificationsNone,
            PAAppTheme.colors.reminderContainer,
            PAAppTheme.colors.onReminderContainer,
        )
        QuickCreateOption.ALARM -> Triple(
            Icons.Rounded.Alarm,
            PAAppTheme.colors.alarmContainer,
            PAAppTheme.colors.onAlarmContainer,
        )
        QuickCreateOption.ACTIVITY -> Triple(
            Icons.AutoMirrored.Rounded.DirectionsWalk,
            PAAppTheme.colors.activityContainer,
            PAAppTheme.colors.onActivityContainer,
        )
    }

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.medium)
            .clickable(onClick = onClick),
        shape = MaterialTheme.shapes.medium,
        color = PAAppTheme.colors.subtleSurface,
        border = BorderStroke(1.dp, PAAppTheme.colors.borderSubtle),
    ) {
        Row(
            modifier = Modifier.padding(PAAppTheme.spacing.md),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Surface(
                modifier = Modifier.size(44.dp),
                shape = CircleShape,
                color = containerColor,
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = contentColor,
                        modifier = Modifier.size(22.dp),
                    )
                }
            }
            Spacer(modifier = Modifier.width(PAAppTheme.spacing.md))
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Text(
                    text = option.title,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = option.subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Spacer(modifier = Modifier.width(PAAppTheme.spacing.xs))
            PAAppBadgePill(
                text = if (isReady) option.tag else "Soon",
                containerColor = if (isReady) containerColor else PAAppTheme.colors.cardSurface,
                contentColor = if (isReady) contentColor else MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}
