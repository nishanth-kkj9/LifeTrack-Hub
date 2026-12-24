package com.aistudio.lifetrackhub.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import kotlinx.coroutines.flow.Flow

@Dao
interface LifeTrackDao {
    @Query("SELECT * FROM tasks WHERE userId = :userId")
    fun observeTasks(userId: String): Flow<List<TaskEntity>>

    @Query("SELECT * FROM tasks WHERE userId = :userId")
    suspend fun getTasks(userId: String): List<TaskEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertTasks(items: List<TaskEntity>)

    @Query("DELETE FROM tasks WHERE userId = :userId")
    suspend fun clearTasks(userId: String)

    @Query("SELECT * FROM transactions WHERE userId = :userId")
    suspend fun getTransactions(userId: String): List<TransactionEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertTransactions(items: List<TransactionEntity>)

    @Query("DELETE FROM transactions WHERE userId = :userId")
    suspend fun clearTransactions(userId: String)

    @Query("SELECT * FROM recurring_transactions WHERE userId = :userId")
    suspend fun getRecurring(userId: String): List<RecurringTransactionEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertRecurring(items: List<RecurringTransactionEntity>)

    @Query("DELETE FROM recurring_transactions WHERE userId = :userId")
    suspend fun clearRecurring(userId: String)

    @Query("SELECT * FROM exams WHERE userId = :userId")
    suspend fun getExams(userId: String): List<ExamEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertExams(items: List<ExamEntity>)

    @Query("DELETE FROM exams WHERE userId = :userId")
    suspend fun clearExams(userId: String)

    @Query("SELECT * FROM habits WHERE userId = :userId")
    suspend fun getHabits(userId: String): List<HabitEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertHabits(items: List<HabitEntity>)

    @Query("DELETE FROM habits WHERE userId = :userId")
    suspend fun clearHabits(userId: String)

    @Query("SELECT * FROM notes WHERE userId = :userId")
    suspend fun getNotes(userId: String): List<NoteEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertNotes(items: List<NoteEntity>)

    @Query("DELETE FROM notes WHERE userId = :userId")
    suspend fun clearNotes(userId: String)

    @Query("SELECT * FROM daily_metrics WHERE userId = :userId")
    suspend fun getDailyMetrics(userId: String): List<DailyMetricEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertDailyMetrics(items: List<DailyMetricEntity>)

    @Query("DELETE FROM daily_metrics WHERE userId = :userId")
    suspend fun clearDailyMetrics(userId: String)

    @Query("SELECT * FROM user_metadata WHERE userId = :userId LIMIT 1")
    suspend fun getMetadata(userId: String): UserMetadataEntity?

    @Query("SELECT * FROM user_metadata WHERE userId = :userId LIMIT 1")
    fun observeMetadata(userId: String): Flow<UserMetadataEntity?>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertMetadata(item: UserMetadataEntity)

    @Query("UPDATE user_metadata SET pendingUpload = :pending, lastSyncedAt = :syncedAt WHERE userId = :userId")
    suspend fun updateSyncFlags(userId: String, pending: Boolean, syncedAt: Long)

    @Query("SELECT * FROM pomodoro_sessions WHERE userId = :userId ORDER BY completedAt DESC LIMIT 100")
    fun observePomodoroSessions(userId: String): Flow<List<PomodoroSessionEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPomodoroSession(session: PomodoroSessionEntity)

    @Query("DELETE FROM pomodoro_sessions WHERE userId = :userId AND id = :id")
    suspend fun deletePomodoroSession(userId: String, id: String)

    @Query("DELETE FROM user_metadata WHERE userId = :userId")
    suspend fun clearMetadata(userId: String)

    @Query("DELETE FROM pomodoro_sessions WHERE userId = :userId")
    suspend fun clearPomodoroSessions(userId: String)

    @Transaction
    suspend fun replaceSnapshot(
        userId: String,
        tasks: List<TaskEntity>,
        transactions: List<TransactionEntity>,
        recurring: List<RecurringTransactionEntity>,
        exams: List<ExamEntity>,
        habits: List<HabitEntity>,
        notes: List<NoteEntity>,
        metrics: List<DailyMetricEntity>,
        metadata: UserMetadataEntity
    ) {
        clearTasks(userId)
        clearTransactions(userId)
        clearRecurring(userId)
        clearExams(userId)
        clearHabits(userId)
        clearNotes(userId)
        clearDailyMetrics(userId)
        if (tasks.isNotEmpty()) upsertTasks(tasks)
        if (transactions.isNotEmpty()) upsertTransactions(transactions)
        if (recurring.isNotEmpty()) upsertRecurring(recurring)
        if (exams.isNotEmpty()) upsertExams(exams)
        if (habits.isNotEmpty()) upsertHabits(habits)
        if (notes.isNotEmpty()) upsertNotes(notes)
        if (metrics.isNotEmpty()) upsertDailyMetrics(metrics)
        upsertMetadata(metadata)
    }

    @Transaction
    suspend fun clearAllForUser(userId: String) {
        clearTasks(userId)
        clearTransactions(userId)
        clearRecurring(userId)
        clearExams(userId)
        clearHabits(userId)
        clearNotes(userId)
        clearDailyMetrics(userId)
        clearMetadata(userId)
        clearPomodoroSessions(userId)
    }
}
