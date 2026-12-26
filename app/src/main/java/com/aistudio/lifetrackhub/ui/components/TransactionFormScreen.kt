package com.aistudio.lifetrackhub.ui.components

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.outlined.CalendarToday
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberDatePickerState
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
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.aistudio.lifetrackhub.domain.DateUtils
import com.aistudio.lifetrackhub.domain.FinanceEngine
import com.aistudio.lifetrackhub.domain.TransactionItem
import kotlinx.coroutines.delay
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TransactionFormScreen(
    initial: TransactionItem? = null,
    defaultPaymentMethod: String,
    onDismiss: () -> Unit,
    onSave: (TransactionItem) -> Unit
) {
    BackHandler(onBack = onDismiss)

    val focusRequester = remember { FocusRequester() }
    val keyboardController = LocalSoftwareKeyboardController.current

    var amountStr by rememberSaveable(initial?.id) {
        mutableStateOf(
            initial?.let {
                if (it.amount % 1.0 == 0.0) it.amount.toLong().toString() else it.amount.toString()
            }.orEmpty()
        )
    }
    var type by rememberSaveable(initial?.id) { mutableStateOf(initial?.type ?: "expense") }
    var category by rememberSaveable(initial?.id) {
        mutableStateOf(initial?.category ?: FinanceEngine.EXPENSE_CATEGORIES.first())
    }
    var date by rememberSaveable(initial?.id) {
        mutableStateOf(initial?.date?.ifBlank { DateUtils.todayString() } ?: DateUtils.todayString())
    }
    var paymentMethod by rememberSaveable(initial?.id) {
        mutableStateOf(initial?.paymentMethod ?: defaultPaymentMethod.ifBlank { FinanceEngine.PAYMENT_METHODS.first() })
    }
    var title by rememberSaveable(initial?.id) { mutableStateOf(initial?.title.orEmpty()) }
    var notes by rememberSaveable(initial?.id) { mutableStateOf(initial?.notes.orEmpty()) }
    var showDatePicker by remember { mutableStateOf(false) }

    val categories = if (type == "income") FinanceEngine.INCOME_CATEGORIES else FinanceEngine.EXPENSE_CATEGORIES
    if (category !in categories) {
        category = categories.first()
    }

    val parsedAmount = amountStr.trim().toDoubleOrNull() ?: 0.0
    val canSave = parsedAmount > 0.0

    LaunchedEffect(initial?.id) {
        if (initial == null) {
            delay(100)
            runCatching { focusRequester.requestFocus() }
            keyboardController?.show()
        }
    }

    fun submit() {
        if (!canSave) return
        val base = initial ?: TransactionItem()
        onSave(
            base.copy(
                title = title.trim().ifBlank { category },
                amount = parsedAmount,
                type = type,
                category = category,
                date = date.ifBlank { DateUtils.todayString() },
                paymentMethod = paymentMethod,
                notes = notes.trim()
            )
        )
    }

    if (showDatePicker) {
        val initialMillis = remember(date) {
            val d = DateUtils.parseDate(date) ?: LocalDate.now()
            d.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
        }
        val datePickerState = rememberDatePickerState(initialSelectedDateMillis = initialMillis)
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        datePickerState.selectedDateMillis?.let { millis ->
                            date = Instant.ofEpochMilli(millis).atZone(ZoneOffset.UTC).toLocalDate().toString()
                        }
                        showDatePicker = false
                    }
                ) {
                    Text("OK")
                }
            },
            dismissButton = {
                TextButton(onClick = { showDatePicker = false }) {
                    Text("Cancel")
                }
            }
        ) {
            DatePicker(state = datePickerState)
        }
    }

    Scaffold(
        modifier = Modifier
            .fillMaxSize()
            .testTag("transaction_form_screen"),
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        when {
                            initial != null -> "Edit transaction"
                            type == "income" -> "New income"
                            else -> "New expense"
                        }
                    )
                },
                navigationIcon = {
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.testTag("tx_form_close_button")
                    ) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    TextButton(
                        onClick = { submit() },
                        enabled = canSave,
                        modifier = Modifier.testTag("save_tx_button")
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
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
                .imePadding()
                .padding(vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Amount first with number keyboard
            OutlinedTextField(
                value = amountStr,
                onValueChange = { raw ->
                    if (raw.isEmpty() || raw.matches(Regex("""^\d*\.?\d{0,2}$"""))) {
                        amountStr = raw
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
                    .padding(horizontal = 16.dp)
                    .focusRequester(focusRequester)
                    .testTag("tx_amount_input")
            )

            // Expense / Income toggle
            Row(
                modifier = Modifier.padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilterChip(
                    selected = type == "expense",
                    onClick = { type = "expense" },
                    label = { Text("Expense") },
                    modifier = Modifier.testTag("tx_type_expense_chip")
                )
                FilterChip(
                    selected = type == "income",
                    onClick = { type = "income" },
                    label = { Text("Income") },
                    modifier = Modifier.testTag("tx_type_income_chip")
                )
            }

            // Category
            Text(
                text = "Category",
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                categories.forEach { c ->
                    FilterChip(
                        selected = category == c,
                        onClick = { category = c },
                        label = { Text(c) }
                    )
                }
            }

            // Date using Material DatePicker
            ListItem(
                headlineContent = { Text("Date") },
                supportingContent = {
                    Text(
                        when (date) {
                            DateUtils.todayString() -> "Today · ${DateUtils.formatShortDate(date)}"
                            DateUtils.offsetDateString(-1) -> "Yesterday · ${DateUtils.formatShortDate(date)}"
                            else -> DateUtils.formatShortDate(date)
                        }
                    )
                },
                leadingContent = {
                    Icon(
                        Icons.Outlined.CalendarToday,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                },
                colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { showDatePicker = true }
                    .testTag("tx_date_row")
            )

            // Payment method
            Text(
                text = "Payment method",
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FinanceEngine.PAYMENT_METHODS.forEach { pm ->
                    FilterChip(
                        selected = paymentMethod == pm,
                        onClick = { paymentMethod = pm },
                        label = { Text(pm) }
                    )
                }
            }

            // Optional title and notes
            OutlinedTextField(
                value = title,
                onValueChange = { title = it },
                label = { Text("Title (optional)") },
                placeholder = { Text(category) },
                singleLine = true,
                keyboardOptions = KeyboardOptions(
                    capitalization = KeyboardCapitalization.Sentences,
                    imeAction = ImeAction.Next
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .testTag("tx_title_input")
            )

            OutlinedTextField(
                value = notes,
                onValueChange = { notes = it },
                label = { Text("Notes (optional)") },
                minLines = 2,
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
            )

            Spacer(Modifier.height(24.dp))
        }
    }
}
