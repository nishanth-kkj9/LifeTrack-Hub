package com.aistudio.lifetrackhub.ui.screens

import android.content.Intent
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import com.aistudio.lifetrackhub.domain.DateUtils
import com.aistudio.lifetrackhub.domain.QuickNote
import com.aistudio.lifetrackhub.domain.SampleData
import com.aistudio.lifetrackhub.ui.components.EmptyStatePanel
import java.util.Locale

private val NOTE_TABS = listOf(
    "active" to "Active",
    "pinned" to "Pinned",
    "archived" to "Archived"
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NotesScreen(
    notes: List<QuickNote>,
    onAddNoteClick: () -> Unit,
    onEditNote: (QuickNote) -> Unit,
    onTogglePin: (String) -> Unit,
    onDeleteNote: (String) -> Unit
) {
    val context = LocalContext.current
    var query by rememberSaveable { mutableStateOf("") }
    var tab by rememberSaveable { mutableStateOf("active") }
    var selectedCategory by rememberSaveable { mutableStateOf("All") }

    val activeNotes = remember(notes) { notes.filter { it.active } }
    val categories = remember(activeNotes) { SampleData.noteCategoriesFor(activeNotes) }

    val filtered = remember(activeNotes, query, tab, selectedCategory) {
        val q = query.trim().lowercase(Locale.ROOT)
        activeNotes.filter { n ->
            val tabOk = when (tab) {
                "pinned" -> n.pinned && !n.archived
                "archived" -> n.archived
                else -> !n.archived
            }
            val catOk = selectedCategory == "All" || n.category.equals(selectedCategory, ignoreCase = true)
            val qOk = q.isEmpty() ||
                n.title.lowercase(Locale.ROOT).contains(q) ||
                n.content.lowercase(Locale.ROOT).contains(q)
            tabOk && catOk && qOk
        }.sortedWith(compareByDescending<QuickNote> { it.pinned }.thenByDescending { it.updatedAt })
    }

    val selectedTabIndex = NOTE_TABS.indexOfFirst { it.first == tab }.coerceAtLeast(0)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .testTag("notes_screen")
    ) {
        PrimaryTabRow(
            selectedTabIndex = selectedTabIndex,
            containerColor = MaterialTheme.colorScheme.background
        ) {
            NOTE_TABS.forEachIndexed { idx, (id, label) ->
                Tab(
                    selected = selectedTabIndex == idx,
                    onClick = { tab = id },
                    text = { Text(label, maxLines = 1) },
                    modifier = Modifier.testTag("notes_tab_$id")
                )
            }
        }

        LazyColumn(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
            contentPadding = PaddingValues(bottom = 96.dp)
        ) {
            item {
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null) },
                    trailingIcon = {
                        if (query.isNotEmpty()) {
                            IconButton(onClick = { query = "" }) {
                                Icon(Icons.Outlined.Close, contentDescription = "Clear search")
                            }
                        }
                    },
                    placeholder = { Text("Search notes") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 8.dp)
                        .testTag("notes_search_input")
                )
            }

            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 16.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilterChip(
                        selected = selectedCategory == "All",
                        onClick = { selectedCategory = "All" },
                        label = { Text("All") }
                    )
                    categories.forEach { cat ->
                        FilterChip(
                            selected = selectedCategory.equals(cat.id, ignoreCase = true),
                            onClick = { selectedCategory = cat.id },
                            label = { Text(cat.label) }
                        )
                    }
                }
            }

            if (filtered.isEmpty()) {
                item {
                    val hasFilters = query.isNotBlank() || selectedCategory != "All"
                    EmptyStatePanel(
                        icon = Icons.Outlined.Description,
                        title = if (hasFilters) "No matching notes" else "No notes here",
                        description = if (hasFilters) {
                            "Clear your search or category filter."
                        } else {
                            "Tap + to capture ideas, checklists, or quick notes."
                        },
                        actionLabel = if (hasFilters) "Reset filters" else "New note",
                        onAction = {
                            if (hasFilters) {
                                query = ""
                                selectedCategory = "All"
                            } else {
                                onAddNoteClick()
                            }
                        }
                    )
                }
            } else {
                items(filtered, key = { it.id }) { note ->
                    val dismissState = rememberSwipeToDismissBoxState()
                    LaunchedEffect(dismissState.currentValue) {
                        if (dismissState.currentValue == SwipeToDismissBoxValue.EndToStart) {
                            onDeleteNote(note.id)
                            dismissState.snapTo(SwipeToDismissBoxValue.Settled)
                        }
                    }

                    SwipeToDismissBox(
                        state = dismissState,
                        enableDismissFromStartToEnd = false,
                        enableDismissFromEndToStart = true,
                        modifier = Modifier.animateItem(),
                        backgroundContent = {
                            if (dismissState.dismissDirection == SwipeToDismissBoxValue.EndToStart) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .background(MaterialTheme.colorScheme.errorContainer)
                                        .padding(horizontal = 20.dp),
                                    contentAlignment = Alignment.CenterEnd
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.Delete,
                                        contentDescription = "Delete note",
                                        tint = MaterialTheme.colorScheme.onErrorContainer
                                    )
                                }
                            } else {
                                Box(modifier = Modifier.fillMaxSize())
                            }
                        }
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(MaterialTheme.colorScheme.background)
                        ) {
                            ListItem(
                                overlineContent = {
                                    Text(
                                        "${note.category} · ${DateUtils.relativeTimestamp(note.contentUpdatedAt.takeIf { it > 0 } ?: note.updatedAt)}",
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                },
                                headlineContent = {
                                    Text(
                                        text = note.title,
                                        style = MaterialTheme.typography.bodyLarge,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                },
                                supportingContent = if (note.content.isNotBlank()) {
                                    { MarkdownLiteText(note.content, maxLines = 2) }
                                } else null,
                                trailingContent = {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        IconButton(onClick = { onTogglePin(note.id) }) {
                                            Icon(
                                                imageVector = if (note.pinned) Icons.Rounded.PushPin else Icons.Outlined.PushPin,
                                                contentDescription = if (note.pinned) "Unpin note" else "Pin note",
                                                tint = if (note.pinned) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                        IconButton(onClick = {
                                            val shareIntent = Intent(Intent.ACTION_SEND).apply {
                                                type = "text/plain"
                                                putExtra(Intent.EXTRA_SUBJECT, note.title)
                                                putExtra(Intent.EXTRA_TEXT, "${note.title}\n\n${note.content}")
                                            }
                                            context.startActivity(Intent.createChooser(shareIntent, "Share note"))
                                        }) {
                                            Icon(
                                                imageVector = Icons.Outlined.Share,
                                                contentDescription = "Share note",
                                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                },
                                colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { onEditNote(note) }
                                    .testTag("note_row_${note.id}")
                            )
                            HorizontalDivider(
                                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f),
                                modifier = Modifier.padding(horizontal = 16.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MarkdownLiteText(raw: String, maxLines: Int = Int.MAX_VALUE) {
    val formatted = remember(raw) {
        buildAnnotatedString {
            raw.lines().forEachIndexed { idx, line ->
                if (idx > 0) append("\n")
                val trimmed = line.trimStart()
                when {
                    trimmed.startsWith("- ") || trimmed.startsWith("* ") -> {
                        append("• ")
                        appendInlineStyles(trimmed.drop(2))
                    }
                    trimmed.startsWith("# ") -> {
                        withStyle(SpanStyle(fontWeight = FontWeight.SemiBold)) { append(trimmed.drop(2)) }
                    }
                    else -> appendInlineStyles(line)
                }
            }
        }
    }
    Text(
        text = formatted,
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        maxLines = maxLines,
        overflow = TextOverflow.Ellipsis
    )
}

private fun androidx.compose.ui.text.AnnotatedString.Builder.appendInlineStyles(text: String) {
    var i = 0
    while (i < text.length) {
        when {
            text.startsWith("**", i) -> {
                val end = text.indexOf("**", i + 2)
                if (end > i + 2) {
                    withStyle(SpanStyle(fontWeight = FontWeight.SemiBold)) { append(text.substring(i + 2, end)) }
                    i = end + 2
                } else {
                    append('*'); i++
                }
            }
            text[i] == '*' -> {
                val end = text.indexOf('*', i + 1)
                if (end > i + 1) {
                    withStyle(SpanStyle(fontStyle = FontStyle.Italic)) { append(text.substring(i + 1, end)) }
                    i = end + 1
                } else {
                    append('*'); i++
                }
            }
            else -> {
                append(text[i]); i++
            }
        }
    }
}
