package com.aistudio.lifetrackhub.ui.screens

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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.outlined.AccountBalanceWallet
import androidx.compose.material.icons.outlined.CalendarToday
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.aistudio.lifetrackhub.domain.DateUtils
import com.aistudio.lifetrackhub.domain.TaskItem
import com.aistudio.lifetrackhub.domain.UserAppData
import com.aistudio.lifetrackhub.ui.components.EmptyStatePanel
import com.aistudio.lifetrackhub.ui.components.SectionHeader
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth

@Composable
fun CalendarScreen(
    data: UserAppData,
    weekStartsOnMonday: Boolean,
    use24Hour: Boolean,
    onOpenTask: (TaskItem) -> Unit,
    onNavigate: (String) -> Unit
) {
    val today = remember { LocalDate.now() }
    val currentMonthKey = remember(today) { YearMonth.from(today).toString() }
    var displayMonthKey by rememberSaveable { mutableStateOf(currentMonthKey) }
    var selectedDate by rememberSaveable { mutableStateOf(today.toString()) }

    val displayMonth = remember(displayMonthKey) {
        runCatching { YearMonth.parse(displayMonthKey) }.getOrElse { YearMonth.from(today) }
    }

    val dayHeaders = remember(weekStartsOnMonday) {
        if (weekStartsOnMonday) {
            listOf("Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun")
        } else {
            listOf("Sun", "Mon", "Tue", "Wed", "Thu", "Fri", "Sat")
        }
    }

    val firstOfMonth = displayMonth.atDay(1)
    val leadingBlanks = if (weekStartsOnMonday) {
        firstOfMonth.dayOfWeek.value - 1
    } else {
        if (firstOfMonth.dayOfWeek == DayOfWeek.SUNDAY) 0 else firstOfMonth.dayOfWeek.value
    }
    val daysInMonth = displayMonth.lengthOfMonth()
    val rows = (leadingBlanks + daysInMonth + 6) / 7

    val tasksByDate = remember(data.tasks) {
        data.tasks.filter { it.active && it.dueDate.isNotBlank() }.groupBy { it.dueDate }
    }
    val txsByDate = remember(data.transactions) {
        data.transactions.filter { it.active }.groupBy { it.date }
    }
    val habitDates = remember(data.habits) {
        data.habits
            .filter { it.active }
            .flatMap { it.completedDates }
            .toSet()
    }

    val selTasks = remember(tasksByDate, selectedDate) {
        tasksByDate[selectedDate].orEmpty()
    }
    val selTxs = remember(txsByDate, selectedDate) {
        txsByDate[selectedDate].orEmpty()
    }
    val selHabits = remember(data.habits, selectedDate) {
        data.habits.filter { it.active && it.completedDates.contains(selectedDate) }
    }

    val colorScheme = MaterialTheme.colorScheme
    val todayStr = today.toString()
    val selectedLabel = if (selectedDate == todayStr) {
        "Today · ${DateUtils.formatShortDate(selectedDate)}"
    } else {
        DateUtils.formatShortDate(selectedDate)
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("calendar_screen"),
        contentPadding = PaddingValues(bottom = 32.dp)
    ) {
        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 4.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = { displayMonthKey = displayMonth.minusMonths(1).toString() },
                        modifier = Modifier.testTag("calendar_prev_month")
                    ) {
                        Icon(
                            Icons.AutoMirrored.Rounded.KeyboardArrowLeft,
                            contentDescription = "Previous month"
                        )
                    }
                    Text(
                        text = DateUtils.formatMonthLabel(displayMonthKey),
                        style = MaterialTheme.typography.titleMedium,
                        color = colorScheme.onSurface,
                        modifier = Modifier.weight(1f),
                        textAlign = TextAlign.Center
                    )
                    if (displayMonthKey != currentMonthKey || selectedDate != todayStr) {
                        TextButton(
                            onClick = {
                                displayMonthKey = currentMonthKey
                                selectedDate = todayStr
                            },
                            modifier = Modifier.testTag("calendar_today_button")
                        ) {
                            Text("Today")
                        }
                    }
                    IconButton(
                        onClick = { displayMonthKey = displayMonth.plusMonths(1).toString() },
                        modifier = Modifier.testTag("calendar_next_month")
                    ) {
                        Icon(
                            Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                            contentDescription = "Next month"
                        )
                    }
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp)
                ) {
                    dayHeaders.forEach { d ->
                        Text(
                            text = d,
                            style = MaterialTheme.typography.labelSmall,
                            color = colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    for (r in 0 until rows) {
                        Row(modifier = Modifier.fillMaxWidth()) {
                            for (c in 0 until 7) {
                                val dayNum = r * 7 + c - leadingBlanks + 1
                                if (dayNum in 1..daysInMonth) {
                                    val dateStr = displayMonth.atDay(dayNum).toString()
                                    val isSelected = dateStr == selectedDate
                                    val isToday = dateStr == todayStr
                                    val hasTask = !tasksByDate[dateStr].isNullOrEmpty()
                                    val hasHabit = habitDates.contains(dateStr)
                                    val hasTx = !txsByDate[dateStr].isNullOrEmpty()

                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .heightIn(min = 48.dp)
                                            .clip(CircleShape)
                                            .background(
                                                when {
                                                    isSelected -> colorScheme.primary
                                                    isToday -> colorScheme.primaryContainer
                                                    else -> Color.Transparent
                                                }
                                            )
                                            .clickable { selectedDate = dateStr }
                                            .testTag("calendar_day_$dateStr"),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Column(
                                            horizontalAlignment = Alignment.CenterHorizontally,
                                            verticalArrangement = Arrangement.spacedBy(4.dp)
                                        ) {
                                            Text(
                                                text = "$dayNum",
                                                style = MaterialTheme.typography.bodyMedium,
                                                color = when {
                                                    isSelected -> colorScheme.onPrimary
                                                    isToday -> colorScheme.onPrimaryContainer
                                                    else -> colorScheme.onSurface
                                                },
                                                maxLines = 1
                                            )
                                            Row(
                                                modifier = Modifier.height(4.dp),
                                                horizontalArrangement = Arrangement.spacedBy(3.dp),
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                if (hasTask) {
                                                    Box(
                                                        Modifier
                                                            .size(4.dp)
                                                            .clip(CircleShape)
                                                            .background(
                                                                if (isSelected) colorScheme.onPrimary else colorScheme.primary
                                                            )
                                                    )
                                                }
                                                if (hasHabit) {
                                                    Box(
                                                        Modifier
                                                            .size(4.dp)
                                                            .clip(CircleShape)
                                                            .background(
                                                                if (isSelected) colorScheme.onPrimary else colorScheme.tertiary
                                                            )
                                                    )
                                                }
                                                if (hasTx) {
                                                    Box(
                                                        Modifier
                                                            .size(4.dp)
                                                            .clip(CircleShape)
                                                            .background(
                                                                if (isSelected) colorScheme.onPrimary else colorScheme.secondary
                                                            )
                                                    )
                                                }
                                            }
                                        }
                                    }
                                } else {
                                    Spacer(
                                        modifier = Modifier
                                            .weight(1f)
                                            .heightIn(min = 48.dp)
                                    )
                                }
                            }
                        }
                    }
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 4.dp, bottom = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterHorizontally),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    LegendDot(colorScheme.primary, "Tasks")
                    LegendDot(colorScheme.tertiary, "Habits")
                    LegendDot(colorScheme.secondary, "Money")
                }
            }
            HorizontalDivider(color = colorScheme.outlineVariant.copy(alpha = 0.6f))
        }

        item {
            Spacer(Modifier.height(12.dp))
            SectionHeader(title = selectedLabel)
        }

        if (selTasks.isEmpty() && selTxs.isEmpty() && selHabits.isEmpty()) {
            item {
                EmptyStatePanel(
                    icon = Icons.Outlined.CalendarToday,
                    title = "Nothing scheduled",
                    description = "No tasks, habits, or transactions recorded on this day."
                )
            }
        } else {
            if (selTasks.isNotEmpty()) {
                item {
                    SectionHeader(title = "Tasks (${selTasks.size})")
                }
                items(selTasks, key = { "cal_task_${it.id}" }) { task ->
                    ListItem(
                        headlineContent = {
                            Text(
                                text = task.title,
                                style = MaterialTheme.typography.bodyLarge,
                                textDecoration = if (task.completed) TextDecoration.LineThrough else TextDecoration.None,
                                color = if (task.completed) colorScheme.onSurfaceVariant else colorScheme.onSurface,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        },
                        supportingContent = task.dueTime?.takeIf { it.isNotBlank() }?.let { t ->
                            {
                                Text(
                                    text = DateUtils.formatAppTime(t, use24Hour),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = colorScheme.onSurfaceVariant
                                )
                            }
                        },
                        leadingContent = {
                            Icon(
                                imageVector = if (task.completed) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked,
                                contentDescription = if (task.completed) "Completed" else "Open",
                                tint = if (task.completed) colorScheme.primary else colorScheme.onSurfaceVariant
                            )
                        },
                        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onOpenTask(task) }
                    )
                    HorizontalDivider(
                        color = colorScheme.outlineVariant.copy(alpha = 0.5f),
                        modifier = Modifier.padding(start = 56.dp, end = 16.dp)
                    )
                }
            }

            if (selHabits.isNotEmpty()) {
                item {
                    Spacer(Modifier.height(8.dp))
                    SectionHeader(
                        title = "Habits (${selHabits.size})",
                        actionLabel = "View all",
                        onAction = { onNavigate("habits") }
                    )
                }
                items(selHabits, key = { "cal_habit_${it.id}" }) { habit ->
                    ListItem(
                        headlineContent = {
                            Text(
                                text = habit.name,
                                style = MaterialTheme.typography.bodyLarge,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        },
                        leadingContent = {
                            Icon(
                                imageVector = Icons.Rounded.CheckCircle,
                                contentDescription = "Completed",
                                tint = colorScheme.tertiary
                            )
                        },
                        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onNavigate("habits") }
                    )
                    HorizontalDivider(
                        color = colorScheme.outlineVariant.copy(alpha = 0.5f),
                        modifier = Modifier.padding(start = 56.dp, end = 16.dp)
                    )
                }
            }

            if (selTxs.isNotEmpty()) {
                item {
                    Spacer(Modifier.height(8.dp))
                    SectionHeader(
                        title = "Transactions (${selTxs.size})",
                        actionLabel = "View all",
                        onAction = { onNavigate("finances") }
                    )
                }
                items(selTxs, key = { "cal_tx_${it.id}" }) { tx ->
                    val isIncome = tx.type == "income"
                    ListItem(
                        headlineContent = {
                            Text(
                                text = tx.title,
                                style = MaterialTheme.typography.bodyLarge,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        },
                        supportingContent = {
                            Text(
                                text = tx.category,
                                style = MaterialTheme.typography.bodySmall,
                                color = colorScheme.onSurfaceVariant
                            )
                        },
                        leadingContent = {
                            Icon(
                                imageVector = Icons.Outlined.AccountBalanceWallet,
                                contentDescription = null,
                                tint = colorScheme.secondary
                            )
                        },
                        trailingContent = {
                            Text(
                                text = "${if (isIncome) "+" else "-"}${DateUtils.formatCurrencyInr(tx.amount)}",
                                style = MaterialTheme.typography.bodyMedium,
                                color = if (isIncome) colorScheme.primary else colorScheme.onSurface
                            )
                        },
                        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onNavigate("finances") }
                    )
                    HorizontalDivider(
                        color = colorScheme.outlineVariant.copy(alpha = 0.5f),
                        modifier = Modifier.padding(start = 56.dp, end = 16.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun LegendDot(color: Color, label: String) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Box(
            Modifier
                .size(6.dp)
                .clip(CircleShape)
                .background(color)
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}
