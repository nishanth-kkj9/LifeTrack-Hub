package com.aistudio.lifetrackhub.domain

import java.util.Locale

data class ReminderDigest(
    val title: String,
    val body: String,
    val hasActionableItems: Boolean,
    val firstTaskId: String? = null,
    val firstTaskTitle: String? = null
)

/**
 * Pure deterministic summary builder for daily local reminder notifications
 * and shared task ordering for the home screen widget.
 */
object ReminderDigestBuilder {
    private fun priorityRank(priority: String): Int = when (priority.lowercase(Locale.ROOT)) {
        "urgent" -> 0
        "high" -> 1
        "medium" -> 2
        "low" -> 3
        else -> 4
    }

    /**
     * Returns open overdue and due-today tasks ordered deterministically:
     * overdue first, then dueDate, dueTime, priority, and createdAt.
     */
    fun pickTodayOpenTasks(
        tasks: List<TaskItem>,
        todayStr: String = DateUtils.todayString(),
        limit: Int = Int.MAX_VALUE
    ): List<TaskItem> {
        return tasks
            .filter { it.active && !it.completed && it.dueDate.isNotBlank() && it.dueDate <= todayStr }
            .sortedWith(
                compareBy<TaskItem>(
                    { if (it.dueDate < todayStr) 0 else 1 },
                    { it.dueDate },
                    { it.dueTime.orEmpty().ifBlank { "99:99" } },
                    { priorityRank(it.priority) },
                    { it.createdAt }
                )
            )
            .take(limit)
    }

    fun build(
        data: UserAppData,
        todayStr: String = DateUtils.todayString()
    ): ReminderDigest {
        val dueOrOverdue = pickTodayOpenTasks(data.tasks, todayStr)
        val firstTask = dueOrOverdue.firstOrNull()
        val overdueCount = dueOrOverdue.count { it.dueDate < todayStr }
        val dueTodayCount = dueOrOverdue.count { it.dueDate == todayStr }

        val pendingHabits = data.habits.count {
            it.active && HabitScoringEngine.todayStatus(it, todayStr) == "DUE"
        }

        val parts = mutableListOf<String>()
        if (overdueCount > 0) parts.add("$overdueCount overdue")
        if (dueTodayCount > 0) parts.add("$dueTodayCount due today")
        if (pendingHabits > 0) parts.add("$pendingHabits habit${if (pendingHabits == 1) "" else "s"} left")

        if (parts.isEmpty()) {
            return ReminderDigest(
                title = "You're all caught up",
                body = "No overdue tasks or pending habits for today.",
                hasActionableItems = false
            )
        }

        val totalTasks = overdueCount + dueTodayCount
        val title = when {
            overdueCount > 0 -> "$overdueCount overdue task${if (overdueCount == 1) "" else "s"} to review"
            totalTasks > 0 -> "$totalTasks task${if (totalTasks == 1) "" else "s"} on today's plan"
            else -> "$pendingHabits habit${if (pendingHabits == 1) "" else "s"} waiting today"
        }
        val body = if (firstTask != null) {
            "First: ${firstTask.title.trim()} · ${parts.joinToString(" · ")}"
        } else {
            parts.joinToString(" · ")
        }
        return ReminderDigest(
            title = title,
            body = body,
            hasActionableItems = true,
            firstTaskId = firstTask?.id,
            firstTaskTitle = firstTask?.title?.trim()
        )
    }
}
