package com.aistudio.lifetrackhub.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Insights
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.aistudio.lifetrackhub.domain.CorrelationEngine
import com.aistudio.lifetrackhub.domain.DailyLifeMetric
import com.aistudio.lifetrackhub.domain.DateUtils
import com.aistudio.lifetrackhub.domain.UserAppData
import com.aistudio.lifetrackhub.ui.components.EmptyStatePanel
import com.aistudio.lifetrackhub.ui.components.MetricStatTile
import com.aistudio.lifetrackhub.ui.components.SectionCard
import com.aistudio.lifetrackhub.ui.theme.Emerald600
import com.aistudio.lifetrackhub.ui.theme.Indigo600
import com.aistudio.lifetrackhub.ui.theme.Purple600
import java.util.Locale

@Composable
fun InsightsScreen(
    data: UserAppData,
    onUpsertMetric: (DailyLifeMetric) -> Unit
) {
    var range by remember { mutableStateOf("7d") } // 7d, 30d, all
    var showCheckin by remember { mutableStateOf(false) }
    val today = DateUtils.todayString()

    val cutoffDate = remember(range, today) {
        when (range) {
            "7d" -> DateUtils.offsetDateString(-6)
            "30d" -> DateUtils.offsetDateString(-29)
            else -> "0000-00-00"
        }
    }

    val activeMetrics = remember(data.dailyMetrics, cutoffDate) {
        data.dailyMetrics.filter { it.active && it.date >= cutoffDate }.sortedByDescending { it.date }
    }
    val correlations = remember(activeMetrics) {
        CorrelationEngine.analyzeLifeMetricCorrelations(activeMetrics)
    }

    val avgSleep = activeMetrics.mapNotNull { it.sleepHours }.takeIf { it.isNotEmpty() }?.average()
    val avgMood = activeMetrics.mapNotNull { it.moodLevel?.toDouble() }.takeIf { it.isNotEmpty() }?.average()
    val avgFocus = activeMetrics.mapNotNull { it.focusHours }.takeIf { it.isNotEmpty() }?.average()
    val tasksCompleted = data.tasks.count {
        it.active && it.completed && (it.completedAt?.let { ms -> DateUtils.epochToLocalDateString(ms) >= cutoffDate } ?: true)
    }

    if (showCheckin) {
        DailyCheckinDialog(
            initial = data.dailyMetrics.firstOrNull { it.active && it.date == today },
            date = today,
            onDismiss = { showCheckin = false },
            onSave = onUpsertMetric
        )
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("insights_screen"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Insights", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                Button(onClick = { showCheckin = true }, modifier = Modifier.testTag("daily_checkin_button")) {
                    Text("Daily Check-in")
                }
            }
        }

        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(selected = range == "7d", onClick = { range = "7d" }, label = { Text("7 Days") })
                FilterChip(selected = range == "30d", onClick = { range = "30d" }, label = { Text("30 Days") })
                FilterChip(selected = range == "all", onClick = { range = "all" }, label = { Text("All Time") })
            }
        }

        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                MetricStatTile(
                    label = "Avg Sleep",
                    value = avgSleep?.let { String.format(Locale.US, "%.1fh", it) } ?: "—",
                    subtitle = "${activeMetrics.size} check-ins",
                    icon = Icons.Outlined.Insights,
                    tint = Indigo600,
                    modifier = Modifier.weight(1f)
                )
                MetricStatTile(
                    label = "Avg Mood",
                    value = avgMood?.let { String.format(Locale.US, "%.1f/5", it) } ?: "—",
                    subtitle = "$tasksCompleted tasks done",
                    icon = Icons.Outlined.Insights,
                    tint = Emerald600,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        item {
            SectionCard {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Column {
                        Text("Avg Deep Focus", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(avgFocus?.let { String.format(Locale.US, "%.1f hrs/day", it) } ?: "No data yet", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, color = Purple600)
                    }
                    Text("Range: ${range.uppercase()}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }

        item {
            Text("Honest Correlations", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        }

        if (correlations.isEmpty()) {
            item {
                EmptyStatePanel(
                    icon = Icons.Outlined.Insights,
                    title = "Not enough paired data yet",
                    description = "Log at least 3 days of check-ins so Pearson correlations can be computed honestly from your own records.",
                    actionLabel = "Log Today's Check-in",
                    onAction = { showCheckin = true }
                )
            }
        } else {
            items(correlations, key = { "${it.metricA}-${it.metricB}" }) { corr ->
                SectionCard {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Text("${corr.metricA} × ${corr.metricB}", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                            Surface(shape = RoundedCornerShape(999.dp), color = MaterialTheme.colorScheme.secondaryContainer) {
                                Text(
                                    "r = ${if (corr.coefficient > 0) "+" else ""}${corr.coefficient}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                )
                            }
                        }
                        Text(corr.insightText, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text("${corr.relationship} · n = ${corr.sampleSize} days · ${corr.confidence} confidence", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                    }
                }
            }
        }

        if (activeMetrics.isNotEmpty()) {
            item { Text("Recent Check-ins", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold) }
            items(activeMetrics.take(7), key = { it.date }) { m ->
                SectionCard {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(DateUtils.formatShortDate(m.date), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                        Text("Sleep ${m.sleepHours ?: "-"}h · Mood ${m.moodLevel ?: "-"}/5 · Energy ${m.energyLevel ?: "-"}/5 · Stress ${m.stressLevel ?: "-"}/5", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text("Water ${m.waterLitres ?: "-"}L · Focus ${m.focusHours ?: "-"}h · Steps ${m.stepsCount ?: "-"}${if (m.workoutDone == true) " · Workout ✓" else ""}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        if (m.journalNotes.isNotBlank()) Text(m.journalNotes, style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
        }

        item { Spacer(Modifier.height(72.dp)) }
    }
}

@Composable
private fun DailyCheckinDialog(
    initial: DailyLifeMetric?,
    date: String,
    onDismiss: () -> Unit,
    onSave: (DailyLifeMetric) -> Unit
) {
    var sleep by remember { mutableFloatStateOf((initial?.sleepHours ?: 7.0).toFloat()) }
    var mood by remember { mutableIntStateOf(initial?.moodLevel ?: 4) }
    var energy by remember { mutableIntStateOf(initial?.energyLevel ?: 4) }
    var stress by remember { mutableIntStateOf(initial?.stressLevel ?: 2) }
    var water by remember { mutableFloatStateOf((initial?.waterLitres ?: 2.0).toFloat()) }
    var focus by remember { mutableFloatStateOf((initial?.focusHours ?: 3.0).toFloat()) }
    var steps by remember { mutableStateOf(initial?.stepsCount?.toString().orEmpty()) }
    var screenTime by remember { mutableStateOf(initial?.screenTimeHours?.toString().orEmpty()) }
    var workout by remember { mutableStateOf(initial?.workoutDone ?: false) }
    var notes by remember { mutableStateOf(initial?.journalNotes.orEmpty()) }

    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(modifier = Modifier.fillMaxWidth().padding(16.dp), shape = RoundedCornerShape(24.dp), color = MaterialTheme.colorScheme.surface) {
            Column(modifier = Modifier.verticalScroll(rememberScrollState()).padding(20.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Daily Check-in · ${DateUtils.formatShortDate(date)}", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                Text("Sleep: ${String.format(Locale.US, "%.1f", sleep)} hrs", style = MaterialTheme.typography.labelLarge)
                Slider(value = sleep, onValueChange = { sleep = it }, valueRange = 0f..14f)
                Text("Mood: $mood / 5", style = MaterialTheme.typography.labelLarge)
                Slider(value = mood.toFloat(), onValueChange = { mood = it.toInt() }, valueRange = 1f..5f, steps = 3)
                Text("Energy: $energy / 5", style = MaterialTheme.typography.labelLarge)
                Slider(value = energy.toFloat(), onValueChange = { energy = it.toInt() }, valueRange = 1f..5f, steps = 3)
                Text("Stress: $stress / 5", style = MaterialTheme.typography.labelLarge)
                Slider(value = stress.toFloat(), onValueChange = { stress = it.toInt() }, valueRange = 1f..5f, steps = 3)
                Text("Water: ${String.format(Locale.US, "%.1f", water)} L", style = MaterialTheme.typography.labelLarge)
                Slider(value = water, onValueChange = { water = it }, valueRange = 0f..6f)
                Text("Focus: ${String.format(Locale.US, "%.1f", focus)} hrs", style = MaterialTheme.typography.labelLarge)
                Slider(value = focus, onValueChange = { focus = it }, valueRange = 0f..12f)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = steps, onValueChange = { steps = it }, label = { Text("Steps") }, singleLine = true, modifier = Modifier.weight(1f))
                    OutlinedTextField(value = screenTime, onValueChange = { screenTime = it }, label = { Text("Screen hrs") }, singleLine = true, modifier = Modifier.weight(1f))
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("Workout completed")
                    Switch(checked = workout, onCheckedChange = { workout = it })
                }
                OutlinedTextField(value = notes, onValueChange = { notes = it }, label = { Text("Journal note") }, minLines = 2, modifier = Modifier.fillMaxWidth())
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    TextButton(onClick = onDismiss) { Text("Cancel") }
                    Button(
                        onClick = {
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
                                    stepsCount = steps.toIntOrNull(),
                                    screenTimeHours = screenTime.toDoubleOrNull(),
                                    workoutDone = workout,
                                    journalNotes = notes.trim()
                                )
                            )
                            onDismiss()
                        },
                        modifier = Modifier.testTag("save_checkin_button")
                    ) { Text("Save") }
                }
            }
        }
    }
}
