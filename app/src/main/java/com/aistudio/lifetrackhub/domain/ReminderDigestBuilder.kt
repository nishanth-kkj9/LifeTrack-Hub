package com.aistudio.lifetrackhub.domain

data class ReminderDigest(
    val title: String,
    val body: String,
    val hasActionableItems: Boolean
)

/**
 * Pure deterministic summary builder for daily local reminder notifications.
 */
object ReminderDigestBuilder {
    fun build(
        data: UserAppData,
        todayStr: String = DateUtils.todayString()
    ): ReminderDigest {
        val activeTasks = data.tasks.filter { it.active && !it.completed }
        val overdueCount = activeTasks.count {
            it.dueDate.isNotBlank() && it.dueDate < todayStr
        }
        val dueTodayCount = activeTasks.count { it.dueDate == todayStr }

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
        return ReminderDigest(
            title = title,
            body = parts.joinToString(" · "),
            hasActionableItems = true
        )
    }
}
