package com.aistudio.lifetrackhub.ui.components

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CalendarToday
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.dropUnlessResumed
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.aistudio.lifetrackhub.domain.DailyLifeMetric
import com.aistudio.lifetrackhub.domain.DateUtils
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DailyCheckinScreen(
    initial: DailyLifeMetric?,
    date: String,
    onDateSelected: (String) -> Unit,
    onDismiss: () -> Unit,
    onSave: (DailyLifeMetric) -> Unit
) {
    val keyId = initial?.id ?: "new-$date"
    val initialSleep = (initial?.sleepHours ?: 7.0).toFloat()
    val initialMood = initial?.moodLevel ?: 4
    val initialEnergy = initial?.energyLevel ?: 4
    val initialStress = initial?.stressLevel ?: 2
    val initialWater = (initial?.waterLitres ?: 2.0).toFloat()
    val initialFocus = (initial?.focusHours ?: 3.0).toFloat()
    val initialSteps = initial?.stepsCount?.toString().orEmpty()
    val initialScreenTime = initial?.screenTimeHours?.toString().orEmpty()
    val initialWorkout = initial?.workoutDone ?: false
    val initialNotes = initial?.journalNotes.orEmpty()

    var sleep by rememberSaveable(keyId) { mutableFloatStateOf(initialSleep) }
    var mood by rememberSaveable(keyId) { mutableIntStateOf(initialMood) }
    var energy by rememberSaveable(keyId) { mutableIntStateOf(initialEnergy) }
    var stress by rememberSaveable(keyId) { mutableIntStateOf(initialStress) }
    var water by rememberSaveable(keyId) { mutableFloatStateOf(initialWater) }
    var focus by rememberSaveable(keyId) { mutableFloatStateOf(initialFocus) }
    var steps by rememberSaveable(keyId) { mutableStateOf(initialSteps) }
    var screenTime by rememberSaveable(keyId) { mutableStateOf(initialScreenTime) }
    var workout by rememberSaveable(keyId) { mutableStateOf(initialWorkout) }
    var notes by rememberSaveable(keyId) { mutableStateOf(initialNotes) }
    var showDatePicker by rememberSaveable { mutableStateOf(false) }
    var showDiscardDialog by remember { mutableStateOf(false) }
    var isSubmitted by remember { mutableStateOf(false) }

    val hasUnsavedChanges = sleep != initialSleep ||
        mood != initialMood ||
        energy != initialEnergy ||
        stress != initialStress ||
        water != initialWater ||
        focus != initialFocus ||
        steps != initialSteps ||
        screenTime != initialScreenTime ||
        workout != initialWorkout ||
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

    if (showDatePicker) {
        val initialMillis = (DateUtils.parseDate(date) ?: LocalDate.now())
            .atStartOfDay(ZoneOffset.UTC)
            .toInstant()
            .toEpochMilli()
        val pickerState = rememberDatePickerState(initialSelectedDateMillis = initialMillis)
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        val millis = pickerState.selectedDateMillis
                        if (millis != null) {
                            val picked = Instant.ofEpochMilli(millis)
                                .atZone(ZoneOffset.UTC)
                                .toLocalDate()
                                .toString()
                            onDateSelected(picked)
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
            DatePicker(state = pickerState)
        }
    }

    Scaffold(
        modifier = Modifier
            .fillMaxSize()
            .testTag("daily_checkin_screen"),
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = { Text("Daily check-in") },
                navigationIcon = {
                    IconButton(
                        onClick = requestDismiss,
                        modifier = Modifier.testTag("close_checkin_button")
                    ) {
                        Icon(Icons.Outlined.Close, contentDescription = "Close")
                    }
                },
                actions = {
                    TextButton(
                        onClick = dropUnlessResumed {
                            if (isSubmitted) return@dropUnlessResumed
                            isSubmitted = true
                            onSave(
                                DailyLifeMetric(
                                    id = "metric-$date",
                                    date = date,
                                    sleepHours = ((sleep * 10).toInt() / 10.0),
                                    moodLevel = mood,
                                    energyLevel = energy,
                                    stressLevel = stress,
                                    waterLitres = ((water * 10).toInt() / 10.0),
                                    focusHours = ((focus * 10).toInt() / 10.0),
                                    stepsCount = steps.trim().toIntOrNull(),
                                    screenTimeHours = screenTime.trim().toDoubleOrNull(),
                                    workoutDone = workout,
                                    journalNotes = notes.trim()
                                )
                            )
                            onDismiss()
                        },
                        enabled = !isSubmitted,
                        modifier = Modifier.testTag("save_checkin_button")
                    ) {
                        Text("Save")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background
                )
            )
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .consumeWindowInsets(innerPadding)
                .imePadding(),
            contentPadding = PaddingValues(bottom = 32.dp)
        ) {
            item {
                ListItem(
                    headlineContent = {
                        Text(
                            text = DateUtils.formatShortDate(date),
                            style = MaterialTheme.typography.bodyLarge
                        )
                    },
                    supportingContent = {
                        Text(
                            text = if (date == DateUtils.todayString()) "Today · tap to change date" else "Tap to change date",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    },
                    leadingContent = {
                        Icon(
                            Icons.Outlined.CalendarToday,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    },
                    colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { showDatePicker = true }
                        .testTag("checkin_date_row")
                )
                HorizontalDivider(
                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f),
                    modifier = Modifier.padding(horizontal = 16.dp)
                )
            }

            item {
                Spacer(Modifier.height(12.dp))
                SectionHeader(title = "Wellbeing")
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    SliderField(
                        label = "Sleep",
                        valueText = String.format(Locale.US, "%.1f h", sleep),
                        value = sleep,
                        onValueChange = { sleep = it },
                        valueRange = 0f..14f
                    )
                    SliderField(
                        label = "Mood",
                        valueText = "$mood / 5",
                        value = mood.toFloat(),
                        onValueChange = { mood = it.toInt() },
                        valueRange = 1f..5f,
                        steps = 3
                    )
                    SliderField(
                        label = "Energy",
                        valueText = "$energy / 5",
                        value = energy.toFloat(),
                        onValueChange = { energy = it.toInt() },
                        valueRange = 1f..5f,
                        steps = 3
                    )
                    SliderField(
                        label = "Stress",
                        valueText = "$stress / 5",
                        value = stress.toFloat(),
                        onValueChange = { stress = it.toInt() },
                        valueRange = 1f..5f,
                        steps = 3
                    )
                }
                Spacer(Modifier.height(8.dp))
                HorizontalDivider(
                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f),
                    modifier = Modifier.padding(horizontal = 16.dp)
                )
            }

            item {
                Spacer(Modifier.height(12.dp))
                SectionHeader(title = "Habits and activity")
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    SliderField(
                        label = "Water",
                        valueText = String.format(Locale.US, "%.1f L", water),
                        value = water,
                        onValueChange = { water = it },
                        valueRange = 0f..6f
                    )
                    SliderField(
                        label = "Focus time",
                        valueText = String.format(Locale.US, "%.1f h", focus),
                        value = focus,
                        onValueChange = { focus = it },
                        valueRange = 0f..12f
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 4.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedTextField(
                            value = steps,
                            onValueChange = { steps = it.filter { ch -> ch.isDigit() } },
                            label = { Text("Steps") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("checkin_steps_input")
                        )
                        OutlinedTextField(
                            value = screenTime,
                            onValueChange = { next ->
                                if (next.isEmpty() || next.matches(Regex("^\\d*\\.?\\d*$"))) {
                                    screenTime = next
                                }
                            },
                            label = { Text("Screen time (h)") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("checkin_screen_time_input")
                        )
                    }
                }
                ListItem(
                    headlineContent = {
                        Text(
                            text = "Workout completed",
                            style = MaterialTheme.typography.bodyLarge
                        )
                    },
                    trailingContent = {
                        Switch(
                            checked = workout,
                            onCheckedChange = { workout = it },
                            modifier = Modifier.testTag("checkin_workout_switch")
                        )
                    },
                    colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { workout = !workout }
                )
                HorizontalDivider(
                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f),
                    modifier = Modifier.padding(horizontal = 16.dp)
                )
            }

            item {
                Spacer(Modifier.height(12.dp))
                SectionHeader(title = "Journal")
                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    placeholder = { Text("Anything worth noting about today…") },
                    minLines = 3,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp)
                        .testTag("checkin_journal_input")
                )
            }
        }
    }
}

@Composable
private fun SliderField(
    label: String,
    valueText: String,
    value: Float,
    onValueChange: (Float) -> Unit,
    valueRange: ClosedFloatingPointRange<Float>,
    steps: Int = 0
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = valueText,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.primary
            )
        }
        Slider(
            value = value,
            onValueChange = onValueChange,
            valueRange = valueRange,
            steps = steps
        )
    }
}
