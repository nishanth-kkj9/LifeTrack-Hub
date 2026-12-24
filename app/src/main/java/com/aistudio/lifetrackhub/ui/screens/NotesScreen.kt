package com.aistudio.lifetrackhub.ui.screens

import android.content.Intent
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Archive
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.aistudio.lifetrackhub.domain.DateUtils
import com.aistudio.lifetrackhub.domain.QuickNote
import com.aistudio.lifetrackhub.domain.SampleData
import com.aistudio.lifetrackhub.ui.components.EmptyStatePanel
import com.aistudio.lifetrackhub.ui.components.SectionCard
import java.util.Locale

@Composable
fun NotesScreen(
    notes: List<QuickNote>,
    onAddNote: (QuickNote) -> Unit,
    onUpdateNote: (QuickNote) -> Unit,
    onTogglePin: (String) -> Unit,
    onToggleArchive: (String) -> Unit,
    onDeleteNote: (String) -> Unit
) {
    val context = LocalContext.current
    var query by remember { mutableStateOf("") }
    var tab by remember { mutableStateOf("active") } // pinned, active, archived
    var selectedCategory by remember { mutableStateOf("All") }
    var editingNote by remember { mutableStateOf<QuickNote?>(null) }
    var showCreate by remember { mutableStateOf(false) }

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
            val qOk = q.isEmpty() || n.title.lowercase().contains(q) || n.content.lowercase().contains(q)
            tabOk && catOk && qOk
        }.sortedWith(compareByDescending<QuickNote> { it.pinned }.thenByDescending { it.updatedAt })
    }

    if (showCreate || editingNote != null) {
        NoteEditorDialog(
            initial = editingNote,
            existingCategories = categories.map { it.id },
            onDismiss = { showCreate = false; editingNote = null },
            onSave = { note ->
                if (editingNote == null) onAddNote(note) else onUpdateNote(note)
                showCreate = false
                editingNote = null
            }
        )
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("notes_screen"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text("Notes", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                    Text("${activeNotes.count { !it.archived }} active · ${activeNotes.count { it.archived }} archived", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Button(onClick = { showCreate = true }, modifier = Modifier.testTag("add_note_button")) {
                    Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("New")
                }
            }
        }

        item {
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null) },
                placeholder = { Text("Search notes...") },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth().testTag("notes_search_input")
            )
        }

        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(selected = tab == "active", onClick = { tab = "active" }, label = { Text("Active") })
                FilterChip(selected = tab == "pinned", onClick = { tab = "pinned" }, label = { Text("Pinned") })
                FilterChip(selected = tab == "archived", onClick = { tab = "archived" }, label = { Text("Archived") })
            }
        }

        item {
            Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                FilterChip(selected = selectedCategory == "All", onClick = { selectedCategory = "All" }, label = { Text("All") })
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
                EmptyStatePanel(
                    icon = Icons.Outlined.Description,
                    title = "No notes here",
                    description = "Save formulas, exam summaries, checklists, or ideas.",
                    actionLabel = "Create Note",
                    onAction = { showCreate = true }
                )
            }
        } else {
            items(filtered, key = { it.id }) { note ->
                SectionCard(modifier = Modifier.clickable { editingNote = note }) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Surface(shape = RoundedCornerShape(999.dp), color = MaterialTheme.colorScheme.secondaryContainer) {
                                Text(
                                    note.category,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                )
                            }
                            Row {
                                IconButton(onClick = { onTogglePin(note.id) }) {
                                    Icon(
                                        if (note.pinned) Icons.Rounded.PushPin else Icons.Outlined.PushPin,
                                        contentDescription = "Pin note",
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
                                    Icon(Icons.Outlined.Share, contentDescription = "Share note")
                                }
                                IconButton(onClick = { onToggleArchive(note.id) }) {
                                    Icon(Icons.Outlined.Archive, contentDescription = "Archive note")
                                }
                                IconButton(onClick = { onDeleteNote(note.id) }) {
                                    Icon(Icons.Outlined.Delete, contentDescription = "Delete note", tint = MaterialTheme.colorScheme.error)
                                }
                            }
                        }
                        Text(note.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        MarkdownLiteText(note.content, maxLines = 6)
                        Text(
                            "Updated ${DateUtils.relativeTimestamp(note.contentUpdatedAt.takeIf { it > 0 } ?: note.updatedAt)}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
        item { Spacer(Modifier.height(72.dp)) }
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
                        withStyle(SpanStyle(fontWeight = FontWeight.Bold)) { append(trimmed.drop(2)) }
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
                    withStyle(SpanStyle(fontWeight = FontWeight.Bold)) { append(text.substring(i + 2, end)) }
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

@Composable
private fun NoteEditorDialog(
    initial: QuickNote?,
    existingCategories: List<String>,
    onDismiss: () -> Unit,
    onSave: (QuickNote) -> Unit
) {
    var title by remember { mutableStateOf(initial?.title.orEmpty()) }
    var content by remember { mutableStateOf(initial?.content.orEmpty()) }
    var category by remember { mutableStateOf(initial?.category ?: "General") }
    var customCat by remember { mutableStateOf("") }
    var catError by remember { mutableStateOf<String?>(null) }
    val allCats = remember(existingCategories, category) { (existingCategories + category).distinct() }

    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(modifier = Modifier.fillMaxWidth().padding(16.dp), shape = RoundedCornerShape(24.dp), color = MaterialTheme.colorScheme.surface) {
            Column(modifier = Modifier.verticalScroll(rememberScrollState()).padding(20.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text(if (initial == null) "New Note" else "Edit Note", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                    IconButton(onClick = onDismiss) { Icon(Icons.Outlined.Close, contentDescription = "Close") }
                }
                OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("Title") }, singleLine = true, modifier = Modifier.fillMaxWidth().testTag("note_title_input"))
                Text("Category", style = MaterialTheme.typography.labelLarge)
                Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    allCats.forEach { c -> FilterChip(selected = category == c, onClick = { category = c }, label = { Text(c) }) }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(
                        value = customCat,
                        onValueChange = { customCat = it; catError = null },
                        label = { Text("Custom category") },
                        isError = catError != null,
                        supportingText = catError?.let { msg -> { Text(msg) } },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedButton(onClick = {
                        val trimmed = customCat.trim()
                        when {
                            trimmed.isEmpty() -> catError = "Enter a name"
                            trimmed.length > SampleData.MAX_NOTE_CATEGORY_LENGTH -> catError = "Max 24 chars"
                            else -> { category = trimmed; customCat = "" }
                        }
                    }) { Text("Use") }
                }
                OutlinedTextField(
                    value = content,
                    onValueChange = { content = it },
                    label = { Text("Content (supports **bold**, *italic*, - bullets)") },
                    minLines = 5,
                    modifier = Modifier.fillMaxWidth().testTag("note_content_input")
                )
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    TextButton(onClick = onDismiss) { Text("Cancel") }
                    Button(
                        onClick = {
                            if (title.isNotBlank()) {
                                val base = initial ?: QuickNote()
                                onSave(base.copy(title = title.trim(), content = content.trim(), category = category))
                            }
                        },
                        enabled = title.isNotBlank(),
                        modifier = Modifier.testTag("save_note_button")
                    ) { Text(if (initial == null) "Create" else "Save") }
                }
            }
        }
    }
}
