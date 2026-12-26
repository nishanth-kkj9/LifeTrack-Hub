package com.aistudio.lifetrackhub.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Insights
import androidx.compose.material.icons.outlined.Timer
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.aistudio.lifetrackhub.data.local.PomodoroSessionEntity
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
    pomodoroSessions: List<PomodoroSessionEntity>,
    onUpsertMetric: (DailyLifeMetric) -> Unit
) {
    var range by remember { mutableStateOf("7d") } // 7d, 30d, all
    var editingCheckinDate by remember { mutableStateOf<String?>(null) }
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
    val chartMetrics = remember(activeMetrics) { activeMetrics.sortedBy { it.date }.takeLast(14) }
    val correlations = remember(activeMetrics) {
        CorrelationEngine.analyzeLifeMetricCorrelations(activeMetrics)
    }

    val avgSleep = activeMetrics.mapNotNull { it.sleepHours }.takeIf { it.isNotEmpty() }?.average()
    val avgMood = activeMetrics.mapNotNull { it.moodLevel?.toDouble() }.takeIf { it.isNotEmpty() }?.average()
    val avgFocus = activeMetrics.mapNotNull { it.focusHours }.takeIf { it.isNotEmpty() }?.average()
    val activeTasks = remember(data.tasks) { data.tasks.filter { it.active } }
    val tasksCompleted = activeTasks.count {
        it.completed && (it.completedAt?.let { ms -> DateUtils.epochToLocalDateString(ms) >= cutoffDate } ?: true)
    }
    val completionRate = if (activeTasks.isNotEmpty()) {
        (activeTasks.count { it.completed } * 100) / activeTasks.size
    } else 0

    val workSessionsInRange = remember(pomodoroSessions, cutoffDate) {
        pomodoroSessions.filter {
            it.mode == "work" && DateUtils.epochToLocalDateString(it.completedAt) >= cutoffDate
        }
    }
    val totalFocusMinutes = workSessionsInRange.sumOf { it.durationMinutes }

    val activeEditDate = editingCheckinDate
    if (activeEditDate != null) {
        DailyCheckinDialog(
            initial = data.dailyMetrics.firstOrNull { it.active && it.date == activeEditDate },
            date = activeEditDate,
            onDismiss = { editingCheckinDate = null },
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
                Button(onClick = { editingCheckinDate = today }, modifier = Modifier.testTag("daily_checkin_button")) {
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

        // Productivity & Pomodoro Focus summary
        item {
            SectionCard {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(Icons.Outlined.Timer, contentDescription = null, tint = Purple600)
                            Column {
                                Text("Focus & Task Velocity", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                Text(
                                    "${workSessionsInRange.size} Pomodoro sessions · ${totalFocusMinutes}m logged",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        Text(
                            "$completionRate%",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            color = Purple600
                        )
                    }
                    LinearProgressIndicator(
                        progress = { (completionRate / 100f).coerceIn(0f, 1f) },
                        color = Purple600,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(8.dp)
                            .clip(RoundedCornerShape(999.dp))
                    )
                    Text(
                        text = buildString {
                            append("Task completion: ${activeTasks.count { it.completed }}/${activeTasks.size}")
                            avgFocus?.let { append(String.format(Locale.US, " · Avg check-in focus: %.1fh/day", it)) }
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        // Native Canvas Sleep & Mood Trend Chart
        if (chartMetrics.size >= 2) {
            item {
                SectionCard {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("Sleep & Mood Trend", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            Text("${chartMetrics.size} days", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                            Row(horizontalArrangement = Arrangement.spacedBy(5.dp), verticalAlignment = Alignment.CenterVertically) {
                                Box(Modifier.size(10.dp).clip(RoundedCornerShape(3.dp)).background(Indigo600.copy(alpha = 0.7f)))
                                Text("Sleep (0–12h)", style = MaterialTheme.typography.labelSmall)
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(5.dp), verticalAlignment = Alignment.CenterVertically) {
                                Box(Modifier.size(10.dp).clip(RoundedCornerShape(5.dp)).background(Emerald600))
                                Text("Mood (1–5)", style = MaterialTheme.typography.labelSmall)
                            }
                        }
                        val outlineColor = MaterialTheme.colorScheme.outlineVariant
                        Canvas(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(140.dp)
                        ) {
                            val w = size.width
                            val h = size.height
                            val count = chartMetrics.size
                            val slotW = w / count
                            val barW = (slotW * 0.45f).coerceAtMost(32f)

                            // Subtle horizontal guides
                            for (step in 1..3) {
                                val y = h * (step / 4f)
                                drawLine(outlineColor, Offset(0f, y), Offset(w, y), strokeWidth = 1f)
                            }

                            // Sleep bars
                            chartMetrics.forEachIndexed { idx, m ->
                                val sleepVal = (m.sleepHours ?: 0.0).coerceIn(0.0, 12.0).toFloat()
                                val barH = (sleepVal / 12f) * h
                                val x = idx * slotW + (slotW - barW) / 2f
                                drawRoundRect(
                                    color = Indigo600.copy(alpha = 0.42f),
                                    topLeft = Offset(x, h - barH),
                                    size = Size(barW, barH),
                                    cornerRadius = CornerRadius(8f, 8f)
                                )
                            }

                            // Mood trend line
                            val linePath = Path()
                            var started = false
                            chartMetrics.forEachIndexed { idx, m ->
                                val moodVal = m.moodLevel ?: return@forEachIndexed
                                val cx = idx * slotW + slotW / 2f
                                val cy = h - ((moodVal.coerceIn(1, 5) - 1) / 4f) * (h - 20f) - 10f
                                if (!started) {
                                    linePath.moveTo(cx, cy)
                                    started = true
                                } else {
                                    linePath.lineTo(cx, cy)
                                }
                                drawCircle(color = Emerald600, radius = 6f, center = Offset(cx, cy))
                            }
                            if (started) {
                                drawPath(
                                    path = linePath,
                                    color = Emerald600,
                                    style = Stroke(width = 4f, cap = StrokeCap.Round)
                                )
                            }
                        }
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(chartMetrics.first().date.takeLast(5), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(chartMetrics.last().date.takeLast(5), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
        }

        item {
            Text("Statistical Correlations", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        }

        if (correlations.isEmpty()) {
            item {
                EmptyStatePanel(
                    icon = Icons.Outlined.Insights,
                    title = "Not enough paired data yet",
                    description = "Log at least 3 days of check-ins so Pearson correlations can be computed honestly from your own records.",
                    actionLabel = "Log Today's Check-in",
                    onAction = { editingCheckinDate = today }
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
            item { Text("Recent Check-ins (tap to edit)", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold) }
            items(activeMetrics.take(10), key = { it.date }) { m ->
                SectionCard(modifier = Modifier.clickable { editingCheckinDate = m.date }) {
                    Row(verticalAlignment = Alignment.Top) {
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(DateUtils.formatShortDate(m.date), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                            Text("Sleep ${m.sleepHours ?: "-"}h · Mood ${m.moodLevel ?: "-"}/5 · Energy ${m.energyLevel ?: "-"}/5 · Stress ${m.stressLevel ?: "-"}/5", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text("Water ${m.waterLitres ?: "-"}L · Focus ${m.focusHours ?: "-"}h · Steps ${m.stepsCount ?: "-"}${if (m.workoutDone == true) " · Workout ✓" else ""}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            if (m.journalNotes.isNotBlank()) Text(m.journalNotes, style = MaterialTheme.typography.bodySmall)
                        }
                        Icon(
                            Icons.Outlined.Edit,
                            contentDescription = "Edit check-in for ${m.date}",
                            modifier = Modifier.size(18.dp),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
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
