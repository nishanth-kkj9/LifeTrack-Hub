package com.aistudio.lifetrackhub.ui.screens

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.LibraryBooks
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.DeleteSweep
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Timer
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.aistudio.lifetrackhub.domain.DateUtils
import com.aistudio.lifetrackhub.domain.TaskFilterSortEngine
import com.aistudio.lifetrackhub.domain.TaskItem
import com.aistudio.lifetrackhub.domain.TaskSortOption
import com.aistudio.lifetrackhub.domain.TaskTemplate
import com.aistudio.lifetrackhub.ui.components.EmptyStatePanel
import com.aistudio.lifetrackhub.ui.components.QuickAddTaskBar
import com.aistudio.lifetrackhub.ui.components.SectionCard
import com.aistudio.lifetrackhub.ui.components.TaskRowCard
import com.aistudio.lifetrackhub.ui.components.TaskTemplatesDialog
import com.aistudio.lifetrackhub.ui.theme.Amber100
import com.aistudio.lifetrackhub.ui.theme.Amber700
import com.aistudio.lifetrackhub.ui.theme.Emerald100
import com.aistudio.lifetrackhub.ui.theme.Emerald700
import com.aistudio.lifetrackhub.ui.theme.Indigo100
import com.aistudio.lifetrackhub.ui.theme.Indigo700
import com.aistudio.lifetrackhub.ui.theme.Rose100
import com.aistudio.lifetrackhub.ui.theme.Rose700

@Composable
fun TasksScreen(
    tasks: List<TaskItem>,
    use24Hour: Boolean,
    onAddTask: (TaskItem) -> Unit,
    onOpenNewTaskDialog: () -> Unit,
    onToggleTask: (String) -> Unit,
    onToggleStar: (String) -> Unit,
    onUpdateTask: (TaskItem) -> Unit,
    onOpenTask: (TaskItem) -> Unit,
    onStartFocus: (TaskItem) -> Unit,
    onOpenPomodoro: () -> Unit,
    onApplyTemplate: (TaskTemplate) -> Unit,
    onClearCompleted: () -> Unit
) {
    var viewMode by remember { mutableStateOf("list") } // list, kanban, matrix, schedule
    var filterMode by remember { mutableStateOf("all") } // all, active, overdue, today, starred, done
    var sortOption by remember { mutableStateOf(TaskSortOption.SMART) }
    var categoryFilter by remember { mutableStateOf<String?>(null) }
    var searchQuery by remember { mutableStateOf("") }
    var showTemplates by remember { mutableStateOf(false) }
    val today = DateUtils.todayString()

    val activeTasks = remember(tasks) { tasks.filter { it.active } }
    val doneCount = activeTasks.count { it.completed }
    val availableCategories = remember(activeTasks) {
        activeTasks.map { it.category.lowercase() }.filter { it.isNotBlank() }.distinct().sorted()
    }
    val filtered = remember(activeTasks, filterMode, sortOption, categoryFilter, searchQuery, today) {
        TaskFilterSortEngine.filterAndSort(
            tasks = activeTasks,
            filterMode = filterMode,
            sortOption = sortOption,
            categoryFilter = categoryFilter,
            searchQuery = searchQuery,
            todayStr = today
        )
    }

    if (showTemplates) {
        TaskTemplatesDialog(onDismiss = { showTemplates = false }, onApply = onApplyTemplate)
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("tasks_screen"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Tasks", style = MaterialTheme.typography.headlineSmall)
                        Text(
                            "${activeTasks.count { !it.completed }} remaining · $doneCount done",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    IconButton(
                        onClick = onOpenPomodoro,
                        modifier = Modifier.testTag("tasks_open_pomodoro_button")
                    ) {
                        Icon(
                            Icons.Outlined.Timer,
                            contentDescription = "Open focus timer",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedButton(
                        onClick = { showTemplates = true },
                        modifier = Modifier.testTag("task_templates_button")
                    ) {
                        Icon(Icons.AutoMirrored.Outlined.LibraryBooks, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Templates")
                    }
                    Button(
                        onClick = onOpenNewTaskDialog,
                        modifier = Modifier.testTag("add_task_button")
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("New")
                    }
                }
            }
        }

        item { QuickAddTaskBar(onAddParsed = onAddTask) }

        // Search input
        item {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null) },
                trailingIcon = {
                    if (searchQuery.isNotEmpty()) {
                        IconButton(onClick = { searchQuery = "" }) {
                            Icon(Icons.Outlined.Close, contentDescription = "Clear search")
                        }
                    }
                },
                placeholder = { Text("Search tasks, tags, or descriptions...") },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("tasks_search_input")
            )
        }

        // View switcher
        item {
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                listOf("list" to "List", "kanban" to "Kanban", "matrix" to "Eisenhower", "schedule" to "Schedule").forEach { (id, label) ->
                    FilterChip(
                        selected = viewMode == id,
                        onClick = { viewMode = id },
                        label = { Text(label) },
                        modifier = Modifier.testTag("tasks_view_$id")
                    )
                }
            }
        }

        // Filter row
        item {
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                listOf("all" to "All", "active" to "Active", "today" to "Today", "overdue" to "Overdue", "starred" to "Starred", "done" to "Done").forEach { (id, label) ->
                    FilterChip(
                        selected = filterMode == id,
                        onClick = { filterMode = id },
                        label = { Text(label) },
                        modifier = Modifier.testTag("tasks_filter_$id")
                    )
                }
                if (doneCount > 0) {
                    TextButton(
                        onClick = onClearCompleted,
                        modifier = Modifier.testTag("clear_completed_tasks_button")
                    ) {
                        Icon(Icons.Outlined.DeleteSweep, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Clear Done")
                    }
                }
            }
        }

        // Sort + Category row
        item {
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Sort:", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                TaskSortOption.entries.forEach { opt ->
                    FilterChip(
                        selected = sortOption == opt,
                        onClick = { sortOption = opt },
                        label = { Text(opt.label) },
                        modifier = Modifier.testTag("tasks_sort_${opt.id}")
                    )
                }
                if (availableCategories.size > 1) {
                    Text("·", color = MaterialTheme.colorScheme.onSurfaceVariant)
                    availableCategories.forEach { cat ->
                        FilterChip(
                            selected = categoryFilter == cat,
                            onClick = { categoryFilter = if (categoryFilter == cat) null else cat },
                            label = { Text(cat.replaceFirstChar { it.uppercase() }) }
                        )
                    }
                }
            }
        }

        if (filtered.isEmpty()) {
            item {
                val hasActiveFilters = searchQuery.isNotBlank() || categoryFilter != null || filterMode != "all"
                EmptyStatePanel(
                    icon = Icons.Outlined.CheckCircle,
                    title = "No tasks match this filter",
                    description = if (hasActiveFilters) "Clear your search or filters to view all tasks." else "Add your first task with natural language above.",
                    actionLabel = if (hasActiveFilters) "Reset Filters" else "Add Task",
                    onAction = {
                        if (hasActiveFilters) {
                            searchQuery = ""
                            categoryFilter = null
                            filterMode = "all"
                        } else {
                            onOpenNewTaskDialog()
                        }
                    }
                )
            }
        } else {
            when (viewMode) {
                "list" -> {
                    items(filtered, key = { it.id }) { task ->
                        TaskRowCard(
                            task = task,
                            use24Hour = use24Hour,
                            onToggleComplete = { onToggleTask(task.id) },
                            onToggleStar = { onToggleStar(task.id) },
                            onClick = { onOpenTask(task) },
                            onFocus = { onStartFocus(task) }
                        )
                    }
                }
                "kanban" -> {
                    val columns = listOf(
                        "todo" to "To Do",
                        "in_progress" to "In Progress",
                        "in_review" to "In Review",
                        "done" to "Done"
                    )
                    columns.forEach { (statusId, label) ->
                        val colTasks = filtered.filter {
                            if (statusId == "done") it.completed || it.status == "done"
                            else !it.completed && it.status == statusId
                        }
                        item(key = "col-$statusId") {
                            SectionCard {
                                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Text("$label (${colTasks.size})", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                    if (colTasks.isEmpty()) {
                                        Text("No items", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    } else {
                                        colTasks.forEach { t ->
                                            TaskRowCard(
                                                task = t,
                                                use24Hour = use24Hour,
                                                onToggleComplete = { onToggleTask(t.id) },
                                                onToggleStar = { onToggleStar(t.id) },
                                                onClick = { onOpenTask(t) }
                                            )
                                            Row(
                                                modifier = Modifier.horizontalScroll(rememberScrollState()),
                                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                                            ) {
                                                columns.filter { it.first != statusId }.forEach { (targetId, targetLabel) ->
                                                    FilterChip(
                                                        selected = false,
                                                        onClick = {
                                                            onUpdateTask(t.copy(status = targetId, completed = targetId == "done"))
                                                        },
                                                        label = { Text("→ $targetLabel", style = MaterialTheme.typography.labelSmall) }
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
                "matrix" -> {
                    val q1 = filtered.filter { !it.completed && (it.priority == "urgent" || (it.priority == "high" && it.dueDate <= today)) }
                    val q2 = filtered.filter { !it.completed && it !in q1 && it.priority == "high" }
                    val q3 = filtered.filter { !it.completed && it !in q1 && it !in q2 && it.dueDate == today }
                    val q4 = filtered.filter { !it.completed && it !in q1 && it !in q2 && it !in q3 }

                    val quads = listOf(
                        Triple("Do First (Urgent & Important)", q1, Rose100 to Rose700),
                        Triple("Schedule (Important)", q2, Indigo100 to Indigo700),
                        Triple("Delegate / Quick (Urgent)", q3, Amber100 to Amber700),
                        Triple("Later (Low Priority)", q4, Emerald100 to Emerald700)
                    )
                    items(quads, key = { it.first }) { (title, itemsList, colors) ->
                        SectionCard(containerColor = colors.first.copy(alpha = 0.35f)) {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Surface(shape = RoundedCornerShape(999.dp), color = colors.first) {
                                    Text(
                                        "$title · ${itemsList.size}",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = colors.second,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                    )
                                }
                                if (itemsList.isEmpty()) {
                                    Text("Clear quadrant", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                } else {
                                    itemsList.forEach { t ->
                                        TaskRowCard(
                                            task = t,
                                            use24Hour = use24Hour,
                                            onToggleComplete = { onToggleTask(t.id) },
                                            onToggleStar = { onToggleStar(t.id) },
                                            onClick = { onOpenTask(t) }
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
                "schedule" -> {
                    val grouped = filtered.groupBy { it.dueDate.ifBlank { "Unscheduled" } }.toSortedMap()
                    grouped.forEach { (date, list) ->
                        item(key = "day-$date") {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text(
                                    text = when (date) {
                                        today -> "Today · ${DateUtils.formatShortDate(date)}"
                                        DateUtils.offsetDateString(1) -> "Tomorrow · ${DateUtils.formatShortDate(date)}"
                                        "Unscheduled" -> "Unscheduled"
                                        else -> DateUtils.formatShortDate(date)
                                    },
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                list.forEach { t ->
                                    TaskRowCard(
                                        task = t,
                                        use24Hour = use24Hour,
                                        onToggleComplete = { onToggleTask(t.id) },
                                        onToggleStar = { onToggleStar(t.id) },
                                        onClick = { onOpenTask(t) },
                                        onFocus = { onStartFocus(t) }
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        item { Spacer(Modifier.height(72.dp)) }
    }
}
