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
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.DirectionsWalk
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Alarm
import androidx.compose.material.icons.rounded.CheckCircleOutline
import androidx.compose.material.icons.rounded.NotificationsNone
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.FloatingActionButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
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
import `in`.prashant.paapp.R
import `in`.prashant.paapp.core.common.QuickCreateOption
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
import `in`.prashant.paapp.feature.planner.TaskEditorBottomSheet
import `in`.prashant.paapp.feature.planner.TaskEditorViewModel
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PAAppShell(
    appContainer: AppContainer,
    currentThemeMode: ThemeMode,
    onThemeModeSelected: (ThemeMode) -> Unit,
    modifier: Modifier = Modifier,
    navController: NavHostController = rememberNavController(),
) {
    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentDestination = navBackStackEntry?.destination
    var showCreateSheet by rememberSaveable { mutableStateOf(false) }
    var showTaskEditor by rememberSaveable { mutableStateOf(false) }
    val snackbarHostState = remember { SnackbarHostState() }
    val coroutineScope = rememberCoroutineScope()

    val homeViewModel: HomeViewModel = viewModel(
        factory = HomeViewModel.provideFactory(
            taskRepository = appContainer.taskRepository,
            shellRepository = appContainer.foundationShellRepository,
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
            PAAppBottomBar(
                destinations = TopLevelDestination.entries,
                isSelected = { destination ->
                    currentDestination?.hierarchy?.any { it.route == destination.route } == true
                },
                onNavigate = { destination ->
                    navController.navigateToTopLevel(destination)
                },
            )
        },
        floatingActionButton = {
            FloatingActionButton(
                onClick = { showCreateSheet = true },
                shape = CircleShape,
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                elevation = FloatingActionButtonDefaults.elevation(
                    defaultElevation = 2.dp,
                    pressedElevation = 4.dp,
                ),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Add,
                    contentDescription = stringResource(R.string.fab_quick_create_description),
                    modifier = Modifier.size(26.dp),
                )
            }
        },
    ) { innerPadding ->
        NavHost(
            navController = navController,
            startDestination = TopLevelDestination.HOME.route,
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
        ) {
            composable(TopLevelDestination.HOME.route) {
                val homeUiState by homeViewModel.uiState.collectAsStateWithLifecycle()
                HomeScreen(
                    uiState = homeUiState,
                    currentThemeMode = currentThemeMode,
                    onThemeModeSelected = onThemeModeSelected,
                    onToggleTaskCompletion = homeViewModel::toggleTaskCompletion,
                    onTaskClick = { task ->
                        taskEditorViewModel.startEdit(task)
                        showTaskEditor = true
                    },
                    onNavigateToPlanner = {
                        navController.navigateToTopLevel(TopLevelDestination.PLANNER)
                    },
                    onNavigateToActivity = {
                        navController.navigateToTopLevel(TopLevelDestination.ACTIVITY)
                    },
                )
            }
            composable(TopLevelDestination.PLANNER.route) {
                val plannerUiState by plannerViewModel.uiState.collectAsStateWithLifecycle()
                PlannerScreen(
                    uiState = plannerUiState,
                    onSelectAllFilter = plannerViewModel::selectAllFilter,
                    onSelectDateFilter = plannerViewModel::selectDateFilter,
                    onAddTaskClick = { defaultDate ->
                        taskEditorViewModel.startCreate(defaultDate)
                        showTaskEditor = true
                    },
                    onTaskClick = { task ->
                        taskEditorViewModel.startEdit(task)
                        showTaskEditor = true
                    },
                    onToggleTaskCompletion = plannerViewModel::toggleTaskCompletion,
                )
            }
            composable(TopLevelDestination.ACTIVITY.route) {
                val activityUiState by activityViewModel.uiState.collectAsStateWithLifecycle()
                ActivityScreen(
                    uiState = activityUiState,
                    onHistoryDateSelected = activityViewModel::selectHistoryDate,
                    onQuickCreateClick = { showCreateSheet = true },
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

    if (showTaskEditor) {
        val editorState by taskEditorViewModel.uiState.collectAsStateWithLifecycle()
        TaskEditorBottomSheet(
            uiState = editorState,
            onTitleChanged = taskEditorViewModel::onTitleChanged,
            onDescriptionChanged = taskEditorViewModel::onDescriptionChanged,
            onDateSelected = taskEditorViewModel::onDateSelected,
            onTimeSelected = taskEditorViewModel::onTimeSelected,
            onCompletionChanged = taskEditorViewModel::onCompletionChanged,
            onSaveClick = taskEditorViewModel::saveTask,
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
private fun PAAppBottomBar(
    destinations: List<TopLevelDestination>,
    isSelected: (TopLevelDestination) -> Boolean,
    onNavigate: (TopLevelDestination) -> Unit,
) {
    Surface(
        color = PAAppTheme.colors.cardSurface,
        border = BorderStroke(1.dp, PAAppTheme.colors.borderSubtle),
        tonalElevation = 0.dp,
        shadowElevation = 0.dp,
    ) {
        NavigationBar(
            modifier = Modifier.navigationBarsPadding(),
            containerColor = Color.Transparent,
            tonalElevation = 0.dp,
        ) {
            destinations.forEach { destination ->
                val selected = isSelected(destination)
                NavigationBarItem(
                    selected = selected,
                    onClick = { onNavigate(destination) },
                    icon = {
                        Icon(
                            imageVector = if (selected) destination.selectedIcon else destination.unselectedIcon,
                            contentDescription = destination.label,
                        )
                    },
                    label = {
                        Text(
                            text = destination.label,
                            style = MaterialTheme.typography.labelMedium,
                        )
                    },
                    colors = NavigationBarItemDefaults.colors(
                        selectedIconColor = MaterialTheme.colorScheme.onPrimaryContainer,
                        selectedTextColor = MaterialTheme.colorScheme.primary,
                        indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                        unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                        unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant,
                    ),
                )
            }
        }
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
        Spacer(modifier = Modifier.height(PAAppTheme.spacing.xxs))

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
