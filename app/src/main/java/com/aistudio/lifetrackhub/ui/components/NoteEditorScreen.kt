package com.aistudio.lifetrackhub.ui.components

import android.content.Intent
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.outlined.Archive
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.dropUnlessResumed
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import com.aistudio.lifetrackhub.domain.QuickNote
import com.aistudio.lifetrackhub.domain.SampleData
import kotlinx.coroutines.delay

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NoteEditorScreen(
    initial: QuickNote?,
    prefill: QuickNote? = null,
    existingCategories: List<String>,
    onDismiss: () -> Unit,
    onSave: (QuickNote) -> Unit,
    onTogglePin: ((String) -> Unit)? = null,
    onToggleArchive: ((String) -> Unit)? = null,
    onDelete: ((String) -> Unit)? = null
) {
    val context = LocalContext.current
    val focusRequester = remember { FocusRequester() }
    val keyboardController = LocalSoftwareKeyboardController.current
    val seed = initial ?: prefill
    val formKey = initial?.id ?: "new"
    val initialTitle = seed?.title.orEmpty()
    val initialContent = seed?.content.orEmpty()
    val initialCategory = seed?.category ?: "General"

    var title by rememberSaveable(formKey) { mutableStateOf(initialTitle) }
    var content by rememberSaveable(formKey) { mutableStateOf(initialContent) }
    var category by rememberSaveable(formKey) { mutableStateOf(initialCategory) }
    var customCat by rememberSaveable(formKey) { mutableStateOf("") }
    var catError by remember { mutableStateOf<String?>(null) }
    var showMenu by remember { mutableStateOf(false) }
    var showDiscardDialog by remember { mutableStateOf(false) }
    var isSubmitted by remember { mutableStateOf(false) }

    val hasUnsavedChanges = title != initialTitle || content != initialContent || category != initialCategory
    BackHandler(enabled = hasUnsavedChanges) { showDiscardDialog = true }

    val requestDismiss = dropUnlessResumed {
        if (hasUnsavedChanges) showDiscardDialog = true else onDismiss()
    }

    if (showDiscardDialog) {
        DiscardChangesDialog(
            onKeepEditing = { showDiscardDialog = false },
            onDiscard = {
                showDiscardDialog = false
                onDismiss()
            }
        )
    }

    val allCats = remember(existingCategories, category) { (existingCategories + category).distinct() }

    LaunchedEffect(initial?.id) {
        if (initial == null) {
            delay(100)
            runCatching { focusRequester.requestFocus() }
            keyboardController?.show()
        }
    }

    fun shareCurrent() {
        val shareIntent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, title.trim())
            putExtra(Intent.EXTRA_TEXT, buildString {
                if (title.isNotBlank()) append(title.trim())
                if (title.isNotBlank() && content.isNotBlank()) append("\n\n")
                if (content.isNotBlank()) append(content.trim())
            })
        }
        context.startActivity(Intent.createChooser(shareIntent, "Share note"))
    }

    fun submit() {
        if (isSubmitted) return
        val cleanTitle = title.trim()
        if (cleanTitle.isEmpty()) return
        isSubmitted = true
        val base = initial ?: QuickNote()
        onSave(base.copy(title = cleanTitle, content = content.trim(), category = category))
    }

    Scaffold(
        modifier = Modifier
            .fillMaxSize()
            .testTag("note_editor_screen"),
        topBar = {
            TopAppBar(
                title = { Text(if (initial == null) "New note" else "Edit note") },
                navigationIcon = {
                    IconButton(onClick = requestDismiss) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    if (title.isNotBlank() || content.isNotBlank()) {
                        IconButton(onClick = { shareCurrent() }) {
                            Icon(Icons.Outlined.Share, contentDescription = "Share note")
                        }
                    }
                    if (initial != null) {
                        Box {
                            IconButton(onClick = { showMenu = true }) {
                                Icon(Icons.Outlined.MoreVert, contentDescription = "More options")
                            }
                            DropdownMenu(
                                expanded = showMenu,
                                onDismissRequest = { showMenu = false }
                            ) {
                                if (onTogglePin != null) {
                                    DropdownMenuItem(
                                        text = { Text(if (initial.pinned) "Unpin" else "Pin") },
                                        leadingIcon = { Icon(Icons.Outlined.PushPin, contentDescription = null) },
                                        onClick = {
                                            showMenu = false
                                            onTogglePin(initial.id)
                                        }
                                    )
                                }
                                if (onToggleArchive != null) {
                                    DropdownMenuItem(
                                        text = { Text(if (initial.archived) "Unarchive" else "Archive") },
                                        leadingIcon = { Icon(Icons.Outlined.Archive, contentDescription = null) },
                                        onClick = {
                                            if (isSubmitted) return@DropdownMenuItem
                                            isSubmitted = true
                                            showMenu = false
                                            onToggleArchive(initial.id)
                                            onDismiss()
                                        }
                                    )
                                }
                                if (onDelete != null) {
                                    DropdownMenuItem(
                                        text = { Text("Delete", color = MaterialTheme.colorScheme.error) },
                                        leadingIcon = {
                                            Icon(
                                                Icons.Outlined.Delete,
                                                contentDescription = null,
                                                tint = MaterialTheme.colorScheme.error
                                            )
                                        },
                                        onClick = {
                                            if (isSubmitted) return@DropdownMenuItem
                                            isSubmitted = true
                                            showMenu = false
                                            onDelete(initial.id)
                                            onDismiss()
                                        }
                                    )
                                }
                            }
                        }
                    }
                    TextButton(
                        onClick = dropUnlessResumed { submit() },
                        enabled = title.isNotBlank() && !isSubmitted,
                        modifier = Modifier.testTag("save_note_button")
                    ) {
                        Text("Save")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background)
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .consumeWindowInsets(innerPadding)
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            OutlinedTextField(
                value = title,
                onValueChange = { title = it },
                label = { Text("Title") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                modifier = Modifier
                    .fillMaxWidth()
                    .focusRequester(focusRequester)
                    .testTag("note_title_input")
            )

            OutlinedTextField(
                value = content,
                onValueChange = { content = it },
                label = { Text("Note") },
                placeholder = { Text("Write a note, checklist, or idea") },
                minLines = 8,
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("note_content_input")
            )

            Text(
                text = "Category",
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.primary
            )
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                allCats.forEach { c ->
                    FilterChip(
                        selected = category == c,
                        onClick = { category = c },
                        label = { Text(c) }
                    )
                }
            }

            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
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
                        else -> {
                            category = trimmed
                            customCat = ""
                        }
                    }
                }) {
                    Text("Use")
                }
            }
        }
    }
}
