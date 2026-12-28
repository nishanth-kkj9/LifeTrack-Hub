package com.aistudio.lifetrackhub.ui.screens

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.outlined.AccountBalanceWallet
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Insights
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.aistudio.lifetrackhub.domain.DateUtils
import com.aistudio.lifetrackhub.domain.FinanceEngine
import com.aistudio.lifetrackhub.domain.HabitItem
import com.aistudio.lifetrackhub.domain.HabitScoringEngine
import com.aistudio.lifetrackhub.domain.TaskItem
import com.aistudio.lifetrackhub.domain.UserAppData
import com.aistudio.lifetrackhub.ui.components.EmptyStatePanel
import com.aistudio.lifetrackhub.ui.components.GroupedListRow
import com.aistudio.lifetrackhub.ui.components.SectionHeader
import com.aistudio.lifetrackhub.ui.components.TaskListRow
import com.aistudio.lifetrackhub.ui.components.habitCategoryIcon
import java.time.YearMonth

@Composable
fun TodayScreen(
    data: UserAppData,
    userName: String?,
    use24Hour: Boolean,
    trailingActions: @Composable RowScope.() -> Unit,
    onToggleTask: (String) -> Unit,
    onToggleStar: (String) -> Unit,
    onOpenTask: (TaskItem) -> Unit,
    onToggleHabit: (String) -> Unit,
    onNavigate: (String) -> Unit,
    onLoadSample: () -> Unit
) {
    val today = DateUtils.todayString()
    val activeTasks = remember(data.tasks) { data.tasks.filter { it.active } }
    val activeHabits = remember(data.habits) { data.habits.filter { it.active } }

    // Summary stats: tasks done, habits done, spent today
    val taskSummary = remember(activeTasks, today) {
        val pool = activeTasks.filter {
            it.dueDate == today ||
                DateUtils.isTaskOverdue(it) ||
                (it.completed && it.completedAt != null && DateUtils.epochToLocalDateString(it.completedAt) == today)
        }
        val effective = pool.ifEmpty { activeTasks }
        effective.count { it.completed } to effective.size
    }
    val habitsDone = remember(activeHabits, today) {
        activeHabits.count { it.completedDates.contains(today) }
    }
    val spentToday = remember(data.transactions, today) {
        data.transactions
            .filter { it.active && it.type == "expense" && it.date == today && it.amount.isFinite() }
            .sumOf { it.amount }
    }

    // "Up next": overdue and today's open tasks, maximum 3
    val upNextTasks = remember(activeTasks, today) {
        fun priorityWeight(p: String): Int = when (p) {
            "urgent" -> 0
            "high" -> 1
            "medium" -> 2
            else -> 3
        }
        activeTasks
            .filter { !it.completed && (DateUtils.isTaskOverdue(it) || it.dueDate == today) }
            .sortedWith(
                compareBy<TaskItem>(
                    { if (DateUtils.isTaskOverdue(it)) 0 else 1 },
                    { it.dueDate.ifBlank { "9999-99-99" } },
                    { it.dueTime.orEmpty().ifBlank { "99:99" } },
                    { priorityWeight(it.priority) }
                )
            )
            .take(3)
    }

    val monthSummary = remember(data.transactions, today) {
        FinanceEngine.summarizeMonth(data.transactions, DateUtils.monthKey(today), today)
    }
    val budgetStatus = FinanceEngine.budgetStatus(monthSummary.expense, data.budget.monthlyBudget)
    val dailyBudgetPace = remember(data.budget.monthlyBudget) {
        val daysInMonth = YearMonth.now().lengthOfMonth().coerceAtLeast(1)
        if (data.budget.monthlyBudget > 0.0) data.budget.monthlyBudget / daysInMonth else 0.0
    }
    val todayMetric = remember(data.dailyMetrics, today) {
        data.dailyMetrics.firstOrNull { it.active && it.date == today }
    }

    val firstName = userName?.trim()?.substringBefore(" ").orEmpty()
    val greeting = if (firstName.isNotBlank()) {
        "${DateUtils.greetingForCurrentHour()}, $firstName"
    } else {
        DateUtils.greetingForCurrentHour()
    }
    val isEmptyAll = activeTasks.isEmpty() && activeHabits.isEmpty() && data.transactions.none { it.active }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Top))
            .testTag("today_screen"),
        contentPadding = PaddingValues(top = 8.dp, bottom = 96.dp)
    ) {
        // 1. Date (small), greeting (large), search icon
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 16.dp, end = 4.dp, top = 8.dp, bottom = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Text(
                        text = DateUtils.formatTodayFullHeader(),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = greeting,
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    content = trailingActions
                )
            }
        }

        if (isEmptyAll) {
            item {
                EmptyStatePanel(
                    icon = Icons.Outlined.CheckCircle,
                    title = "Nothing planned yet",
                    description = "Tap Add to create your first task, or load sample data to explore.",
                    actionLabel = "Load sample data",
                    onAction = onLoadSample
                )
            }
        } else {
            // 2. One summary container: tasks done, habits done, spent today
            item {
                val tasksProgress = if (taskSummary.second > 0) {
                    taskSummary.first.toFloat() / taskSummary.second
                } else 0f
                val habitsProgress = if (activeHabits.isNotEmpty()) {
                    habitsDone.toFloat() / activeHabits.size
                } else 0f
                val spentProgress = when {
                    dailyBudgetPace > 0.0 -> (spentToday / dailyBudgetPace).toFloat().coerceIn(0f, 1f)
                    spentToday > 0.0 -> 1f
                    else -> 0f
                }
                val spentOverPace = dailyBudgetPace > 0.0 && spentToday > dailyBudgetPace

                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp)
                        .testTag("today_summary_card"),
                    shape = RoundedCornerShape(20.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 14.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        SummaryProgressItem(
                            value = "${taskSummary.first}/${taskSummary.second}",
                            label = "Tasks",
                            progress = tasksProgress,
                            color = MaterialTheme.colorScheme.primary,
                            onClick = { onNavigate("tasks") },
                            modifier = Modifier.weight(1f)
                        )
                        SummaryProgressItem(
                            value = "$habitsDone/${activeHabits.size}",
                            label = "Habits",
                            progress = habitsProgress,
                            color = MaterialTheme.colorScheme.primary,
                            onClick = { onNavigate("habits") },
                            modifier = Modifier.weight(1f)
                        )
                        SummaryProgressItem(
                            value = DateUtils.formatCurrencyInr(spentToday),
                            label = "Spent today",
                            progress = spentProgress,
                            color = if (spentOverPace) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.tertiary,
                            onClick = { onNavigate("finances") },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }

            // 3. "Up next": overdue and today's open tasks, maximum 3, with "View all"
            item {
                Spacer(Modifier.height(12.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 16.dp, end = 8.dp, top = 8.dp, bottom = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Up next",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                    TextButton(
                        onClick = { onNavigate("tasks") },
                        modifier = Modifier.testTag("today_view_all_tasks_button")
                    ) {
                        Text("View all")
                    }
                }
            }
            if (upNextTasks.isEmpty()) {
                item {
                    GroupedListRow(index = 0, count = 1) {
                        ListItem(
                            headlineContent = {
                                Text(
                                    text = "Nothing due today",
                                    style = MaterialTheme.typography.bodyLarge,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            },
                            supportingContent = {
                                Text(
                                    text = "Overdue and today's tasks will appear here.",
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
                itemsIndexed(upNextTasks, key = { _, it -> "task_${it.id}" }) { index, task ->
                    GroupedListRow(
                        index = index,
                        count = upNextTasks.size,
                        modifier = Modifier.animateItem()
                    ) {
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

            // 4. "Habits": a row of round toggle buttons (icon, short name, streak). Done = filled, rounded square, tick.
            if (activeHabits.isNotEmpty()) {
                item {
                    Spacer(Modifier.height(12.dp))
                    SectionHeader(
                        title = "Habits",
                        actionLabel = "View all",
                        onAction = { onNavigate("habits") }
                    )
                }
                item {
                    LazyRow(
                        modifier = Modifier.fillMaxWidth(),
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        itemsIndexed(activeHabits, key = { _, it -> "habit_${it.id}" }) { _, habit ->
                            val done = habit.completedDates.contains(today)
                            val analysis = remember(habit, today) { HabitScoringEngine.analyze(habit, today) }
                            TodayHabitToggle(
                                habit = habit,
                                done = done,
                                streak = analysis.currentStreak,
                                onToggle = { onToggleHabit(habit.id) }
                            )
                        }
                    }
                }
            }

            // 5. Money row (left this month + progress) and Daily check-in row
            item {
                Spacer(Modifier.height(12.dp))
                SectionHeader(title = "Money")
                val hasBudget = data.budget.monthlyBudget > 0.0
                val moneyHeadline = when {
                    hasBudget && budgetStatus.over -> "${DateUtils.formatCurrencyInr(-budgetStatus.remaining)} over budget"
                    hasBudget -> "${DateUtils.formatCurrencyInr(budgetStatus.remaining)} left this month"
                    else -> "${DateUtils.formatCurrencyInr(monthSummary.expense)} spent this month"
                }
                GroupedListRow(index = 0, count = 1) {
                    ListItem(
                        headlineContent = {
                            Text(
                                text = moneyHeadline,
                                style = MaterialTheme.typography.bodyLarge,
                                color = if (hasBudget && budgetStatus.over) {
                                    MaterialTheme.colorScheme.error
                                } else {
                                    MaterialTheme.colorScheme.onSurface
                                }
                            )
                        },
                        supportingContent = {
                            Column(
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.padding(top = 6.dp)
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
                                        text = "${DateUtils.formatCurrencyInr(monthSummary.expense)} of ${DateUtils.formatCurrencyInr(data.budget.monthlyBudget)} · ${budgetStatus.percent}%",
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
                                tint = if (hasBudget && budgetStatus.over) {
                                    MaterialTheme.colorScheme.error
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                }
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

@Composable
private fun SummaryProgressItem(
    value: String,
    label: String,
    progress: Float,
    color: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 4.dp, vertical = 6.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Text(
            text = value,
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        LinearProgressIndicator(
            progress = { progress.coerceIn(0f, 1f) },
            color = color,
            trackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
            modifier = Modifier
                .fillMaxWidth()
                .height(4.dp)
                .clip(RoundedCornerShape(999.dp))
        )
    }
}

@Composable
private fun TodayHabitToggle(
    habit: HabitItem,
    done: Boolean,
    streak: Int,
    onToggle: () -> Unit
) {
    val colorScheme = MaterialTheme.colorScheme
    val corner by animateDpAsState(targetValue = if (done) 16.dp else 28.dp, label = "habitCorner")
    val bgColor by animateColorAsState(
        targetValue = if (done) colorScheme.primary else colorScheme.surfaceContainerLow,
        label = "habitBg"
    )
    val iconTint by animateColorAsState(
        targetValue = if (done) colorScheme.onPrimary else colorScheme.onSurfaceVariant,
        label = "habitTint"
    )
    val stateDesc = "${habit.name}, $streak day streak, ${if (done) "completed. Double tap to undo" else "not completed. Double tap to complete"}"

    Column(
        modifier = Modifier
            .widthIn(min = 68.dp, max = 80.dp)
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onToggle)
            .padding(vertical = 4.dp)
            .semantics(mergeDescendants = true) { contentDescription = stateDesc }
            .testTag("today_habit_row_${habit.id}"),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Surface(
            modifier = Modifier.size(56.dp),
            shape = RoundedCornerShape(corner),
            color = bgColor,
            border = if (done) null else BorderStroke(1.dp, colorScheme.outlineVariant)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = if (done) Icons.Rounded.Check else habitCategoryIcon(habit.name, habit.category),
                    contentDescription = null,
                    tint = iconTint,
                    modifier = Modifier.size(24.dp)
                )
            }
        }
        Text(
            text = habit.name.trim(),
            style = MaterialTheme.typography.labelMedium,
            color = if (done) colorScheme.onSurfaceVariant else colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center,
            modifier = Modifier.width(72.dp)
        )
        Text(
            text = "${streak}d",
            style = MaterialTheme.typography.labelSmall,
            color = if (done) colorScheme.primary else colorScheme.onSurfaceVariant,
            maxLines = 1
        )
    }
}
