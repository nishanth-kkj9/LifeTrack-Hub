package com.aistudio.lifetrackhub.data.local

import com.aistudio.lifetrackhub.domain.BudgetSettings
import com.aistudio.lifetrackhub.domain.DailyLifeMetric
import com.aistudio.lifetrackhub.domain.ExamReminder
import com.aistudio.lifetrackhub.domain.HabitItem
import com.aistudio.lifetrackhub.domain.QuickNote
import com.aistudio.lifetrackhub.domain.RecurringTransactionItem
import com.aistudio.lifetrackhub.domain.TaskItem
import com.aistudio.lifetrackhub.domain.TransactionItem
import com.aistudio.lifetrackhub.domain.UserAppData
import com.aistudio.lifetrackhub.domain.VtuProfile
import kotlinx.coroutines.flow.Flow
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

class RoomLocalDataSource(private val dao: LifeTrackDao) {
    private val json = Json {
        ignoreUnknownKeys = true
        coerceInputValues = true
        encodeDefaults = true
        explicitNulls = false
    }

    suspend fun loadUserData(userId: String): UserAppData? {
        val meta = dao.getMetadata(userId) ?: return null
        val tasks = dao.getTasks(userId).mapNotNull { runCatching { json.decodeFromString<TaskItem>(it.payloadJson) }.getOrNull() }
        val txs = dao.getTransactions(userId).mapNotNull { runCatching { json.decodeFromString<TransactionItem>(it.payloadJson) }.getOrNull() }
        val rec = dao.getRecurring(userId).mapNotNull { runCatching { json.decodeFromString<RecurringTransactionItem>(it.payloadJson) }.getOrNull() }
        val exams = dao.getExams(userId).mapNotNull { runCatching { json.decodeFromString<ExamReminder>(it.payloadJson) }.getOrNull() }
        val habits = dao.getHabits(userId).mapNotNull { runCatching { json.decodeFromString<HabitItem>(it.payloadJson) }.getOrNull() }
        val notes = dao.getNotes(userId).mapNotNull { runCatching { json.decodeFromString<QuickNote>(it.payloadJson) }.getOrNull() }
        val metrics = dao.getDailyMetrics(userId).mapNotNull { runCatching { json.decodeFromString<DailyLifeMetric>(it.payloadJson) }.getOrNull() }
        val budget = runCatching { json.decodeFromString<BudgetSettings>(meta.budgetJson) }.getOrDefault(BudgetSettings())
        // Legacy unused fields kept for schema, sync, and backup compatibility
        val vtu = runCatching { json.decodeFromString<VtuProfile>(meta.vtuProfileJson) }.getOrDefault(VtuProfile())

        return UserAppData(
            tasks = tasks,
            transactions = txs,
            recurringTransactions = rec,
            budget = budget,
            exams = exams,
            habits = habits,
            notes = notes,
            dailyMetrics = metrics,
            vtuProfile = vtu,
            masterPlan = meta.masterPlan,
            lastUpdated = meta.lastUpdated,
            version = meta.version
        )
    }

    suspend fun saveUserData(
        userId: String,
        data: UserAppData,
        pendingUpload: Boolean,
        lastSyncedAt: Long = 0L
    ) {
        val existingMeta = dao.getMetadata(userId)
        val effectiveSynced = if (lastSyncedAt > 0L) lastSyncedAt else existingMeta?.lastSyncedAt ?: 0L
        dao.replaceSnapshot(
            userId = userId,
            tasks = data.tasks.map {
                TaskEntity(userId, it.id, it.title, it.dueDate, it.priority, it.completed, it.updatedAt, it.deletedAt, json.encodeToString(it))
            },
            transactions = data.transactions.map {
                TransactionEntity(userId, it.id, it.title, it.amount, it.type, it.category, it.date, it.updatedAt, it.deletedAt, json.encodeToString(it))
            },
            recurring = data.recurringTransactions.map {
                RecurringTransactionEntity(userId, it.id, it.updatedAt, it.deletedAt, json.encodeToString(it))
            },
            exams = data.exams.map {
                ExamEntity(userId, it.id, it.examDate, it.updatedAt, it.deletedAt, json.encodeToString(it))
            },
            habits = data.habits.map {
                HabitEntity(userId, it.id, it.updatedAt, it.deletedAt, json.encodeToString(it))
            },
            notes = data.notes.map {
                NoteEntity(userId, it.id, it.pinned, it.archived, it.updatedAt, it.deletedAt, json.encodeToString(it))
            },
            metrics = data.dailyMetrics.map {
                DailyMetricEntity(userId, it.date, it.updatedAt, it.deletedAt, json.encodeToString(it))
            },
            metadata = UserMetadataEntity(
                userId = userId,
                budgetJson = json.encodeToString(data.budget),
                vtuProfileJson = json.encodeToString(data.vtuProfile),
                masterPlan = data.masterPlan,
                lastUpdated = data.lastUpdated,
                version = data.version.coerceAtLeast(1),
                pendingUpload = pendingUpload,
                lastSyncedAt = effectiveSynced
            )
        )
    }

    suspend fun getPendingUpload(userId: String): Boolean = dao.getMetadata(userId)?.pendingUpload ?: false

    suspend fun markSynced(userId: String, syncedAt: Long = System.currentTimeMillis()) {
        dao.updateSyncFlags(userId, pending = false, syncedAt = syncedAt)
    }

    fun observePomodoroSessions(userId: String): Flow<List<PomodoroSessionEntity>> =
        dao.observePomodoroSessions(userId)

    suspend fun recordPomodoroSession(session: PomodoroSessionEntity) =
        dao.insertPomodoroSession(session)

    suspend fun deletePomodoroSession(userId: String, id: String) =
        dao.deletePomodoroSession(userId, id)

    suspend fun clearAllForUser(userId: String) = dao.clearAllForUser(userId)

    /** Deterministic per-record last-write-wins merge based on updatedAt timestamps. */
    fun merge(local: UserAppData, remote: UserAppData): UserAppData {
        fun <T> mergeList(
            a: List<T>,
            b: List<T>,
            idOf: (T) -> String,
            updatedOf: (T) -> Long
        ): List<T> {
            val map = linkedMapOf<String, T>()
            for (item in a) map[idOf(item)] = item
            for (item in b) {
                val id = idOf(item)
                val prev = map[id]
                if (prev == null || updatedOf(item) >= updatedOf(prev)) {
                    map[id] = item
                }
            }
            return map.values.toList()
        }

        val remoteNewer = remote.lastUpdated >= local.lastUpdated
        return UserAppData(
            tasks = mergeList(local.tasks, remote.tasks, { it.id }, { it.updatedAt }),
            transactions = mergeList(local.transactions, remote.transactions, { it.id }, { it.updatedAt }),
            recurringTransactions = mergeList(local.recurringTransactions, remote.recurringTransactions, { it.id }, { it.updatedAt }),
            budget = if (remoteNewer) remote.budget else local.budget,
            exams = mergeList(local.exams, remote.exams, { it.id }, { it.updatedAt }),
            habits = mergeList(local.habits, remote.habits, { it.id }, { it.updatedAt }),
            notes = mergeList(local.notes, remote.notes, { it.id }, { it.updatedAt }),
            dailyMetrics = mergeList(local.dailyMetrics, remote.dailyMetrics, { it.date }, { it.updatedAt }),
            vtuProfile = if (remoteNewer) remote.vtuProfile else local.vtuProfile,
            masterPlan = if (remoteNewer) remote.masterPlan else local.masterPlan,
            lastUpdated = maxOf(local.lastUpdated, remote.lastUpdated),
            version = maxOf(local.version, remote.version)
        )
    }
}
