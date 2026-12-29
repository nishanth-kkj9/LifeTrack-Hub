package com.aistudio.lifetrackhub.ui.components

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CalendarToday
import androidx.compose.material.icons.outlined.Flag
import androidx.compose.material.icons.outlined.Label
import androidx.compose.material.icons.outlined.Repeat
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.Timer
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.aistudio.lifetrackhub.domain.DateUtils
import com.aistudio.lifetrackhub.domain.FinanceEngine
import com.aistudio.lifetrackhub.domain.HabitItem
import com.aistudio.lifetrackhub.domain.HabitScoringEngine
import com.aistudio.lifetrackhub.domain.NaturalLanguageTaskParser
import com.aistudio.lifetrackhub.domain.QuickNote
import com.aistudio.lifetrackhub.domain.SampleData
import com.aistudio.lifetrackhub.domain.TaskItem
import com.aistudio.lifetrackhub.domain.TransactionItem
import kotlinx.coroutines.delay

private enum class QuickAddMode(val label: String) {
    TASK("Task"),
    EXPENSE("Expense"),
    HABIT("Habit"),
    NOTE("Note")
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun QuickAddSheet(
    lastPaymentMethod: String,
    use24Hour: Boolean,
    onDismiss: () -> Unit,
    onAddTask: (TaskItem) -> Unit,
    onAddTransaction: (TransactionItem) -> Unit,
    onAddHabit: (HabitItem) -> Unit,
    onAddNote: (QuickNote) -> Unit,
    onOpenTaskForm: (TaskItem) -> Unit = {},
    onOpenTransactionForm: (TransactionItem) -> Unit = {},
    onOpenHabitForm: (HabitItem) -> Unit = {},
    onOpenNoteForm: (QuickNote) -> Unit = {}
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val focusRequester = remember { FocusRequester() }
    val keyboardController = LocalSoftwareKeyboardController.current

    var mode by rememberSaveable { mutableStateOf(QuickAddMode.TASK) }
    var isSubmitted by remember { mutableStateOf(false) }

    // Task fields
    var taskInput by rememberSaveable { mutableStateOf("") }
    val parsedTask = remember(taskInput) {
        if (taskInput.isNotBlank()) NaturalLanguageTaskParser.parse(taskInput) else null
    }

    // Expense / income fields
    var txType by rememberSaveable { mutableStateOf("expense") }
    var txAmount by rememberSaveable { mutableStateOf("") }
    var txTitle by rememberSaveable { mutableStateOf("") }
    var txCategory by rememberSaveable { mutableStateOf(FinanceEngine.EXPENSE_CATEGORIES.first()) }
    var txPaymentMethod by rememberSaveable {
        mutableStateOf(lastPaymentMethod.ifBlank { FinanceEngine.PAYMENT_METHODS.first() })
    }

    // Habit fields
    var habitName by rememberSaveable { mutableStateOf("") }
    var habitCategory by rememberSaveable {
        mutableStateOf(HabitScoringEngine.CATEGORIES.firstOrNull() ?: "Personal")
    }

    // Note fields
    var noteTitle by rememberSaveable { mutableStateOf("") }
    var noteContent by rememberSaveable { mutableStateOf("") }
    var noteCategory by rememberSaveable { mutableStateOf("General") }

    LaunchedEffect(mode) {
        // Wait briefly for the modal window to attach before requesting focus and keyboard.
        delay(120)
        runCatching { focusRequester.requestFocus() }
        keyboardController?.show()
    }

    fun buildTaskDraft(): TaskItem {
        val raw = taskInput.trim()
        if (raw.isEmpty()) return TaskItem(dueDate = DateUtils.todayString())
        val parsed = NaturalLanguageTaskParser.parse(raw)
        return TaskItem(
            title = parsed.title,
            category = parsed.category,
            priority = parsed.priority,
            dueDate = parsed.dueDate,
            dueTime = parsed.dueTime,
            estimatedMinutes = parsed.estimatedMinutes,
            recurring = parsed.recurring,
            tags = parsed.tags
        )
    }

    fun buildTransactionDraft(): TransactionItem {
        val amount = txAmount.trim().toDoubleOrNull() ?: 0.0
        return TransactionItem(
            title = txTitle.trim(),
            amount = amount,
            type = txType,
            category = txCategory,
            date = DateUtils.todayString(),
            paymentMethod = txPaymentMethod
        )
    }

    fun buildHabitDraft(): HabitItem = HabitItem(
        name = habitName.trim(),
        category = habitCategory,
        scheduleType = "daily",
        targetDaysPerWeek = 7
    )

    fun buildNoteDraft(): QuickNote = QuickNote(
        title = noteTitle.trim(),
        content = noteContent.trim(),
        category = noteCategory
    )

    fun submitTask() {
        if (isSubmitted || taskInput.isBlank()) return
        isSubmitted = true
        onAddTask(buildTaskDraft())
        onDismiss()
    }

    fun submitTransaction() {
        if (isSubmitted) return
        val draft = buildTransactionDraft()
        if (draft.amount <= 0.0) return
        isSubmitted = true
        onAddTransaction(draft.copy(title = draft.title.ifBlank { draft.category }))
        onDismiss()
    }

    fun submitHabit() {
        if (isSubmitted) return
        val draft = buildHabitDraft()
        if (draft.name.isEmpty()) return
        isSubmitted = true
        onAddHabit(draft)
        onDismiss()
    }

    fun submitNote() {
        if (isSubmitted) return
        val draft = buildNoteDraft()
        if (draft.title.isEmpty() && draft.content.isEmpty()) return
        isSubmitted = true
        onAddNote(
            draft.copy(
                title = draft.title.ifBlank { draft.content.lineSequence().firstOrNull().orEmpty().take(40) }
            )
        )
        onDismiss()
    }

    fun openMoreOptions() {
        if (isSubmitted) return
        isSubmitted = true
        onDismiss()
        when (mode) {
            QuickAddMode.TASK -> onOpenTaskForm(buildTaskDraft())
            QuickAddMode.EXPENSE -> onOpenTransactionForm(buildTransactionDraft())
            QuickAddMode.HABIT -> onOpenHabitForm(buildHabitDraft())
            QuickAddMode.NOTE -> onOpenNoteForm(buildNoteDraft())
        }
    }

    val canSave = !isSubmitted && when (mode) {
        QuickAddMode.TASK -> taskInput.isNotBlank()
        QuickAddMode.EXPENSE -> (txAmount.trim().toDoubleOrNull() ?: 0.0) > 0.0
        QuickAddMode.HABIT -> habitName.isNotBlank()
        QuickAddMode.NOTE -> noteTitle.isNotBlank() || noteContent.isNotBlank()
    }

    val onSave: () -> Unit = {
        when (mode) {
            QuickAddMode.TASK -> submitTask()
            QuickAddMode.EXPENSE -> submitTransaction()
            QuickAddMode.HABIT -> submitHabit()
            QuickAddMode.NOTE -> submitNote()
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        modifier = Modifier.testTag("quick_add_sheet")
    ) {
        // Outer Column holds imePadding and pins the Save bar directly above the keyboard.
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .imePadding()
        ) {
            // Segmented control: Task / Expense / Habit / Note
            SingleChoiceSegmentedButtonRow(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .padding(bottom = 12.dp)
            ) {
                QuickAddMode.entries.forEachIndexed { idx, item ->
                    SegmentedButton(
                        selected = mode == item,
                        onClick = { mode = item },
                        shape = SegmentedButtonDefaults.itemShape(index = idx, count = QuickAddMode.entries.size),
                        modifier = Modifier.testTag("quick_add_mode_${item.name.lowercase()}")
                    ) {
                        Text(
                            text = item.label,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            // Scrollable form body
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f, fill = false)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                when (mode) {
                    QuickAddMode.TASK -> {
                        OutlinedTextField(
                            value = taskInput,
                            onValueChange = { taskInput = it },
                            label = { Text("New task") },
                            placeholder = { Text("e.g. Call dentist tomorrow 4pm !high #personal") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(
                                capitalization = KeyboardCapitalization.Sentences,
                                imeAction = ImeAction.Done
                            ),
                            keyboardActions = KeyboardActions(onDone = { submitTask() }),
                            modifier = Modifier
                                .fillMaxWidth()
                                .focusRequester(focusRequester)
                                .testTag("quick_add_task_input")
                        )

                        if (parsedTask != null) {
                            val todayStr = DateUtils.todayString()
                            val tomorrowStr = DateUtils.offsetDateString(1)
                            val dateLabel = when (parsedTask.dueDate) {
                                todayStr -> "Today"
                                tomorrowStr -> "Tomorrow"
                                else -> DateUtils.formatShortDate(parsedTask.dueDate)
                            }
                            val priorityColor = when (parsedTask.priority) {
                                "urgent" -> MaterialTheme.colorScheme.errorContainer
                                "high" -> MaterialTheme.colorScheme.tertiaryContainer
                                else -> MaterialTheme.colorScheme.surfaceContainerHigh
                            }
                            val priorityTextColor = when (parsedTask.priority) {
                                "urgent" -> MaterialTheme.colorScheme.onErrorContainer
                                "high" -> MaterialTheme.colorScheme.onTertiaryContainer
                                else -> MaterialTheme.colorScheme.onSurfaceVariant
                            }

                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("quick_add_parsed_chips")
                            ) {
                                ParsedInfoChip(
                                    icon = Icons.Outlined.CalendarToday,
                                    text = dateLabel,
                                    containerColor = MaterialTheme.colorScheme.secondaryContainer,
                                    contentColor = MaterialTheme.colorScheme.onSecondaryContainer
                                )
                                if (!parsedTask.dueTime.isNullOrBlank()) {
                                    ParsedInfoChip(
                                        icon = Icons.Outlined.Schedule,
                                        text = DateUtils.formatAppTime(parsedTask.dueTime, use24Hour),
                                        containerColor = MaterialTheme.colorScheme.secondaryContainer,
                                        contentColor = MaterialTheme.colorScheme.onSecondaryContainer
                                    )
                                }
                                ParsedInfoChip(
                                    icon = Icons.Outlined.Flag,
                                    text = parsedTask.priority.replaceFirstChar { it.uppercase() },
                                    containerColor = priorityColor,
                                    contentColor = priorityTextColor
                                )
                                ParsedInfoChip(
                                    icon = Icons.Outlined.Label,
                                    text = parsedTask.category.replaceFirstChar { it.uppercase() },
                                    containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                                    contentColor = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                if (parsedTask.recurring != "none") {
                                    ParsedInfoChip(
                                        icon = Icons.Outlined.Repeat,
                                        text = parsedTask.recurring.replaceFirstChar { it.uppercase() },
                                        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                                        contentColor = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                if (parsedTask.estimatedMinutes != 25) {
                                    ParsedInfoChip(
                                        icon = Icons.Outlined.Timer,
                                        text = "${parsedTask.estimatedMinutes}m",
                                        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                                        contentColor = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }

                    QuickAddMode.EXPENSE -> {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            FilterChip(
                                selected = txType == "expense",
                                onClick = {
                                    txType = "expense"
                                    if (txCategory !in FinanceEngine.EXPENSE_CATEGORIES) {
                                        txCategory = FinanceEngine.EXPENSE_CATEGORIES.first()
                                    }
                                },
                                label = { Text("Expense") },
                                modifier = Modifier.testTag("quick_add_tx_expense_chip")
                            )
                            FilterChip(
                                selected = txType == "income",
                                onClick = {
                                    txType = "income"
                                    if (txCategory !in FinanceEngine.INCOME_CATEGORIES) {
                                        txCategory = FinanceEngine.INCOME_CATEGORIES.first()
                                    }
                                },
                                label = { Text("Income") },
                                modifier = Modifier.testTag("quick_add_tx_income_chip")
                            )
                        }
                        OutlinedTextField(
                            value = txAmount,
                            onValueChange = { raw ->
                                if (raw.isEmpty() || raw.matches(Regex("""^\d*\.?\d{0,2}$"""))) {
                                    txAmount = raw
                                }
                            },
                            label = { Text("Amount") },
                            prefix = { Text("₹") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(
                                keyboardType = KeyboardType.Decimal,
                                imeAction = ImeAction.Next
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .focusRequester(focusRequester)
                                .testTag("quick_add_expense_amount_input")
                        )
                        OutlinedTextField(
                            value = txTitle,
                            onValueChange = { txTitle = it },
                            label = { Text("Note (optional)") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(
                                capitalization = KeyboardCapitalization.Sentences,
                                imeAction = ImeAction.Done
                            ),
                            keyboardActions = KeyboardActions(onDone = { submitTransaction() }),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("quick_add_expense_title_input")
                        )
                        val categories = if (txType == "income") FinanceEngine.INCOME_CATEGORIES else FinanceEngine.EXPENSE_CATEGORIES
                        Row(
                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            categories.forEach { cat ->
                                FilterChip(
                                    selected = txCategory == cat,
                                    onClick = { txCategory = cat },
                                    label = { Text(cat) }
                                )
                            }
                        }
                        Row(
                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            FinanceEngine.PAYMENT_METHODS.forEach { method ->
                                FilterChip(
                                    selected = txPaymentMethod == method,
                                    onClick = { txPaymentMethod = method },
                                    label = { Text(method) }
                                )
                            }
                        }
                    }

                    QuickAddMode.HABIT -> {
                        OutlinedTextField(
                            value = habitName,
                            onValueChange = { habitName = it },
                            label = { Text("New habit") },
                            placeholder = { Text("e.g. Read 20 pages") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(
                                capitalization = KeyboardCapitalization.Sentences,
                                imeAction = ImeAction.Done
                            ),
                            keyboardActions = KeyboardActions(onDone = { submitHabit() }),
                            modifier = Modifier
                                .fillMaxWidth()
                                .focusRequester(focusRequester)
                                .testTag("quick_add_habit_input")
                        )
                        Row(
                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            HabitScoringEngine.CATEGORIES.forEach { cat ->
                                FilterChip(
                                    selected = habitCategory == cat,
                                    onClick = { habitCategory = cat },
                                    label = { Text(cat) }
                                )
                            }
                        }
                    }

                    QuickAddMode.NOTE -> {
                        OutlinedTextField(
                            value = noteTitle,
                            onValueChange = { noteTitle = it },
                            label = { Text("Note title") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(
                                capitalization = KeyboardCapitalization.Sentences,
                                imeAction = ImeAction.Next
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .focusRequester(focusRequester)
                                .testTag("quick_add_note_title_input")
                        )
                        OutlinedTextField(
                            value = noteContent,
                            onValueChange = { noteContent = it },
                            label = { Text("Details (optional)") },
                            minLines = 2,
                            maxLines = 4,
                            keyboardOptions = KeyboardOptions(
                                capitalization = KeyboardCapitalization.Sentences
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("quick_add_note_content_input")
                        )
                        Row(
                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            SampleData.DEFAULT_NOTE_CATEGORIES.forEach { cat ->
                                FilterChip(
                                    selected = noteCategory == cat.id,
                                    onClick = { noteCategory = cat.id },
                                    label = { Text(cat.label) }
                                )
                            }
                        }
                    }
                }
                Spacer(Modifier.height(12.dp))
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))

            // Pinned action bar that stays above the keyboard
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                TextButton(
                    onClick = { openMoreOptions() },
                    modifier = Modifier.testTag("quick_add_more_options_button")
                ) {
                    Text("More options")
                }
                Button(
                    onClick = onSave,
                    enabled = canSave,
                    modifier = Modifier.testTag("quick_add_save_button")
                ) {
                    Text("Save")
                }
            }
        }
    }
}

@Composable
private fun ParsedInfoChip(
    icon: ImageVector,
    text: String,
    containerColor: Color,
    contentColor: Color
) {
    Surface(
        shape = RoundedCornerShape(8.dp),
        color = containerColor
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = contentColor,
                modifier = Modifier.size(14.dp)
            )
            Text(
                text = text,
                style = MaterialTheme.typography.labelMedium,
                color = contentColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
