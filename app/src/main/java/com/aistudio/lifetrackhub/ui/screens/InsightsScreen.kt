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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Insights
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.aistudio.lifetrackhub.data.local.PomodoroSessionEntity
import com.aistudio.lifetrackhub.domain.CorrelationEngine
import com.aistudio.lifetrackhub.domain.DateUtils
import com.aistudio.lifetrackhub.domain.UserAppData
import com.aistudio.lifetrackhub.ui.components.EmptyStatePanel
import com.aistudio.lifetrackhub.ui.components.SectionCard
import com.aistudio.lifetrackhub.ui.components.SectionHeader
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun InsightsScreen(
    data: UserAppData,
    pomodoroSessions: List<PomodoroSessionEntity>,
    onOpenCheckin: (String) -> Unit
) {
    val tabLabels = remember { listOf("7 days", "30 days", "All") }
    var selectedTab by rememberSaveable { mutableIntStateOf(0) }
    val today = DateUtils.todayString()

    val cutoffDate = remember(selectedTab, today) {
        when (selectedTab) {
            0 -> DateUtils.offsetDateString(-6)
            1 -> DateUtils.offsetDateString(-29)
            else -> "0000-00-00"
        }
    }

    val activeMetrics = remember(data.dailyMetrics, cutoffDate) {
        data.dailyMetrics
            .filter { it.active && it.date >= cutoffDate }
            .sortedByDescending { it.date }
    }
    val chartMetrics = remember(activeMetrics) {
        activeMetrics.sortedBy { it.date }.takeLast(14)
    }
    val correlations = remember(activeMetrics) {
        CorrelationEngine.analyzeLifeMetricCorrelations(activeMetrics)
    }

    val avgSleep = activeMetrics.mapNotNull { it.sleepHours }.takeIf { it.isNotEmpty() }?.average()
    val avgMood = activeMetrics.mapNotNull { it.moodLevel?.toDouble() }.takeIf { it.isNotEmpty() }?.average()
    val avgFocus = activeMetrics.mapNotNull { it.focusHours }.takeIf { it.isNotEmpty() }?.average()

    val activeTasks = remember(data.tasks) { data.tasks.filter { it.active } }
    val completedInRange = activeTasks.count {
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

    val colorScheme = MaterialTheme.colorScheme

    Column(
        modifier = Modifier
            .fillMaxSize()
            .testTag("insights_screen")
    ) {
        PrimaryTabRow(selectedTabIndex = selectedTab) {
            tabLabels.forEachIndexed { index, label ->
                Tab(
                    selected = selectedTab == index,
                    onClick = { selectedTab = index },
                    text = { Text(label, maxLines = 1) },
                    modifier = Modifier.testTag("insights_tab_${index}")
                )
            }
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(top = 16.dp, bottom = 96.dp)
        ) {
            // Single clearly labelled summary card
            item {
                Box(modifier = Modifier.padding(horizontal = 16.dp)) {
                    SectionCard {
                        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            Text(
                                text = "Summary",
                                style = MaterialTheme.typography.titleSmall,
                                color = colorScheme.onSurfaceVariant
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(16.dp)
                            ) {
                                SummaryFigure(
                                    label = "Avg sleep",
                                    value = avgSleep?.let { String.format(Locale.US, "%.1fh", it) } ?: "—",
                                    modifier = Modifier.weight(1f)
                                )
                                SummaryFigure(
                                    label = "Avg mood",
                                    value = avgMood?.let { String.format(Locale.US, "%.1f/5", it) } ?: "—",
                                    modifier = Modifier.weight(1f)
                                )
                                SummaryFigure(
                                    label = "Tasks done",
                                    value = "$completedInRange",
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            HorizontalDivider(color = colorScheme.outlineVariant.copy(alpha = 0.6f))
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "Task completion",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = colorScheme.onSurface
                                    )
                                    Text(
                                        text = "$completionRate%",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = colorScheme.primary
                                    )
                                }
                                LinearProgressIndicator(
                                    progress = { (completionRate / 100f).coerceIn(0f, 1f) },
                                    color = colorScheme.primary,
                                    trackColor = colorScheme.surfaceContainerHighest,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(6.dp)
                                        .clip(RoundedCornerShape(999.dp))
                                )
                                Text(
                                    text = buildString {
                                        append("${workSessionsInRange.size} focus sessions · ${totalFocusMinutes}m")
                                        append(" · ${activeMetrics.size} check-ins")
                                        avgFocus?.let {
                                            append(String.format(Locale.US, " · %.1fh focus/day", it))
                                        }
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }

            // Sleep and mood trend chart
            if (chartMetrics.size >= 2) {
                item {
                    Spacer(Modifier.height(16.dp))
                    SectionHeader(title = "Sleep and mood trend")
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(16.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            TrendLegendItem(colorScheme.primary.copy(alpha = 0.45f), "Sleep (0–12h)", isDot = false)
                            TrendLegendItem(colorScheme.tertiary, "Mood (1–5)", isDot = true)
                        }
                        val outlineColor = colorScheme.outlineVariant
                        val barColor = colorScheme.primary.copy(alpha = 0.35f)
                        val lineColor = colorScheme.tertiary
                        Canvas(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(132.dp)
                        ) {
                            val w = size.width
                            val h = size.height
                            val count = chartMetrics.size
                            val slotW = w / count
                            val barW = (slotW * 0.45f).coerceAtMost(32f)

                            for (step in 1..3) {
                                val y = h * (step / 4f)
                                drawLine(outlineColor, Offset(0f, y), Offset(w, y), strokeWidth = 1f)
                            }

                            chartMetrics.forEachIndexed { idx, m ->
                                val sleepVal = (m.sleepHours ?: 0.0).coerceIn(0.0, 12.0).toFloat()
                                val barH = (sleepVal / 12f) * h
                                val x = idx * slotW + (slotW - barW) / 2f
                                drawRoundRect(
                                    color = barColor,
                                    topLeft = Offset(x, h - barH),
                                    size = Size(barW, barH),
                                    cornerRadius = CornerRadius(8f, 8f)
                                )
                            }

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
                                drawCircle(color = lineColor, radius = 6f, center = Offset(cx, cy))
                            }
                            if (started) {
                                drawPath(
                                    path = linePath,
                                    color = lineColor,
                                    style = Stroke(width = 4f, cap = StrokeCap.Round)
                                )
                            }
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = DateUtils.formatShortDate(chartMetrics.first().date),
                                style = MaterialTheme.typography.labelSmall,
                                color = colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = DateUtils.formatShortDate(chartMetrics.last().date),
                                style = MaterialTheme.typography.labelSmall,
                                color = colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    HorizontalDivider(
                        color = colorScheme.outlineVariant.copy(alpha = 0.5f),
                        modifier = Modifier.padding(horizontal = 16.dp)
                    )
                }
            }

            // Statistical correlations
            item {
                Spacer(Modifier.height(16.dp))
                SectionHeader(title = "Correlations")
            }

            if (correlations.isEmpty()) {
                item {
                    EmptyStatePanel(
                        icon = Icons.Outlined.Insights,
                        title = "Not enough data yet",
                        description = "Log at least 3 days of check-ins to calculate correlations from your records.",
                        actionLabel = "Log check-in",
                        onAction = { onOpenCheckin(today) }
                    )
                }
            } else {
                items(correlations, key = { "${it.metricA}-${it.metricB}" }) { corr ->
                    ListItem(
                        headlineContent = {
                            Text(
                                text = "${corr.metricA} × ${corr.metricB}",
                                style = MaterialTheme.typography.bodyLarge
                            )
                        },
                        supportingContent = {
                            Column(
                                verticalArrangement = Arrangement.spacedBy(4.dp),
                                modifier = Modifier.padding(top = 4.dp)
                            ) {
                                Text(
                                    text = corr.insightText,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = colorScheme.onSurfaceVariant
                                )
                                Text(
                                    text = "${corr.relationship} · n = ${corr.sampleSize} days · ${corr.confidence} confidence",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = colorScheme.primary
                                )
                            }
                        },
                        trailingContent = {
                            Surface(
                                shape = RoundedCornerShape(999.dp),
                                color = colorScheme.secondaryContainer
                            ) {
                                Text(
                                    text = "r = ${if (corr.coefficient > 0) "+" else ""}${corr.coefficient}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = colorScheme.onSecondaryContainer,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                )
                            }
                        },
                        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                        modifier = Modifier.fillMaxWidth()
                    )
                    HorizontalDivider(
                        color = colorScheme.outlineVariant.copy(alpha = 0.5f),
                        modifier = Modifier.padding(horizontal = 16.dp)
                    )
                }
            }

            // Recent check-ins
            if (activeMetrics.isNotEmpty()) {
                item {
                    Spacer(Modifier.height(16.dp))
                    SectionHeader(title = "Recent check-ins")
                }
                items(activeMetrics.take(10), key = { it.date }) { m ->
                    ListItem(
                        headlineContent = {
                            Text(
                                text = DateUtils.formatShortDate(m.date),
                                style = MaterialTheme.typography.bodyLarge
                            )
                        },
                        supportingContent = {
                            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(
                                    text = "Sleep ${m.sleepHours ?: "-"}h · Mood ${m.moodLevel ?: "-"}/5 · Energy ${m.energyLevel ?: "-"}/5 · Stress ${m.stressLevel ?: "-"}/5",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = colorScheme.onSurfaceVariant
                                )
                                Text(
                                    text = buildString {
                                        append("Water ${m.waterLitres ?: "-"}L · Focus ${m.focusHours ?: "-"}h")
                                        m.stepsCount?.let { append(" · $it steps") }
                                        if (m.workoutDone == true) append(" · Workout")
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = colorScheme.onSurfaceVariant
                                )
                                if (m.journalNotes.isNotBlank()) {
                                    Text(
                                        text = m.journalNotes,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = colorScheme.onSurface,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.padding(top = 2.dp)
                                    )
                                }
                            }
                        },
                        trailingContent = {
                            Icon(
                                imageVector = Icons.Outlined.Edit,
                                contentDescription = "Edit check-in",
                                modifier = Modifier.size(18.dp),
                                tint = colorScheme.onSurfaceVariant
                            )
                        },
                        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onOpenCheckin(m.date) }
                            .testTag("checkin_row_${m.date}")
                    )
                    HorizontalDivider(
                        color = colorScheme.outlineVariant.copy(alpha = 0.5f),
                        modifier = Modifier.padding(horizontal = 16.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun SummaryFigure(
    label: String,
    value: String,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            text = value,
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun TrendLegendItem(
    color: Color,
    label: String,
    isDot: Boolean
) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(8.dp)
                .clip(if (isDot) CircleShape else RoundedCornerShape(2.dp))
                .background(color)
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}
