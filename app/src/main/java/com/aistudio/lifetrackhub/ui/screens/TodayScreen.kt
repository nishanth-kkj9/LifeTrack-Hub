package com.aistudio.lifetrackhub.ui.screens

import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.outlined.AccountBalanceWallet
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Insights
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import com.aistudio.lifetrackhub.domain.DateUtils
import com.aistudio.lifetrackhub.domain.FinanceEngine
import com.aistudio.lifetrackhub.domain.HabitScoringEngine
import com.aistudio.lifetrackhub.domain.TaskItem
import com.aistudio.lifetrackhub.domain.UserAppData
import com.aistudio.lifetrackhub.ui.components.EmptyStatePanel
import com.aistudio.lifetrackhub.ui.components.GroupedListRow
import com.aistudio.lifetrackhub.ui.components.SectionHeader
import com.aistudio.lifetrackhub.ui.components.TaskListRow

@Composable
fun TodayScreen(
    data: UserAppData,
    userName: String?,
    use24Hour: Boolean,
    onToggleTask: (String) -> Unit,
    onToggleStar: (String) -> Unit,
    onOpenTask: (TaskItem) -> Unit,
    onToggleHabit: (String) -> Unit,
    onNavigate: (String) -> Unit,
    onLoadSample: () -> Unit
) {
    val today = DateUtils.todayString()

    val openTasks = remember(data.tasks, today) {
        val active = data.tasks.filter { it.active && !it.completed }
        fun rank(t: TaskItem): Int = when {
            DateUtils.isTaskOverdue(t) -> 0
            t.dueDate == today -> 1
            t.priority == "urgent" -> 2
            t.starred -> 3
            else -> 4
        }
        active.sortedWith(
            compareBy<TaskItem>(
                { rank(it) },
                { it.dueDate.ifBlank { "9999-99-99" } }
            )
        )
    }

    val activeHabits = remember(data.habits) { data.habits.filter { it.active } }
    val monthSummary = remember(data.transactions, today) {
        FinanceEngine.summarizeMonth(data.transactions, DateUtils.monthKey(today), today)
    }
    val budgetStatus = FinanceEngine.budgetStatus(monthSummary.expense, data.budget.monthlyBudget)
    val todayMetric = remember(data.dailyMetrics, today) {
        data.dailyMetrics.firstOrNull { it.active && it.date == today }
    }

    val firstName = userName?.trim()?.substringBefore(" ").orEmpty()
    val greeting = if (firstName.isNotBlank()) {
        "${DateUtils.greetingForCurrentHour()}, $firstName"
    } else {
        DateUtils.greetingForCurrentHour()
    }
    val isEmptyAll = data.tasks.none { it.active } && activeHabits.isEmpty() && data.transactions.none { it.active }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("today_screen"),
        contentPadding = PaddingValues(top = 8.dp, bottom = 96.dp)
    ) {
        // 1. Date and short greeting as plain text
        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = DateUtils.formatTodayFullHeader(),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = greeting,
                    style = MaterialTheme.typography.headlineSmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
        }

        if (isEmptyAll) {
            item {
                EmptyStatePanel(
                    icon = Icons.Outlined.CheckCircle,
                    title = "Nothing planned yet",
                    description = "Tap + to add your first task, or load sample data to explore.",
                    actionLabel = "Load sample data",
                    onAction = onLoadSample
                )
            }
        } else {
            // 2. Tasks: overdue and due today first, maximum 5, then "View all"
            item {
                Spacer(Modifier.height(8.dp))
                SectionHeader(title = "Tasks")
            }
            if (openTasks.isEmpty()) {
                item {
                    GroupedListRow(index = 0, count = 1) {
                        ListItem(
                            headlineContent = {
                                Text(
                                    text = "All caught up",
                                    style = MaterialTheme.typography.bodyLarge,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            },
                            supportingContent = {
                                Text(
                                    text = "No open tasks remaining.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            },
                            colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onNavigate("tasks") }
                        )
                    }
                }
            } else {
                val visibleTasks = openTasks.take(5)
                itemsIndexed(visibleTasks, key = { _, it -> "task_${it.id}" }) { index, task ->
                    GroupedListRow(index = index, count = visibleTasks.size) {
                        TaskListRow(
                            task = task,
                            use24Hour = use24Hour,
                            onToggleComplete = { onToggleTask(task.id) },
                            onToggleStar = { onToggleStar(task.id) },
                            onClick = { onOpenTask(task) }
                        )
                    }
                }
            }
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp),
                    horizontalArrangement = Arrangement.Start
                ) {
                    TextButton(
                        onClick = { onNavigate("tasks") },
                        modifier = Modifier.testTag("today_view_all_tasks_button")
                    ) {
                        Text("View all")
                    }
                }
            }

            // 3. Habits: one tap to check in
            if (activeHabits.isNotEmpty()) {
                item {
                    Spacer(Modifier.height(8.dp))
                    SectionHeader(
                        title = "Habits",
                        actionLabel = "View all",
                        onAction = { onNavigate("habits") }
                    )
                }
                itemsIndexed(activeHabits, key = { _, it -> "habit_${it.id}" }) { index, habit ->
                    val done = habit.completedDates.contains(today)
                    val analysis = remember(habit, today) { HabitScoringEngine.analyze(habit, today) }
                    GroupedListRow(index = index, count = activeHabits.size) {
                        ListItem(
                            headlineContent = {
                                Text(
                                    text = habit.name,
                                    style = MaterialTheme.typography.bodyLarge,
                                    textDecoration = if (done) TextDecoration.LineThrough else TextDecoration.None,
                                    color = if (done) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface
                                )
                            },
                            supportingContent = {
                                Text(
                                    text = "${analysis.currentStreak} day streak",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            },
                            leadingContent = {
                                Icon(
                                    imageVector = if (done) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked,
                                    contentDescription = if (done) "Completed ${habit.name}" else "Complete ${habit.name}",
                                    tint = if (done) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            },
                            colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onToggleHabit(habit.id) }
                                .testTag("today_habit_row_${habit.id}")
                        )
                    }
                }
            }

            // 4. Money: one row showing this month's spending against budget
            item {
                Spacer(Modifier.height(12.dp))
                SectionHeader(title = "Money")
                val hasBudget = data.budget.monthlyBudget > 0.0
                val moneyHeadline = if (hasBudget) {
                    "${DateUtils.formatCurrencyInr(monthSummary.expense)} of ${DateUtils.formatCurrencyInr(data.budget.monthlyBudget)}"
                } else {
                    "${DateUtils.formatCurrencyInr(monthSummary.expense)} spent this month"
                }
                GroupedListRow(index = 0, count = 1) {
                    ListItem(
                        headlineContent = {
                            Text(
                                text = moneyHeadline,
                                style = MaterialTheme.typography.bodyLarge,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        },
                        supportingContent = {
                            Column(
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.padding(top = 4.dp)
                            ) {
                                if (hasBudget) {
                                    LinearProgressIndicator(
                                        progress = { (budgetStatus.percent / 100f).coerceIn(0f, 1f) },
                                        color = if (budgetStatus.over) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
                                        trackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(4.dp)
                                            .clip(RoundedCornerShape(999.dp))
                                    )
                                    Text(
                                        text = if (budgetStatus.over) {
                                            "Over budget by ${DateUtils.formatCurrencyInr(monthSummary.expense - data.budget.monthlyBudget)}"
                                        } else {
                                            "${budgetStatus.percent}% of monthly budget"
                                        },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = if (budgetStatus.over) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                } else {
                                    Text(
                                        text = "Tap to set a monthly budget",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        },
                        leadingContent = {
                            Icon(
                                imageVector = Icons.Outlined.AccountBalanceWallet,
                                contentDescription = null,
                                tint = if (budgetStatus.over) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        },
                        trailingContent = {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        },
                        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onNavigate("finances") }
                            .testTag("today_money_row")
                    )
                }
            }

            // 5. Daily check-in: one row
            item {
                Spacer(Modifier.height(12.dp))
                SectionHeader(title = "Daily check-in")
                GroupedListRow(index = 0, count = 1) {
                    ListItem(
                        headlineContent = {
                            Text(
                                text = if (todayMetric == null) "Log today's check-in" else "Check-in saved",
                                style = MaterialTheme.typography.bodyLarge,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        },
                        supportingContent = {
                            Text(
                                text = if (todayMetric == null) {
                                    "Sleep, mood, energy, water, and focus"
                                } else {
                                    "Sleep ${todayMetric.sleepHours ?: "-"}h · Mood ${todayMetric.moodLevel ?: "-"}/5 · Energy ${todayMetric.energyLevel ?: "-"}/5"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        },
                        leadingContent = {
                            Icon(
                                imageVector = Icons.Outlined.Insights,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        },
                        trailingContent = {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        },
                        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onNavigate("insights") }
                            .testTag("today_checkin_row")
                    )
                }
            }
        }
    }
}
