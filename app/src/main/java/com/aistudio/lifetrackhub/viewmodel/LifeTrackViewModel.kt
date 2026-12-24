package com.aistudio.lifetrackhub.viewmodel

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.aistudio.lifetrackhub.data.AppPreferences
import com.aistudio.lifetrackhub.data.LifeTrackRepository
import com.aistudio.lifetrackhub.data.LocalPreferencesStore
import com.aistudio.lifetrackhub.data.local.PomodoroSessionEntity
import com.aistudio.lifetrackhub.data.local.RoomLocalDataSource
import com.aistudio.lifetrackhub.data.sync.LifeTrackSyncWorker
import com.aistudio.lifetrackhub.domain.BudgetSettings
import com.aistudio.lifetrackhub.domain.DailyLifeMetric
import com.aistudio.lifetrackhub.domain.DateUtils
import com.aistudio.lifetrackhub.domain.ExamReminder
import com.aistudio.lifetrackhub.domain.ExamTopic
import com.aistudio.lifetrackhub.domain.FinanceEngine
import com.aistudio.lifetrackhub.domain.HabitItem
import com.aistudio.lifetrackhub.domain.HabitScoringEngine
import com.aistudio.lifetrackhub.domain.QuickNote
import com.aistudio.lifetrackhub.domain.RecurringTransactionItem
import com.aistudio.lifetrackhub.domain.SampleData
import com.aistudio.lifetrackhub.domain.Subtask
import com.aistudio.lifetrackhub.domain.TaskItem
import com.aistudio.lifetrackhub.domain.TaskTemplate
import com.aistudio.lifetrackhub.domain.TransactionItem
import com.aistudio.lifetrackhub.domain.UiState
import com.aistudio.lifetrackhub.domain.UserAppData
import com.aistudio.lifetrackhub.domain.VacationPeriod
import com.aistudio.lifetrackhub.domain.VtuEngine
import com.aistudio.lifetrackhub.domain.VtuProfile
import com.aistudio.lifetrackhub.domain.VtuSemesterData
import com.aistudio.lifetrackhub.domain.VtuSubjectRecord
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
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
    private val preferencesStore: LocalPreferencesStore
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

    init {
        viewModelScope.launch {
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

    private fun persist(next: UserAppData, quiet: Boolean = false) {
        val stamped = next.copy(lastUpdated = System.currentTimeMillis())
        currentData = stamped
        _uiState.value = UiState.Success(stamped)
        _syncState.value = SyncState.Syncing
        viewModelScope.launch {
            // Save to Room immediately for local-first durability
            runCatching { localDataSource.saveUserData(userId, stamped, pendingUpload = true) }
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
    fun setTaskRemindersEnabled(enabled: Boolean) = viewModelScope.launch { preferencesStore.setTaskRemindersEnabled(enabled) }
    fun setLastPaymentMethod(method: String) = viewModelScope.launch { preferencesStore.setLastPaymentMethod(method) }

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
        updateData { it.copy(tasks = listOf(withId) + it.tasks) }
    }

    fun updateTask(task: TaskItem) {
        val now = System.currentTimeMillis()
        updateData { data -> data.copy(tasks = data.tasks.map { if (it.id == task.id) task.copy(updatedAt = now) else it }) }
    }

    fun toggleTaskComplete(taskId: String) {
        val now = System.currentTimeMillis()
        updateData { data ->
            data.copy(
                tasks = data.tasks.map { t ->
                    if (t.id == taskId) {
                        val nextDone = !t.completed
                        t.copy(completed = nextDone, status = if (nextDone) "done" else "todo", completedAt = if (nextDone) now else null, updatedAt = now)
                    } else t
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
        val now = System.currentTimeMillis()
        updateData { data -> data.copy(recurringTransactions = data.recurringTransactions.map { if (it.id == id) it.copy(deletedAt = now, updatedAt = now) else it }) }
    }

    fun updateBudget(budget: BudgetSettings) {
        updateData { it.copy(budget = budget) }
        _messageEvents.tryEmit("Budget settings saved")
    }

    // ---- Exams ----
    fun addExam(exam: ExamReminder) {
        val now = System.currentTimeMillis()
        val stamped = exam.copy(id = exam.id.ifBlank { DateUtils.newId("exam") }, createdAt = now, updatedAt = now)
        updateData { it.copy(exams = (it.exams + stamped).sortedBy { e -> e.examDate }) }
    }

    fun updateExam(exam: ExamReminder) {
        val now = System.currentTimeMillis()
        updateData { data -> data.copy(exams = data.exams.map { if (it.id == exam.id) exam.copy(updatedAt = now) else it }.sortedBy { it.examDate }) }
    }

    fun toggleExamTopic(examId: String, topicId: String) {
        val now = System.currentTimeMillis()
        updateData { data ->
            data.copy(exams = data.exams.map { ex ->
                if (ex.id == examId) ex.copy(topics = ex.topics.map { tp -> if (tp.id == topicId) tp.copy(completed = !tp.completed) else tp }, updatedAt = now)
                else ex
            })
        }
    }

    fun addExamTopic(examId: String, title: String) {
        if (title.isBlank()) return
        val now = System.currentTimeMillis()
        updateData { data ->
            data.copy(exams = data.exams.map { ex ->
                if (ex.id == examId) ex.copy(topics = ex.topics + ExamTopic(DateUtils.newId("top"), title.trim(), false), updatedAt = now)
                else ex
            })
        }
    }

    fun cycleExamStatus(examId: String) {
        val order = listOf("not_started", "studying", "reviewing", "ready")
        val now = System.currentTimeMillis()
        updateData { data ->
            data.copy(exams = data.exams.map { ex ->
                if (ex.id == examId) ex.copy(status = order[(order.indexOf(ex.status) + 1) % order.size], updatedAt = now)
                else ex
            })
        }
    }

    fun deleteExam(examId: String) {
        val now = System.currentTimeMillis()
        updateData { data -> data.copy(exams = data.exams.map { if (it.id == examId) it.copy(deletedAt = now, updatedAt = now) else it }) }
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

    // ---- VTU Profile ----
    fun updateVtuProfile(profile: VtuProfile) {
        updateData { it.copy(vtuProfile = profile.copy(lastSyncedAt = System.currentTimeMillis())) }
    }

    fun updateVtuAttendance(semesterNumber: Int, subjectId: String, deltaAttended: Int, deltaTotal: Int) {
        val profile = currentData.vtuProfile
        val nextSems = profile.semesters.map { sem ->
            if (sem.semesterNumber == semesterNumber) {
                sem.copy(subjects = sem.subjects.map { sub ->
                    if (sub.id == subjectId) {
                        val newTotal = (sub.totalClasses + deltaTotal).coerceAtLeast(0)
                        val newAttended = (sub.attendedClasses + deltaAttended).coerceIn(0, newTotal)
                        sub.copy(attendedClasses = newAttended, totalClasses = newTotal)
                    } else sub
                })
            } else sem
        }
        updateVtuProfile(profile.copy(semesters = nextSems))
    }

    fun addOrUpdateVtuSubject(semesterNumber: Int, subject: VtuSubjectRecord) {
        val profile = currentData.vtuProfile
        val exists = profile.semesters.any { it.semesterNumber == semesterNumber }
        val nextSems = if (exists) {
            profile.semesters.map { sem ->
                if (sem.semesterNumber == semesterNumber) {
                    val hasSub = sem.subjects.any { it.id == subject.id }
                    val nextSubs = if (hasSub) sem.subjects.map { if (it.id == subject.id) subject else it } else sem.subjects + subject
                    val (sgpa, credits) = VtuEngine.calculateSgpa(nextSubs, sem.scheme)
                    sem.copy(subjects = nextSubs, sgpa = sgpa, totalCredits = credits)
                } else sem
            }
        } else {
            val (sgpa, credits) = VtuEngine.calculateSgpa(listOf(subject), profile.scheme)
            (profile.semesters + VtuSemesterData(semesterNumber, profile.scheme, profile.branch, listOf(subject), sgpa, credits)).sortedBy { it.semesterNumber }
        }
        updateVtuProfile(profile.copy(semesters = nextSems))
    }

    fun deleteVtuSubject(semesterNumber: Int, subjectId: String) {
        val profile = currentData.vtuProfile
        val nextSems = profile.semesters.map { sem ->
            if (sem.semesterNumber == semesterNumber) {
                val nextSubs = sem.subjects.filterNot { it.id == subjectId }
                val (sgpa, credits) = VtuEngine.calculateSgpa(nextSubs, sem.scheme)
                sem.copy(subjects = nextSubs, sgpa = sgpa, totalCredits = credits)
            } else sem
        }
        updateVtuProfile(profile.copy(semesters = nextSems))
    }

    fun importVtuSubjectsToSemester(semesterNumber: Int, subjects: List<VtuSubjectRecord>, studentName: String?, usn: String?) {
        val profile = currentData.vtuProfile
        val (sgpa, credits) = VtuEngine.calculateSgpa(subjects, profile.scheme)
        val nextSems = if (profile.semesters.any { it.semesterNumber == semesterNumber }) {
            profile.semesters.map { sem ->
                if (sem.semesterNumber == semesterNumber) sem.copy(subjects = subjects, sgpa = sgpa, totalCredits = credits) else sem
            }
        } else {
            (profile.semesters + VtuSemesterData(semesterNumber, profile.scheme, profile.branch, subjects, sgpa, credits)).sortedBy { it.semesterNumber }
        }
        updateVtuProfile(
            profile.copy(
                studentName = studentName?.takeIf { it.isNotBlank() } ?: profile.studentName,
                usn = usn?.takeIf { it.isNotBlank() } ?: profile.usn,
                semesters = nextSems
            )
        )
        _messageEvents.tryEmit("Imported ${subjects.size} subjects to Semester $semesterNumber")
    }
}
