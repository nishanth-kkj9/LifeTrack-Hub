package com.aistudio.lifetrackhub.ui.components

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.outlined.AccountBalanceWallet
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.LocalFireDepartment
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SearchBar
import androidx.compose.material3.SearchBarDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.aistudio.lifetrackhub.domain.DateUtils
import com.aistudio.lifetrackhub.domain.HabitItem
import com.aistudio.lifetrackhub.domain.QuickNote
import com.aistudio.lifetrackhub.domain.TaskItem
import com.aistudio.lifetrackhub.domain.TransactionItem
import com.aistudio.lifetrackhub.domain.UserAppData
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FullScreenSearch(
    data: UserAppData,
    onDismiss: () -> Unit,
    onOpenTask: (TaskItem) -> Unit,
    onOpenHabit: (HabitItem) -> Unit,
    onOpenNote: (QuickNote) -> Unit,
    onOpenTransaction: (TransactionItem) -> Unit
) {
    BackHandler { onDismiss() }

    var query by rememberSaveable { mutableStateOf("") }
    val focusRequester = remember { FocusRequester() }

    LaunchedEffect(Unit) {
        runCatching { focusRequester.requestFocus() }
    }

    val q = query.trim().lowercase(Locale.ROOT)
    val matchingTasks = remember(data.tasks, q) {
        data.tasks
            .filter {
                it.active && (
                    q.isEmpty() ||
                        it.title.lowercase(Locale.ROOT).contains(q) ||
                        it.category.lowercase(Locale.ROOT).contains(q) ||
                        it.description.lowercase(Locale.ROOT).contains(q)
                    )
            }
            .take(if (q.isEmpty()) 4 else 15)
    }
    val matchingNotes = remember(data.notes, q) {
        data.notes
            .filter {
                it.active && (
                    q.isEmpty() ||
                        it.title.lowercase(Locale.ROOT).contains(q) ||
                        it.content.lowercase(Locale.ROOT).contains(q) ||
                        it.category.lowercase(Locale.ROOT).contains(q)
                    )
            }
            .take(if (q.isEmpty()) 3 else 15)
    }
    val matchingHabits = remember(data.habits, q) {
        data.habits
            .filter {
                it.active && (
                    q.isEmpty() ||
                        it.name.lowercase(Locale.ROOT).contains(q) ||
                        it.category.lowercase(Locale.ROOT).contains(q)
                    )
            }
            .take(if (q.isEmpty()) 3 else 15)
    }
    val matchingTransactions = remember(data.transactions, q) {
        data.transactions
            .filter {
                it.active && (
                    q.isEmpty() ||
                        it.title.lowercase(Locale.ROOT).contains(q) ||
                        it.category.lowercase(Locale.ROOT).contains(q) ||
                        it.notes.lowercase(Locale.ROOT).contains(q)
                    )
            }
            .sortedByDescending { it.date }
            .take(if (q.isEmpty()) 4 else 15)
    }

    val hasAnyResults = matchingTasks.isNotEmpty() ||
        matchingNotes.isNotEmpty() ||
        matchingHabits.isNotEmpty() ||
        matchingTransactions.isNotEmpty()

    val colorScheme = MaterialTheme.colorScheme

    SearchBar(
        modifier = Modifier
            .fillMaxSize()
            .testTag("full_screen_search"),
        colors = SearchBarDefaults.colors(containerColor = colorScheme.background),
        inputField = {
            SearchBarDefaults.InputField(
                query = query,
                onQueryChange = { query = it },
                onSearch = { },
                expanded = true,
                onExpandedChange = { expanded -> if (!expanded) onDismiss() },
                placeholder = { Text("Search tasks, notes, habits, money") },
                leadingIcon = {
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.testTag("search_back_button")
                    ) {
                        Icon(
                            Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = "Close search"
                        )
                    }
                },
                trailingIcon = {
                    if (query.isNotEmpty()) {
                        IconButton(
                            onClick = { query = "" },
                            modifier = Modifier.testTag("search_clear_button")
                        ) {
                            Icon(Icons.Outlined.Close, contentDescription = "Clear search")
                        }
                    }
                },
                modifier = Modifier
                    .focusRequester(focusRequester)
                    .testTag("command_palette_input")
            )
        },
        expanded = true,
        onExpandedChange = { expanded -> if (!expanded) onDismiss() }
    ) {
        if (!hasAnyResults) {
            EmptyStatePanel(
                icon = Icons.Outlined.Search,
                title = "No matches",
                description = if (q.isEmpty()) {
                    "Your tasks, notes, habits, and transactions will appear here."
                } else {
                    "No results for \"${query.trim()}\"."
                }
            )
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .navigationBarsPadding()
                    .imePadding(),
                contentPadding = PaddingValues(top = 8.dp, bottom = 32.dp)
            ) {
                if (matchingTasks.isNotEmpty()) {
                    item { SectionHeader(title = "Tasks") }
                    items(matchingTasks, key = { "search_t_${it.id}" }) { task ->
                        ListItem(
                            headlineContent = {
                                Text(
                                    text = task.title,
                                    style = MaterialTheme.typography.bodyLarge,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            },
                            supportingContent = if (task.dueDate.isNotBlank() || task.category.isNotBlank()) {
                                {
                                    Text(
                                        text = buildString {
                                            if (task.dueDate.isNotBlank()) append(DateUtils.formatShortDate(task.dueDate))
                                            if (task.dueDate.isNotBlank() && task.category.isNotBlank()) append(" · ")
                                            if (task.category.isNotBlank()) append(task.category)
                                        },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = colorScheme.onSurfaceVariant
                                    )
                                }
                            } else null,
                            leadingContent = {
                                Icon(
                                    Icons.Outlined.CheckCircle,
                                    contentDescription = null,
                                    tint = colorScheme.onSurfaceVariant
                                )
                            },
                            colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    onOpenTask(task)
                                    onDismiss()
                                }
                        )
                        HorizontalDivider(
                            color = colorScheme.outlineVariant.copy(alpha = 0.5f),
                            modifier = Modifier.padding(start = 56.dp, end = 16.dp)
                        )
                    }
                }

                if (matchingHabits.isNotEmpty()) {
                    item { SectionHeader(title = "Habits", modifier = Modifier.padding(top = 8.dp)) }
                    items(matchingHabits, key = { "search_h_${it.id}" }) { habit ->
                        ListItem(
                            headlineContent = {
                                Text(
                                    text = habit.name,
                                    style = MaterialTheme.typography.bodyLarge,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            },
                            supportingContent = {
                                Text(
                                    text = "${habit.habitScore}% strength · ${habit.category}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = colorScheme.onSurfaceVariant
                                )
                            },
                            leadingContent = {
                                Icon(
                                    Icons.Outlined.LocalFireDepartment,
                                    contentDescription = null,
                                    tint = colorScheme.onSurfaceVariant
                                )
                            },
                            colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    onOpenHabit(habit)
                                    onDismiss()
                                }
                        )
                        HorizontalDivider(
                            color = colorScheme.outlineVariant.copy(alpha = 0.5f),
                            modifier = Modifier.padding(start = 56.dp, end = 16.dp)
                        )
                    }
                }

                if (matchingNotes.isNotEmpty()) {
                    item { SectionHeader(title = "Notes", modifier = Modifier.padding(top = 8.dp)) }
                    items(matchingNotes, key = { "search_n_${it.id}" }) { note ->
                        ListItem(
                            headlineContent = {
                                Text(
                                    text = note.title.ifBlank { "Untitled note" },
                                    style = MaterialTheme.typography.bodyLarge,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            },
                            supportingContent = {
                                Text(
                                    text = note.content.lineSequence().firstOrNull { it.isNotBlank() } ?: note.category,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            },
                            leadingContent = {
                                Icon(
                                    Icons.Outlined.Description,
                                    contentDescription = null,
                                    tint = colorScheme.onSurfaceVariant
                                )
                            },
                            colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    onOpenNote(note)
                                    onDismiss()
                                }
                        )
                        HorizontalDivider(
                            color = colorScheme.outlineVariant.copy(alpha = 0.5f),
                            modifier = Modifier.padding(start = 56.dp, end = 16.dp)
                        )
                    }
                }

                if (matchingTransactions.isNotEmpty()) {
                    item { SectionHeader(title = "Transactions", modifier = Modifier.padding(top = 8.dp)) }
                    items(matchingTransactions, key = { "search_tx_${it.id}" }) { tx ->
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
                                    text = "${DateUtils.formatShortDate(tx.date)} · ${tx.category}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = colorScheme.onSurfaceVariant
                                )
                            },
                            leadingContent = {
                                Icon(
                                    Icons.Outlined.AccountBalanceWallet,
                                    contentDescription = null,
                                    tint = colorScheme.onSurfaceVariant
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
                                .clickable {
                                    onOpenTransaction(tx)
                                    onDismiss()
                                }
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
}
