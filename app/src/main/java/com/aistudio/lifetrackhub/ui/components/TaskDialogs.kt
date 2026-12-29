package com.aistudio.lifetrackhub.ui.components

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.outlined.CalendarToday
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.Timer
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.lifecycle.compose.dropUnlessResumed
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.aistudio.lifetrackhub.domain.DateUtils
import com.aistudio.lifetrackhub.domain.SampleData
import com.aistudio.lifetrackhub.domain.TaskItem
import com.aistudio.lifetrackhub.domain.TaskTemplate
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import java.util.Locale

private val REPEAT_OPTIONS = listOf(
    "none" to "Does not repeat",
    "daily" to "Daily",
    "weekdays" to "Weekdays",
    "weekly" to "Weekly",
    "monthly" to "Monthly"
)

private val PRIORITY_OPTIONS = listOf(
    "urgent" to "Urgent",
    "high" to "High",
    "medium" to "Medium",
    "low" to "Low"
)

private val CATEGORY_OPTIONS = listOf(
    "study", "work", "personal", "finance", "health", "project", "other"
)

private val STATUS_OPTIONS = listOf(
    "todo" to "To do",
    "in_progress" to "In progress",
    "in_review" to "In review",
    "done" to "Done"
)

private val ESTIMATE_OPTIONS = listOf(15, 25, 45, 60, 90)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TaskFormScreen(
    initial: TaskItem? = null,
    prefill: TaskItem? = null,
    use24Hour: Boolean = false,
    onDismiss: () -> Unit,
    onSave: (TaskItem) -> Unit
) {
    val seed = initial ?: prefill
    val formKey = initial?.id ?: "new"
    val initialTitle = seed?.title.orEmpty()
    val initialDueDate = if (seed == null) DateUtils.todayString() else seed.dueDate
    val initialDueTime = seed?.dueTime.orEmpty()
    val initialDescription = seed?.description.orEmpty()
    val initialCategory = seed?.category ?: "personal"
    val initialPriority = seed?.priority ?: "medium"
    val initialRecurring = seed?.recurring ?: "none"
    val initialStatus = seed?.status ?: "todo"
    val initialEstimate = seed?.estimatedMinutes
    val initialNotes = seed?.notes.orEmpty()

    var title by rememberSaveable(formKey) { mutableStateOf(initialTitle) }
    var dueDate by rememberSaveable(formKey) { mutableStateOf(initialDueDate) }
    var dueTime by rememberSaveable(formKey) { mutableStateOf(initialDueTime) }
    var showMoreOptions by rememberSaveable(formKey) { mutableStateOf(prefill != null) }

    var description by rememberSaveable(formKey) { mutableStateOf(initialDescription) }
    var category by rememberSaveable(formKey) { mutableStateOf(initialCategory) }
    var priority by rememberSaveable(formKey) { mutableStateOf(initialPriority) }
    var recurring by rememberSaveable(formKey) { mutableStateOf(initialRecurring) }
    var status by rememberSaveable(formKey) { mutableStateOf(initialStatus) }
    var estimatedMinutes by rememberSaveable(formKey) { mutableStateOf(initialEstimate) }
    var notes by rememberSaveable(formKey) { mutableStateOf(initialNotes) }

    var showDatePicker by remember { mutableStateOf(false) }
    var showDiscardDialog by remember { mutableStateOf(false) }
    var isSubmitted by remember { mutableStateOf(false) }

    val hasUnsavedChanges = title != initialTitle ||
        dueDate != initialDueDate ||
        dueTime != initialDueTime ||
        description != initialDescription ||
        category != initialCategory ||
        priority != initialPriority ||
        recurring != initialRecurring ||
        status != initialStatus ||
        estimatedMinutes != initialEstimate ||
        notes != initialNotes

    BackHandler(enabled = hasUnsavedChanges) { showDiscardDialog = true }

    val requestDismiss = dropUnlessResumed {
        if (hasUnsavedChanges) showDiscardDialog = true else onDismiss()
    }

    if (showDiscardDialog) {
        DiscardChangesDialog(
            onKeepEditing = { showDiscardDialog = false },
            onDiscard = {
                showDiscardDialog = false
                onDismiss()
            }
        )
    }
    var showTimePicker by remember { mutableStateOf(false) }

    fun saveTask() {
        if (isSubmitted) return
        val cleanTitle = title.trim()
        if (cleanTitle.isEmpty()) return
        isSubmitted = true
        val base = initial ?: TaskItem()
        val isDone = status == "done"
        onSave(
            base.copy(
                title = cleanTitle,
                description = description.trim(),
                category = category,
                priority = priority,
                dueDate = dueDate,
                dueTime = dueTime.ifBlank { null },
                recurring = recurring,
                status = status,
                completed = isDone,
                completedAt = if (isDone) base.completedAt ?: System.currentTimeMillis() else null,
                estimatedMinutes = estimatedMinutes,
                notes = notes.trim()
            )
        )
    }

    if (showDatePicker) {
        val initialMillis = remember(dueDate) {
            val d = DateUtils.parseDate(dueDate) ?: LocalDate.now()
            d.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
        }
        val datePickerState = rememberDatePickerState(initialSelectedDateMillis = initialMillis)
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        datePickerState.selectedDateMillis?.let { millis ->
                            val picked = Instant.ofEpochMilli(millis).atZone(ZoneOffset.UTC).toLocalDate()
                            dueDate = picked.toString()
                        }
                        showDatePicker = false
                    }
                ) {
                    Text("OK")
                }
            },
            dismissButton = {
                TextButton(onClick = { showDatePicker = false }) {
                    Text("Cancel")
                }
            }
        ) {
            DatePicker(state = datePickerState)
        }
    }

    if (showTimePicker) {
        val (initHour, initMin) = remember(dueTime) {
            val parts = dueTime.split(":")
            val h = parts.getOrNull(0)?.toIntOrNull()?.coerceIn(0, 23) ?: 9
            val m = parts.getOrNull(1)?.toIntOrNull()?.coerceIn(0, 59) ?: 0
            h to m
        }
        val timePickerState = rememberTimePickerState(
            initialHour = initHour,
            initialMinute = initMin,
            is24Hour = use24Hour
        )
        AlertDialog(
            onDismissRequest = { showTimePicker = false },
            title = { Text("Select time") },
            text = { TimePicker(state = timePickerState) },
            confirmButton = {
                TextButton(
                    onClick = {
                        dueTime = String.format(Locale.US, "%02d:%02d", timePickerState.hour, timePickerState.minute)
                        showTimePicker = false
                    }
                ) {
                    Text("OK")
                }
            },
            dismissButton = {
                TextButton(onClick = { showTimePicker = false }) {
                    Text("Cancel")
                }
            }
        )
    }

    val moreSummary = remember(priority, category, recurring) {
        val priLabel = PRIORITY_OPTIONS.firstOrNull { it.first == priority }?.second ?: priority
        val catLabel = category.replaceFirstChar { it.uppercase() }
        val repeatLabel = REPEAT_OPTIONS.firstOrNull { it.first == recurring }?.second ?: "Does not repeat"
        listOf(priLabel, catLabel, repeatLabel).joinToString(" · ")
    }

    Scaffold(
        modifier = Modifier
            .fillMaxSize()
            .testTag("task_form_screen"),
        topBar = {
            TopAppBar(
                title = { Text(if (initial == null) "New task" else "Edit task") },
                navigationIcon = {
                    IconButton(
                        onClick = requestDismiss,
                        modifier = Modifier.testTag("task_form_close_button")
                    ) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    TextButton(
                        onClick = dropUnlessResumed { saveTask() },
                        enabled = title.isNotBlank() && !isSubmitted,
                        modifier = Modifier.testTag("save_task_button")
                    ) {
                        Text("Save")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background)
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .consumeWindowInsets(innerPadding)
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(vertical = 8.dp)
        ) {
            // Primary fields: title and due date first
            OutlinedTextField(
                value = title,
                onValueChange = { title = it },
                label = { Text("Title") },
                singleLine = false,
                maxLines = 3,
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp)
                    .testTag("task_title_input")
            )

            ListItem(
                headlineContent = { Text("Due date") },
                supportingContent = {
                    Text(
                        when {
                            dueDate.isBlank() -> "No due date"
                            dueDate == DateUtils.todayString() -> "Today · ${DateUtils.formatShortDate(dueDate)}"
                            dueDate == DateUtils.offsetDateString(1) -> "Tomorrow · ${DateUtils.formatShortDate(dueDate)}"
                            else -> DateUtils.formatShortDate(dueDate)
                        }
                    )
                },
                leadingContent = {
                    Icon(
                        Icons.Outlined.CalendarToday,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                },
                trailingContent = {
                    if (dueDate.isNotBlank()) {
                        IconButton(onClick = { dueDate = "" }) {
                            Icon(Icons.Outlined.Close, contentDescription = "Clear due date")
                        }
                    }
                },
                colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { showDatePicker = true }
                    .testTag("task_due_date_row")
            )

            ListItem(
                headlineContent = { Text("Time (optional)") },
                supportingContent = {
                    Text(
                        if (dueTime.isBlank()) "No time"
                        else DateUtils.formatAppTime(dueTime, use24Hour)
                    )
                },
                leadingContent = {
                    Icon(
                        Icons.Outlined.Schedule,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                },
                trailingContent = {
                    if (dueTime.isNotBlank()) {
                        IconButton(onClick = { dueTime = "" }) {
                            Icon(Icons.Outlined.Close, contentDescription = "Clear time")
                        }
                    }
                },
                colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { showTimePicker = true }
                    .testTag("task_due_time_row")
            )

            HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp))

            // Secondary fields under "More options"
            ListItem(
                headlineContent = { Text("More options") },
                supportingContent = if (!showMoreOptions) {
                    {
                        Text(
                            text = moreSummary,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                } else null,
                trailingContent = {
                    Icon(
                        imageVector = if (showMoreOptions) Icons.Rounded.KeyboardArrowUp else Icons.Rounded.KeyboardArrowDown,
                        contentDescription = if (showMoreOptions) "Hide more options" else "Show more options"
                    )
                },
                colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { showMoreOptions = !showMoreOptions }
                    .testTag("task_more_options_toggle")
            )

            AnimatedVisibility(visible = showMoreOptions) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text("Repeat", style = MaterialTheme.typography.labelLarge)
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        REPEAT_OPTIONS.forEach { (id, label) ->
                            FilterChip(
                                selected = recurring == id,
                                onClick = { recurring = id },
                                label = { Text(label) }
                            )
                        }
                    }

                    Text("Priority", style = MaterialTheme.typography.labelLarge)
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        PRIORITY_OPTIONS.forEach { (id, label) ->
                            FilterChip(
                                selected = priority == id,
                                onClick = { priority = id },
                                label = { Text(label) }
                            )
                        }
                    }

                    Text("Category", style = MaterialTheme.typography.labelLarge)
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        CATEGORY_OPTIONS.forEach { c ->
                            FilterChip(
                                selected = category == c,
                                onClick = { category = c },
                                label = { Text(c.replaceFirstChar { it.uppercase() }) }
                            )
                        }
                    }

                    Text("Status", style = MaterialTheme.typography.labelLarge)
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        STATUS_OPTIONS.forEach { (id, label) ->
                            FilterChip(
                                selected = status == id,
                                onClick = { status = id },
                                label = { Text(label) }
                            )
                        }
                    }

                    Text("Estimate", style = MaterialTheme.typography.labelLarge)
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        FilterChip(
                            selected = estimatedMinutes == null,
                            onClick = { estimatedMinutes = null },
                            label = { Text("None") }
                        )
                        ESTIMATE_OPTIONS.forEach { mins ->
                            FilterChip(
                                selected = estimatedMinutes == mins,
                                onClick = { estimatedMinutes = mins },
                                label = { Text("${mins}m") }
                            )
                        }
                    }

                    OutlinedTextField(
                        value = description,
                        onValueChange = { description = it },
                        label = { Text("Description (optional)") },
                        minLines = 2,
                        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                        modifier = Modifier.fillMaxWidth()
                    )

                    OutlinedTextField(
                        value = notes,
                        onValueChange = { notes = it },
                        label = { Text("Notes (optional)") },
                        minLines = 2,
                        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }

            Spacer(Modifier.height(24.dp))
        }
    }
}

@Composable
fun TaskDetailDialog(
    task: TaskItem,
    use24Hour: Boolean,
    onDismiss: () -> Unit,
    onToggleSubtask: (String) -> Unit,
    onAddSubtask: (String) -> Unit,
    onEdit: () -> Unit,
    onStartFocus: () -> Unit,
    onDelete: () -> Unit
) {
    var newSub by rememberSaveable(task.id) { mutableStateOf("") }
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surface
        ) {
            Column(
                modifier = Modifier
                    .verticalScroll(rememberScrollState())
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    PriorityBadge(task.priority)
                    Row {
                        IconButton(onClick = onDelete) {
                            Icon(Icons.Outlined.Delete, contentDescription = "Delete task", tint = MaterialTheme.colorScheme.error)
                        }
                        IconButton(onClick = onDismiss) {
                            Icon(Icons.Outlined.Close, contentDescription = "Close")
                        }
                    }
                }
                Text(task.title, style = MaterialTheme.typography.headlineSmall)
                if (task.description.isNotBlank()) {
                    Text(task.description, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(task.category.replaceFirstChar { it.uppercase() }, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    if (task.dueDate.isNotBlank()) {
                        Text("Due ${DateUtils.formatShortDate(task.dueDate)}", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    if (!task.dueTime.isNullOrBlank()) {
                        Text(DateUtils.formatAppTime(task.dueTime, use24Hour), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    if (task.recurring != "none") {
                        Text("Repeats ${task.recurring}", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                    }
                }
                HorizontalDivider()
                Text("Subtasks (${task.subtasks.count { it.completed }}/${task.subtasks.size})", style = MaterialTheme.typography.titleSmall)
                task.subtasks.forEach { st ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(onClick = { onToggleSubtask(st.id) }) {
                            Icon(
                                if (st.completed) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked,
                                contentDescription = if (st.completed) "Mark subtask incomplete" else "Mark subtask complete",
                                tint = if (st.completed) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Text(
                            st.title,
                            textDecoration = if (st.completed) TextDecoration.LineThrough else TextDecoration.None,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = newSub,
                        onValueChange = { newSub = it },
                        placeholder = { Text("Add subtask") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(onClick = {
                        if (newSub.isNotBlank()) {
                            onAddSubtask(newSub.trim())
                            newSub = ""
                        }
                    }) {
                        Icon(Icons.Rounded.Add, contentDescription = "Add subtask")
                    }
                }
                if (task.notes.isNotBlank()) {
                    HorizontalDivider()
                    Text("Notes", style = MaterialTheme.typography.titleSmall)
                    Text(task.notes, style = MaterialTheme.typography.bodyMedium)
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = onStartFocus, modifier = Modifier.weight(1f)) {
                        Icon(Icons.Outlined.Timer, contentDescription = null)
                        Spacer(Modifier.width(6.dp))
                        Text("Focus")
                    }
                    Button(onClick = onEdit, modifier = Modifier.weight(1f)) {
                        Text("Edit task")
                    }
                }
            }
        }
    }
}

@Composable
fun TaskTemplatesDialog(
    onDismiss: () -> Unit,
    onApply: (TaskTemplate) -> Unit
) {
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surface
        ) {
            Column(
                modifier = Modifier
                    .verticalScroll(rememberScrollState())
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Task templates", style = MaterialTheme.typography.titleLarge)
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Outlined.Close, contentDescription = "Close")
                    }
                }
                SampleData.TASK_TEMPLATES.forEach { tpl ->
                    SectionCard {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(tpl.name, style = MaterialTheme.typography.titleMedium)
                            Text(tpl.description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text("${tpl.tasks.size} tasks with subtasks", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                            Button(onClick = { onApply(tpl); onDismiss() }) {
                                Text("Add tasks")
                            }
                        }
                    }
                }
            }
        }
    }
}
