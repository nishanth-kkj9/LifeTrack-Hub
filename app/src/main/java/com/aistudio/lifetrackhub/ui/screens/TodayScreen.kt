package com.aistudio.lifetrackhub.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.outlined.AccountBalanceWallet
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Insights
import androidx.compose.material.icons.outlined.LocalFireDepartment
import androidx.compose.material.icons.outlined.Timer
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.aistudio.lifetrackhub.R
import com.aistudio.lifetrackhub.domain.DateUtils
import com.aistudio.lifetrackhub.domain.FinanceEngine
import com.aistudio.lifetrackhub.domain.HabitScoringEngine
import com.aistudio.lifetrackhub.domain.TaskItem
import com.aistudio.lifetrackhub.domain.UserAppData
import com.aistudio.lifetrackhub.ui.components.EmptyStatePanel
import com.aistudio.lifetrackhub.ui.components.MetricStatTile
import com.aistudio.lifetrackhub.ui.components.QuickAddTaskBar
import com.aistudio.lifetrackhub.ui.components.SectionCard
import com.aistudio.lifetrackhub.ui.components.TaskRowCard
import com.aistudio.lifetrackhub.ui.theme.Amber500
import com.aistudio.lifetrackhub.ui.theme.Emerald600
import com.aistudio.lifetrackhub.ui.theme.Indigo600
import com.aistudio.lifetrackhub.ui.theme.Rose600
import com.aistudio.lifetrackhub.ui.theme.Slate900

@Composable
fun TodayScreen(
    data: UserAppData,
    userName: String?,
    use24Hour: Boolean,
    pomodoroMinutesToday: Int,
    onAddTask: (TaskItem) -> Unit,
    onOpenNewTaskDialog: () -> Unit,
    onOpenPomodoro: () -> Unit,
    onToggleTask: (String) -> Unit,
    onToggleStar: (String) -> Unit,
    onOpenTask: (TaskItem) -> Unit,
    onStartFocus: (TaskItem) -> Unit,
    onToggleHabit: (String) -> Unit,
    onNavigate: (String) -> Unit,
    onLoadSample: () -> Unit
) {
    val today = DateUtils.todayString()
    val inPreview = LocalInspectionMode.current

    val orderedTasks = remember(data.tasks, today) {
        val active = data.tasks.filter { it.active }
        fun rank(t: TaskItem): Int = when {
            t.completed -> 5
            DateUtils.isTaskOverdue(t) -> 0
            t.priority == "urgent" -> 1
            t.dueDate == today -> 2
            t.starred -> 3
            else -> 4
        }
        active.sortedWith(compareBy<TaskItem>({ rank(it) }, { it.dueDate.ifBlank { "9999-99-99" } }))
    }

    val pendingCount = orderedTasks.count { !it.completed }
    val doneTodayCount = orderedTasks.count { it.completed && it.completedAt?.let { ms -> DateUtils.epochToLocalDateString(ms) == today } == true }
    val activeHabits = remember(data.habits) { data.habits.filter { it.active } }
    val habitsDoneToday = activeHabits.count { it.completedDates.contains(today) }

    val monthSummary = remember(data.transactions) {
        FinanceEngine.summarizeMonth(data.transactions, DateUtils.monthKey(today), today)
    }
    val budgetStatus = FinanceEngine.budgetStatus(monthSummary.expense, data.budget.monthlyBudget)
    val todayMetric = data.dailyMetrics.firstOrNull { it.active && it.date == today }

    val firstName = userName?.trim()?.substringBefore(" ").orEmpty().ifBlank { "there" }
    val isEmptyAll = orderedTasks.isEmpty() && activeHabits.isEmpty() && data.transactions.none { it.active }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("today_screen"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(16f / 7.2f)
                    .clip(RoundedCornerShape(24.dp))
            ) {
                if (inPreview) {
                    Image(
                        painter = painterResource(R.drawable.img_today_hero),
                        contentDescription = "Today overview banner",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    AsyncImage(
                        model = R.drawable.img_today_hero,
                        contentDescription = "Today overview banner",
                        contentScale = ContentScale.Crop,
                        placeholder = painterResource(R.drawable.img_today_hero),
                        error = painterResource(R.drawable.img_today_hero),
                        modifier = Modifier.fillMaxSize()
                    )
                }
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.horizontalGradient(
                                listOf(Slate900.copy(alpha = 0.88f), Slate900.copy(alpha = 0.40f))
                            )
                        )
                        .padding(20.dp),
                    contentAlignment = Alignment.BottomStart
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(5.dp), modifier = Modifier.fillMaxWidth()) {
                        Text(
                            text = DateUtils.formatTodayFullHeader(),
                            style = MaterialTheme.typography.labelMedium,
                            color = Color.White.copy(alpha = 0.85f)
                        )
                        Text(
                            text = "${DateUtils.greetingForCurrentHour()}, $firstName",
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.Bold,
                            color = Color.White
                        )
                        val totalTodayUnits = (doneTodayCount + habitsDoneToday)
                        val targetTodayUnits = (orderedTasks.count { !it.completed && it.dueDate == today } + doneTodayCount + activeHabits.size)
                        val dailyProgress = if (targetTodayUnits > 0) (totalTodayUnits.toFloat() / targetTodayUnits).coerceIn(0f, 1f) else 0f
                        Text(
                            text = "$pendingCount open · $habitsDoneToday/${activeHabits.size} habits · ${pomodoroMinutesToday}m focus today",
                            style = MaterialTheme.typography.bodySmall,
                            color = Color.White.copy(alpha = 0.9f)
                        )
                        if (targetTodayUnits > 0) {
                            LinearProgressIndicator(
                                progress = { dailyProgress },
                                color = Emerald600,
                                trackColor = Color.White.copy(alpha = 0.25f),
                                modifier = Modifier
                                    .fillMaxWidth(0.75f)
                                    .height(6.dp)
                                    .clip(RoundedCornerShape(999.dp))
                            )
                        }
                    }
                }
            }
        }

        item {
            QuickAddTaskBar(onAddParsed = onAddTask)
        }

        // Quick Action Shortcuts
        item {
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                AssistChip(
                    onClick = onOpenNewTaskDialog,
                    label = { Text("New Task") },
                    leadingIcon = { Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp)) },
                    modifier = Modifier.testTag("today_quick_new_task")
                )
                AssistChip(
                    onClick = onOpenPomodoro,
                    label = { Text("Focus (${pomodoroMinutesToday}m)") },
                    leadingIcon = { Icon(Icons.Outlined.Timer, contentDescription = null, modifier = Modifier.size(18.dp)) },
                    modifier = Modifier.testTag("today_quick_focus")
                )
                AssistChip(
                    onClick = { onNavigate("finances") },
                    label = { Text("Finances") },
                    leadingIcon = { Icon(Icons.Outlined.AccountBalanceWallet, contentDescription = null, modifier = Modifier.size(18.dp)) }
                )
                AssistChip(
                    onClick = { onNavigate("calendar") },
                    label = { Text("Calendar") },
                    leadingIcon = { Icon(Icons.Outlined.CalendarMonth, contentDescription = null, modifier = Modifier.size(18.dp)) }
                )
                AssistChip(
                    onClick = { onNavigate("insights") },
                    label = { Text("Check-in") },
                    leadingIcon = { Icon(Icons.Outlined.Insights, contentDescription = null, modifier = Modifier.size(18.dp)) }
                )
            }
        }

        if (isEmptyAll) {
            item {
                EmptyStatePanel(
                    icon = Icons.Outlined.CheckCircle,
                    title = "Welcome to LifeTrack Hub",
                    description = "Start adding tasks above, or load sample data to explore every view immediately.",
                    actionLabel = "Load Sample Data",
                    onAction = onLoadSample
                )
            }
        }

        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                MetricStatTile(
                    label = "Tasks",
                    value = "$pendingCount open",
                    subtitle = "$doneTodayCount done today",
                    icon = Icons.Outlined.CheckCircle,
                    tint = Indigo600,
                    modifier = Modifier.weight(1f),
                    onClick = { onNavigate("tasks") }
                )
                MetricStatTile(
                    label = "Habits",
                    value = "$habitsDoneToday/${activeHabits.size}",
                    subtitle = "Checked today",
                    icon = Icons.Outlined.LocalFireDepartment,
                    tint = Amber500,
                    modifier = Modifier.weight(1f),
                    onClick = { onNavigate("habits") }
                )
            }
        }

        item {
            MetricStatTile(
                label = "Month Spend",
                value = DateUtils.formatCurrencyInr(monthSummary.expense),
                subtitle = if (data.budget.monthlyBudget > 0) "${budgetStatus.percent}% of budget" else "Set a budget",
                icon = Icons.Outlined.AccountBalanceWallet,
                tint = if (budgetStatus.over) Rose600 else Emerald600,
                modifier = Modifier.fillMaxWidth(),
                onClick = { onNavigate("finances") }
            )
        }

        // Priority Task Queue
        if (orderedTasks.isNotEmpty()) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Priority Queue", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    TextButton(onClick = { onNavigate("tasks") }) {
                        Text("View all")
                        Spacer(Modifier.width(4.dp))
                        Icon(Icons.AutoMirrored.Rounded.ArrowForward, contentDescription = null, modifier = Modifier.size(16.dp))
                    }
                }
            }
            items(orderedTasks.take(5), key = { it.id }) { task ->
                TaskRowCard(
                    task = task,
                    use24Hour = use24Hour,
                    onToggleComplete = { onToggleTask(task.id) },
                    onToggleStar = { onToggleStar(task.id) },
                    onClick = { onOpenTask(task) },
                    onFocus = { onStartFocus(task) }
                )
            }
        }

        // Today Habits Quick Check-in
        if (activeHabits.isNotEmpty()) {
            item {
                SectionCard {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Today's Habits", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            TextButton(onClick = { onNavigate("habits") }) { Text("Manage") }
                        }
                        activeHabits.take(4).forEach { habit ->
                            val done = habit.completedDates.contains(today)
                            val analysis = HabitScoringEngine.analyze(habit, today)
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable { onToggleHabit(habit.id) }
                                    .padding(vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                IconButton(onClick = { onToggleHabit(habit.id) }) {
                                    Icon(
                                        if (done) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked,
                                        contentDescription = "Toggle ${habit.name}",
                                        tint = if (done) Emerald600 else MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(habit.name, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                                    Text(
                                        "${analysis.currentStreak}d streak · ${analysis.strengthScore}% strength",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // Budget snapshot bar
        if (data.budget.monthlyBudget > 0) {
            item {
                SectionCard {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text("Monthly Budget", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                            Text(
                                "${DateUtils.formatCurrencyInr(monthSummary.expense)} / ${DateUtils.formatCurrencyInr(data.budget.monthlyBudget)}",
                                style = MaterialTheme.typography.labelMedium,
                                color = if (budgetStatus.over) Rose600 else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        LinearProgressIndicator(
                            progress = { (budgetStatus.percent / 100f).coerceIn(0f, 1f) },
                            color = when {
                                budgetStatus.over -> Rose600
                                budgetStatus.percent >= 70 -> Amber500
                                else -> Emerald600
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(8.dp)
                                .clip(RoundedCornerShape(999.dp))
                        )
                    }
                }
            }
        }

        // Daily check-in summary pill
        item {
            SectionCard {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onNavigate("insights") },
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            if (todayMetric == null) "Log your daily check-in" else "Today's Check-in Saved",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            if (todayMetric == null) "Track sleep, mood, energy, water & focus hours."
                            else "Sleep: ${todayMetric.sleepHours ?: "-"}h · Mood: ${todayMetric.moodLevel ?: "-"}/5 · Energy: ${todayMetric.energyLevel ?: "-"}/5",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Icon(Icons.AutoMirrored.Rounded.ArrowForward, contentDescription = "Open Insights")
                }
            }
        }

        item { Spacer(Modifier.height(72.dp)) }
    }
}
