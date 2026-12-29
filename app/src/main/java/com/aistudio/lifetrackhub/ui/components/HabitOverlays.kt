package com.aistudio.lifetrackhub.ui.components

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.outlined.CalendarToday
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.dropUnlessResumed
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.aistudio.lifetrackhub.domain.DateUtils
import com.aistudio.lifetrackhub.domain.HabitItem
import com.aistudio.lifetrackhub.domain.HabitScoringEngine
import kotlinx.coroutines.delay
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HabitFormScreen(
    initial: HabitItem? = null,
    prefill: HabitItem? = null,
    onDismiss: () -> Unit,
    onSave: (HabitItem) -> Unit
) {
    val focusRequester = remember { FocusRequester() }
    val keyboardController = LocalSoftwareKeyboardController.current
    val seed = initial ?: prefill
    val formKey = initial?.id ?: "new"
    val initialName = seed?.name.orEmpty()
    val initialCategory = seed?.category ?: HabitScoringEngine.CATEGORIES.firstOrNull() ?: "Personal"
    val initialSchedule = seed?.scheduleType ?: "daily"
    val initialTarget = seed?.targetDaysPerWeek ?: 5
    val initialCustomDays = if (seed != null && seed.customDays.isNotEmpty()) {
        seed.customDays.joinToString(",")
    } else {
        "1,2,3,4,5"
    }

    var name by rememberSaveable(formKey) { mutableStateOf(initialName) }
    var category by rememberSaveable(formKey) { mutableStateOf(initialCategory) }
    var scheduleType by rememberSaveable(formKey) { mutableStateOf(initialSchedule) }
    var targetPerWeek by rememberSaveable(formKey) { mutableIntStateOf(initialTarget) }
    var customDaysStr by rememberSaveable(formKey) { mutableStateOf(initialCustomDays) }
    var showDiscardDialog by remember { mutableStateOf(false) }
    var isSubmitted by remember { mutableStateOf(false) }

    val hasUnsavedChanges = name != initialName ||
        category != initialCategory ||
        scheduleType != initialSchedule ||
        targetPerWeek != initialTarget ||
        customDaysStr != initialCustomDays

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
    val customDays = remember(customDaysStr) {
        customDaysStr.split(",").mapNotNull { it.toIntOrNull() }.toSet()
    }
    val dayNames = listOf(0 to "Sun", 1 to "Mon", 2 to "Tue", 3 to "Wed", 4 to "Thu", 5 to "Fri", 6 to "Sat")

    LaunchedEffect(initial?.id) {
        if (initial == null) {
            delay(100)
            runCatching { focusRequester.requestFocus() }
            keyboardController?.show()
        }
    }

    fun submit() {
        if (isSubmitted) return
        val trimmed = name.trim()
        if (trimmed.isEmpty()) return
        isSubmitted = true
        val resolvedDays = customDays.sorted().ifEmpty { listOf(1, 2, 3, 4, 5) }
        val next = (initial ?: HabitItem()).copy(
            name = trimmed,
            category = category,
            scheduleType = scheduleType,
            targetDaysPerWeek = when (scheduleType) {
                "daily" -> 7
                "custom_days" -> resolvedDays.size
                else -> targetPerWeek
            },
            customDays = if (scheduleType == "custom_days") resolvedDays else emptyList()
        )
        onSave(next)
    }

    Scaffold(
        modifier = Modifier
            .fillMaxSize()
            .testTag("habit_form_screen"),
        topBar = {
            TopAppBar(
                title = { Text(if (initial == null) "New habit" else "Edit habit") },
                navigationIcon = {
                    IconButton(onClick = requestDismiss) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    TextButton(
                        onClick = dropUnlessResumed { submit() },
                        enabled = name.isNotBlank() && !isSubmitted,
                        modifier = Modifier.testTag("save_habit_button")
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
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                label = { Text("Habit name") },
                placeholder = { Text("e.g. Read 20 pages") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                modifier = Modifier
                    .fillMaxWidth()
                    .focusRequester(focusRequester)
                    .testTag("habit_name_input")
            )

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Category", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    HabitScoringEngine.CATEGORIES.forEach { c ->
                        FilterChip(
                            selected = category == c,
                            onClick = { category = c },
                            label = { Text(c) }
                        )
                    }
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Schedule", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilterChip(selected = scheduleType == "daily", onClick = { scheduleType = "daily" }, label = { Text("Daily") })
                    FilterChip(selected = scheduleType == "weekly_target", onClick = { scheduleType = "weekly_target" }, label = { Text("Weekly target") })
                    FilterChip(selected = scheduleType == "custom_days", onClick = { scheduleType = "custom_days" }, label = { Text("Custom days") })
                }
                if (scheduleType == "weekly_target") {
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        (1..7).forEach { n ->
                            FilterChip(
                                selected = targetPerWeek == n,
                                onClick = { targetPerWeek = n },
                                label = { Text("${n}x") }
                            )
                        }
                    }
                }
                if (scheduleType == "custom_days") {
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        dayNames.forEach { (idx, lbl) ->
                            FilterChip(
                                selected = idx in customDays,
                                onClick = {
                                    val next = if (idx in customDays) customDays - idx else customDays + idx
                                    customDaysStr = next.sorted().joinToString(",")
                                },
                                label = { Text(lbl) }
                            )
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HabitDetailScreen(
    habit: HabitItem,
    onDismiss: () -> Unit,
    onEdit: () -> Unit,
    onToggleDate: (String) -> Unit,
    onSaveNote: (String, String) -> Unit,
    onAddVacation: (String, String, String) -> Unit,
    onDelete: () -> Unit
) {
    val today = remember { LocalDate.now() }
    val todayStr = today.toString()
    val analysis = remember(habit, todayStr) { HabitScoringEngine.analyze(habit, todayStr) }
    val last28 = remember(today) { (27 downTo 0).map { today.minusDays(it.toLong()).toString() } }

    var selectedDate by rememberSaveable(habit.id) { mutableStateOf(todayStr) }
    var noteDraft by rememberSaveable(habit.id, selectedDate, habit.notes[selectedDate]) {
        mutableStateOf(habit.notes[selectedDate].orEmpty())
    }
    var vacStart by rememberSaveable(habit.id) { mutableStateOf(todayStr) }
    var vacEnd by rememberSaveable(habit.id) { mutableStateOf(today.plusDays(3).toString()) }
    var vacReason by rememberSaveable(habit.id) { mutableStateOf("Travel / break") }
    var pickingVacStart by remember { mutableStateOf(false) }
    var pickingVacEnd by remember { mutableStateOf(false) }

    if (pickingVacStart || pickingVacEnd) {
        val current = if (pickingVacStart) vacStart else vacEnd
        val initialMillis = remember(current) {
            val d = DateUtils.parseDate(current) ?: LocalDate.now()
            d.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
        }
        val state = rememberDatePickerState(initialSelectedDateMillis = initialMillis)
        DatePickerDialog(
            onDismissRequest = { pickingVacStart = false; pickingVacEnd = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        state.selectedDateMillis?.let { millis ->
                            val picked = Instant.ofEpochMilli(millis).atZone(ZoneOffset.UTC).toLocalDate().toString()
                            if (pickingVacStart) {
                                vacStart = picked
                                if (vacEnd < picked) vacEnd = picked
                            } else {
                                vacEnd = if (picked < vacStart) vacStart else picked
                            }
                        }
                        pickingVacStart = false
                        pickingVacEnd = false
                    }
                ) {
                    Text("OK")
                }
            },
            dismissButton = {
                TextButton(onClick = { pickingVacStart = false; pickingVacEnd = false }) {
                    Text("Cancel")
                }
            }
        ) {
            DatePicker(state = state)
        }
    }

    val selectedDone = habit.completedDates.contains(selectedDate)

    Scaffold(
        modifier = Modifier
            .fillMaxSize()
            .testTag("habit_detail_screen"),
        topBar = {
            TopAppBar(
                title = { Text(habit.name, maxLines = 1) },
                navigationIcon = {
                    IconButton(onClick = dropUnlessResumed { onDismiss() }) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    IconButton(onClick = dropUnlessResumed { onEdit() }, modifier = Modifier.testTag("edit_habit_button")) {
                        Icon(Icons.Outlined.Edit, contentDescription = "Edit habit")
                    }
                    IconButton(onClick = dropUnlessResumed { onDelete() }, modifier = Modifier.testTag("delete_habit_button")) {
                        Icon(Icons.Outlined.Delete, contentDescription = "Delete habit", tint = MaterialTheme.colorScheme.error)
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
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            // Strength score summary
            SectionCard(modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.Bottom
                    ) {
                        Column {
                            Text("Strength score", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(
                                text = "${analysis.strengthScore}%",
                                style = MaterialTheme.typography.headlineMedium,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        Text(
                            text = analysis.healthLabel,
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    LinearProgressIndicator(
                        progress = { analysis.strengthScore / 100f },
                        color = if (analysis.strengthScore >= 70) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.tertiary,
                        trackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(6.dp)
                            .clip(RoundedCornerShape(999.dp))
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "Streak ${analysis.currentStreak}d (best ${analysis.bestStreak}d)",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = "30d rate ${analysis.completionRate}%",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            // 28-day heatmap
            SectionHeader(title = "Last 28 days")
            Column(
                modifier = Modifier.padding(horizontal = 16.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                for (r in 0 until 4) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        for (c in 0 until 7) {
                            val d = last28[r * 7 + c]
                            val done = habit.completedDates.contains(d)
                            val vac = HabitScoringEngine.isDateInVacation(d, habit.vacationPeriods)
                            val isSelected = d == selectedDate
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .aspectRatio(1f)
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(
                                        when {
                                            done -> MaterialTheme.colorScheme.primary
                                            vac -> MaterialTheme.colorScheme.tertiaryContainer
                                            else -> MaterialTheme.colorScheme.surfaceContainerHigh
                                        }
                                    )
                                    .then(
                                        if (isSelected) {
                                            Modifier.border(
                                                width = 2.dp,
                                                color = MaterialTheme.colorScheme.onSurface,
                                                shape = RoundedCornerShape(8.dp)
                                            )
                                        } else {
                                            Modifier
                                        }
                                    )
                                    .clickable { selectedDate = d },
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = d.takeLast(2),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = when {
                                        done -> MaterialTheme.colorScheme.onPrimary
                                        vac -> MaterialTheme.colorScheme.onTertiaryContainer
                                        else -> MaterialTheme.colorScheme.onSurface
                                    },
                                    textAlign = TextAlign.Center
                                )
                            }
                        }
                    }
                }
                Spacer(Modifier.height(4.dp))
                ListItem(
                    headlineContent = { Text(DateUtils.formatShortDate(selectedDate)) },
                    supportingContent = { Text(if (selectedDone) "Completed" else "Not completed") },
                    leadingContent = {
                        Icon(
                            imageVector = if (selectedDone) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked,
                            contentDescription = null,
                            tint = if (selectedDone) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    },
                    trailingContent = {
                        TextButton(onClick = { onToggleDate(selectedDate) }) {
                            Text(if (selectedDone) "Uncheck" else "Check in")
                        }
                    },
                    colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                    modifier = Modifier.fillMaxWidth()
                )
            }

            HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp))

            // Daily note
            SectionHeader(title = "Daily note")
            Column(
                modifier = Modifier.padding(horizontal = 16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = noteDraft,
                    onValueChange = { noteDraft = it },
                    label = { Text("Note for ${DateUtils.formatShortDate(selectedDate)}") },
                    placeholder = { Text("Add a short note") },
                    minLines = 2,
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedButton(onClick = { onSaveNote(selectedDate, noteDraft) }) {
                    Text("Save note")
                }
            }

            HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp))

            // Vacation pauses with Material DatePicker
            SectionHeader(title = "Vacation pauses")
            if (habit.vacationPeriods.isNotEmpty()) {
                habit.vacationPeriods.forEach { vp ->
                    ListItem(
                        headlineContent = { Text(vp.reason.ifBlank { "Paused" }) },
                        supportingContent = {
                            Text("${DateUtils.formatShortDate(vp.startDate)} – ${DateUtils.formatShortDate(vp.endDate)}")
                        },
                        colors = ListItemDefaults.colors(containerColor = Color.Transparent)
                    )
                }
            }
            ListItem(
                headlineContent = { Text("Start date") },
                supportingContent = { Text(DateUtils.formatShortDate(vacStart)) },
                leadingContent = { Icon(Icons.Outlined.CalendarToday, contentDescription = null) },
                colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { pickingVacStart = true }
            )
            ListItem(
                headlineContent = { Text("End date") },
                supportingContent = { Text(DateUtils.formatShortDate(vacEnd)) },
                leadingContent = { Icon(Icons.Outlined.CalendarToday, contentDescription = null) },
                colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { pickingVacEnd = true }
            )
            Column(
                modifier = Modifier.padding(horizontal = 16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = vacReason,
                    onValueChange = { vacReason = it },
                    label = { Text("Reason") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedButton(onClick = { onAddVacation(vacStart, vacEnd, vacReason.trim()) }) {
                    Text("Add pause")
                }
            }
        }
    }
}
