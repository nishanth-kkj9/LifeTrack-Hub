package com.aistudio.lifetrackhub.data.local

import androidx.room.Entity
import androidx.room.Index

@Entity(
    tableName = "tasks",
    primaryKeys = ["userId", "id"],
    indices = [Index(value = ["userId", "dueDate"]), Index(value = ["userId", "updatedAt"])]
)
data class TaskEntity(
    val userId: String,
    val id: String,
    val title: String,
    val dueDate: String,
    val priority: String,
    val completed: Boolean,
    val updatedAt: Long,
    val deletedAt: Long?,
    val payloadJson: String
)

@Entity(
    tableName = "transactions",
    primaryKeys = ["userId", "id"],
    indices = [Index(value = ["userId", "date"]), Index(value = ["userId", "type"])]
)
data class TransactionEntity(
    val userId: String,
    val id: String,
    val title: String,
    val amount: Double,
    val type: String,
    val category: String,
    val date: String,
    val updatedAt: Long,
    val deletedAt: Long?,
    val payloadJson: String
)

@Entity(tableName = "recurring_transactions", primaryKeys = ["userId", "id"])
data class RecurringTransactionEntity(
    val userId: String,
    val id: String,
    val updatedAt: Long,
    val deletedAt: Long?,
    val payloadJson: String
)

/** Unused legacy table kept to preserve saved Room database schema (version 1). */
@Entity(tableName = "exams", primaryKeys = ["userId", "id"])
data class ExamEntity(
    val userId: String,
    val id: String,
    val examDate: String,
    val updatedAt: Long,
    val deletedAt: Long?,
    val payloadJson: String
)

@Entity(tableName = "habits", primaryKeys = ["userId", "id"])
data class HabitEntity(
    val userId: String,
    val id: String,
    val updatedAt: Long,
    val deletedAt: Long?,
    val payloadJson: String
)

@Entity(tableName = "notes", primaryKeys = ["userId", "id"])
data class NoteEntity(
    val userId: String,
    val id: String,
    val pinned: Boolean,
    val archived: Boolean,
    val updatedAt: Long,
    val deletedAt: Long?,
    val payloadJson: String
)

@Entity(tableName = "daily_metrics", primaryKeys = ["userId", "date"])
data class DailyMetricEntity(
    val userId: String,
    val date: String,
    val updatedAt: Long,
    val deletedAt: Long?,
    val payloadJson: String
)

@Entity(tableName = "user_metadata", primaryKeys = ["userId"])
data class UserMetadataEntity(
    val userId: String,
    val budgetJson: String,
    /** Unused legacy column kept to preserve saved Room database schema (version 1). */
    val vtuProfileJson: String,
    val masterPlan: String,
    val lastUpdated: Long,
    val version: Int,
    val pendingUpload: Boolean,
    val lastSyncedAt: Long
)

@Entity(
    tableName = "pomodoro_sessions",
    primaryKeys = ["userId", "id"],
    indices = [Index(value = ["userId", "completedAt"])]
)
data class PomodoroSessionEntity(
    val userId: String,
    val id: String,
    val taskId: String?,
    val taskTitle: String,
    val mode: String, // work, short_break, long_break
    val durationMinutes: Int,
    val completedAt: Long
)
