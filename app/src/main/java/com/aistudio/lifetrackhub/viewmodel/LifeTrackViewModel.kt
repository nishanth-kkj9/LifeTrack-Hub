package com.aistudio.lifetrackhub.viewmodel

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.aistudio.lifetrackhub.data.AppPreferences
import com.aistudio.lifetrackhub.data.AuthMode
import com.aistudio.lifetrackhub.data.LifeTrackRepository
import com.aistudio.lifetrackhub.data.LocalPreferencesStore
import com.aistudio.lifetrackhub.data.local.PomodoroSessionEntity
import com.aistudio.lifetrackhub.data.local.RoomLocalDataSource
import com.aistudio.lifetrackhub.data.notifications.LifeTrackReminderWorker
import com.aistudio.lifetrackhub.data.sync.LifeTrackSyncWorker
import com.aistudio.lifetrackhub.domain.BudgetSettings
import com.aistudio.lifetrackhub.domain.DailyLifeMetric
import com.aistudio.lifetrackhub.domain.DateUtils
import com.aistudio.lifetrackhub.domain.FinanceEngine
import com.aistudio.lifetrackhub.domain.HabitItem
import com.aistudio.lifetrackhub.domain.HabitScoringEngine
import com.aistudio.lifetrackhub.domain.QuickNote
import com.aistudio.lifetrackhub.domain.RecurringTransactionItem
import com.aistudio.lifetrackhub.domain.ReminderDigestBuilder
import com.aistudio.lifetrackhub.widget.TodayTasksWidgetProvider
import com.aistudio.lifetrackhub.domain.SampleData
import com.aistudio.lifetrackhub.domain.Subtask
import com.aistudio.lifetrackhub.domain.TaskItem
import com.aistudio.lifetrackhub.domain.TaskRecurrenceEngine
import com.aistudio.lifetrackhub.domain.TaskTemplate
import com.aistudio.lifetrackhub.domain.TransactionItem
import com.aistudio.lifetrackhub.domain.UiState
import com.aistudio.lifetrackhub.domain.UserAppData
import com.aistudio.lifetrackhub.domain.VacationPeriod
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class UndoEvent(
    val message: String,
    val restoreAction: () -> Unit
)

sealed interface SyncState {
    data object Synced : SyncState
    data object Syncing : SyncState
    data object OfflinePending : SyncState
    data class Error(val message: String) : SyncState
}

class LifeTrackViewModel(
    private val userId: String,
    private val appContext: Context,
    private val localDataSource: RoomLocalDataSource,
    private val repository: LifeTrackRepository,
    private val preferencesStore: LocalPreferencesStore,
    private val externalLocalChanges: Flow<String> = emptyFlow()
) : ViewModel() {

    private val _uiState = MutableStateFlow<UiState<UserAppData>>(UiState.Loading)
    val uiState: StateFlow<UiState<UserAppData>> = _uiState.asStateFlow()

    private val _syncState = MutableStateFlow<SyncState>(SyncState.Syncing)
    val syncState: StateFlow<SyncState> = _syncState.asStateFlow()

    private val _messageEvents = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val messageEvents: SharedFlow<String> = _messageEvents.asSharedFlow()

    private val _undoEvents = MutableSharedFlow<UndoEvent>(extraBufferCapacity = 4)
    val undoEvents: SharedFlow<UndoEvent> = _undoEvents.asSharedFlow()

    val preferences: StateFlow<AppPreferences> = preferencesStore.preferences
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), AppPreferences())

    val pomodoroSessions: StateFlow<List<PomodoroSessionEntity>> = localDataSource
        .observePomodoroSessions(userId)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    private var currentData: UserAppData = SampleData.emptyData()
    private var recurringMaterialized = false
    private val isGuest = AuthMode.isGuest(userId)

    init {
        viewModelScope.launch {
            externalLocalChanges.collect { changedUserId ->
                if (changedUserId == userId) {
                    reloadFromLocalStorage()
                }
            }
        }
        viewModelScope.launch {
            if (isGuest) {
                loadGuestData()
                return@launch
            }

            // 1. Local-first: emit cached Room snapshot immediately
            val cached = runCatching { localDataSource.loadUserData(userId) }.getOrNull()
            if (cached != null) {
                val normalized = cached.copy(habits = cached.habits.map { HabitScoringEngine.recalculate(it) })
                currentData = normalized
                _uiState.value = UiState.Success(normalized)
                if (localDataSource.getPendingUpload(userId)) {
                    _syncState.value = SyncState.OfflinePending
                    LifeTrackSyncWorker.enqueueImmediateSync(appContext)
                }
            }

            // 2. Observe Firestore and merge safely by updatedAt
            try {
                repository.observeUserData(userId).collect { remote ->
                    val baseRemote = remote ?: SampleData.emptyData()
                    val localNow = runCatching { localDataSource.loadUserData(userId) }.getOrNull()
                    val pending = runCatching { localDataSource.getPendingUpload(userId) }.getOrDefault(false)
                    val merged = if (localNow != null && (pending || localNow.lastUpdated > baseRemote.lastUpdated)) {
                        localDataSource.merge(localNow, baseRemote)
                    } else {
                        baseRemote
                    }
                    val normalized = merged.copy(habits = merged.habits.map { HabitScoringEngine.recalculate(it) })
                    currentData = normalized
                    _uiState.value = UiState.Success(normalized)
                    localDataSource.saveUserData(userId, normalized, pendingUpload = pending, lastSyncedAt = if (!pending) System.currentTimeMillis() else 0L)
                    _syncState.value = if (pending) SyncState.OfflinePending else SyncState.Synced

                    if (!recurringMaterialized && normalized.recurringTransactions.isNotEmpty()) {
                        recurringMaterialized = true
                        val mat = FinanceEngine.materializeRecurringTransactions(
                            normalized.transactions,
                            normalized.recurringTransactions
                        )
                        if (mat.changed) {
                            persist(
                                normalized.copy(
                                    transactions = mat.transactions,
                                    recurringTransactions = mat.recurringTransactions
                                )
                            )
                        }
                    }
                }
            } catch (ce: CancellationException) {
                throw ce
            } catch (e: Exception) {
                if (_uiState.value is UiState.Loading) {
                    val fallback = cached ?: SampleData.emptyData()
                    currentData = fallback
                    _uiState.value = UiState.Success(fallback)
                }
                _syncState.value = SyncState.Error(e.message ?: "Offline — changes saved locally")
            }
        }
    }

    // No account: the local Room database is the only copy of the data.
    private suspend fun loadGuestData() {
        _syncState.value = SyncState.Synced
        val stored = try {
            localDataSource.loadUserData(userId) ?: SampleData.emptyData()
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: Exception) {
            // Do not show an empty app here: the next save would overwrite the stored data.
            _uiState.value = UiState.Error(e.message ?: "Could not read data on this device")
            return
        }
        val mat = FinanceEngine.materializeRecurringTransactions(stored.transactions, stored.recurringTransactions)
        val loaded = stored.copy(
            habits = stored.habits.map { HabitScoringEngine.recalculate(it) },
            transactions = mat.transactions,
            recurringTransactions = mat.recurringTransactions
        )
        currentData = loaded
        _uiState.value = UiState.Success(loaded)
        if (mat.changed) persist(loaded)
    }

    internal suspend fun reloadFromLocalStorage() {
        val stored = try {
            localDataSource.loadUserData(userId)
        } catch (ce: CancellationException) {
            throw ce
        } catch (_: Exception) {
            null
        } ?: return
        val normalized = stored.copy(habits = stored.habits.map { HabitScoringEngine.recalculate(it) })
        currentData = normalized
        _uiState.value = UiState.Success(normalized)
        if (!isGuest && runCatching { localDataSource.getPendingUpload(userId) }.getOrDefault(false)) {
            _syncState.value = SyncState.OfflinePending
        }
    }

    private fun persist(next: UserAppData, quiet: Boolean = false) {
        val tasksChanged = next.tasks != currentData.tasks
        val stamped = next.copy(lastUpdated = System.currentTimeMillis())
        currentData = stamped
        _uiState.value = UiState.Success(stamped)
        if (isGuest) {
            viewModelScope.launch {
                runCatching { localDataSource.saveUserData(userId, stamped, pendingUpload = false) }
                    .onSuccess { if (tasksChanged) TodayTasksWidgetProvider.refreshAll(appContext) }
                    .onFailure { _messageEvents.tryEmit("Could not save on this device") }
            }
            return
        }
        _syncState.value = SyncState.Syncing
        viewModelScope.launch {
            // Save to Room immediately for local-first durability
            runCatching { localDataSource.saveUserData(userId, stamped, pendingUpload = true) }
                .onSuccess { if (tasksChanged) TodayTasksWidgetProvider.refreshAll(appContext) }
            repository.saveUserData(stamped)
                .onSuccess {
                    runCatching { localDataSource.markSynced(userId) }
                    _syncState.value = SyncState.Synced
                }
                .onFailure { e ->
                    _syncState.value = SyncState.OfflinePending
                    LifeTrackSyncWorker.enqueueImmediateSync(appContext)
                    if (!quiet) _messageEvents.tryEmit("Saved locally. Cloud sync pending (${e.message ?: "offline"})")
                }
        }
    }

    private fun updateData(transform: (UserAppData) -> UserAppData) {
        persist(transform(currentData))
    }

    fun forceSync() {
        if (isGuest) {
            viewModelScope.launch { loadGuestData() }
            return
        }
        _syncState.value = SyncState.Syncing
        viewModelScope.launch {
            val localNow = runCatching { localDataSource.loadUserData(userId) }.getOrNull()
            val pending = runCatching { localDataSource.getPendingUpload(userId) }.getOrDefault(false)
            repository.getUserData(userId)
                .onSuccess { remote ->
                    val merged = if (localNow != null) localDataSource.merge(localNow, remote) else remote
                    val normalized = merged.copy(habits = merged.habits.map { HabitScoringEngine.recalculate(it) })
                    if (pending || (localNow != null && localNow.lastUpdated > remote.lastUpdated)) {
                        repository.saveUserData(normalized).getOrNull()
                    }
                    localDataSource.saveUserData(userId, normalized, pendingUpload = false, lastSyncedAt = System.currentTimeMillis())
                    currentData = normalized
                    _uiState.value = UiState.Success(normalized)
                    _syncState.value = SyncState.Synced
                    _messageEvents.tryEmit("Synced with cloud")
                }
                .onFailure { e ->
                    _syncState.value = SyncState.Error(e.message ?: "Sync failed")
                    LifeTrackSyncWorker.enqueueImmediateSync(appContext)
                    _messageEvents.tryEmit("Offline — queued background sync")
                }
        }
    }

    fun loadSampleData() {
        persist(SampleData.initialData())
        _messageEvents.tryEmit("Sample data loaded")
    }

    fun resetAllData() {
        persist(SampleData.emptyData())
        _messageEvents.tryEmit("All data cleared")
    }

    fun restoreFromJson(rawJson: String) {
        repository.importFromJsonString(rawJson)
            .onSuccess { imported ->
                val normalized = imported.copy(habits = imported.habits.map { HabitScoringEngine.recalculate(it) })
                persist(normalized)
                _messageEvents.tryEmit("Backup restored successfully")
            }
            .onFailure { e ->
                _messageEvents.tryEmit("Invalid backup file: ${e.message}")
            }
    }

    fun exportBackupJson(): String = repository.exportToJsonString(currentData)

    fun exportTransactionsCsv(): String {
        val sb = StringBuilder("Date,Title,Type,Category,Amount,Payment Method,Notes\n")
        currentData.transactions.filter { it.active }.sortedByDescending { it.date }.forEach { tx ->
            fun esc(s: String) = "\"" + s.replace("\"", "\"\"") + "\""
            sb.append("${tx.date},${esc(tx.title)},${tx.type},${esc(tx.category)},${tx.amount},${esc(tx.paymentMethod)},${esc(tx.notes)}\n")
        }
        return sb.toString()
    }

    fun exportTasksCsv(): String {
        val sb = StringBuilder("Due Date,Due Time,Title,Category,Priority,Status,Completed,Notes\n")
        currentData.tasks.filter { it.active }.forEach { t ->
            fun esc(s: String) = "\"" + s.replace("\"", "\"\"") + "\""
            sb.append("${t.dueDate},${t.dueTime.orEmpty()},${esc(t.title)},${t.category},${t.priority},${t.status},${t.completed},${esc(t.notes)}\n")
        }
        return sb.toString()
    }

    fun deleteCloudAccountData(onComplete: () -> Unit) {
        viewModelScope.launch {
            _syncState.value = SyncState.Syncing
            repository.deleteUserDocument()
                .onSuccess {
                    runCatching { localDataSource.clearAllForUser(userId) }
                    runCatching { Firebase.auth.currentUser?.delete() }
                    _messageEvents.tryEmit("Cloud account data deleted")
                    onComplete()
                }
                .onFailure { e ->
                    _syncState.value = SyncState.Error(e.message ?: "Delete failed")
                    _messageEvents.tryEmit("Could not delete account: ${e.message}")
                }
        }
    }

    // ---- Preferences ----
    fun setUse24HourTime(enabled: Boolean) = viewModelScope.launch { preferencesStore.setUse24HourTime(enabled) }
    fun setWeekStartsOnMonday(monday: Boolean) = viewModelScope.launch { preferencesStore.setWeekStartsOnMonday(monday) }
    fun setThemeMode(mode: String) = viewModelScope.launch { preferencesStore.setThemeMode(mode) }
    fun setTaskRemindersEnabled(enabled: Boolean) {
        viewModelScope.launch { preferencesStore.setTaskRemindersEnabled(enabled) }
        if (enabled) {
            LifeTrackReminderWorker.schedule(appContext)
            _messageEvents.tryEmit("Daily offline reminders enabled")
        } else {
            LifeTrackReminderWorker.cancel(appContext)
            _messageEvents.tryEmit("Daily reminders turned off")
        }
    }

    fun sendReminderDigestNow() {
        val digest = ReminderDigestBuilder.build(currentData)
        val shown = LifeTrackReminderWorker.showDigestNotification(
            context = appContext,
            title = digest.title,
            body = digest.body,
            firstTaskId = digest.firstTaskId
        )
        if (shown) {
            _messageEvents.tryEmit("Reminder preview sent")
        } else {
            _messageEvents.tryEmit("Enable notification permission to preview reminders")
        }
    }

    fun setLastPaymentMethod(method: String) = viewModelScope.launch { preferencesStore.setLastPaymentMethod(method) }

    fun markReminderPermissionAsked() = viewModelScope.launch { preferencesStore.setReminderPermissionAsked(true) }

    fun setTasksViewMode(mode: String) = viewModelScope.launch { preferencesStore.setTasksViewMode(mode) }

    // ---- Pomodoro Session History ----
    fun logPomodoroSession(taskId: String?, taskTitle: String, mode: String, minutes: Int) {
        val safeMins = minutes.coerceAtLeast(1)
        viewModelScope.launch {
            localDataSource.recordPomodoroSession(
                PomodoroSessionEntity(
                    userId = userId,
                    id = DateUtils.newId("pomo"),
                    taskId = taskId,
                    taskTitle = taskTitle.ifBlank { "Focus Session" },
                    mode = mode,
                    durationMinutes = safeMins,
                    completedAt = System.currentTimeMillis()
                )
            )
        }
        if (mode == "work" && !taskId.isNullOrBlank()) {
            logTaskFocusMinutes(taskId, safeMins)
        } else {
            _messageEvents.tryEmit("Logged ${safeMins}m ${mode.replace('_', ' ')} session")
        }
    }

    fun deletePomodoroSession(sessionId: String) {
        viewModelScope.launch { localDataSource.deletePomodoroSession(userId, sessionId) }
    }

    // ---- Tasks ----
    fun addTask(task: TaskItem) {
        val now = System.currentTimeMillis()
        val withId = task.copy(id = task.id.ifBlank { DateUtils.newId("task") }, createdAt = now, updatedAt = now)
        if (withId.completed || withId.status == "done") {
            val result = TaskRecurrenceEngine.completeTask(currentData.tasks, withId, now)
            updateData { it.copy(tasks = result.tasks) }
        } else {
            updateData { it.copy(tasks = listOf(withId) + it.tasks) }
        }
    }

    fun updateTask(task: TaskItem) {
        val now = System.currentTimeMillis()
        val prev = currentData.tasks.firstOrNull { it.id == task.id }
        val wasDone = prev != null && (prev.completed || prev.status == "done")
        val nextDone = task.completed || task.status == "done"

        if (!wasDone && nextDone) {
            val result = TaskRecurrenceEngine.completeTask(currentData.tasks, task, now)
            val spawnedId = result.nextOccurrence?.id
            updateData { it.copy(tasks = result.tasks) }
            if (prev != null) {
                _undoEvents.tryEmit(
                    UndoEvent("Completed \"${task.title}\"") {
                        val restoreAt = System.currentTimeMillis()
                        updateData { data ->
                            data.copy(
                                tasks = TaskRecurrenceEngine.undoCompletion(
                                    tasks = data.tasks,
                                    previousTask = prev,
                                    spawnedOccurrenceId = spawnedId,
                                    restoreAt = restoreAt
                                )
                            )
                        }
                    }
                )
            }
        } else {
            val stamped = if (!nextDone) {
                task.copy(completed = false, completedAt = null, updatedAt = now)
            } else {
                task.copy(completed = true, status = "done", completedAt = task.completedAt ?: now, updatedAt = now)
            }
            updateData { data -> data.copy(tasks = data.tasks.map { if (it.id == task.id) stamped else it }) }
        }
    }

    fun toggleTaskComplete(taskId: String) {
        val prev = currentData.tasks.firstOrNull { it.id == taskId } ?: return
        val now = System.currentTimeMillis()
        val nextDone = !prev.completed
        if (nextDone) {
            val result = TaskRecurrenceEngine.completeTask(currentData.tasks, prev, now)
            val spawnedId = result.nextOccurrence?.id
            updateData { it.copy(tasks = result.tasks) }
            _undoEvents.tryEmit(
                UndoEvent("Completed \"${prev.title}\"") {
                    val restoreAt = System.currentTimeMillis()
                    updateData { data ->
                        data.copy(
                            tasks = TaskRecurrenceEngine.undoCompletion(
                                tasks = data.tasks,
                                previousTask = prev,
                                spawnedOccurrenceId = spawnedId,
                                restoreAt = restoreAt
                            )
                        )
                    }
                }
            )
        } else {
            updateData { data ->
                data.copy(
                    tasks = data.tasks.map { t ->
                        if (t.id == taskId) {
                            t.copy(
                                completed = false,
                                status = "todo",
                                completedAt = null,
                                updatedAt = now
                            )
                        } else t
                    }
                )
            }
            _undoEvents.tryEmit(
                UndoEvent("Reopened \"${prev.title}\"") {
                    val restoreAt = System.currentTimeMillis()
                    updateData { data ->
                        data.copy(
                            tasks = TaskRecurrenceEngine.undoCompletion(
                                tasks = data.tasks,
                                previousTask = prev,
                                spawnedOccurrenceId = null,
                                restoreAt = restoreAt
                            )
                        )
                    }
                }
            )
        }
    }

    fun toggleTaskStar(taskId: String) {
        val now = System.currentTimeMillis()
        updateData { data -> data.copy(tasks = data.tasks.map { if (it.id == taskId) it.copy(starred = !it.starred, updatedAt = now) else it }) }
    }

    fun toggleSubtask(taskId: String, subtaskId: String) {
        val now = System.currentTimeMillis()
        updateData { data ->
            data.copy(tasks = data.tasks.map { t ->
                if (t.id == taskId) t.copy(subtasks = t.subtasks.map { st -> if (st.id == subtaskId) st.copy(completed = !st.completed) else st }, updatedAt = now)
                else t
            })
        }
    }

    fun addSubtask(taskId: String, title: String) {
        if (title.isBlank()) return
        val now = System.currentTimeMillis()
        updateData { data ->
            data.copy(tasks = data.tasks.map { t ->
                if (t.id == taskId) t.copy(subtasks = t.subtasks + Subtask(DateUtils.newId("st"), title.trim(), false), updatedAt = now)
                else t
            })
        }
    }

    fun logTaskFocusMinutes(taskId: String, minutes: Int) {
        val now = System.currentTimeMillis()
        updateData { data ->
            data.copy(tasks = data.tasks.map { t ->
                if (t.id == taskId) t.copy(actualMinutes = (t.actualMinutes ?: 0) + minutes, updatedAt = now) else t
            })
        }
        _messageEvents.tryEmit("Logged ${minutes}m focus session")
    }

    fun deleteTask(taskId: String) {
        val prev = currentData.tasks.firstOrNull { it.id == taskId } ?: return
        val now = System.currentTimeMillis()
        updateData { data -> data.copy(tasks = data.tasks.map { if (it.id == taskId) it.copy(deletedAt = now, updatedAt = now) else it }) }
        _undoEvents.tryEmit(UndoEvent("Deleted \"${prev.title}\"") {
            updateData { data -> data.copy(tasks = data.tasks.map { if (it.id == taskId) it.copy(deletedAt = null, updatedAt = System.currentTimeMillis()) else it }) }
        })
    }

    fun clearCompletedTasks() {
        val completedIds = currentData.tasks.filter { it.active && it.completed }.map { it.id }.toSet()
        if (completedIds.isEmpty()) return
        val now = System.currentTimeMillis()
        updateData { data ->
            data.copy(tasks = data.tasks.map { if (it.id in completedIds) it.copy(deletedAt = now, updatedAt = now) else it })
        }
        _undoEvents.tryEmit(UndoEvent("Cleared ${completedIds.size} completed task${if (completedIds.size == 1) "" else "s"}") {
            val restoreAt = System.currentTimeMillis()
            updateData { data ->
                data.copy(tasks = data.tasks.map { if (it.id in completedIds) it.copy(deletedAt = null, updatedAt = restoreAt) else it })
            }
        })
    }

    fun applyTaskTemplate(template: TaskTemplate) {
        val now = System.currentTimeMillis()
        val newTasks = template.tasks.mapIndexed { idx, tt ->
            TaskItem(
                id = DateUtils.newId("tpl-$idx"),
                title = tt.title,
                description = tt.description,
                category = tt.category,
                priority = tt.priority,
                dueDate = DateUtils.offsetDateString(idx.toLong()),
                estimatedMinutes = tt.estimatedMinutes,
                subtasks = tt.subtasks.mapIndexed { sIdx, st -> Subtask(DateUtils.newId("st-$sIdx"), st, false) },
                tags = tt.tags,
                createdAt = now + idx,
                updatedAt = now + idx
            )
        }
        updateData { it.copy(tasks = newTasks + it.tasks) }
        _messageEvents.tryEmit("Added ${newTasks.size} tasks from ${template.name}")
    }

    // ---- Transactions & Budgets ----
    fun addTransaction(tx: TransactionItem) {
        val now = System.currentTimeMillis()
        val stamped = tx.copy(id = tx.id.ifBlank { DateUtils.newId("tx") }, createdAt = now, updatedAt = now)
        setLastPaymentMethod(stamped.paymentMethod)
        updateData { it.copy(transactions = listOf(stamped) + it.transactions) }
    }

    fun updateTransaction(tx: TransactionItem) {
        val now = System.currentTimeMillis()
        updateData { data -> data.copy(transactions = data.transactions.map { if (it.id == tx.id) tx.copy(updatedAt = now) else it }) }
    }

    fun deleteTransaction(txId: String) {
        val prev = currentData.transactions.firstOrNull { it.id == txId } ?: return
        val now = System.currentTimeMillis()
        updateData { data -> data.copy(transactions = data.transactions.map { if (it.id == txId) it.copy(deletedAt = now, updatedAt = now) else it }) }
        _undoEvents.tryEmit(UndoEvent("Deleted \"${prev.title}\"") {
            updateData { data -> data.copy(transactions = data.transactions.map { if (it.id == txId) it.copy(deletedAt = null, updatedAt = System.currentTimeMillis()) else it }) }
        })
    }

    fun addRecurringTransaction(item: RecurringTransactionItem) {
        val now = System.currentTimeMillis()
        val stamped = item.copy(id = item.id.ifBlank { DateUtils.newId("rec") }, createdAt = now, updatedAt = now)
        val nextSchedules = listOf(stamped) + currentData.recurringTransactions
        val mat = FinanceEngine.materializeRecurringTransactions(currentData.transactions, nextSchedules)
        persist(currentData.copy(transactions = mat.transactions, recurringTransactions = mat.recurringTransactions))
    }

    fun deleteRecurringTransaction(id: String) {
        val prev = currentData.recurringTransactions.firstOrNull { it.id == id } ?: return
        val now = System.currentTimeMillis()
        updateData { data -> data.copy(recurringTransactions = data.recurringTransactions.map { if (it.id == id) it.copy(deletedAt = now, updatedAt = now) else it }) }
        _undoEvents.tryEmit(UndoEvent("Deleted \"${prev.title}\"") {
            updateData { data -> data.copy(recurringTransactions = data.recurringTransactions.map { if (it.id == id) it.copy(deletedAt = null, updatedAt = System.currentTimeMillis()) else it }) }
        })
    }

    fun updateBudget(budget: BudgetSettings) {
        updateData { it.copy(budget = budget) }
        _messageEvents.tryEmit("Budget settings saved")
    }

    // ---- Habits ----
    fun addHabit(habit: HabitItem) {
        val now = System.currentTimeMillis()
        val stamped = HabitScoringEngine.recalculate(habit.copy(id = habit.id.ifBlank { DateUtils.newId("habit") }, createdAt = now, updatedAt = now))
        updateData { it.copy(habits = it.habits + stamped) }
    }

    fun updateHabit(habit: HabitItem) {
        val now = System.currentTimeMillis()
        updateData { data ->
            data.copy(habits = data.habits.map { if (it.id == habit.id) HabitScoringEngine.recalculate(habit.copy(updatedAt = now)) else it })
        }
    }

    fun toggleHabitDate(habitId: String, dateStr: String = DateUtils.todayString()) {
        if (dateStr > DateUtils.todayString()) return
        val now = System.currentTimeMillis()
        var toggledName = ""
        var wasDone = false
        updateData { data ->
            data.copy(habits = data.habits.map { h ->
                if (h.id == habitId) {
                    toggledName = h.name
                    wasDone = h.completedDates.contains(dateStr)
                    val nextDates = if (wasDone) h.completedDates - dateStr else (h.completedDates + dateStr).distinct()
                    HabitScoringEngine.recalculate(h.copy(completedDates = nextDates, updatedAt = now))
                } else h
            })
        }
        if (dateStr == DateUtils.todayString() && wasDone) {
            _undoEvents.tryEmit(UndoEvent("Unchecked \"$toggledName\"") { toggleHabitDate(habitId, dateStr) })
        }
    }

    fun saveHabitNote(habitId: String, dateStr: String, note: String) {
        val now = System.currentTimeMillis()
        updateData { data ->
            data.copy(habits = data.habits.map { h ->
                if (h.id == habitId) {
                    val nextNotes = h.notes.toMutableMap()
                    if (note.isBlank()) nextNotes.remove(dateStr) else nextNotes[dateStr] = note.trim()
                    h.copy(notes = nextNotes, updatedAt = now)
                } else h
            })
        }
    }

    fun addHabitVacation(habitId: String, start: String, end: String, reason: String) {
        val now = System.currentTimeMillis()
        updateData { data ->
            data.copy(habits = data.habits.map { h ->
                if (h.id == habitId) {
                    val next = h.vacationPeriods + VacationPeriod(DateUtils.newId("vac"), start, end, reason.trim())
                    HabitScoringEngine.recalculate(h.copy(vacationPeriods = next, updatedAt = now))
                } else h
            })
        }
    }

    fun deleteHabit(habitId: String) {
        val prev = currentData.habits.firstOrNull { it.id == habitId } ?: return
        val now = System.currentTimeMillis()
        updateData { data -> data.copy(habits = data.habits.map { if (it.id == habitId) it.copy(deletedAt = now, updatedAt = now) else it }) }
        _undoEvents.tryEmit(UndoEvent("Deleted \"${prev.name}\"") {
            updateData { data -> data.copy(habits = data.habits.map { if (it.id == habitId) it.copy(deletedAt = null, updatedAt = System.currentTimeMillis()) else it }) }
        })
    }

    // ---- Notes ----
    fun addNote(note: QuickNote) {
        val now = System.currentTimeMillis()
        val stamped = note.copy(id = note.id.ifBlank { DateUtils.newId("note") }, createdAt = now, contentUpdatedAt = now, updatedAt = now)
        updateData { it.copy(notes = listOf(stamped) + it.notes) }
    }

    fun updateNote(note: QuickNote) {
        val now = System.currentTimeMillis()
        updateData { data ->
            data.copy(notes = data.notes.map {
                if (it.id == note.id) {
                    val contentChanged = it.title != note.title || it.content != note.content
                    note.copy(contentUpdatedAt = if (contentChanged) now else it.contentUpdatedAt, updatedAt = now)
                } else it
            })
        }
    }

    fun toggleNotePin(noteId: String) {
        val now = System.currentTimeMillis()
        updateData { data -> data.copy(notes = data.notes.map { if (it.id == noteId) it.copy(pinned = !it.pinned, updatedAt = now) else it }) }
    }

    fun toggleNoteArchive(noteId: String) {
        val now = System.currentTimeMillis()
        var archived = false
        updateData { data ->
            data.copy(notes = data.notes.map {
                if (it.id == noteId) {
                    archived = !it.archived
                    it.copy(archived = archived, pinned = if (archived) false else it.pinned, updatedAt = now)
                } else it
            })
        }
        _undoEvents.tryEmit(UndoEvent(if (archived) "Note archived" else "Note restored") { toggleNoteArchive(noteId) })
    }

    fun deleteNote(noteId: String) {
        val prev = currentData.notes.firstOrNull { it.id == noteId } ?: return
        val now = System.currentTimeMillis()
        updateData { data -> data.copy(notes = data.notes.map { if (it.id == noteId) it.copy(deletedAt = now, updatedAt = now) else it }) }
        _undoEvents.tryEmit(UndoEvent("Deleted \"${prev.title}\"") {
            updateData { data -> data.copy(notes = data.notes.map { if (it.id == noteId) it.copy(deletedAt = null, updatedAt = System.currentTimeMillis()) else it }) }
        })
    }

    // ---- Daily Life Metrics ----
    fun upsertDailyMetric(metric: DailyLifeMetric) {
        val now = System.currentTimeMillis()
        val existingIdx = currentData.dailyMetrics.indexOfFirst { it.date == metric.date }
        val stamped = metric.copy(id = metric.id.ifBlank { "metric-${metric.date}" }, updatedAt = now, deletedAt = null)
        updateData { data ->
            val next = if (existingIdx >= 0) data.dailyMetrics.map { if (it.date == metric.date) stamped else it }
            else listOf(stamped) + data.dailyMetrics
            data.copy(dailyMetrics = next.sortedByDescending { it.date })
        }
        _messageEvents.tryEmit("Daily check-in saved")
    }
}
