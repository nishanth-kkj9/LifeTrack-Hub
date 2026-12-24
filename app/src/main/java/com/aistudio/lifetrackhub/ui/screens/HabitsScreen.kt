package com.aistudio.lifetrackhub.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.LocalFireDepartment
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.aistudio.lifetrackhub.domain.DateUtils
import com.aistudio.lifetrackhub.domain.HabitItem
import com.aistudio.lifetrackhub.domain.HabitScoringEngine
import com.aistudio.lifetrackhub.ui.components.EmptyStatePanel
import com.aistudio.lifetrackhub.ui.components.SectionCard
import com.aistudio.lifetrackhub.ui.theme.Amber500
import com.aistudio.lifetrackhub.ui.theme.Emerald600
import java.time.LocalDate

@Composable
fun HabitsScreen(
    habits: List<HabitItem>,
    onAddHabit: (HabitItem) -> Unit,
    onUpdateHabit: (HabitItem) -> Unit,
    onToggleHabitDate: (String, String) -> Unit,
    onSaveHabitNote: (String, String, String) -> Unit,
    onAddVacation: (String, String, String, String) -> Unit,
    onDeleteHabit: (String) -> Unit
) {
    val today = DateUtils.todayString()
    val activeHabits = remember(habits) { habits.filter { it.active } }
    var showAdd by remember { mutableStateOf(false) }
    var editingHabit by remember { mutableStateOf<HabitItem?>(null) }
    var selectedHabitId by remember { mutableStateOf<String?>(null) }
    val selectedHabit = activeHabits.firstOrNull { it.id == selectedHabitId }

    if (showAdd || editingHabit != null) {
        AddHabitDialog(
            initial = editingHabit,
            onDismiss = { showAdd = false; editingHabit = null },
            onSave = { h ->
                if (editingHabit == null) onAddHabit(h) else onUpdateHabit(h)
                showAdd = false
                editingHabit = null
            }
        )
    }
    if (selectedHabit != null) {
        HabitDetailDialog(
            habit = selectedHabit,
            onDismiss = { selectedHabitId = null },
            onEdit = { editingHabit = selectedHabit; selectedHabitId = null },
            onToggleDate = { d -> onToggleHabitDate(selectedHabit.id, d) },
            onSaveNote = { d, n -> onSaveHabitNote(selectedHabit.id, d, n) },
            onAddVacation = { s, e, r -> onAddVacation(selectedHabit.id, s, e, r) },
            onDelete = { onDeleteHabit(selectedHabit.id); selectedHabitId = null }
        )
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("habits_screen"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text("Habits", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                    val doneCount = activeHabits.count { it.completedDates.contains(today) }
                    Text("$doneCount / ${activeHabits.size} completed today", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Button(onClick = { showAdd = true }, modifier = Modifier.testTag("add_habit_button")) {
                    Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("New")
                }
            }
        }

        if (activeHabits.isEmpty()) {
            item {
                EmptyStatePanel(
                    icon = Icons.Outlined.LocalFireDepartment,
                    title = "No habits yet",
                    description = "Build consistency with Loop exponential-decay strength scoring and streaks.",
                    actionLabel = "Create Habit",
                    onAction = { showAdd = true }
                )
            }
        } else {
            items(activeHabits, key = { it.id }) { habit ->
                val analysis = HabitScoringEngine.analyze(habit, today)
                val status = HabitScoringEngine.todayStatus(habit, today)
                val done = status == "COMPLETED"
                SectionCard(modifier = Modifier.clickable { selectedHabitId = habit.id }) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconButton(
                                onClick = { onToggleHabitDate(habit.id, today) },
                                modifier = Modifier.testTag("habit_toggle_button")
                            ) {
                                Icon(
                                    if (done) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked,
                                    contentDescription = "Toggle ${habit.name}",
                                    tint = if (done) Emerald600 else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(habit.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                                Text(
                                    "${habit.category} · ${habit.scheduleType.replace('_', ' ')} · $status",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Column(horizontalAlignment = Alignment.End) {
                                Text("${analysis.strengthScore}%", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = Emerald600)
                                Text(analysis.healthLabel, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                        LinearProgressIndicator(
                            progress = { analysis.strengthScore / 100f },
                            color = if (analysis.strengthScore >= 70) Emerald600 else Amber500,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(6.dp)
                                .clip(RoundedCornerShape(999.dp))
                        )
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("Streak: ${analysis.currentStreak}d (best ${analysis.bestStreak}d)", style = MaterialTheme.typography.labelSmall)
                            Text("30d rate: ${analysis.completionRate}%", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
        }
        item { Spacer(Modifier.height(72.dp)) }
    }
}

@Composable
private fun AddHabitDialog(
    initial: HabitItem? = null,
    onDismiss: () -> Unit,
    onSave: (HabitItem) -> Unit
) {
    var name by remember(initial) { mutableStateOf(initial?.name ?: "") }
    var category by remember(initial) { mutableStateOf(initial?.category ?: "Study") }
    var scheduleType by remember(initial) { mutableStateOf(initial?.scheduleType ?: "daily") }
    var targetPerWeek by remember(initial) { mutableStateOf(initial?.targetDaysPerWeek ?: 5) }
    var customDays by remember(initial) {
        mutableStateOf(if (initial != null && initial.customDays.isNotEmpty()) initial.customDays.toSet() else setOf(1, 2, 3, 4, 5))
    }
    val dayNames = listOf(0 to "Sun", 1 to "Mon", 2 to "Tue", 3 to "Wed", 4 to "Thu", 5 to "Fri", 6 to "Sat")

    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(modifier = Modifier.fillMaxWidth().padding(16.dp), shape = RoundedCornerShape(24.dp), color = MaterialTheme.colorScheme.surface) {
            Column(modifier = Modifier.verticalScroll(rememberScrollState()).padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(if (initial == null) "New Habit" else "Edit Habit", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Habit name") }, singleLine = true, modifier = Modifier.fillMaxWidth().testTag("habit_name_input"))
                Text("Category", style = MaterialTheme.typography.labelLarge)
                Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    HabitScoringEngine.CATEGORIES.forEach { c ->
                        FilterChip(selected = category == c, onClick = { category = c }, label = { Text(c) })
                    }
                }
                Text("Schedule", style = MaterialTheme.typography.labelLarge)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(selected = scheduleType == "daily", onClick = { scheduleType = "daily" }, label = { Text("Daily") })
                    FilterChip(selected = scheduleType == "weekly_target", onClick = { scheduleType = "weekly_target" }, label = { Text("Weekly Target") })
                    FilterChip(selected = scheduleType == "custom_days", onClick = { scheduleType = "custom_days" }, label = { Text("Custom") })
                }
                if (scheduleType == "weekly_target") {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        (1..7).forEach { n -> FilterChip(selected = targetPerWeek == n, onClick = { targetPerWeek = n }, label = { Text("${n}x") }) }
                    }
                }
                if (scheduleType == "custom_days") {
                    Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        dayNames.forEach { (idx, lbl) ->
                            FilterChip(
                                selected = idx in customDays,
                                onClick = { customDays = if (idx in customDays) customDays - idx else customDays + idx },
                                label = { Text(lbl) }
                            )
                        }
                    }
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    TextButton(onClick = onDismiss) { Text("Cancel") }
                    Button(
                        onClick = {
                            if (name.isNotBlank()) {
                                val next = (initial ?: HabitItem()).copy(
                                    name = name.trim(),
                                    category = category,
                                    scheduleType = scheduleType,
                                    targetDaysPerWeek = if (scheduleType == "daily") 7 else if (scheduleType == "custom_days") customDays.size.coerceAtLeast(1) else targetPerWeek,
                                    customDays = if (scheduleType == "custom_days") customDays.sorted() else emptyList()
                                )
                                onSave(next)
                                onDismiss()
                            }
                        },
                        enabled = name.isNotBlank(),
                        modifier = Modifier.testTag("save_habit_button")
                    ) { Text(if (initial == null) "Create" else "Update") }
                }
            }
        }
    }
}

@Composable
private fun HabitDetailDialog(
    habit: HabitItem,
    onDismiss: () -> Unit,
    onEdit: () -> Unit,
    onToggleDate: (String) -> Unit,
    onSaveNote: (String, String) -> Unit,
    onAddVacation: (String, String, String) -> Unit,
    onDelete: () -> Unit
) {
    val today = remember { LocalDate.now() }
    val last28 = remember(today) { (27 downTo 0).map { today.minusDays(it.toLong()).toString() } }
    var selectedDate by remember { mutableStateOf(today.toString()) }
    var noteDraft by remember(selectedDate, habit.notes) { mutableStateOf(habit.notes[selectedDate].orEmpty()) }
    var vacStart by remember { mutableStateOf(today.toString()) }
    var vacEnd by remember { mutableStateOf(today.plusDays(3).toString()) }
    var vacReason by remember { mutableStateOf("Travel / Break") }

    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(modifier = Modifier.fillMaxWidth().padding(16.dp), shape = RoundedCornerShape(24.dp), color = MaterialTheme.colorScheme.surface) {
            Column(modifier = Modifier.verticalScroll(rememberScrollState()).padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text(habit.name, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                    IconButton(onClick = onEdit, modifier = Modifier.testTag("edit_habit_button")) { Icon(Icons.Outlined.Edit, contentDescription = "Edit habit") }
                    IconButton(onClick = onDelete) { Icon(Icons.Outlined.Delete, contentDescription = "Delete habit", tint = MaterialTheme.colorScheme.error) }
                    IconButton(onClick = onDismiss) { Icon(Icons.Outlined.Close, contentDescription = "Close") }
                }
                Text("28-Day Heatmap (tap to select, double-action below to toggle)", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                for (r in 0 until 4) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        for (c in 0 until 7) {
                            val d = last28[r * 7 + c]
                            val done = habit.completedDates.contains(d)
                            val vac = HabitScoringEngine.isDateInVacation(d, habit.vacationPeriods)
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .aspectRatio(1f)
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(
                                        when {
                                            done -> Emerald600
                                            vac -> Amber500.copy(alpha = 0.4f)
                                            else -> MaterialTheme.colorScheme.surfaceVariant
                                        }
                                    )
                                    .clickable { selectedDate = d; onToggleDate(d) },
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    d.takeLast(2),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (done) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                                    textAlign = TextAlign.Center
                                )
                            }
                        }
                    }
                }
                HorizontalDivider()
                Text("Note for ${DateUtils.formatShortDate(selectedDate)}", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                OutlinedTextField(value = noteDraft, onValueChange = { noteDraft = it }, placeholder = { Text("Add a reflection...") }, modifier = Modifier.fillMaxWidth())
                OutlinedButton(onClick = { onSaveNote(selectedDate, noteDraft) }) { Text("Save Day Note") }
                HorizontalDivider()
                Text("Pause / Vacation Period", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = vacStart, onValueChange = { vacStart = it }, label = { Text("Start") }, singleLine = true, modifier = Modifier.weight(1f))
                    OutlinedTextField(value = vacEnd, onValueChange = { vacEnd = it }, label = { Text("End") }, singleLine = true, modifier = Modifier.weight(1f))
                }
                OutlinedTextField(value = vacReason, onValueChange = { vacReason = it }, label = { Text("Reason") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedButton(onClick = { onAddVacation(vacStart.trim(), vacEnd.trim(), vacReason.trim()) }) { Text("Add Vacation Pause") }
            }
        }
    }
}
