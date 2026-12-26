package com.aistudio.lifetrackhub.ui.screens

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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import com.aistudio.lifetrackhub.domain.DateUtils
import com.aistudio.lifetrackhub.domain.TaskItem
import com.aistudio.lifetrackhub.domain.UserAppData
import com.aistudio.lifetrackhub.ui.components.SectionCard
import com.aistudio.lifetrackhub.ui.theme.Emerald500
import com.aistudio.lifetrackhub.ui.theme.Indigo600
import com.aistudio.lifetrackhub.ui.theme.Rose600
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
    var displayMonth by remember { mutableStateOf(YearMonth.from(today)) }
    var selectedDate by remember { mutableStateOf(today.toString()) }

    val dayHeaders = if (weekStartsOnMonday) {
        listOf("Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun")
    } else {
        listOf("Sun", "Mon", "Tue", "Wed", "Thu", "Fri", "Sat")
    }

    val firstOfMonth = displayMonth.atDay(1)
    val leadingBlanks = if (weekStartsOnMonday) {
        firstOfMonth.dayOfWeek.value - 1
    } else {
        if (firstOfMonth.dayOfWeek == DayOfWeek.SUNDAY) 0 else firstOfMonth.dayOfWeek.value
    }
    val daysInMonth = displayMonth.lengthOfMonth()
    val totalCells = ((leadingBlanks + daysInMonth + 6) / 7) * 7

    val tasksByDate = remember(data.tasks) { data.tasks.filter { it.active }.groupBy { it.dueDate } }
    val txsByDate = remember(data.transactions) { data.transactions.filter { it.active }.groupBy { it.date } }

    val selTasks = tasksByDate[selectedDate].orEmpty()
    val selTxs = txsByDate[selectedDate].orEmpty()
    val selHabits = data.habits.filter { it.active && it.completedDates.contains(selectedDate) }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("calendar_screen"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            SectionCard {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(onClick = { displayMonth = displayMonth.minusMonths(1) }) {
                            Icon(Icons.AutoMirrored.Rounded.KeyboardArrowLeft, contentDescription = "Previous month")
                        }
                        Text(
                            text = DateUtils.formatMonthLabel(displayMonth.toString()),
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold
                        )
                        IconButton(onClick = { displayMonth = displayMonth.plusMonths(1) }) {
                            Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, contentDescription = "Next month")
                        }
                    }

                    Row(modifier = Modifier.fillMaxWidth()) {
                        dayHeaders.forEach { d ->
                            Text(
                                text = d,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }

                    val rows = totalCells / 7
                    for (r in 0 until rows) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            for (c in 0 until 7) {
                                val cellIndex = r * 7 + c
                                val dayNum = cellIndex - leadingBlanks + 1
                                if (dayNum in 1..daysInMonth) {
                                    val dateStr = displayMonth.atDay(dayNum).toString()
                                    val isSelected = dateStr == selectedDate
                                    val isToday = dateStr == today.toString()
                                    val hasTask = !tasksByDate[dateStr].isNullOrEmpty()
                                    val hasTx = !txsByDate[dateStr].isNullOrEmpty()
                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .aspectRatio(1f)
                                            .clip(RoundedCornerShape(12.dp))
                                            .background(
                                                when {
                                                    isSelected -> MaterialTheme.colorScheme.primary
                                                    isToday -> MaterialTheme.colorScheme.primaryContainer
                                                    else -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f)
                                                }
                                            )
                                            .clickable { selectedDate = dateStr },
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                            Text(
                                                text = "$dayNum",
                                                style = MaterialTheme.typography.bodyMedium,
                                                fontWeight = if (isSelected || isToday) FontWeight.Bold else FontWeight.Normal,
                                                color = if (isSelected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface
                                            )
                                            Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                                                if (hasTask) Box(Modifier.size(4.dp).clip(CircleShape).background(if (isSelected) MaterialTheme.colorScheme.onPrimary else Indigo600))
                                                if (hasTx) Box(Modifier.size(4.dp).clip(CircleShape).background(if (isSelected) MaterialTheme.colorScheme.onPrimary else Emerald500))
                                            }
                                        }
                                    }
                                } else {
                                    Spacer(Modifier.weight(1f))
                                }
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(14.dp, Alignment.CenterHorizontally),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        LegendDot(Indigo600, "Task")
                        LegendDot(Emerald500, "Transaction")
                    }
                }
            }
        }

        item {
            Text(
                text = "Agenda · ${DateUtils.formatShortDate(selectedDate)}",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
        }

        if (selTasks.isEmpty() && selTxs.isEmpty() && selHabits.isEmpty()) {
            item {
                SectionCard {
                    Text(
                        "No tasks, habits, or transactions recorded on this date.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        } else {
            if (selTasks.isNotEmpty()) {
                item {
                    SectionCard {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text("Tasks (${selTasks.size})", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = Indigo600)
                            selTasks.forEach { t ->
                                Text(
                                    text = "${if (t.completed) "✓" else "•"} ${t.title}${t.dueTime?.let { " · ${DateUtils.formatAppTime(it, use24Hour)}" }.orEmpty()}",
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(10.dp))
                                        .clickable { onOpenTask(t) }
                                        .padding(vertical = 8.dp, horizontal = 6.dp)
                                )
                            }
                        }
                    }
                }
            }
            if (selHabits.isNotEmpty()) {
                item {
                    SectionCard(modifier = Modifier.clickable { onNavigate("habits") }) {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text("Completed Habits (${selHabits.size})", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = Emerald500)
                            selHabits.forEach { h -> Text("✓ ${h.name}") }
                        }
                    }
                }
            }
            if (selTxs.isNotEmpty()) {
                item {
                    SectionCard(modifier = Modifier.clickable { onNavigate("finances") }) {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text("Transactions (${selTxs.size})", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                            selTxs.forEach { tx ->
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text(tx.title, modifier = Modifier.weight(1f))
                                    Text(
                                        "${if (tx.type == "income") "+" else "-"}${DateUtils.formatCurrencyInr(tx.amount)}",
                                        color = if (tx.type == "income") Emerald500 else Rose600,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        item { Spacer(Modifier.height(72.dp)) }
    }
}

@Composable
private fun LegendDot(color: androidx.compose.ui.graphics.Color, label: String) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
        Box(Modifier.size(7.dp).clip(CircleShape).background(color))
        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
