package com.aistudio.lifetrackhub.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.DeleteSweep
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Timer
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.aistudio.lifetrackhub.domain.DateUtils
import com.aistudio.lifetrackhub.domain.TaskFilterSortEngine
import com.aistudio.lifetrackhub.domain.TaskItem
import com.aistudio.lifetrackhub.domain.TaskSortOption
import com.aistudio.lifetrackhub.domain.TaskTemplate
import com.aistudio.lifetrackhub.ui.components.EmptyStatePanel
import com.aistudio.lifetrackhub.ui.components.SectionHeader
import com.aistudio.lifetrackhub.ui.components.TaskListRow
import com.aistudio.lifetrackhub.ui.components.TaskTemplatesDialog

private val TASK_TABS = listOf(
    "list" to "List",
    "kanban" to "Board",
    "matrix" to "Priority",
    "schedule" to "Schedule"
)

private val BOARD_COLUMNS = listOf(
    "todo" to "To do",
    "in_progress" to "In progress",
    "in_review" to "In review",
    "done" to "Done"
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TasksScreen(
    tasks: List<TaskItem>,
    use24Hour: Boolean,
    onOpenNewTask: () -> Unit,
    onToggleTask: (String) -> Unit,
    onToggleStar: (String) -> Unit,
    onUpdateTask: (TaskItem) -> Unit,
    onDeleteTask: (String) -> Unit,
    onOpenTask: (TaskItem) -> Unit,
    onStartFocus: (TaskItem) -> Unit,
    onOpenPomodoro: () -> Unit,
    onApplyTemplate: (TaskTemplate) -> Unit,
    onClearCompleted: () -> Unit
) {
    var viewMode by rememberSaveable { mutableStateOf("list") }
    var filterMode by rememberSaveable { mutableStateOf("all") }
    var sortOptionId by rememberSaveable { mutableStateOf(TaskSortOption.SMART.id) }
    var categoryFilter by rememberSaveable { mutableStateOf<String?>(null) }
    var searchQuery by rememberSaveable { mutableStateOf("") }
    var showTemplates by remember { mutableStateOf(false) }

    val sortOption = remember(sortOptionId) {
        TaskSortOption.entries.firstOrNull { it.id == sortOptionId } ?: TaskSortOption.SMART
    }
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

    val selectedTabIndex = TASK_TABS.indexOfFirst { it.first == viewMode }.coerceAtLeast(0)
    val colorScheme = MaterialTheme.colorScheme

    Column(
        modifier = Modifier
            .fillMaxSize()
            .testTag("tasks_screen")
    ) {
        PrimaryTabRow(
            selectedTabIndex = selectedTabIndex,
            containerColor = MaterialTheme.colorScheme.background
        ) {
            TASK_TABS.forEachIndexed { idx, (id, label) ->
                Tab(
                    selected = selectedTabIndex == idx,
                    onClick = { viewMode = id },
                    text = { Text(label, maxLines = 1) },
                    modifier = Modifier.testTag("tasks_view_$id")
                )
            }
        }

        LazyColumn(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
            contentPadding = PaddingValues(bottom = 96.dp)
        ) {
            // Compact summary + templates + focus timer
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 16.dp, end = 8.dp, top = 8.dp, bottom = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "${activeTasks.count { !it.completed }} open · $doneCount done",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.weight(1f)
                    )
                    TextButton(
                        onClick = { showTemplates = true },
                        modifier = Modifier.testTag("task_templates_button")
                    ) {
                        Icon(
                            Icons.AutoMirrored.Outlined.LibraryBooks,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(4.dp))
                        Text("Templates")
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
            }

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
                    placeholder = { Text("Search tasks") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 4.dp)
                        .testTag("tasks_search_input")
                )
            }

            // Status filter chips
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 16.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    listOf(
                        "all" to "All",
                        "active" to "Active",
                        "today" to "Today",
                        "overdue" to "Overdue",
                        "starred" to "Starred",
                        "done" to "Done"
                    ).forEach { (id, label) ->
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
                            Icon(Icons.Outlined.DeleteSweep, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Clear done")
                        }
                    }
                }
            }

            // Sort + category filter chips
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 16.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        "Sort:",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    TaskSortOption.entries.forEach { opt ->
                        FilterChip(
                            selected = sortOption == opt,
                            onClick = { sortOptionId = opt.id },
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
                        title = if (hasActiveFilters) "No matching tasks" else "No tasks yet",
                        description = if (hasActiveFilters) {
                            "Clear your search or filters to see all tasks."
                        } else {
                            "Tap + to add a task, or start from a template."
                        },
                        actionLabel = if (hasActiveFilters) "Reset filters" else "Add task",
                        onAction = {
                            if (hasActiveFilters) {
                                searchQuery = ""
                                categoryFilter = null
                                filterMode = "all"
                            } else {
                                onOpenNewTask()
                            }
                        }
                    )
                }
            } else {
                when (viewMode) {
                    "list" -> {
                        items(filtered, key = { it.id }) { task ->
                            SwipeableTaskRow(
                                task = task,
                                use24Hour = use24Hour,
                                onToggleComplete = { onToggleTask(task.id) },
                                onToggleStar = { onToggleStar(task.id) },
                                onClick = { onOpenTask(task) },
                                onFocus = { onStartFocus(task) },
                                onDelete = { onDeleteTask(task.id) }
                            )
                        }
                    }

                    "kanban" -> {
                        BOARD_COLUMNS.forEach { (statusId, label) ->
                            val colTasks = filtered.filter {
                                if (statusId == "done") it.completed || it.status == "done"
                                else !it.completed && it.status == statusId
                            }
                            item(key = "col-header-$statusId") {
                                Spacer(Modifier.height(8.dp))
                                SectionHeader(title = "$label (${colTasks.size})")
                            }
                            if (colTasks.isEmpty()) {
                                item(key = "col-empty-$statusId") {
                                    Text(
                                        text = "No tasks",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                                    )
                                }
                            } else {
                                items(colTasks, key = { "col-$statusId-${it.id}" }) { t ->
                                    Column(modifier = Modifier.fillMaxWidth()) {
                                        TaskListRow(
                                            task = t,
                                            use24Hour = use24Hour,
                                            onToggleComplete = { onToggleTask(t.id) },
                                            onToggleStar = { onToggleStar(t.id) },
                                            onClick = { onOpenTask(t) }
                                        )
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .horizontalScroll(rememberScrollState())
                                                .padding(start = 56.dp, end = 16.dp, bottom = 8.dp),
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            BOARD_COLUMNS.filter { it.first != statusId }.forEach { (targetId, targetLabel) ->
                                                FilterChip(
                                                    selected = false,
                                                    onClick = {
                                                        onUpdateTask(t.copy(status = targetId, completed = targetId == "done"))
                                                    },
                                                    label = { Text("→ $targetLabel", style = MaterialTheme.typography.labelSmall) }
                                                )
                                            }
                                        }
                                        HorizontalDivider(
                                            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f),
                                            modifier = Modifier.padding(start = 56.dp, end = 16.dp)
                                        )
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
                            QuadGroup("Do first", "Urgent & important", q1, colorScheme.errorContainer, colorScheme.onErrorContainer),
                            QuadGroup("Schedule", "Important", q2, colorScheme.primaryContainer, colorScheme.onPrimaryContainer),
                            QuadGroup("Quick", "Due today", q3, colorScheme.tertiaryContainer, colorScheme.onTertiaryContainer),
                            QuadGroup("Later", "Low priority", q4, colorScheme.secondaryContainer, colorScheme.onSecondaryContainer)
                        )
                        quads.forEach { q ->
                            item(key = "quad-header-${q.title}") {
                                Spacer(Modifier.height(8.dp))
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 16.dp, vertical = 4.dp),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Surface(shape = RoundedCornerShape(999.dp), color = q.container) {
                                        Text(
                                            text = "${q.title} · ${q.items.size}",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = q.content,
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                        )
                                    }
                                    Text(
                                        text = q.subtitle,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            if (q.items.isEmpty()) {
                                item(key = "quad-empty-${q.title}") {
                                    Text(
                                        text = "No tasks",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                                    )
                                }
                            } else {
                                items(q.items, key = { "quad-${q.title}-${it.id}" }) { t ->
                                    TaskListRow(
                                        task = t,
                                        use24Hour = use24Hour,
                                        onToggleComplete = { onToggleTask(t.id) },
                                        onToggleStar = { onToggleStar(t.id) },
                                        onClick = { onOpenTask(t) }
                                    )
                                    HorizontalDivider(
                                        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f),
                                        modifier = Modifier.padding(start = 56.dp, end = 16.dp)
                                    )
                                }
                            }
                        }
                    }

                    "schedule" -> {
                        val grouped = filtered.groupBy { it.dueDate.ifBlank { "Unscheduled" } }.toSortedMap()
                        grouped.forEach { (date, list) ->
                            item(key = "day-header-$date") {
                                Spacer(Modifier.height(8.dp))
                                SectionHeader(
                                    title = when (date) {
                                        today -> "Today · ${DateUtils.formatShortDate(date)}"
                                        DateUtils.offsetDateString(1) -> "Tomorrow · ${DateUtils.formatShortDate(date)}"
                                        "Unscheduled" -> "Unscheduled"
                                        else -> DateUtils.formatShortDate(date)
                                    }
                                )
                            }
                            items(list, key = { "day-$date-${it.id}" }) { t ->
                                TaskListRow(
                                    task = t,
                                    use24Hour = use24Hour,
                                    onToggleComplete = { onToggleTask(t.id) },
                                    onToggleStar = { onToggleStar(t.id) },
                                    onClick = { onOpenTask(t) },
                                    onFocus = { onStartFocus(t) }
                                )
                                HorizontalDivider(
                                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f),
                                    modifier = Modifier.padding(start = 56.dp, end = 16.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

private data class QuadGroup(
    val title: String,
    val subtitle: String,
    val items: List<TaskItem>,
    val container: androidx.compose.ui.graphics.Color,
    val content: androidx.compose.ui.graphics.Color
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SwipeableTaskRow(
    task: TaskItem,
    use24Hour: Boolean,
    onToggleComplete: () -> Unit,
    onToggleStar: () -> Unit,
    onClick: () -> Unit,
    onFocus: () -> Unit,
    onDelete: () -> Unit
) {
    val dismissState = rememberSwipeToDismissBoxState()
    LaunchedEffect(dismissState.currentValue) {
        if (dismissState.currentValue == SwipeToDismissBoxValue.EndToStart) {
            onDelete()
            dismissState.snapTo(SwipeToDismissBoxValue.Settled)
        }
    }

    SwipeToDismissBox(
        state = dismissState,
        enableDismissFromStartToEnd = false,
        enableDismissFromEndToStart = true,
        backgroundContent = {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(MaterialTheme.colorScheme.errorContainer)
                    .padding(horizontal = 20.dp),
                contentAlignment = Alignment.CenterEnd
            ) {
                Icon(
                    imageVector = Icons.Outlined.Delete,
                    contentDescription = "Delete task",
                    tint = MaterialTheme.colorScheme.onErrorContainer
                )
            }
        }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(MaterialTheme.colorScheme.background)
        ) {
            TaskListRow(
                task = task,
                use24Hour = use24Hour,
                onToggleComplete = onToggleComplete,
                onToggleStar = onToggleStar,
                onClick = onClick,
                onFocus = onFocus
            )
            HorizontalDivider(
                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f),
                modifier = Modifier.padding(start = 56.dp, end = 16.dp)
            )
        }
    }
}
