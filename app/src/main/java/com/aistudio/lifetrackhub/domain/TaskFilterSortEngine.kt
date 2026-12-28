package com.aistudio.lifetrackhub.domain

import java.util.Locale

enum class TaskSortOption(val id: String, val label: String) {
    SMART("smart", "Smart"),
    DUE_DATE("due_date", "Due Date"),
    PRIORITY("priority", "Priority"),
    NEWEST("newest", "Newest")
}

/**
 * Pure deterministic task filtering and sorting helper shared by TasksScreen and unit tests.
 */
object TaskFilterSortEngine {
    private fun priorityRank(priority: String): Int = when (priority.lowercase(Locale.ROOT)) {
        "urgent" -> 0
        "high" -> 1
        "medium" -> 2
        "low" -> 3
        else -> 4
    }

    private fun smartRank(task: TaskItem, todayStr: String): Int = when {
        task.completed -> 5
        task.dueDate.isNotBlank() && task.dueDate < todayStr -> 0
        task.priority.equals("urgent", ignoreCase = true) -> 1
        task.dueDate == todayStr -> 2
        task.starred -> 3
        else -> 4
    }

    fun filterAndSort(
        tasks: List<TaskItem>,
        filterMode: String,
        sortOption: TaskSortOption,
        categoryFilter: String? = null,
        searchQuery: String = "",
        todayStr: String = DateUtils.todayString()
    ): List<TaskItem> {
        val q = searchQuery.trim().lowercase(Locale.ROOT)
        val filtered = tasks.filter { t ->
            if (!t.active) return@filter false
            val matchesFilter = when (filterMode) {
                "active" -> !t.completed
                "overdue" -> !t.completed && t.dueDate.isNotBlank() && t.dueDate < todayStr
                "today" -> t.dueDate == todayStr
                "upcoming" -> !t.completed && t.dueDate.isNotBlank() && t.dueDate > todayStr
                "starred" -> t.starred
                "done" -> t.completed
                else -> true
            }
            val matchesCategory = categoryFilter == null || t.category.equals(categoryFilter, ignoreCase = true)
            val matchesQuery = q.isEmpty() ||
                t.title.lowercase(Locale.ROOT).contains(q) ||
                t.description.lowercase(Locale.ROOT).contains(q) ||
                t.category.lowercase(Locale.ROOT).contains(q) ||
                t.tags.any { it.lowercase(Locale.ROOT).contains(q) }
            matchesFilter && matchesCategory && matchesQuery
        }

        val comparator = when (sortOption) {
            TaskSortOption.SMART -> compareBy<TaskItem>(
                { smartRank(it, todayStr) },
                { priorityRank(it.priority) },
                { it.dueDate.ifBlank { "9999-99-99" } }
            )
            TaskSortOption.DUE_DATE -> compareBy<TaskItem>(
                { it.completed },
                { it.dueDate.ifBlank { "9999-99-99" } },
                { it.dueTime.orEmpty().ifBlank { "99:99" } },
                { priorityRank(it.priority) }
            )
            TaskSortOption.PRIORITY -> compareBy<TaskItem>(
                { it.completed },
                { priorityRank(it.priority) },
                { it.dueDate.ifBlank { "9999-99-99" } }
            )
            TaskSortOption.NEWEST -> compareByDescending<TaskItem> { it.createdAt }
        }
        return filtered.sortedWith(comparator)
    }
}
