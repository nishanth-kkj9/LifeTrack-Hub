package com.aistudio.lifetrackhub.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Autorenew
import androidx.compose.material.icons.outlined.Bedtime
import androidx.compose.material.icons.outlined.CardGiftcard
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Code
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.DirectionsBus
import androidx.compose.material.icons.outlined.DirectionsRun
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.FitnessCenter
import androidx.compose.material.icons.outlined.Flight
import androidx.compose.material.icons.outlined.Gavel
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Laptop
import androidx.compose.material.icons.outlined.LocalFireDepartment
import androidx.compose.material.icons.outlined.MenuBook
import androidx.compose.material.icons.outlined.Movie
import androidx.compose.material.icons.outlined.Payments
import androidx.compose.material.icons.outlined.ReceiptLong
import androidx.compose.material.icons.outlined.Restaurant
import androidx.compose.material.icons.outlined.Savings
import androidx.compose.material.icons.outlined.School
import androidx.compose.material.icons.outlined.SelfImprovement
import androidx.compose.material.icons.outlined.ShoppingBag
import androidx.compose.material.icons.outlined.ShoppingCart
import androidx.compose.material.icons.outlined.Timer
import androidx.compose.material.icons.outlined.TrendingUp
import androidx.compose.material.icons.outlined.WaterDrop
import androidx.compose.material.icons.outlined.Wifi
import androidx.compose.material.icons.outlined.WorkOutline
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material.icons.rounded.Replay
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarBorder
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.aistudio.lifetrackhub.data.local.PomodoroSessionEntity
import com.aistudio.lifetrackhub.domain.DateUtils
import com.aistudio.lifetrackhub.domain.NaturalLanguageTaskParser
import com.aistudio.lifetrackhub.domain.TaskItem
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun SectionHeader(
    title: String,
    modifier: Modifier = Modifier,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(
                start = 16.dp,
                end = if (actionLabel != null && onAction != null) 8.dp else 16.dp,
                top = 8.dp,
                bottom = 4.dp
            ),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.primary
        )
        if (actionLabel != null && onAction != null) {
            TextButton(onClick = onAction) {
                Text(actionLabel)
            }
        }
    }
}

/**
 * Maps a habit's name and category to an expressive Material icon.
 */
fun habitCategoryIcon(name: String, category: String): ImageVector {
    val n = name.lowercase(Locale.ROOT)
    val c = category.lowercase(Locale.ROOT)
    return when {
        "water" in n || "hydrat" in n || "drink" in n -> Icons.Outlined.WaterDrop
        "sleep" in n || "bed" in n || "rest" in n -> Icons.Outlined.Bedtime
        "run" in n || "walk" in n || "jog" in n || "step" in n || "cardio" in n -> Icons.Outlined.DirectionsRun
        "gym" in n || "workout" in n || "exercise" in n || "lift" in n || "pushup" in n || "fitness" in n -> Icons.Outlined.FitnessCenter
        "meditat" in n || "mind" in n || "breath" in n || "yoga" in n || "journal" in n -> Icons.Outlined.SelfImprovement
        "read" in n || "book" in n || "study" in n || "learn" in n || "revise" in n || "review" in n -> Icons.Outlined.MenuBook
        "code" in n || "dsa" in n || "leetcode" in n || "program" in n || "practice" in n -> Icons.Outlined.Code
        "save" in n || "budget" in n || "expense" in n || "spend" in n || "money" in n -> Icons.Outlined.Savings
        "health" in c || "fitness" in c -> Icons.Outlined.FitnessCenter
        "study" in c || "learning" in c || "education" in c -> Icons.Outlined.MenuBook
        "finance" in c || "money" in c -> Icons.Outlined.Savings
        "mind" in c || "wellness" in c -> Icons.Outlined.SelfImprovement
        "work" in c || "code" in c || "project" in c -> Icons.Outlined.Code
        else -> Icons.Outlined.LocalFireDepartment
    }
}

/**
 * Maps a transaction's category and type to an expressive Material icon.
 */
fun transactionCategoryIcon(category: String, type: String): ImageVector {
    val c = category.lowercase(Locale.ROOT)
    if (type == "income") {
        return when {
            "salary" in c || "wage" in c -> Icons.Outlined.WorkOutline
            "freelance" in c || "gig" in c -> Icons.Outlined.Laptop
            "allowance" in c || "grant" in c -> Icons.Outlined.CardGiftcard
            "invest" in c || "saving" in c -> Icons.Outlined.TrendingUp
            else -> Icons.Outlined.Savings
        }
    }
    return when {
        "food" in c || "dining" in c -> Icons.Outlined.Restaurant
        "grocer" in c -> Icons.Outlined.ShoppingCart
        "housing" in c || "rent" in c -> Icons.Outlined.Home
        "tuition" in c || "education" in c -> Icons.Outlined.School
        "book" in c || "suppl" in c -> Icons.Outlined.MenuBook
        "transport" in c -> Icons.Outlined.DirectionsBus
        "travel" in c -> Icons.Outlined.Flight
        "bill" in c || "utilit" in c -> Icons.Outlined.ReceiptLong
        "mobile" in c || "internet" in c -> Icons.Outlined.Wifi
        "subscript" in c -> Icons.Outlined.Autorenew
        "entertain" in c -> Icons.Outlined.Movie
        "shop" in c -> Icons.Outlined.ShoppingBag
        "health" in c || "wellness" in c -> Icons.Outlined.FavoriteBorder
        "fee" in c || "fine" in c -> Icons.Outlined.Gavel
        else -> Icons.Outlined.Payments
    }
}

/**
 * Corner radii for a row at [index] in a grouped list of [count] items:
 * 20dp outer corners, 4dp inner corners.
 */
fun groupedListItemShape(index: Int, count: Int): RoundedCornerShape {
    val outer = 20.dp
    val inner = 4.dp
    return when {
        count <= 1 -> RoundedCornerShape(outer)
        index == 0 -> RoundedCornerShape(
            topStart = outer,
            topEnd = outer,
            bottomStart = inner,
            bottomEnd = inner
        )
        index == count - 1 -> RoundedCornerShape(
            topStart = inner,
            topEnd = inner,
            bottomStart = outer,
            bottomEnd = outer
        )
        else -> RoundedCornerShape(inner)
    }
}

/**
 * Single row inside a grouped list on `surfaceContainerLow` with 16dp side margin,
 * 20dp outer / 4dp inner corners, and a 2dp gap below non-final rows.
 */
@Composable
fun GroupedListRow(
    index: Int,
    count: Int,
    modifier: Modifier = Modifier,
    containerColor: Color = MaterialTheme.colorScheme.surfaceContainerLow,
    content: @Composable () -> Unit
) {
    val shape = groupedListItemShape(index, count)
    Column(modifier = modifier.fillMaxWidth()) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .clip(shape),
            shape = shape,
            color = containerColor
        ) {
            content()
        }
        if (index < count - 1) {
            Spacer(Modifier.height(2.dp))
        }
    }
}

/**
 * Static grouped list container for non-lazy sections.
 */
@Composable
fun GroupedList(
    items: List<@Composable () -> Unit>,
    modifier: Modifier = Modifier,
    containerColor: Color = MaterialTheme.colorScheme.surfaceContainerLow
) {
    Column(modifier = modifier.fillMaxWidth()) {
        items.forEachIndexed { index, itemContent ->
            GroupedListRow(
                index = index,
                count = items.size,
                containerColor = containerColor,
                content = itemContent
            )
        }
    }
}

@Composable
fun SectionCard(
    modifier: Modifier = Modifier,
    containerColor: Color = MaterialTheme.colorScheme.surfaceContainerLow,
    content: @Composable () -> Unit
) {
    Card(
        modifier = modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = containerColor),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
    ) {
        Box(modifier = Modifier.padding(16.dp)) {
            content()
        }
    }
}

@Composable
fun MetricStatTile(
    label: String,
    value: String,
    subtitle: String? = null,
    icon: ImageVector,
    tint: Color = MaterialTheme.colorScheme.primary,
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null
) {
    Surface(
        modifier = modifier
            .clip(MaterialTheme.shapes.large)
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier),
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surfaceContainerLow
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(32.dp)
                        .clip(CircleShape)
                        .background(tint.copy(alpha = 0.14f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(18.dp))
                }
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Text(
                text = value,
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (!subtitle.isNullOrBlank()) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
fun PriorityBadge(priority: String, modifier: Modifier = Modifier) {
    val (bg, fg, label) = when (priority.lowercase(Locale.ROOT)) {
        "urgent" -> Triple(MaterialTheme.colorScheme.errorContainer, MaterialTheme.colorScheme.onErrorContainer, "Urgent")
        "high" -> Triple(MaterialTheme.colorScheme.tertiaryContainer, MaterialTheme.colorScheme.onTertiaryContainer, "High")
        "low" -> Triple(MaterialTheme.colorScheme.secondaryContainer, MaterialTheme.colorScheme.onSecondaryContainer, "Low")
        else -> Triple(MaterialTheme.colorScheme.primaryContainer, MaterialTheme.colorScheme.onPrimaryContainer, "Medium")
    }
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(999.dp),
        color = bg
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = fg,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
        )
    }
}

@Composable
fun LoadingStateView(
    message: String = "Loading…",
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        CircularProgressIndicator()
        Text(
            text = message,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
fun ErrorStateView(
    message: String,
    modifier: Modifier = Modifier,
    title: String = "Something went wrong",
    retryLabel: String = "Try again",
    onRetry: (() -> Unit)? = null
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Box(
            modifier = Modifier
                .size(48.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.errorContainer),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Outlined.ErrorOutline,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onErrorContainer,
                modifier = Modifier.size(24.dp)
            )
        }
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.Center
        )
        Text(
            text = message,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
        if (onRetry != null) {
            Button(onClick = onRetry, modifier = Modifier.padding(top = 4.dp)) {
                Text(retryLabel)
            }
        }
    }
}

@Composable
fun EmptyStatePanel(
    icon: ImageVector,
    title: String,
    description: String,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 24.dp, vertical = 32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Box(
            modifier = Modifier
                .size(48.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.primaryContainer),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                modifier = Modifier.size(24.dp)
            )
        }
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.Center
        )
        Text(
            text = description,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
        if (actionLabel != null && onAction != null) {
            Button(onClick = onAction, modifier = Modifier.padding(top = 4.dp)) {
                Text(actionLabel)
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TaskListRow(
    task: TaskItem,
    use24Hour: Boolean,
    onToggleComplete: () -> Unit,
    onToggleStar: () -> Unit,
    onClick: () -> Unit,
    onFocus: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val overdue = DateUtils.isTaskOverdue(task)
    val priorityLower = task.priority.lowercase(Locale.ROOT)
    val priorityLabel = when (priorityLower) {
        "urgent" -> "Urgent"
        "high" -> "High"
        "low" -> "Low"
        else -> "Medium"
    }
    val priorityTint = when (priorityLower) {
        "urgent" -> MaterialTheme.colorScheme.error
        "high" -> MaterialTheme.colorScheme.tertiary
        "low" -> MaterialTheme.colorScheme.outline
        else -> MaterialTheme.colorScheme.onSurfaceVariant
    }
    val checkTint by animateColorAsState(
        if (task.completed) MaterialTheme.colorScheme.primary else priorityTint,
        label = "taskCheck"
    )
    val doneSubs = task.subtasks.count { it.completed }
    val priorityTextColor = if (task.completed) {
        MaterialTheme.colorScheme.onSurfaceVariant
    } else {
        when (priorityLower) {
            "urgent" -> MaterialTheme.colorScheme.error
            "high" -> MaterialTheme.colorScheme.tertiary
            else -> MaterialTheme.colorScheme.onSurfaceVariant
        }
    }

    ListItem(
        modifier = modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .testTag("task_item_card"),
        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
        leadingContent = {
            IconButton(onClick = onToggleComplete, modifier = Modifier.testTag("task_toggle_button")) {
                Icon(
                    imageVector = if (task.completed) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked,
                    contentDescription = if (task.completed) {
                        "Mark ${task.title} incomplete"
                    } else {
                        "Mark ${task.title} complete, $priorityLabel priority"
                    },
                    tint = checkTint
                )
            }
        },
        headlineContent = {
            Text(
                text = task.title,
                style = MaterialTheme.typography.bodyLarge,
                textDecoration = if (task.completed) TextDecoration.LineThrough else TextDecoration.None,
                color = if (task.completed) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        },
        supportingContent = {
            FlowRow(
                verticalArrangement = Arrangement.spacedBy(2.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.padding(top = 2.dp)
            ) {
                Text(
                    text = priorityLabel,
                    style = MaterialTheme.typography.bodySmall,
                    color = priorityTextColor
                )
                if (task.dueDate.isNotBlank()) {
                    Text(
                        text = "·",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = buildString {
                            append(
                                when (task.dueDate) {
                                    DateUtils.todayString() -> "Today"
                                    DateUtils.offsetDateString(1) -> "Tomorrow"
                                    else -> DateUtils.formatShortDate(task.dueDate)
                                }
                            )
                            if (!task.dueTime.isNullOrBlank()) {
                                append(" · ")
                                append(DateUtils.formatAppTime(task.dueTime, use24Hour))
                            }
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = if (overdue) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                if (task.subtasks.isNotEmpty()) {
                    Text(
                        text = "· $doneSubs/${task.subtasks.size}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        },
        trailingContent = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (onFocus != null && !task.completed) {
                    IconButton(onClick = onFocus) {
                        Icon(
                            Icons.Outlined.Timer,
                            contentDescription = "Start focus timer",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                IconButton(onClick = onToggleStar) {
                    Icon(
                        imageVector = if (task.starred) Icons.Rounded.Star else Icons.Rounded.StarBorder,
                        contentDescription = if (task.starred) "Unstar task" else "Star task",
                        tint = if (task.starred) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    )
}

@Composable
fun TaskRowCard(
    task: TaskItem,
    use24Hour: Boolean,
    onToggleComplete: () -> Unit,
    onToggleStar: () -> Unit,
    onClick: () -> Unit,
    onFocus: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier.fillMaxWidth()) {
        TaskListRow(
            task = task,
            use24Hour = use24Hour,
            onToggleComplete = onToggleComplete,
            onToggleStar = onToggleStar,
            onClick = onClick,
            onFocus = onFocus
        )
        HorizontalDivider(
            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f),
            modifier = Modifier.padding(start = 56.dp, end = 16.dp)
        )
    }
}

@Composable
fun QuickAddTaskBar(
    onAddParsed: (TaskItem) -> Unit,
    modifier: Modifier = Modifier
) {
    var input by remember { mutableStateOf("") }
    val preview = remember(input) {
        if (input.isNotBlank()) NaturalLanguageTaskParser.parse(input) else null
    }
    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedTextField(
                value = input,
                onValueChange = { input = it },
                placeholder = { Text("Quick add e.g. \"Pay rent tomorrow 5pm !high #finance 15m\"") },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .weight(1f)
                    .testTag("quick_add_input")
            )
            Surface(
                onClick = {
                    if (input.isNotBlank()) {
                        val p = NaturalLanguageTaskParser.parse(input)
                        onAddParsed(
                            TaskItem(
                                title = p.title,
                                category = p.category,
                                priority = p.priority,
                                dueDate = p.dueDate,
                                dueTime = p.dueTime,
                                estimatedMinutes = p.estimatedMinutes,
                                recurring = p.recurring,
                                tags = p.tags
                            )
                        )
                        input = ""
                    }
                },
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier
                    .size(52.dp)
                    .testTag("quick_add_button")
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(Icons.Rounded.Add, contentDescription = "Add task", tint = MaterialTheme.colorScheme.onPrimary)
                }
            }
        }
        if (preview != null) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.padding(horizontal = 4.dp)
            ) {
                PriorityBadge(preview.priority)
                Text(
                    text = "#${preview.category} · ${preview.dueDate}${preview.dueTime?.let { " $it" }.orEmpty()} · ${preview.estimatedMinutes}m",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
fun PomodoroFocusDialog(
    taskTitle: String,
    recentSessions: List<PomodoroSessionEntity>,
    onDismiss: () -> Unit,
    onCompleteSession: (mode: String, minutes: Int) -> Unit,
    onDeleteSession: (sessionId: String) -> Unit
) {
    var mode by remember { mutableStateOf("work") } // work, short_break, long_break
    var selectedMinutes by remember { mutableIntStateOf(25) }
    var remainingSeconds by remember { mutableIntStateOf(25 * 60) }
    var running by remember { mutableStateOf(false) }
    var completedCycles by remember { mutableIntStateOf(0) }
    val dateFmt = remember { SimpleDateFormat("MMM d, HH:mm", Locale.getDefault()) }

    fun switchMode(nextMode: String, minutes: Int) {
        running = false
        mode = nextMode
        selectedMinutes = minutes
        remainingSeconds = minutes * 60
    }

    LaunchedEffect(running) {
        while (running && remainingSeconds > 0) {
            delay(1_000L)
            remainingSeconds--
        }
        if (running && remainingSeconds == 0) {
            running = false
            onCompleteSession(mode, selectedMinutes)
            if (mode == "work") {
                completedCycles++
                if (completedCycles % 4 == 0) switchMode("long_break", 15) else switchMode("short_break", 5)
            } else {
                switchMode("work", 25)
            }
        }
    }

    val mins = remainingSeconds / 60
    val secs = remainingSeconds % 60
    val progress = if (selectedMinutes > 0) {
        1f - (remainingSeconds.toFloat() / (selectedMinutes * 60f))
    } else 0f

    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 6.dp
        ) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 16.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Pomodoro Timer", style = MaterialTheme.typography.titleLarge)
                            Text(
                                text = "Cycles completed this session: $completedCycles",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        IconButton(onClick = onDismiss) {
                            Icon(Icons.Outlined.Close, contentDescription = "Close timer")
                        }
                    }
                }
                item {
                    Text(
                        text = taskTitle,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                item {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        FilterChip(
                            selected = mode == "work",
                            onClick = { switchMode("work", 25) },
                            label = { Text("Focus") },
                            modifier = Modifier.testTag("pomodoro_mode_work")
                        )
                        FilterChip(
                            selected = mode == "short_break",
                            onClick = { switchMode("short_break", 5) },
                            label = { Text("Short Break") },
                            modifier = Modifier.testTag("pomodoro_mode_short_break")
                        )
                        FilterChip(
                            selected = mode == "long_break",
                            onClick = { switchMode("long_break", 15) },
                            label = { Text("Long Break") },
                            modifier = Modifier.testTag("pomodoro_mode_long_break")
                        )
                    }
                }
                item {
                    Box(contentAlignment = Alignment.Center, modifier = Modifier.size(164.dp)) {
                        CircularProgressIndicator(
                            progress = { progress.coerceIn(0f, 1f) },
                            modifier = Modifier.size(164.dp),
                            strokeWidth = 10.dp,
                            trackColor = MaterialTheme.colorScheme.surfaceVariant
                        )
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(
                                text = String.format(Locale.US, "%02d:%02d", mins, secs),
                                style = MaterialTheme.typography.headlineLarge
                            )
                            Text(
                                text = when (mode) {
                                    "short_break" -> "Short Break"
                                    "long_break" -> "Long Break"
                                    else -> "Focus"
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }
                if (mode == "work") {
                    item {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf(15, 25, 45).forEach { m ->
                                FilterChip(
                                    selected = selectedMinutes == m,
                                    onClick = {
                                        running = false
                                        selectedMinutes = m
                                        remainingSeconds = m * 60
                                    },
                                    label = { Text("${m}m") }
                                )
                            }
                        }
                    }
                }
                item {
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        OutlinedButton(onClick = {
                            running = false
                            remainingSeconds = selectedMinutes * 60
                        }) {
                            Icon(Icons.Rounded.Replay, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Reset")
                        }
                        Button(
                            onClick = { running = !running },
                            modifier = Modifier.testTag("pomodoro_play_pause_button")
                        ) {
                            Icon(
                                if (running) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(if (running) "Pause" else "Start")
                        }
                    }
                }
                item {
                    TextButton(
                        onClick = {
                            val elapsed = ((selectedMinutes * 60 - remainingSeconds) / 60).coerceAtLeast(1)
                            onCompleteSession(mode, elapsed)
                            if (mode == "work") completedCycles++
                            onDismiss()
                        },
                        modifier = Modifier.testTag("pomodoro_log_finish_button")
                    ) {
                        Text("Log Session & Finish")
                    }
                }
                if (recentSessions.isNotEmpty()) {
                    item { HorizontalDivider() }
                    item {
                        Text(
                            text = "Recent Sessions (${recentSessions.size})",
                            style = MaterialTheme.typography.titleSmall,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                    items(recentSessions.take(5), key = { it.id }) { session ->
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = MaterialTheme.shapes.medium,
                            color = MaterialTheme.colorScheme.surfaceContainerLow
                        ) {
                            Row(
                                modifier = Modifier.padding(start = 12.dp, top = 6.dp, bottom = 6.dp, end = 4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = session.taskTitle,
                                        style = MaterialTheme.typography.bodySmall,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "${session.mode.replace('_', ' ')} · ${session.durationMinutes}m · ${dateFmt.format(Date(session.completedAt))}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                IconButton(onClick = { onDeleteSession(session.id) }) {
                                    Icon(
                                        Icons.Outlined.Delete,
                                        contentDescription = "Delete session",
                                        modifier = Modifier.size(18.dp),
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant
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

@Composable
fun DiscardChangesDialog(
    onKeepEditing: () -> Unit,
    onDiscard: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onKeepEditing,
        title = { Text("Discard changes?") },
        text = { Text("You have unsaved changes. Are you sure you want to leave?") },
        confirmButton = {
            TextButton(onClick = onDiscard) {
                Text("Discard")
            }
        },
        dismissButton = {
            TextButton(onClick = onKeepEditing) {
                Text("Keep editing")
            }
        }
    )
}
