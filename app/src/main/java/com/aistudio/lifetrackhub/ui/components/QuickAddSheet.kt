package com.aistudio.lifetrackhub.ui.components

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AccountBalanceWallet
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.LocalFireDepartment
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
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

private enum class QuickAddMode {
    TASK,
    EXPENSE,
    HABIT,
    NOTE
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun QuickAddSheet(
    lastPaymentMethod: String,
    use24Hour: Boolean,
    onDismiss: () -> Unit,
    onAddTask: (TaskItem) -> Unit,
    onAddTransaction: (TransactionItem) -> Unit,
    onAddHabit: (HabitItem) -> Unit,
    onAddNote: (QuickNote) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val focusRequester = remember { FocusRequester() }
    val keyboardController = LocalSoftwareKeyboardController.current

    var mode by rememberSaveable { mutableStateOf(QuickAddMode.TASK) }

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
        delay(100)
        runCatching { focusRequester.requestFocus() }
        keyboardController?.show()
    }

    fun submitTask() {
        val raw = taskInput.trim()
        if (raw.isEmpty()) return
        val parsed = NaturalLanguageTaskParser.parse(raw)
        onAddTask(
            TaskItem(
                title = parsed.title,
                category = parsed.category,
                priority = parsed.priority,
                dueDate = parsed.dueDate,
                dueTime = parsed.dueTime,
                estimatedMinutes = parsed.estimatedMinutes,
                recurring = parsed.recurring,
                tags = parsed.tags
            )
        )
        onDismiss()
    }

    fun submitTransaction() {
        val amount = txAmount.trim().toDoubleOrNull() ?: return
        if (amount <= 0.0) return
        val title = txTitle.trim().ifBlank { txCategory }
        onAddTransaction(
            TransactionItem(
                title = title,
                amount = amount,
                type = txType,
                category = txCategory,
                date = DateUtils.todayString(),
                paymentMethod = txPaymentMethod
            )
        )
        onDismiss()
    }

    fun submitHabit() {
        val name = habitName.trim()
        if (name.isEmpty()) return
        onAddHabit(
            HabitItem(
                name = name,
                category = habitCategory,
                scheduleType = "daily",
                targetDaysPerWeek = 7
            )
        )
        onDismiss()
    }

    fun submitNote() {
        val title = noteTitle.trim()
        val content = noteContent.trim()
        if (title.isEmpty() && content.isEmpty()) return
        onAddNote(
            QuickNote(
                title = title.ifBlank { content.lineSequence().firstOrNull().orEmpty().take(40) },
                content = content,
                category = noteCategory
            )
        )
        onDismiss()
    }

    val canSave = when (mode) {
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
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp)
                .padding(bottom = 16.dp)
                .navigationBarsPadding()
                .imePadding(),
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
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 4.dp)
                        ) {
                            PriorityBadge(parsedTask.priority)
                            val meta = buildString {
                                append("#${parsedTask.category}")
                                append(" · ")
                                append(
                                    if (parsedTask.dueDate == DateUtils.todayString()) "Today"
                                    else DateUtils.formatShortDate(parsedTask.dueDate)
                                )
                                if (!parsedTask.dueTime.isNullOrBlank()) {
                                    append(" ")
                                    append(DateUtils.formatAppTime(parsedTask.dueTime, use24Hour))
                                }
                            }
                            Text(
                                text = meta,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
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

            // One-tap alternatives to switch what to add
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (mode != QuickAddMode.TASK) {
                    FilterChip(
                        selected = false,
                        onClick = { mode = QuickAddMode.TASK },
                        label = { Text("Task") },
                        leadingIcon = {
                            Icon(
                                Icons.Outlined.CheckCircle,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                        },
                        modifier = Modifier.testTag("quick_add_mode_task")
                    )
                }
                if (mode != QuickAddMode.EXPENSE) {
                    FilterChip(
                        selected = false,
                        onClick = { mode = QuickAddMode.EXPENSE },
                        label = { Text("Expense") },
                        leadingIcon = {
                            Icon(
                                Icons.Outlined.AccountBalanceWallet,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                        },
                        modifier = Modifier.testTag("quick_add_mode_expense")
                    )
                }
                if (mode != QuickAddMode.HABIT) {
                    FilterChip(
                        selected = false,
                        onClick = { mode = QuickAddMode.HABIT },
                        label = { Text("Habit") },
                        leadingIcon = {
                            Icon(
                                Icons.Outlined.LocalFireDepartment,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                        },
                        modifier = Modifier.testTag("quick_add_mode_habit")
                    )
                }
                if (mode != QuickAddMode.NOTE) {
                    FilterChip(
                        selected = false,
                        onClick = { mode = QuickAddMode.NOTE },
                        label = { Text("Note") },
                        leadingIcon = {
                            Icon(
                                Icons.Outlined.Description,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                        },
                        modifier = Modifier.testTag("quick_add_mode_note")
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically
            ) {
                TextButton(
                    onClick = onDismiss,
                    modifier = Modifier.testTag("quick_add_cancel_button")
                ) {
                    Text("Cancel")
                }
                Spacer(Modifier.size(8.dp))
                Button(
                    onClick = onSave,
                    enabled = canSave,
                    modifier = Modifier.testTag("quick_add_save_button")
                ) {
                    Text("Save")
                }
            }
            Spacer(Modifier.height(4.dp))
        }
    }
}
