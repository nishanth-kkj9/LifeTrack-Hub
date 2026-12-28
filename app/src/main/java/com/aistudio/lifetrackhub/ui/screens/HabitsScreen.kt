package com.aistudio.lifetrackhub.ui.screens

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.LocalFireDepartment
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.aistudio.lifetrackhub.domain.DateUtils
import com.aistudio.lifetrackhub.domain.HabitItem
import com.aistudio.lifetrackhub.domain.HabitScoringEngine
import com.aistudio.lifetrackhub.ui.components.EmptyStatePanel
import com.aistudio.lifetrackhub.ui.components.habitCategoryIcon
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HabitsScreen(
    habits: List<HabitItem>,
    onAddHabitClick: () -> Unit,
    onOpenHabit: (HabitItem) -> Unit,
    onToggleHabitDate: (String, String) -> Unit,
    onDeleteHabit: (String) -> Unit
) {
    val today = remember { LocalDate.now() }
    val todayStr = today.format(DateTimeFormatter.ISO_LOCAL_DATE)
    val last7Days = remember(todayStr) {
        (6L downTo 0L).map { offset -> today.minusDays(offset) }
    }
    val activeHabits = remember(habits) { habits.filter { it.active } }
    val doneCount = activeHabits.count { it.completedDates.contains(todayStr) }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("habits_screen"),
        contentPadding = PaddingValues(top = 8.dp, bottom = 96.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        if (activeHabits.isNotEmpty()) {
            item(key = "habits_summary") {
                Text(
                    text = "$doneCount of ${activeHabits.size} completed today",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 4.dp)
                )
            }
        }

        if (activeHabits.isEmpty()) {
            item(key = "habits_empty") {
                EmptyStatePanel(
                    icon = Icons.Outlined.LocalFireDepartment,
                    title = "No habits yet",
                    description = "Tap + to add a daily habit and track your streaks.",
                    actionLabel = "Add habit",
                    onAction = onAddHabitClick
                )
            }
        } else {
            items(activeHabits, key = { it.id }) { habit ->
                HabitCardItem(
                    habit = habit,
                    todayStr = todayStr,
                    last7Days = last7Days,
                    modifier = Modifier.animateItem(),
                    onOpen = { onOpenHabit(habit) },
                    onToggleDate = { dateStr ->
                        if (dateStr <= todayStr) {
                            onToggleHabitDate(habit.id, dateStr)
                        }
                    },
                    onDelete = { onDeleteHabit(habit.id) }
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun HabitCardItem(
    habit: HabitItem,
    todayStr: String,
    last7Days: List<LocalDate>,
    modifier: Modifier = Modifier,
    onOpen: () -> Unit,
    onToggleDate: (String) -> Unit,
    onDelete: () -> Unit
) {
    val analysis = remember(habit, todayStr) { HabitScoringEngine.analyze(habit, todayStr) }
    val status = remember(habit, todayStr) { HabitScoringEngine.todayStatus(habit, todayStr) }
    val doneToday = status == "COMPLETED"
    val paused = analysis.isOnVacationToday
    val isRest = !doneToday && status == "REST"

    val dismissState = rememberSwipeToDismissBoxState()
    LaunchedEffect(dismissState.currentValue) {
        if (dismissState.currentValue == SwipeToDismissBoxValue.EndToStart) {
            onDelete()
            dismissState.snapTo(SwipeToDismissBoxValue.Settled)
        }
    }

    val colorScheme = MaterialTheme.colorScheme
    val todayBg by animateColorAsState(
        targetValue = if (doneToday) colorScheme.primary else colorScheme.surfaceContainerHigh,
        label = "habitTodayBg"
    )
    val todayFg by animateColorAsState(
        targetValue = if (doneToday) colorScheme.onPrimary else colorScheme.onSurfaceVariant,
        label = "habitTodayFg"
    )
    val todayCorner by animateDpAsState(
        targetValue = if (doneToday) 14.dp else 24.dp,
        label = "habitTodayCorner"
    )

    SwipeToDismissBox(
        state = dismissState,
        enableDismissFromStartToEnd = false,
        enableDismissFromEndToStart = true,
        modifier = modifier.padding(horizontal = 16.dp),
        backgroundContent = {
            if (dismissState.dismissDirection == SwipeToDismissBoxValue.EndToStart) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .clip(RoundedCornerShape(20.dp))
                        .background(colorScheme.errorContainer)
                        .padding(horizontal = 20.dp),
                    contentAlignment = Alignment.CenterEnd
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Delete,
                        contentDescription = "Delete habit",
                        tint = colorScheme.onErrorContainer
                    )
                }
            } else {
                Box(modifier = Modifier.fillMaxSize())
            }
        }
    ) {
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = colorScheme.surfaceContainerLow,
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(20.dp))
                .clickable(onClick = onOpen)
                .testTag("habit_row_${habit.id}")
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Surface(
                        modifier = Modifier.size(40.dp),
                        shape = RoundedCornerShape(12.dp),
                        color = if (doneToday) colorScheme.primaryContainer else colorScheme.surfaceContainerHigh
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = habitCategoryIcon(habit.name, habit.category),
                                contentDescription = null,
                                tint = if (doneToday) colorScheme.onPrimaryContainer else colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                    }

                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Text(
                            text = habit.name,
                            style = MaterialTheme.typography.titleMedium,
                            textDecoration = if (doneToday) TextDecoration.LineThrough else TextDecoration.None,
                            color = if (doneToday) colorScheme.onSurfaceVariant else colorScheme.onSurface,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = buildString {
                                append("${analysis.currentStreak} day streak")
                                when {
                                    paused -> append(" · Paused")
                                    isRest -> append(" · Rest day")
                                }
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    Surface(
                        shape = RoundedCornerShape(todayCorner),
                        color = todayBg,
                        border = if (doneToday) null else BorderStroke(1.5.dp, colorScheme.outlineVariant),
                        modifier = Modifier
                            .size(48.dp)
                            .clip(RoundedCornerShape(todayCorner))
                            .clickable(
                                role = Role.Checkbox,
                                onClick = { onToggleDate(todayStr) }
                            )
                            .semantics {
                                contentDescription = if (doneToday) {
                                    "Mark ${habit.name} incomplete for today"
                                } else {
                                    "Complete ${habit.name} for today"
                                }
                            }
                            .testTag("habit_toggle_button")
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Rounded.Check,
                                contentDescription = null,
                                tint = if (doneToday) todayFg else colorScheme.onSurfaceVariant.copy(alpha = 0.45f),
                                modifier = Modifier.size(24.dp)
                            )
                        }
                    }
                }

                // Last 7 days ending today (no future dates allowed)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    last7Days.forEach { dayDate ->
                        val dateStr = dayDate.format(DateTimeFormatter.ISO_LOCAL_DATE)
                        val isToday = dateStr == todayStr
                        val completed = habit.completedDates.contains(dateStr)
                        val onVacation = HabitScoringEngine.isDateInVacation(dateStr, habit.vacationPeriods)
                        val dayLetter = dayDate.dayOfWeek
                            .getDisplayName(TextStyle.NARROW, Locale.getDefault())
                        val dayLabel = DateUtils.formatShortDate(dateStr)

                        val pillBg = when {
                            completed -> colorScheme.primary
                            onVacation -> colorScheme.tertiaryContainer
                            else -> colorScheme.surfaceContainerHigh
                        }
                        val pillFg = when {
                            completed -> colorScheme.onPrimary
                            onVacation -> colorScheme.onTertiaryContainer
                            isToday -> colorScheme.primary
                            else -> colorScheme.onSurfaceVariant
                        }

                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                            modifier = Modifier
                                .weight(1f)
                                .minimumInteractiveComponentSize()
                                .clip(RoundedCornerShape(12.dp))
                                .clickable(
                                    role = Role.Checkbox,
                                    onClick = { onToggleDate(dateStr) }
                                )
                                .padding(vertical = 4.dp)
                                .semantics {
                                    contentDescription = buildString {
                                        append(dayLabel)
                                        if (isToday) append(" (today)")
                                        append(": ")
                                        append(
                                            when {
                                                completed -> "completed, tap to undo"
                                                onVacation -> "paused, tap to mark done"
                                                else -> "not done, tap to mark done"
                                            }
                                        )
                                    }
                                }
                                .testTag("habit_day_${habit.id}_$dateStr")
                        ) {
                            Text(
                                text = dayLetter,
                                style = MaterialTheme.typography.labelSmall,
                                color = if (isToday) colorScheme.primary else colorScheme.onSurfaceVariant,
                                fontWeight = if (isToday) FontWeight.Bold else FontWeight.Normal,
                                maxLines = 1
                            )
                            Surface(
                                modifier = Modifier.size(30.dp),
                                shape = if (completed) RoundedCornerShape(10.dp) else CircleShape,
                                color = pillBg,
                                border = if (isToday && !completed) {
                                    BorderStroke(1.5.dp, colorScheme.primary)
                                } else {
                                    null
                                }
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    if (completed) {
                                        Icon(
                                            imageVector = Icons.Rounded.Check,
                                            contentDescription = null,
                                            tint = pillFg,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    } else {
                                        Text(
                                            text = dayDate.dayOfMonth.toString(),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = pillFg,
                                            fontWeight = if (isToday) FontWeight.SemiBold else FontWeight.Normal,
                                            maxLines = 1
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
