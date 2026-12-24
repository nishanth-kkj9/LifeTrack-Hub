package com.aistudio.lifetrackhub.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AccountBalanceWallet
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.CloudDone
import androidx.compose.material.icons.outlined.CloudSync
import androidx.compose.material.icons.outlined.CloudUpload
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.Insights
import androidx.compose.material.icons.outlined.LocalFireDepartment
import androidx.compose.material.icons.outlined.MoreHoriz
import androidx.compose.material.icons.outlined.School
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Timer
import androidx.compose.material.icons.outlined.Today
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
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
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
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
import com.aistudio.lifetrackhub.LifeTrackApplication
import com.aistudio.lifetrackhub.data.AppPreferences
import com.aistudio.lifetrackhub.domain.TaskItem
import com.aistudio.lifetrackhub.domain.UiState
import com.aistudio.lifetrackhub.ui.components.AddEditTaskDialog
import com.aistudio.lifetrackhub.ui.components.AuthScreen
import com.aistudio.lifetrackhub.ui.components.CommandPaletteDialog
import com.aistudio.lifetrackhub.ui.components.EmptyStatePanel
import com.aistudio.lifetrackhub.ui.components.PomodoroFocusDialog
import com.aistudio.lifetrackhub.ui.components.TaskDetailDialog
import com.aistudio.lifetrackhub.ui.screens.AcademicsScreen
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
@Serializable data object AcademicsRoute
@Serializable data object FinancesRoute
@Serializable data object HabitsRoute
@Serializable data object NotesRoute
@Serializable data object InsightsRoute
@Serializable data object SettingsRoute

private data class NavDest(
    val id: String,
    val label: String,
    val icon: ImageVector,
    val route: Any
)

private val PRIMARY_DESTS = listOf(
    NavDest("today", "Today", Icons.Outlined.Today, HomeRoute),
    NavDest("tasks", "Tasks", Icons.Outlined.CheckCircle, TasksRoute),
    NavDest("academics", "Academics", Icons.Outlined.School, AcademicsRoute),
    NavDest("finances", "Finances", Icons.Outlined.AccountBalanceWallet, FinancesRoute)
)

private val SECONDARY_DESTS = listOf(
    NavDest("calendar", "Calendar", Icons.Outlined.CalendarMonth, CalendarRoute),
    NavDest("habits", "Habits", Icons.Outlined.LocalFireDepartment, HabitsRoute),
    NavDest("notes", "Notes", Icons.Outlined.Description, NotesRoute),
    NavDest("insights", "Insights", Icons.Outlined.Insights, InsightsRoute),
    NavDest("settings", "Settings", Icons.Outlined.Settings, SettingsRoute)
)

private val ALL_DESTS = PRIMARY_DESTS + SECONDARY_DESTS

private fun routeIdFromString(id: String): Any = when (id) {
    "tasks" -> TasksRoute
    "calendar" -> CalendarRoute
    "academics" -> AcademicsRoute
    "finances" -> FinancesRoute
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
    if (user == null) {
        AuthScreen()
    } else {
        key(user.uid) {
            val app = LocalContext.current.applicationContext as LifeTrackApplication
            val vm: LifeTrackViewModel = viewModel(
                key = user.uid,
                factory = viewModelFactory {
                    addInitializer(LifeTrackViewModel::class) {
                        LifeTrackViewModel(
                            userId = user.uid,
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
    user: FirebaseUser,
    viewModel: LifeTrackViewModel,
    onPreferencesChanged: (AppPreferences) -> Unit
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val syncState by viewModel.syncState.collectAsStateWithLifecycle()
    val preferences by viewModel.preferences.collectAsStateWithLifecycle()
    val pomodoroSessions by viewModel.pomodoroSessions.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentDest = backStackEntry?.destination

    val currentDestItem = ALL_DESTS.firstOrNull { dest ->
        when (dest.route) {
            HomeRoute -> currentDest?.hasRoute<HomeRoute>() == true
            TasksRoute -> currentDest?.hasRoute<TasksRoute>() == true
            CalendarRoute -> currentDest?.hasRoute<CalendarRoute>() == true
            AcademicsRoute -> currentDest?.hasRoute<AcademicsRoute>() == true
            FinancesRoute -> currentDest?.hasRoute<FinancesRoute>() == true
            HabitsRoute -> currentDest?.hasRoute<HabitsRoute>() == true
            NotesRoute -> currentDest?.hasRoute<NotesRoute>() == true
            InsightsRoute -> currentDest?.hasRoute<InsightsRoute>() == true
            SettingsRoute -> currentDest?.hasRoute<SettingsRoute>() == true
            else -> false
        }
    } ?: PRIMARY_DESTS.first()

    fun navigateSingleTop(route: Any) {
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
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

    var showMoreSheet by remember { mutableStateOf(false) }
    var showCommandPalette by remember { mutableStateOf(false) }
    var showAddTaskDialog by remember { mutableStateOf(false) }
    var editingTask by remember { mutableStateOf<TaskItem?>(null) }
    var detailTaskId by remember { mutableStateOf<String?>(null) }
    var showFocusDialog by remember { mutableStateOf(false) }
    var focusTask by remember { mutableStateOf<TaskItem?>(null) }

    val currentData = (uiState as? UiState.Success)?.data
    val detailTask = currentData?.tasks?.firstOrNull { it.id == detailTaskId && it.active }

    if (showCommandPalette && currentData != null) {
        CommandPaletteDialog(
            data = currentData,
            onDismiss = { showCommandPalette = false },
            onNavigate = { routeId -> navigateSingleTop(routeIdFromString(routeId)) }
        )
    }
    if (showAddTaskDialog || editingTask != null) {
        AddEditTaskDialog(
            initial = editingTask,
            onDismiss = { showAddTaskDialog = false; editingTask = null },
            onSave = { t ->
                if (editingTask == null) viewModel.addTask(t) else viewModel.updateTask(t)
                showAddTaskDialog = false; editingTask = null
            }
        )
    }
    if (detailTask != null) {
        TaskDetailDialog(
            task = detailTask,
            use24Hour = preferences.use24HourTime,
            onDismiss = { detailTaskId = null },
            onToggleSubtask = { subId -> viewModel.toggleSubtask(detailTask.id, subId) },
            onAddSubtask = { title -> viewModel.addSubtask(detailTask.id, title) },
            onEdit = { editingTask = detailTask; detailTaskId = null },
            onStartFocus = {
                focusTask = detailTask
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
                focusTask = null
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
    if (showMoreSheet) {
        ModalBottomSheet(onDismissRequest = { showMoreSheet = false }) {
            Column(
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    "More Views",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(bottom = 8.dp)
                )
                SECONDARY_DESTS.forEach { dest ->
                    val selected = currentDestItem.id == dest.id
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                navigateSingleTop(dest.route)
                                showMoreSheet = false
                            }
                            .padding(vertical = 14.dp, horizontal = 8.dp)
                            .testTag("more_nav_${dest.id}"),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            dest.icon,
                            contentDescription = null,
                            tint = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(Modifier.width(16.dp))
                        Text(
                            dest.label,
                            style = MaterialTheme.typography.bodyLarge,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                        )
                    }
                }
                Spacer(Modifier.size(20.dp))
            }
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 600.dp

        Row(modifier = Modifier.fillMaxSize()) {
            if (useRail) {
                NavigationRail(modifier = Modifier.testTag("navigation_rail")) {
                    ALL_DESTS.forEach { dest ->
                        NavigationRailItem(
                            selected = currentDestItem.id == dest.id,
                            onClick = { navigateSingleTop(dest.route) },
                            icon = { Icon(dest.icon, contentDescription = dest.label) },
                            label = { Text(dest.label, maxLines = 1) }
                        )
                    }
                }
            }

            Scaffold(
                modifier = Modifier.weight(1f),
                contentWindowInsets = WindowInsets.navigationBars,
                snackbarHost = { SnackbarHost(snackbarHostState) },
                topBar = {
                    TopAppBar(
                        title = {
                            Text(
                                text = currentDestItem.label,
                                fontWeight = FontWeight.Bold
                            )
                        },
                        colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background),
                        actions = {
                            IconButton(
                                onClick = {
                                    focusTask = null
                                    showFocusDialog = true
                                },
                                modifier = Modifier.testTag("open_pomodoro_button")
                            ) {
                                Icon(Icons.Outlined.Timer, contentDescription = "Open Pomodoro timer")
                            }
                            IconButton(
                                onClick = { showCommandPalette = true },
                                modifier = Modifier.testTag("search_button")
                            ) {
                                Icon(Icons.Outlined.Search, contentDescription = "Search")
                            }
                            IconButton(
                                onClick = { viewModel.forceSync() },
                                modifier = Modifier.testTag("sync_status_button")
                            ) {
                                when (syncState) {
                                    SyncState.Synced -> Icon(
                                        Icons.Outlined.CloudDone,
                                        contentDescription = "Synced with cloud",
                                        tint = MaterialTheme.colorScheme.primary
                                    )
                                    SyncState.Syncing -> Icon(
                                        Icons.Outlined.CloudSync,
                                        contentDescription = "Syncing with cloud"
                                    )
                                    SyncState.OfflinePending -> Icon(
                                        Icons.Outlined.CloudUpload,
                                        contentDescription = "Offline — queued for background sync",
                                        tint = MaterialTheme.colorScheme.secondary
                                    )
                                    is SyncState.Error -> Icon(
                                        Icons.Outlined.ErrorOutline,
                                        contentDescription = "Sync error — tap to retry",
                                        tint = MaterialTheme.colorScheme.error
                                    )
                                }
                            }
                        }
                    )
                },
                bottomBar = {
                    if (!useRail) {
                        NavigationBar(modifier = Modifier.testTag("bottom_nav_bar")) {
                            PRIMARY_DESTS.forEach { dest ->
                                NavigationBarItem(
                                    selected = currentDestItem.id == dest.id,
                                    onClick = { navigateSingleTop(dest.route) },
                                    icon = { Icon(dest.icon, contentDescription = dest.label) },
                                    label = { Text(dest.label, maxLines = 1) },
                                    modifier = Modifier.testTag("nav_${dest.id}_button")
                                )
                            }
                            val inSecondary = SECONDARY_DESTS.any { it.id == currentDestItem.id }
                            NavigationBarItem(
                                selected = inSecondary,
                                onClick = { showMoreSheet = true },
                                icon = { Icon(Icons.Outlined.MoreHoriz, contentDescription = "More") },
                                label = { Text("More") },
                                modifier = Modifier.testTag("nav_more_button")
                            )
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
                                CircularProgressIndicator()
                            }
                            is UiState.Error -> Box(Modifier.padding(24.dp)) {
                                EmptyStatePanel(
                                    icon = Icons.Outlined.ErrorOutline,
                                    title = "Sync Error",
                                    description = state.message,
                                    actionLabel = "Retry",
                                    onAction = { viewModel.forceSync() }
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
                                            userName = user.displayName,
                                            use24Hour = preferences.use24HourTime,
                                            onAddTask = viewModel::addTask,
                                            onToggleTask = viewModel::toggleTaskComplete,
                                            onToggleStar = viewModel::toggleTaskStar,
                                            onOpenTask = { detailTaskId = it.id },
                                            onStartFocus = { task ->
                                                focusTask = task
                                                showFocusDialog = true
                                            },
                                            onToggleHabit = { viewModel.toggleHabitDate(it) },
                                            onNavigate = { routeId -> navigateSingleTop(routeIdFromString(routeId)) },
                                            onLoadSample = viewModel::loadSampleData
                                        )
                                    }
                                    composable<TasksRoute> {
                                        TasksScreen(
                                            tasks = data.tasks,
                                            use24Hour = preferences.use24HourTime,
                                            onAddTask = viewModel::addTask,
                                            onOpenNewTaskDialog = { showAddTaskDialog = true },
                                            onToggleTask = viewModel::toggleTaskComplete,
                                            onToggleStar = viewModel::toggleTaskStar,
                                            onUpdateTask = viewModel::updateTask,
                                            onOpenTask = { detailTaskId = it.id },
                                            onStartFocus = { task ->
                                                focusTask = task
                                                showFocusDialog = true
                                            },
                                            onApplyTemplate = viewModel::applyTaskTemplate
                                        )
                                    }
                                    composable<CalendarRoute> {
                                        CalendarScreen(
                                            data = data,
                                            weekStartsOnMonday = preferences.weekStartsOnMonday,
                                            use24Hour = preferences.use24HourTime
                                        )
                                    }
                                    composable<AcademicsRoute> {
                                        AcademicsScreen(
                                            exams = data.exams,
                                            vtuProfile = data.vtuProfile,
                                            use24Hour = preferences.use24HourTime,
                                            onAddExam = viewModel::addExam,
                                            onUpdateExam = viewModel::updateExam,
                                            onToggleExamTopic = viewModel::toggleExamTopic,
                                            onAddExamTopic = viewModel::addExamTopic,
                                            onCycleExamStatus = viewModel::cycleExamStatus,
                                            onDeleteExam = viewModel::deleteExam,
                                            onUpdateVtuProfile = viewModel::updateVtuProfile,
                                            onAddOrUpdateSubject = viewModel::addOrUpdateVtuSubject,
                                            onDeleteSubject = viewModel::deleteVtuSubject,
                                            onMarkAttendance = viewModel::updateVtuAttendance,
                                            onImportSubjects = viewModel::importVtuSubjectsToSemester
                                        )
                                    }
                                    composable<FinancesRoute> {
                                        FinancesScreen(
                                            transactions = data.transactions,
                                            recurringTransactions = data.recurringTransactions,
                                            budget = data.budget,
                                            lastPaymentMethod = preferences.lastPaymentMethod,
                                            onAddTransaction = viewModel::addTransaction,
                                            onUpdateTransaction = viewModel::updateTransaction,
                                            onDeleteTransaction = viewModel::deleteTransaction,
                                            onAddRecurring = viewModel::addRecurringTransaction,
                                            onDeleteRecurring = viewModel::deleteRecurringTransaction,
                                            onUpdateBudget = viewModel::updateBudget
                                        )
                                    }
                                    composable<HabitsRoute> {
                                        HabitsScreen(
                                            habits = data.habits,
                                            onAddHabit = viewModel::addHabit,
                                            onUpdateHabit = viewModel::updateHabit,
                                            onToggleHabitDate = viewModel::toggleHabitDate,
                                            onSaveHabitNote = viewModel::saveHabitNote,
                                            onAddVacation = viewModel::addHabitVacation,
                                            onDeleteHabit = viewModel::deleteHabit
                                        )
                                    }
                                    composable<NotesRoute> {
                                        NotesScreen(
                                            notes = data.notes,
                                            onAddNote = viewModel::addNote,
                                            onUpdateNote = viewModel::updateNote,
                                            onTogglePin = viewModel::toggleNotePin,
                                            onToggleArchive = viewModel::toggleNoteArchive,
                                            onDeleteNote = viewModel::deleteNote
                                        )
                                    }
                                    composable<InsightsRoute> {
                                        InsightsScreen(
                                            data = data,
                                            onUpsertMetric = viewModel::upsertDailyMetric
                                        )
                                    }
                                    composable<SettingsRoute> {
                                        SettingsScreen(
                                            userEmail = user.email,
                                            userName = user.displayName,
                                            syncState = syncState,
                                            preferences = preferences,
                                            onForceSync = viewModel::forceSync,
                                            onLoadSample = viewModel::loadSampleData,
                                            onResetAll = viewModel::resetAllData,
                                            onSetUse24Hour = viewModel::setUse24HourTime,
                                            onSetWeekStartsMonday = viewModel::setWeekStartsOnMonday,
                                            onSetThemeMode = viewModel::setThemeMode,
                                            onSetReminders = viewModel::setTaskRemindersEnabled,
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
}
