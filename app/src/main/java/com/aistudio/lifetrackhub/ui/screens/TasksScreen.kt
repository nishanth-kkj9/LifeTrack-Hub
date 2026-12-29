package com.aistudio.lifetrackhub.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Replay
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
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
import com.aistudio.lifetrackhub.ui.components.GroupedListRow
import com.aistudio.lifetrackhub.ui.components.SectionHeader
import com.aistudio.lifetrackhub.ui.components.TaskListRow
import com.aistudio.lifetrackhub.ui.components.TaskTemplatesDialog

private val BOARD_COLUMNS = listOf(
    "todo" to "To do",
    "in_progress" to "In progress",
    "in_review" to "In review",
    "done" to "Done"
)

private val QUICK_FILTERS = listOf(
    "active" to "Open",
    "today" to "Today",
    "upcoming" to "Upcoming"
)

private val ALL_STATUS_FILTERS = listOf(
    "active" to "Open",
    "all" to "All",
    "overdue" to "Overdue",
    "today" to "Today",
    "upcoming" to "Upcoming",
    "starred" to "Starred",
    "done" to "Done"
)

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun TasksScreen(
    tasks: List<TaskItem>,
    viewMode: String,
    use24Hour: Boolean,
    showTemplates: Boolean,
    onDismissTemplates: () -> Unit,
    onOpenNewTask: () -> Unit,
    onToggleTask: (String) -> Unit,
    onToggleStar: (String) -> Unit,
    onUpdateTask: (TaskItem) -> Unit,
    onDeleteTask: (String) -> Unit,
    onOpenTask: (TaskItem) -> Unit,
    onStartFocus: (TaskItem) -> Unit,
    onApplyTemplate: (TaskTemplate) -> Unit
) {
    var filterMode by rememberSaveable { mutableStateOf("active") }
    var sortOptionId by rememberSaveable { mutableStateOf(TaskSortOption.SMART.id) }
    var categoryFilter by rememberSaveable { mutableStateOf<String?>(null) }
    var showFilterSheet by rememberSaveable { mutableStateOf(false) }

    val sortOption = remember(sortOptionId) {
        TaskSortOption.entries.firstOrNull { it.id == sortOptionId } ?: TaskSortOption.SMART
    }
    val today = DateUtils.todayString()
    val tomorrow = remember(today) { DateUtils.offsetDateString(1) }

    val activeTasks = remember(tasks) { tasks.filter { it.active } }
    val availableCategories = remember(activeTasks) {
        activeTasks.map { it.category.lowercase() }.filter { it.isNotBlank() }.distinct().sorted()
    }
    val filtered = remember(activeTasks, filterMode, sortOption, categoryFilter, today) {
        TaskFilterSortEngine.filterAndSort(
            tasks = activeTasks,
            filterMode = filterMode,
            sortOption = sortOption,
            categoryFilter = categoryFilter,
            searchQuery = "",
            todayStr = today
        )
    }

    val extraFilterCount = remember(filterMode, categoryFilter, sortOption) {
        var count = 0
        if (filterMode in listOf("all", "overdue", "starred", "done")) count++
        if (categoryFilter != null) count++
        if (sortOption != TaskSortOption.SMART) count++
        count
    }

    if (showTemplates) {
        TaskTemplatesDialog(onDismiss = onDismissTemplates, onApply = onApplyTemplate)
    }

    if (showFilterSheet) {
        ModalBottomSheet(
            onDismissRequest = { showFilterSheet = false },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 20.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Filter & sort", style = MaterialTheme.typography.titleLarge)
                    TextButton(
                        onClick = {
                            filterMode = "active"
                            categoryFilter = null
                            sortOptionId = TaskSortOption.SMART.id
                        }
                    ) {
                        Text("Reset")
                    }
                }

                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        "Status",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        ALL_STATUS_FILTERS.forEach { (id, label) ->
                            FilterChip(
                                selected = filterMode == id,
                                onClick = { filterMode = id },
                                label = { Text(label) },
                                modifier = Modifier.testTag("tasks_sheet_filter_$id")
                            )
                        }
                    }
                }

                if (availableCategories.isNotEmpty()) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            "Category",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            FilterChip(
                                selected = categoryFilter == null,
                                onClick = { categoryFilter = null },
                                label = { Text("All") }
                            )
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

                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        "Sort by",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        TaskSortOption.entries.forEach { opt ->
                            FilterChip(
                                selected = sortOption == opt,
                                onClick = { sortOptionId = opt.id },
                                label = { Text(opt.label) },
                                modifier = Modifier.testTag("tasks_sort_${opt.id}")
                            )
                        }
                    }
                }

                Button(
                    onClick = { showFilterSheet = false },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Done")
                }
            }
        }
    }

    val colorScheme = MaterialTheme.colorScheme

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("tasks_screen"),
        contentPadding = PaddingValues(top = 4.dp, bottom = 96.dp)
    ) {
        // One chip row only: Open (default), Today, Upcoming, Filter
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                QUICK_FILTERS.forEach { (id, label) ->
                    FilterChip(
                        selected = filterMode == id,
                        onClick = { filterMode = id },
                        label = { Text(label) },
                        modifier = Modifier.testTag("tasks_filter_$id")
                    )
                }
                FilterChip(
                    selected = extraFilterCount > 0,
                    onClick = { showFilterSheet = true },
                    leadingIcon = {
                        Icon(
                            Icons.Outlined.Tune,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                    },
                    label = {
                        Text(if (extraFilterCount > 0) "Filter ($extraFilterCount)" else "Filter")
                    },
                    modifier = Modifier.testTag("tasks_filter_sheet_button")
                )
            }
        }

        if (filtered.isEmpty()) {
            item {
                val hasActiveFilters = filterMode != "active" || categoryFilter != null || sortOption != TaskSortOption.SMART
                EmptyStatePanel(
                    icon = Icons.Outlined.CheckCircle,
                    title = if (hasActiveFilters || activeTasks.isNotEmpty()) "No matching tasks" else "No tasks yet",
                    description = if (hasActiveFilters || activeTasks.isNotEmpty()) {
                        "Try another filter or switch back to all tasks."
                    } else {
                        "Tap + to add a task, or pick a template from the menu."
                    },
                    actionLabel = if (hasActiveFilters) "Reset filters" else "Add task",
                    onAction = {
                        if (hasActiveFilters) {
                            filterMode = "active"
                            categoryFilter = null
                            sortOptionId = TaskSortOption.SMART.id
                        } else {
                            onOpenNewTask()
                        }
                    }
                )
            }
        } else {
            when (viewMode) {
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
                            itemsIndexed(colTasks, key = { _, it -> "col-$statusId-${it.id}" }) { index, t ->
                                GroupedListRow(
                                    index = index,
                                    count = colTasks.size,
                                    modifier = Modifier.animateItem()
                                ) {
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
                                                        val isDone = targetId == "done"
                                                        onUpdateTask(
                                                            t.copy(
                                                                status = targetId,
                                                                completed = isDone,
                                                                completedAt = if (isDone) t.completedAt ?: System.currentTimeMillis() else null
                                                            )
                                                        )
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

                "matrix" -> {
                    val q1 = filtered.filter { !it.completed && (it.priority == "urgent" || (it.priority == "high" && it.dueDate.isNotBlank() && it.dueDate <= today)) }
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
                            itemsIndexed(q.items, key = { _, it -> "quad-${q.title}-${it.id}" }) { index, t ->
                                GroupedListRow(
                                    index = index,
                                    count = q.items.size,
                                    modifier = Modifier.animateItem()
                                ) {
                                    TaskListRow(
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

                "schedule" -> {
                    val grouped = filtered.groupBy { it.dueDate.ifBlank { "Unscheduled" } }.toSortedMap()
                    grouped.forEach { (date, list) ->
                        item(key = "day-header-$date") {
                            Spacer(Modifier.height(8.dp))
                            SectionHeader(
                                title = when (date) {
                                    today -> "Today · ${DateUtils.formatShortDate(date)}"
                                    tomorrow -> "Tomorrow · ${DateUtils.formatShortDate(date)}"
                                    "Unscheduled" -> "Unscheduled"
                                    else -> DateUtils.formatShortDate(date)
                                }
                            )
                        }
                        itemsIndexed(list, key = { _, it -> "day-$date-${it.id}" }) { index, t ->
                            GroupedListRow(
                                index = index,
                                count = list.size,
                                modifier = Modifier.animateItem()
                            ) {
                                SwipeableTaskRow(
                                    task = t,
                                    use24Hour = use24Hour,
                                    onToggleComplete = { onToggleTask(t.id) },
                                    onToggleStar = { onToggleStar(t.id) },
                                    onClick = { onOpenTask(t) },
                                    onFocus = { onStartFocus(t) },
                                    onDelete = { onDeleteTask(t.id) }
                                )
                            }
                        }
                    }
                }

                else -> {
                    // List view groups: Overdue, Today, Tomorrow, Later, No date (plus Completed when shown)
                    val overdue = mutableListOf<TaskItem>()
                    val dueToday = mutableListOf<TaskItem>()
                    val dueTomorrow = mutableListOf<TaskItem>()
                    val later = mutableListOf<TaskItem>()
                    val noDate = mutableListOf<TaskItem>()
                    val completed = mutableListOf<TaskItem>()

                    filtered.forEach { t ->
                        when {
                            t.completed -> completed.add(t)
                            t.dueDate.isBlank() -> noDate.add(t)
                            DateUtils.isTaskOverdue(t) -> overdue.add(t)
                            t.dueDate == today -> dueToday.add(t)
                            t.dueDate == tomorrow -> dueTomorrow.add(t)
                            else -> later.add(t)
                        }
                    }

                    val sections = buildList {
                        if (overdue.isNotEmpty()) add("overdue" to ("Overdue" to overdue))
                        if (dueToday.isNotEmpty()) add("today" to ("Today" to dueToday))
                        if (dueTomorrow.isNotEmpty()) add("tomorrow" to ("Tomorrow" to dueTomorrow))
                        if (later.isNotEmpty()) add("later" to ("Later" to later))
                        if (noDate.isNotEmpty()) add("no_date" to ("No date" to noDate))
                        if (completed.isNotEmpty()) add("completed" to ("Completed" to completed))
                    }

                    sections.forEach { (keyPrefix, pair) ->
                        val (label, groupTasks) = pair
                        item(key = "grp-header-$keyPrefix") {
                            Spacer(Modifier.height(6.dp))
                            SectionHeader(title = label)
                        }
                        itemsIndexed(groupTasks, key = { _, it -> "grp-$keyPrefix-${it.id}" }) { index, task ->
                            GroupedListRow(
                                index = index,
                                count = groupTasks.size,
                                modifier = Modifier.animateItem()
                            ) {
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
        when (dismissState.currentValue) {
            SwipeToDismissBoxValue.StartToEnd -> {
                onToggleComplete()
                dismissState.snapTo(SwipeToDismissBoxValue.Settled)
            }
            SwipeToDismissBoxValue.EndToStart -> {
                onDelete()
                dismissState.snapTo(SwipeToDismissBoxValue.Settled)
            }
            SwipeToDismissBoxValue.Settled -> Unit
        }
    }

    SwipeToDismissBox(
        state = dismissState,
        enableDismissFromStartToEnd = true,
        enableDismissFromEndToStart = true,
        backgroundContent = {
            when (dismissState.dismissDirection) {
                SwipeToDismissBoxValue.StartToEnd -> {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(MaterialTheme.colorScheme.primaryContainer)
                            .padding(horizontal = 20.dp),
                        contentAlignment = Alignment.CenterStart
                    ) {
                        Icon(
                            imageVector = if (task.completed) Icons.Rounded.Replay else Icons.Rounded.CheckCircle,
                            contentDescription = if (task.completed) "Reopen task" else "Complete task",
                            tint = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                    }
                }
                SwipeToDismissBoxValue.EndToStart -> {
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
                SwipeToDismissBoxValue.Settled -> {
                    Box(modifier = Modifier.fillMaxSize())
                }
            }
        }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(MaterialTheme.colorScheme.surfaceContainerLow)
        ) {
            TaskListRow(
                task = task,
                use24Hour = use24Hour,
                onToggleComplete = onToggleComplete,
                onToggleStar = onToggleStar,
                onClick = onClick,
                onFocus = onFocus
            )
        }
    }
}
