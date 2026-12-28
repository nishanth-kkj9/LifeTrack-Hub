package com.aistudio.lifetrackhub.ui

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.LibraryBooks
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Insights
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.MoreHoriz
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Today
import androidx.compose.material.icons.outlined.AccountBalanceWallet
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.CloudSync
import androidx.compose.material.icons.outlined.CloudUpload
import androidx.compose.material.icons.outlined.DeleteSweep
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.Insights
import androidx.compose.material.icons.outlined.LocalFireDepartment
import androidx.compose.material.icons.outlined.MoreHoriz
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.PieChart
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Timer
import androidx.compose.material.icons.outlined.Today
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MediumTopAppBar
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.work.ExistingPeriodicWorkPolicy
import com.aistudio.lifetrackhub.data.AuthMode
import com.aistudio.lifetrackhub.LifeTrackApplication
import com.aistudio.lifetrackhub.data.AppPreferences
import com.aistudio.lifetrackhub.data.notifications.LifeTrackReminderWorker
import com.aistudio.lifetrackhub.domain.DateUtils
import com.aistudio.lifetrackhub.domain.SampleData
import com.aistudio.lifetrackhub.domain.UiState
import com.aistudio.lifetrackhub.ui.components.AuthScreen
import com.aistudio.lifetrackhub.ui.components.DailyCheckinScreen
import com.aistudio.lifetrackhub.ui.components.ErrorStateView
import com.aistudio.lifetrackhub.ui.components.FullScreenSearch
import com.aistudio.lifetrackhub.ui.components.GroupedListRow
import com.aistudio.lifetrackhub.ui.components.HabitDetailScreen
import com.aistudio.lifetrackhub.ui.components.HabitFormScreen
import com.aistudio.lifetrackhub.ui.components.LoadingStateView
import com.aistudio.lifetrackhub.ui.components.NoteEditorScreen
import com.aistudio.lifetrackhub.ui.components.PomodoroFocusDialog
import com.aistudio.lifetrackhub.ui.components.QuickAddSheet
import com.aistudio.lifetrackhub.ui.components.TaskDetailDialog
import com.aistudio.lifetrackhub.ui.components.TaskFormScreen
import com.aistudio.lifetrackhub.ui.components.TransactionFormScreen
import com.aistudio.lifetrackhub.ui.screens.CalendarScreen
import com.aistudio.lifetrackhub.ui.screens.FinancesScreen
import com.aistudio.lifetrackhub.ui.screens.HabitsScreen
import com.aistudio.lifetrackhub.ui.screens.InsightsScreen
import com.aistudio.lifetrackhub.ui.screens.NotesScreen
import com.aistudio.lifetrackhub.ui.screens.SettingsScreen
import com.aistudio.lifetrackhub.ui.screens.TasksScreen
import com.aistudio.lifetrackhub.ui.screens.TodayScreen
import com.aistudio.lifetrackhub.viewmodel.LifeTrackViewModel
import com.aistudio.lifetrackhub.viewmodel.SyncState
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import kotlinx.serialization.Serializable

// Type-safe Navigation Compose route keys
@Serializable data object HomeRoute
@Serializable data object TasksRoute
@Serializable data object CalendarRoute
@Serializable data object FinancesRoute
@Serializable data object MoreRoute
@Serializable data object HabitsRoute
@Serializable data object NotesRoute
@Serializable data object InsightsRoute
@Serializable data object SettingsRoute

private data class NavDest(
    val id: String,
    val label: String,
    val icon: ImageVector,
    val selectedIcon: ImageVector,
    val route: Any,
    val subtitle: String? = null
)

private val PRIMARY_DESTS = listOf(
    NavDest("today", "Today", Icons.Outlined.Today, Icons.Filled.Today, HomeRoute),
    NavDest("tasks", "Tasks", Icons.Outlined.CheckCircle, Icons.Filled.CheckCircle, TasksRoute),
    NavDest("calendar", "Calendar", Icons.Outlined.CalendarMonth, Icons.Filled.CalendarMonth, CalendarRoute),
    NavDest("finances", "Money", Icons.Outlined.AccountBalanceWallet, Icons.Filled.AccountBalanceWallet, FinancesRoute)
)

private val MORE_NAV_DEST = NavDest("more", "More", Icons.Outlined.MoreHoriz, Icons.Filled.MoreHoriz, MoreRoute)

private val BOTTOM_BAR_DESTS = PRIMARY_DESTS + MORE_NAV_DEST

private val SECONDARY_DESTS = listOf(
    NavDest("habits", "Habits", Icons.Outlined.LocalFireDepartment, Icons.Filled.LocalFireDepartment, HabitsRoute, "Daily streaks and check-ins"),
    NavDest("notes", "Notes", Icons.Outlined.Description, Icons.Filled.Description, NotesRoute, "Quick notes and checklists"),
    NavDest("insights", "Insights", Icons.Outlined.Insights, Icons.Filled.Insights, InsightsRoute, "Trends and daily check-in"),
    NavDest("settings", "Settings", Icons.Outlined.Settings, Icons.Filled.Settings, SettingsRoute, "Account, sync, theme, and backup")
)

private val ALL_DESTS = PRIMARY_DESTS + SECONDARY_DESTS
private val ROUTE_DESTS = PRIMARY_DESTS + MORE_NAV_DEST + SECONDARY_DESTS

private fun routeIdFromString(id: String): Any = when (id) {
    "tasks" -> TasksRoute
    "calendar" -> CalendarRoute
    "finances" -> FinancesRoute
    "more" -> MoreRoute
    "habits" -> HabitsRoute
    "notes" -> NotesRoute
    "insights" -> InsightsRoute
    "settings" -> SettingsRoute
    else -> HomeRoute
}

@Composable
fun AppNavigation(
    onPreferencesChanged: (AppPreferences) -> Unit
) {
    var currentUser by remember { mutableStateOf<FirebaseUser?>(Firebase.auth.currentUser) }

    DisposableEffect(Unit) {
        val listener = FirebaseAuth.AuthStateListener { auth ->
            currentUser = auth.currentUser
        }
        Firebase.auth.addAuthStateListener(listener)
        onDispose { Firebase.auth.removeAuthStateListener(listener) }
    }

    val user = currentUser
    val userId = AuthMode.activeUserId(user?.uid)
    if (userId == null) {
        AuthScreen()
    } else {
        key(userId) {
            val app = LocalContext.current.applicationContext as LifeTrackApplication
            val vm: LifeTrackViewModel = viewModel(
                key = userId,
                factory = viewModelFactory {
                    addInitializer(LifeTrackViewModel::class) {
                        LifeTrackViewModel(
                            userId = userId,
                            appContext = app,
                            localDataSource = app.localDataSource,
                            repository = app.repository,
                            preferencesStore = app.preferencesStore
                        )
                    }
                }
            )
            AppShell(
                user = user,
                viewModel = vm,
                onPreferencesChanged = onPreferencesChanged
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AppShell(
    user: FirebaseUser?,
    viewModel: LifeTrackViewModel,
    onPreferencesChanged: (AppPreferences) -> Unit
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val syncState by viewModel.syncState.collectAsStateWithLifecycle()
    val preferences by viewModel.preferences.collectAsStateWithLifecycle()
    val pomodoroSessions by viewModel.pomodoroSessions.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentDest = backStackEntry?.destination

    val taskNotificationPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            if (preferences.taskRemindersEnabled) {
                LifeTrackReminderWorker.schedule(context, ExistingPeriodicWorkPolicy.KEEP)
            }
        } else {
            viewModel.setTaskRemindersEnabled(false)
        }
    }

    fun maybeRequestNotificationPermissionForTask(dueDate: String) {
        if (dueDate.isBlank()) return
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return
        if (preferences.reminderPermissionAsked) return
        viewModel.markReminderPermissionAsked()
        if (!LifeTrackReminderWorker.hasNotificationPermission(context)) {
            taskNotificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    val currentDestItem = ROUTE_DESTS.firstOrNull { dest ->
        when (dest.route) {
            HomeRoute -> currentDest?.hasRoute<HomeRoute>() == true
            TasksRoute -> currentDest?.hasRoute<TasksRoute>() == true
            CalendarRoute -> currentDest?.hasRoute<CalendarRoute>() == true
            FinancesRoute -> currentDest?.hasRoute<FinancesRoute>() == true
            MoreRoute -> currentDest?.hasRoute<MoreRoute>() == true
            HabitsRoute -> currentDest?.hasRoute<HabitsRoute>() == true
            NotesRoute -> currentDest?.hasRoute<NotesRoute>() == true
            InsightsRoute -> currentDest?.hasRoute<InsightsRoute>() == true
            SettingsRoute -> currentDest?.hasRoute<SettingsRoute>() == true
            else -> false
        }
    } ?: PRIMARY_DESTS.first()

    val inSecondary = SECONDARY_DESTS.any { it.id == currentDestItem.id }
    val onMoreRoot = currentDest?.hasRoute<MoreRoute>() == true

    fun navigateSingleTop(route: Any) {
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }

    fun navigateFromMore(route: Any) {
        navController.navigate(route) {
            launchSingleTop = true
        }
    }

    fun navigateFromContent(route: Any, useRailLayout: Boolean) {
        val isSecondaryRoute = SECONDARY_DESTS.any { it.route == route }
        if (isSecondaryRoute && !useRailLayout) {
            navController.navigate(route) {
                launchSingleTop = true
            }
        } else {
            navigateSingleTop(route)
        }
    }

    LaunchedEffect(preferences) { onPreferencesChanged(preferences) }

    LaunchedEffect(Unit) {
        viewModel.messageEvents.collect { msg ->
            snackbarHostState.showSnackbar(msg, duration = SnackbarDuration.Short)
        }
    }
    LaunchedEffect(Unit) {
        viewModel.undoEvents.collect { event ->
            val result = snackbarHostState.showSnackbar(
                message = event.message,
                actionLabel = "Undo",
                duration = SnackbarDuration.Short
            )
            if (result == SnackbarResult.ActionPerformed) event.restoreAction()
        }
    }

    var showCommandPalette by rememberSaveable { mutableStateOf(false) }
    var showQuickAddSheet by rememberSaveable { mutableStateOf(false) }
    var showAddTaskDialog by rememberSaveable { mutableStateOf(false) }
    var editingTaskId by rememberSaveable { mutableStateOf<String?>(null) }
    var showTxForm by rememberSaveable { mutableStateOf(false) }
    var editingTxId by rememberSaveable { mutableStateOf<String?>(null) }
    var showHabitForm by rememberSaveable { mutableStateOf(false) }
    var editingHabitId by rememberSaveable { mutableStateOf<String?>(null) }
    var detailHabitId by rememberSaveable { mutableStateOf<String?>(null) }
    var showNoteEditor by rememberSaveable { mutableStateOf(false) }
    var editingNoteId by rememberSaveable { mutableStateOf<String?>(null) }
    var editingCheckinDate by rememberSaveable { mutableStateOf<String?>(null) }
    var detailTaskId by rememberSaveable { mutableStateOf<String?>(null) }
    var showFocusDialog by rememberSaveable { mutableStateOf(false) }
    var focusTaskId by rememberSaveable { mutableStateOf<String?>(null) }
    var showTaskTemplates by rememberSaveable { mutableStateOf(false) }
    var showMoneyChartsSheet by rememberSaveable { mutableStateOf(false) }

    val currentData = (uiState as? UiState.Success)?.data
    val editingTask = currentData?.tasks?.firstOrNull { it.id == editingTaskId && it.active }
    val editingTx = currentData?.transactions?.firstOrNull { it.id == editingTxId && it.active }
    val editingHabit = currentData?.habits?.firstOrNull { it.id == editingHabitId && it.active }
    val detailHabit = currentData?.habits?.firstOrNull { it.id == detailHabitId && it.active }
    val editingNote = currentData?.notes?.firstOrNull { it.id == editingNoteId && it.active }
    val detailTask = currentData?.tasks?.firstOrNull { it.id == detailTaskId && it.active }
    val focusTask = currentData?.tasks?.firstOrNull { it.id == focusTaskId && it.active }
    val isTaskFormOpen = showAddTaskDialog || editingTask != null
    val isTxFormOpen = showTxForm || editingTx != null
    val isHabitFormOpen = showHabitForm || editingHabit != null
    val isHabitDetailOpen = detailHabit != null
    val isNoteEditorOpen = showNoteEditor || editingNote != null
    val isCheckinOpen = editingCheckinDate != null
    val isFullScreenFormOpen = isTaskFormOpen || isTxFormOpen || isHabitFormOpen || isHabitDetailOpen || isNoteEditorOpen || isCheckinOpen || showCommandPalette

    if (detailTask != null && !isFullScreenFormOpen) {
        TaskDetailDialog(
            task = detailTask,
            use24Hour = preferences.use24HourTime,
            onDismiss = { detailTaskId = null },
            onToggleSubtask = { subId -> viewModel.toggleSubtask(detailTask.id, subId) },
            onAddSubtask = { title -> viewModel.addSubtask(detailTask.id, title) },
            onEdit = { editingTaskId = detailTask.id; detailTaskId = null },
            onStartFocus = {
                focusTaskId = detailTask.id
                showFocusDialog = true
                detailTaskId = null
            },
            onDelete = { viewModel.deleteTask(detailTask.id); detailTaskId = null }
        )
    }
    if (showFocusDialog) {
        val activeFocusTask = focusTask
        PomodoroFocusDialog(
            taskTitle = activeFocusTask?.title ?: "General Focus Session",
            recentSessions = pomodoroSessions,
            onDismiss = {
                showFocusDialog = false
                focusTaskId = null
            },
            onCompleteSession = { mode, mins ->
                viewModel.logPomodoroSession(
                    taskId = activeFocusTask?.id,
                    taskTitle = activeFocusTask?.title ?: "General Focus Session",
                    mode = mode,
                    minutes = mins
                )
            },
            onDeleteSession = viewModel::deletePomodoroSession
        )
    }
    if (showQuickAddSheet && currentData != null) {
        QuickAddSheet(
            lastPaymentMethod = preferences.lastPaymentMethod,
            use24Hour = preferences.use24HourTime,
            onDismiss = { showQuickAddSheet = false },
            onAddTask = { task ->
                viewModel.addTask(task)
                maybeRequestNotificationPermissionForTask(task.dueDate)
            },
            onAddTransaction = viewModel::addTransaction,
            onAddHabit = viewModel::addHabit,
            onAddNote = viewModel::addNote
        )
    }
    Box(modifier = Modifier.fillMaxSize()) {
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 600.dp

        val showBackButton = inSecondary && (
            !useRail || navController.previousBackStackEntry?.destination?.hasRoute<MoreRoute>() == true
        )

        val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()
        var showTopBarMenu by remember { mutableStateOf(false) }

        LaunchedEffect(currentDestItem.id) {
            scrollBehavior.state.heightOffset = 0f
        }

        Row(modifier = Modifier.fillMaxSize()) {
            if (useRail) {
                NavigationRail(modifier = Modifier.testTag("navigation_rail")) {
                    ALL_DESTS.forEach { dest ->
                        val selected = currentDestItem.id == dest.id
                        NavigationRailItem(
                            selected = selected,
                            onClick = { navigateSingleTop(dest.route) },
                            icon = {
                                Icon(
                                    imageVector = if (selected) dest.selectedIcon else dest.icon,
                                    contentDescription = dest.label
                                )
                            },
                            label = { Text(dest.label, maxLines = 1) },
                            modifier = Modifier.testTag("rail_nav_${dest.id}")
                        )
                    }
                }
            }

            val isTasks = currentDestItem.id == "tasks"
            val isFinances = currentDestItem.id == "finances"
            val showSyncItem = user != null || syncState !is SyncState.Synced
            val showOverflowMenu = isTasks || isFinances || showSyncItem
            val completedTaskCount = currentData?.tasks?.count { it.active && it.completed } ?: 0
            val topBarActions: @Composable RowScope.() -> Unit = {
                IconButton(
                    onClick = { showCommandPalette = true },
                    modifier = Modifier.testTag("search_button")
                ) {
                    Icon(Icons.Outlined.Search, contentDescription = "Search")
                }
                if (showOverflowMenu) {
                    Box {
                        IconButton(
                            onClick = { showTopBarMenu = true },
                            modifier = Modifier.testTag("top_bar_overflow_button")
                        ) {
                            Icon(
                                Icons.Outlined.MoreVert,
                                contentDescription = "More options"
                            )
                        }
                        DropdownMenu(
                            expanded = showTopBarMenu,
                            onDismissRequest = { showTopBarMenu = false }
                        ) {
                            if (isTasks) {
                                listOf(
                                    "list" to "List",
                                    "kanban" to "Board",
                                    "matrix" to "Priority",
                                    "schedule" to "Schedule"
                                ).forEach { (id, label) ->
                                    val selected = preferences.tasksViewMode == id
                                    DropdownMenuItem(
                                        text = { Text(label) },
                                        leadingIcon = {
                                            if (selected) {
                                                Icon(
                                                    Icons.Rounded.Check,
                                                    contentDescription = "Selected",
                                                    tint = MaterialTheme.colorScheme.primary
                                                )
                                            }
                                        },
                                        onClick = {
                                            showTopBarMenu = false
                                            viewModel.setTasksViewMode(id)
                                        },
                                        modifier = Modifier.testTag("tasks_view_$id")
                                    )
                                }
                                HorizontalDivider()
                                DropdownMenuItem(
                                    text = { Text("Templates") },
                                    leadingIcon = {
                                        Icon(
                                            Icons.AutoMirrored.Outlined.LibraryBooks,
                                            contentDescription = null
                                        )
                                    },
                                    onClick = {
                                        showTopBarMenu = false
                                        showTaskTemplates = true
                                    },
                                    modifier = Modifier.testTag("tasks_menu_templates")
                                )
                                DropdownMenuItem(
                                    text = { Text("Focus timer") },
                                    leadingIcon = {
                                        Icon(
                                            Icons.Outlined.Timer,
                                            contentDescription = null
                                        )
                                    },
                                    onClick = {
                                        showTopBarMenu = false
                                        focusTaskId = null
                                        showFocusDialog = true
                                    },
                                    modifier = Modifier.testTag("tasks_menu_focus")
                                )
                                if (completedTaskCount > 0) {
                                    DropdownMenuItem(
                                        text = { Text("Clear done") },
                                        leadingIcon = {
                                            Icon(
                                                Icons.Outlined.DeleteSweep,
                                                contentDescription = null
                                            )
                                        },
                                        onClick = {
                                            showTopBarMenu = false
                                            viewModel.clearCompletedTasks()
                                        },
                                        modifier = Modifier.testTag("tasks_menu_clear_done")
                                    )
                                }
                                if (showSyncItem) {
                                    HorizontalDivider()
                                }
                            } else if (isFinances) {
                                DropdownMenuItem(
                                    text = { Text("Charts") },
                                    leadingIcon = {
                                        Icon(
                                            Icons.Outlined.PieChart,
                                            contentDescription = null
                                        )
                                    },
                                    onClick = {
                                        showTopBarMenu = false
                                        showMoneyChartsSheet = true
                                    },
                                    modifier = Modifier.testTag("money_menu_charts")
                                )
                                if (showSyncItem) {
                                    HorizontalDivider()
                                }
                            }
                            if (showSyncItem) {
                                val syncLabel = when (syncState) {
                                    SyncState.Synced -> "Sync now"
                                    SyncState.Syncing -> "Syncing…"
                                    SyncState.OfflinePending -> "Offline — retry sync"
                                    is SyncState.Error -> "Sync error — retry"
                                }
                                val syncIcon = when (syncState) {
                                    SyncState.OfflinePending -> Icons.Outlined.CloudUpload
                                    is SyncState.Error -> Icons.Outlined.ErrorOutline
                                    else -> Icons.Outlined.CloudSync
                                }
                                val syncTint = when (syncState) {
                                    SyncState.OfflinePending -> MaterialTheme.colorScheme.secondary
                                    is SyncState.Error -> MaterialTheme.colorScheme.error
                                    else -> MaterialTheme.colorScheme.onSurfaceVariant
                                }
                                DropdownMenuItem(
                                    text = { Text(syncLabel) },
                                    leadingIcon = {
                                        Icon(
                                            syncIcon,
                                            contentDescription = null,
                                            tint = syncTint
                                        )
                                    },
                                    onClick = {
                                        showTopBarMenu = false
                                        viewModel.forceSync()
                                    },
                                    modifier = Modifier.testTag("sync_status_button")
                                )
                            }
                        }
                    }
                }
            }
            val hideTopBar = currentDestItem.id == "today" && currentData != null

            Scaffold(
                modifier = Modifier
                    .weight(1f)
                    .then(if (hideTopBar) Modifier else Modifier.nestedScroll(scrollBehavior.nestedScrollConnection)),
                contentWindowInsets = WindowInsets.navigationBars,
                snackbarHost = { SnackbarHost(snackbarHostState) },
                topBar = {
                    if (!hideTopBar) {
                        MediumTopAppBar(
                            title = {
                                Text(
                                    text = currentDestItem.label,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            },
                            navigationIcon = {
                                if (showBackButton) {
                                    IconButton(
                                        onClick = {
                                            if (!navController.popBackStack()) {
                                                navigateSingleTop(if (useRail) HomeRoute else MoreRoute)
                                            }
                                        },
                                        modifier = Modifier.testTag("top_bar_back_button")
                                    ) {
                                        Icon(
                                            Icons.AutoMirrored.Rounded.ArrowBack,
                                            contentDescription = "Back"
                                        )
                                    }
                                }
                            },
                            colors = TopAppBarDefaults.topAppBarColors(
                                containerColor = MaterialTheme.colorScheme.background,
                                scrolledContainerColor = MaterialTheme.colorScheme.surfaceContainer
                            ),
                            scrollBehavior = scrollBehavior,
                            actions = topBarActions
                        )
                    }
                },
                bottomBar = {
                    if (!useRail) {
                        NavigationBar(modifier = Modifier.testTag("bottom_nav_bar")) {
                            BOTTOM_BAR_DESTS.forEach { dest ->
                                val isMoreTab = dest.route == MoreRoute
                                val selected = if (isMoreTab) {
                                    onMoreRoot || inSecondary
                                } else {
                                    currentDestItem.id == dest.id
                                }
                                NavigationBarItem(
                                    selected = selected,
                                    onClick = {
                                        if (isMoreTab && inSecondary) {
                                            if (!navController.popBackStack<MoreRoute>(inclusive = false)) {
                                                navController.navigate(MoreRoute) {
                                                    popUpTo(navController.graph.findStartDestination().id) {
                                                        saveState = true
                                                    }
                                                    launchSingleTop = true
                                                    restoreState = false
                                                }
                                            }
                                        } else {
                                            navigateSingleTop(dest.route)
                                        }
                                    },
                                    icon = {
                                        Icon(
                                            imageVector = if (selected) dest.selectedIcon else dest.icon,
                                            contentDescription = dest.label
                                        )
                                    },
                                    label = { Text(dest.label, maxLines = 1) },
                                    modifier = Modifier.testTag("nav_${dest.id}_button")
                                )
                            }
                        }
                    }
                },
                floatingActionButton = {
                    if (currentData != null && !isFullScreenFormOpen && currentDestItem.id in setOf("today", "tasks", "finances", "habits", "notes", "insights")) {
                        when (currentDestItem.id) {
                            "today" -> {
                                ExtendedFloatingActionButton(
                                    onClick = { showQuickAddSheet = true },
                                    icon = { Icon(Icons.Rounded.Add, contentDescription = null) },
                                    text = { Text("Add") },
                                    modifier = Modifier.testTag("quick_add_fab")
                                )
                            }
                            "finances" -> {
                                ExtendedFloatingActionButton(
                                    onClick = {
                                        editingTxId = null
                                        showTxForm = true
                                    },
                                    icon = { Icon(Icons.Rounded.Add, contentDescription = null) },
                                    text = { Text("Add expense") },
                                    modifier = Modifier.testTag("add_transaction_fab")
                                )
                            }
                            else -> {
                                FloatingActionButton(
                                    onClick = {
                                        when (currentDestItem.id) {
                                            "tasks" -> {
                                                editingTaskId = null
                                                showAddTaskDialog = true
                                            }
                                            "habits" -> {
                                                editingHabitId = null
                                                showHabitForm = true
                                            }
                                            "notes" -> {
                                                editingNoteId = null
                                                showNoteEditor = true
                                            }
                                            "insights" -> {
                                                editingCheckinDate = DateUtils.todayString()
                                            }
                                        }
                                    },
                                    modifier = Modifier.testTag(
                                        when (currentDestItem.id) {
                                            "tasks" -> "add_task_fab"
                                            "habits" -> "add_habit_fab"
                                            "notes" -> "add_note_fab"
                                            else -> "add_checkin_fab"
                                        }
                                    )
                                ) {
                                    Icon(
                                        Icons.Rounded.Add,
                                        contentDescription = when (currentDestItem.id) {
                                            "tasks" -> "New task"
                                            "habits" -> "New habit"
                                            "notes" -> "New note"
                                            else -> "Daily check-in"
                                        }
                                    )
                                }
                            }
                        }
                    }
                }
            ) { innerPadding ->
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding),
                    contentAlignment = Alignment.TopCenter
                ) {
                    Box(modifier = Modifier.widthIn(max = 840.dp).fillMaxSize()) {
                        when (val state = uiState) {
                            UiState.Loading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                LoadingStateView()
                            }
                            is UiState.Error -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                ErrorStateView(
                                    title = "Sync error",
                                    message = state.message,
                                    retryLabel = "Retry",
                                    onRetry = { viewModel.forceSync() }
                                )
                            }
                            is UiState.Success -> {
                                val data = state.data
                                NavHost(
                                    navController = navController,
                                    startDestination = HomeRoute
                                ) {
                                    composable<HomeRoute> {
                                        TodayScreen(
                                            data = data,
                                            userName = user?.displayName,
                                            use24Hour = preferences.use24HourTime,
                                            trailingActions = topBarActions,
                                            onToggleTask = viewModel::toggleTaskComplete,
                                            onToggleStar = viewModel::toggleTaskStar,
                                            onOpenTask = { detailTaskId = it.id },
                                            onToggleHabit = { viewModel.toggleHabitDate(it) },
                                            onNavigate = { routeId -> navigateFromContent(routeIdFromString(routeId), useRail) },
                                            onLoadSample = viewModel::loadSampleData
                                        )
                                    }
                                    composable<TasksRoute> {
                                        TasksScreen(
                                            tasks = data.tasks,
                                            viewMode = preferences.tasksViewMode,
                                            use24Hour = preferences.use24HourTime,
                                            showTemplates = showTaskTemplates,
                                            onDismissTemplates = { showTaskTemplates = false },
                                            onOpenNewTask = {
                                                editingTaskId = null
                                                showAddTaskDialog = true
                                            },
                                            onToggleTask = viewModel::toggleTaskComplete,
                                            onToggleStar = viewModel::toggleTaskStar,
                                            onUpdateTask = viewModel::updateTask,
                                            onDeleteTask = viewModel::deleteTask,
                                            onOpenTask = { detailTaskId = it.id },
                                            onStartFocus = { task ->
                                                focusTaskId = task.id
                                                showFocusDialog = true
                                            },
                                            onApplyTemplate = viewModel::applyTaskTemplate
                                        )
                                    }
                                    composable<CalendarRoute> {
                                        CalendarScreen(
                                            data = data,
                                            weekStartsOnMonday = preferences.weekStartsOnMonday,
                                            use24Hour = preferences.use24HourTime,
                                            onOpenTask = { detailTaskId = it.id },
                                            onNavigate = { routeId -> navigateFromContent(routeIdFromString(routeId), useRail) }
                                        )
                                    }
                                    composable<FinancesRoute> {
                                        FinancesScreen(
                                            transactions = data.transactions,
                                            recurringTransactions = data.recurringTransactions,
                                            budget = data.budget,
                                            showChartsSheet = showMoneyChartsSheet,
                                            onDismissChartsSheet = { showMoneyChartsSheet = false },
                                            onAddTransactionClick = {
                                                editingTxId = null
                                                showTxForm = true
                                            },
                                            onEditTransaction = { tx ->
                                                editingTxId = tx.id
                                                showTxForm = true
                                            },
                                            onDeleteTransaction = viewModel::deleteTransaction,
                                            onAddRecurring = viewModel::addRecurringTransaction,
                                            onDeleteRecurring = viewModel::deleteRecurringTransaction,
                                            onUpdateBudget = viewModel::updateBudget
                                        )
                                    }
                                    composable<MoreRoute> {
                                        MoreScreen(
                                            items = SECONDARY_DESTS,
                                            onOpen = { navigateFromMore(it.route) }
                                        )
                                    }
                                    composable<HabitsRoute> {
                                        HabitsScreen(
                                            habits = data.habits,
                                            onAddHabitClick = {
                                                editingHabitId = null
                                                showHabitForm = true
                                            },
                                            onOpenHabit = { detailHabitId = it.id },
                                            onToggleHabitDate = viewModel::toggleHabitDate,
                                            onDeleteHabit = viewModel::deleteHabit
                                        )
                                    }
                                    composable<NotesRoute> {
                                        NotesScreen(
                                            notes = data.notes,
                                            onAddNoteClick = {
                                                editingNoteId = null
                                                showNoteEditor = true
                                            },
                                            onEditNote = { note ->
                                                editingNoteId = note.id
                                                showNoteEditor = true
                                            },
                                            onTogglePin = viewModel::toggleNotePin,
                                            onDeleteNote = viewModel::deleteNote
                                        )
                                    }
                                    composable<InsightsRoute> {
                                        InsightsScreen(
                                            data = data,
                                            pomodoroSessions = pomodoroSessions,
                                            onOpenCheckin = { date -> editingCheckinDate = date }
                                        )
                                    }
                                    composable<SettingsRoute> {
                                        SettingsScreen(
                                            userEmail = user?.email,
                                            userName = user?.displayName,
                                            isSignedIn = user != null,
                                            syncState = syncState,
                                            preferences = preferences,
                                            onForceSync = viewModel::forceSync,
                                            onLoadSample = viewModel::loadSampleData,
                                            onResetAll = viewModel::resetAllData,
                                            onSetUse24Hour = viewModel::setUse24HourTime,
                                            onSetWeekStartsMonday = viewModel::setWeekStartsOnMonday,
                                            onSetThemeMode = viewModel::setThemeMode,
                                            onSetReminders = viewModel::setTaskRemindersEnabled,
                                            onSendTestReminder = viewModel::sendReminderDigestNow,
                                            exportJsonProvider = viewModel::exportBackupJson,
                                            exportTxCsvProvider = viewModel::exportTransactionsCsv,
                                            exportTasksCsvProvider = viewModel::exportTasksCsv,
                                            onImportJson = viewModel::restoreFromJson,
                                            onDeleteCloudAccount = viewModel::deleteCloudAccountData
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
        }

        if (isTaskFormOpen) {
            TaskFormScreen(
                initial = editingTask,
                use24Hour = preferences.use24HourTime,
                onDismiss = {
                    showAddTaskDialog = false
                    editingTaskId = null
                },
                onSave = { t ->
                    val isNew = editingTask == null
                    if (isNew) viewModel.addTask(t) else viewModel.updateTask(t)
                    if (isNew) maybeRequestNotificationPermissionForTask(t.dueDate)
                    showAddTaskDialog = false
                    editingTaskId = null
                }
            )
        }
        if (isTxFormOpen) {
            TransactionFormScreen(
                initial = editingTx,
                defaultPaymentMethod = preferences.lastPaymentMethod,
                onDismiss = {
                    showTxForm = false
                    editingTxId = null
                },
                onSave = { tx ->
                    if (editingTx == null) viewModel.addTransaction(tx) else viewModel.updateTransaction(tx)
                    showTxForm = false
                    editingTxId = null
                }
            )
        }
        if (detailHabit != null && !isHabitFormOpen) {
            HabitDetailScreen(
                habit = detailHabit,
                onDismiss = { detailHabitId = null },
                onEdit = {
                    editingHabitId = detailHabit.id
                    detailHabitId = null
                },
                onToggleDate = { d -> viewModel.toggleHabitDate(detailHabit.id, d) },
                onSaveNote = { d, note -> viewModel.saveHabitNote(detailHabit.id, d, note) },
                onAddVacation = { s, e, r -> viewModel.addHabitVacation(detailHabit.id, s, e, r) },
                onDelete = {
                    viewModel.deleteHabit(detailHabit.id)
                    detailHabitId = null
                }
            )
        }
        if (isHabitFormOpen) {
            HabitFormScreen(
                initial = editingHabit,
                onDismiss = {
                    showHabitForm = false
                    editingHabitId = null
                },
                onSave = { h ->
                    if (editingHabit == null) viewModel.addHabit(h) else viewModel.updateHabit(h)
                    showHabitForm = false
                    editingHabitId = null
                }
            )
        }
        if (isNoteEditorOpen && currentData != null) {
            val noteCats = remember(currentData.notes) {
                SampleData.noteCategoriesFor(currentData.notes.filter { it.active }).map { it.id }
            }
            NoteEditorScreen(
                initial = editingNote,
                existingCategories = noteCats,
                onDismiss = {
                    showNoteEditor = false
                    editingNoteId = null
                },
                onSave = { n ->
                    if (editingNote == null) viewModel.addNote(n) else viewModel.updateNote(n)
                    showNoteEditor = false
                    editingNoteId = null
                },
                onTogglePin = viewModel::toggleNotePin,
                onToggleArchive = viewModel::toggleNoteArchive,
                onDelete = viewModel::deleteNote
            )
        }
        val activeCheckinDate = editingCheckinDate
        if (activeCheckinDate != null && currentData != null) {
            DailyCheckinScreen(
                initial = currentData.dailyMetrics.firstOrNull { it.active && it.date == activeCheckinDate },
                date = activeCheckinDate,
                onDateSelected = { picked -> editingCheckinDate = picked },
                onDismiss = { editingCheckinDate = null },
                onSave = viewModel::upsertDailyMetric
            )
        }
        if (showCommandPalette && currentData != null) {
            FullScreenSearch(
                data = currentData,
                onDismiss = { showCommandPalette = false },
                onOpenTask = { task -> detailTaskId = task.id },
                onOpenHabit = { habit -> detailHabitId = habit.id },
                onOpenNote = { note ->
                    editingNoteId = note.id
                    showNoteEditor = true
                },
                onOpenTransaction = { tx ->
                    editingTxId = tx.id
                    showTxForm = true
                }
            )
        }
    }
}

@Composable
private fun MoreScreen(
    items: List<NavDest>,
    onOpen: (NavDest) -> Unit
) {
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("more_screen"),
        contentPadding = PaddingValues(top = 8.dp, bottom = 32.dp)
    ) {
        itemsIndexed(items, key = { _, it -> it.id }) { index, dest ->
            GroupedListRow(index = index, count = items.size) {
                ListItem(
                    headlineContent = {
                        Text(
                            text = dest.label,
                            style = MaterialTheme.typography.bodyLarge
                        )
                    },
                    supportingContent = dest.subtitle?.let { subtitle ->
                        {
                            Text(
                                text = subtitle,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    },
                    leadingContent = {
                        Icon(
                            imageVector = dest.icon,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    },
                    trailingContent = {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    },
                    colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onOpen(dest) }
                        .testTag("more_nav_${dest.id}")
                )
            }
        }
    }
}
