package com.aistudio.lifetrackhub.domain

import java.time.DayOfWeek
import java.time.LocalDate

data class TaskCompletionResult(
    val tasks: List<TaskItem>,
    val completedTask: TaskItem,
    val nextOccurrence: TaskItem?
)

/**
 * Single domain helper for completing tasks and spawning the next occurrence
 * when a task repeats (daily, weekdays, weekly, monthly).
 */
object TaskRecurrenceEngine {
    private val RECURRING_SUFFIX_REGEX = Regex("-r-\\d{4}-\\d{2}-\\d{2}$")

    fun seriesIdFor(taskId: String): String =
        taskId.replace(RECURRING_SUFFIX_REGEX, "").ifBlank { "task" }

    fun occurrenceId(seriesId: String, dueDate: String): String =
        "$seriesId-r-$dueDate"

    fun nextDueDate(
        recurring: String,
        dueDate: String,
        today: LocalDate = LocalDate.now()
    ): String? {
        val base = DateUtils.parseDate(dueDate) ?: today
        val next = when (recurring.lowercase()) {
            "daily" -> {
                var d = base.plusDays(1)
                while (!d.isAfter(today)) {
                    d = d.plusDays(1)
                }
                d
            }
            "weekdays" -> {
                var d = nextWeekdayAfter(base)
                while (!d.isAfter(today)) {
                    d = nextWeekdayAfter(d)
                }
                d
            }
            "weekly" -> {
                var d = base.plusWeeks(1)
                while (!d.isAfter(today)) {
                    d = d.plusWeeks(1)
                }
                d
            }
            "monthly" -> {
                var monthsAdded = 1L
                var d = base.plusMonths(monthsAdded)
                while (!d.isAfter(today)) {
                    monthsAdded += 1L
                    d = base.plusMonths(monthsAdded)
                }
                d
            }
            else -> return null
        }
        return next.toString()
    }

    private fun nextWeekdayAfter(date: LocalDate): LocalDate {
        var d = date.plusDays(1)
        while (d.dayOfWeek == DayOfWeek.SATURDAY || d.dayOfWeek == DayOfWeek.SUNDAY) {
            d = d.plusDays(1)
        }
        return d
    }

    /**
     * Marks [task] as done inside [tasks] and, when [TaskItem.recurring] != "none",
     * creates the next occurrence unless an entry with the same series+date ID already exists.
     */
    fun completeTask(
        tasks: List<TaskItem>,
        task: TaskItem,
        now: Long = System.currentTimeMillis(),
        today: LocalDate = LocalDate.now()
    ): TaskCompletionResult {
        val completedTask = task.copy(
            completed = true,
            status = "done",
            completedAt = task.completedAt ?: now,
            updatedAt = now
        )
        val updatedTasks = if (tasks.any { it.id == task.id }) {
            tasks.map { if (it.id == task.id) completedTask else it }
        } else {
            listOf(completedTask) + tasks
        }

        val nextDate = nextDueDate(task.recurring, task.dueDate, today)
            ?: return TaskCompletionResult(
                tasks = updatedTasks,
                completedTask = completedTask,
                nextOccurrence = null
            )

        val nextId = occurrenceId(seriesIdFor(task.id), nextDate)
        if (updatedTasks.any { it.id == nextId && it.active }) {
            return TaskCompletionResult(
                tasks = updatedTasks,
                completedTask = completedTask,
                nextOccurrence = null
            )
        }

        val nextTask = task.copy(
            id = nextId,
            dueDate = nextDate,
            completed = false,
            completedAt = null,
            status = "todo",
            subtasks = task.subtasks.map { st -> st.copy(completed = false) },
            actualMinutes = null,
            createdAt = now,
            updatedAt = now,
            deletedAt = null
        )

        return TaskCompletionResult(
            tasks = listOf(nextTask) + updatedTasks.filterNot { it.id == nextId },
            completedTask = completedTask,
            nextOccurrence = nextTask
        )
    }

    /**
     * Reverts a task completion and removes any newly spawned repeating occurrence.
     */
    fun undoCompletion(
        tasks: List<TaskItem>,
        previousTask: TaskItem,
        spawnedOccurrenceId: String?,
        restoreAt: Long = System.currentTimeMillis()
    ): List<TaskItem> {
        val withoutSpawned = if (spawnedOccurrenceId != null) {
            tasks.filterNot { it.id == spawnedOccurrenceId }
        } else {
            tasks
        }
        return withoutSpawned.map { t ->
            if (t.id == previousTask.id) {
                t.copy(
                    completed = previousTask.completed,
                    status = previousTask.status,
                    completedAt = previousTask.completedAt,
                    updatedAt = restoreAt
                )
            } else {
                t
            }
        }
    }
}
