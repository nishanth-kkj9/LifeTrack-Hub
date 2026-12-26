package com.aistudio.lifetrackhub.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.outlined.AccountBalanceWallet
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.aistudio.lifetrackhub.domain.BudgetLevel
import com.aistudio.lifetrackhub.domain.BudgetSettings
import com.aistudio.lifetrackhub.domain.CategoryBudgetMonthInput
import com.aistudio.lifetrackhub.domain.DateUtils
import com.aistudio.lifetrackhub.domain.FinanceEngine
import com.aistudio.lifetrackhub.domain.RecurringTransactionItem
import com.aistudio.lifetrackhub.domain.TransactionItem
import com.aistudio.lifetrackhub.ui.components.EmptyStatePanel
import com.aistudio.lifetrackhub.ui.components.SectionCard
import com.aistudio.lifetrackhub.ui.theme.Amber500
import com.aistudio.lifetrackhub.ui.theme.Emerald600
import com.aistudio.lifetrackhub.ui.theme.Indigo600
import com.aistudio.lifetrackhub.ui.theme.Purple600
import com.aistudio.lifetrackhub.ui.theme.Rose600
import com.aistudio.lifetrackhub.ui.theme.Sky500
import com.aistudio.lifetrackhub.ui.theme.Teal700
import java.util.Locale

@Composable
fun FinancesScreen(
    transactions: List<TransactionItem>,
    recurringTransactions: List<RecurringTransactionItem>,
    budget: BudgetSettings,
    lastPaymentMethod: String,
    onAddTransaction: (TransactionItem) -> Unit,
    onUpdateTransaction: (TransactionItem) -> Unit,
    onDeleteTransaction: (String) -> Unit,
    onAddRecurring: (RecurringTransactionItem) -> Unit,
    onDeleteRecurring: (String) -> Unit,
    onUpdateBudget: (BudgetSettings) -> Unit
) {
    var selectedMonth by remember { mutableStateOf(DateUtils.monthKey()) }
    var showAddTx by remember { mutableStateOf(false) }
    var editingTx by remember { mutableStateOf<TransactionItem?>(null) }
    var showBudgetDialog by remember { mutableStateOf(false) }
    var showRecurringDialog by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf("") }
    var summaryPeriod by remember { mutableStateOf("month") } // month, week
    var typeFilter by remember { mutableStateOf("all") } // all, expense, income
    var categoryFilter by remember { mutableStateOf<String?>(null) }

    val today = DateUtils.todayString()
    val weekStart = remember(today) { DateUtils.offsetDateString(-6) }
    val prevMonthKey = remember(selectedMonth) { DateUtils.shiftMonthKey(selectedMonth, -1) }
    val summary = remember(transactions, selectedMonth, today) {
        FinanceEngine.summarizeMonth(transactions, selectedMonth, today)
    }
    val weeklySummary = remember(transactions, weekStart, today) {
        FinanceEngine.summarizeDateRange(transactions, weekStart, today)
    }
    val displayedSummary = if (summaryPeriod == "week") weeklySummary else summary
    val prevSummary = remember(transactions, prevMonthKey, today) {
        FinanceEngine.summarizeMonth(transactions, prevMonthKey, today)
    }
    val budgetStatus = FinanceEngine.budgetStatus(summary.expense, budget.monthlyBudget)
    val monthTxs = remember(transactions, selectedMonth) {
        transactions.filter { it.active && DateUtils.monthKey(it.date) == selectedMonth }
    }
    val availableCategories = remember(monthTxs) {
        monthTxs.map { it.category }.distinct().sorted()
    }
    val filteredTxs = remember(monthTxs, searchQuery, typeFilter, categoryFilter) {
        val q = searchQuery.trim().lowercase(Locale.ROOT)
        monthTxs.filter { tx ->
            val matchesType = typeFilter == "all" || tx.type == typeFilter
            val matchesCat = categoryFilter == null || tx.category == categoryFilter
            val matchesQuery = q.isEmpty() ||
                tx.title.lowercase(Locale.ROOT).contains(q) ||
                tx.category.lowercase(Locale.ROOT).contains(q) ||
                tx.paymentMethod.lowercase(Locale.ROOT).contains(q) ||
                tx.notes.lowercase(Locale.ROOT).contains(q)
            matchesType && matchesCat && matchesQuery
        }
    }
    val groups = remember(filteredTxs, today) { FinanceEngine.groupByDate(filteredTxs, today) }
    val upcomingBills = remember(recurringTransactions, today) {
        FinanceEngine.getUpcomingBills(recurringTransactions, today, 30)
    }

    val chartColors = listOf(Teal700, Indigo600, Amber500, Rose600, Purple600, Sky500, Emerald600)
    val sortedCats = remember(summary.expenseByCategory) {
        summary.expenseByCategory.entries.sortedByDescending { it.value }
    }

    if (showAddTx || editingTx != null) {
        AddTransactionDialog(
            initial = editingTx,
            defaultPaymentMethod = lastPaymentMethod,
            onDismiss = { showAddTx = false; editingTx = null },
            onSave = { tx ->
                if (editingTx == null) onAddTransaction(tx) else onUpdateTransaction(tx)
                showAddTx = false
                editingTx = null
            }
        )
    }
    if (showBudgetDialog) {
        BudgetSettingsDialog(
            initial = budget,
            onDismiss = { showBudgetDialog = false },
            onSave = onUpdateBudget
        )
    }
    if (showRecurringDialog) {
        AddRecurringDialog(
            onDismiss = { showRecurringDialog = false },
            onSave = onAddRecurring
        )
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("finances_screen"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Finances", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    IconButton(onClick = { showBudgetDialog = true }) {
                        Icon(Icons.Outlined.Settings, contentDescription = "Budget settings")
                    }
                    Button(onClick = { showAddTx = true }, modifier = Modifier.testTag("add_transaction_button")) {
                        Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Log")
                    }
                }
            }
        }

        // Month switcher
        item {
            SectionCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = { selectedMonth = DateUtils.shiftMonthKey(selectedMonth, -1) }) {
                        Icon(Icons.AutoMirrored.Rounded.KeyboardArrowLeft, contentDescription = "Previous month")
                    }
                    Text(DateUtils.formatMonthLabel(selectedMonth), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    IconButton(onClick = { selectedMonth = DateUtils.shiftMonthKey(selectedMonth, 1) }) {
                        Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, contentDescription = "Next month")
                    }
                }
            }
        }

        // Summary period toggle + Income / Expense / Net
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    FilterChip(
                        selected = summaryPeriod == "month",
                        onClick = { summaryPeriod = "month" },
                        label = { Text("Month") },
                        modifier = Modifier.testTag("finance_period_month")
                    )
                    FilterChip(
                        selected = summaryPeriod == "week",
                        onClick = { summaryPeriod = "week" },
                        label = { Text("Last 7 Days") },
                        modifier = Modifier.testTag("finance_period_week")
                    )
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    SummaryPill("Income", DateUtils.formatCurrencyInr(displayedSummary.income), Emerald600, Modifier.weight(1f))
                    SummaryPill("Expense", DateUtils.formatCurrencyInr(displayedSummary.expense), Rose600, Modifier.weight(1f))
                    SummaryPill("Net", DateUtils.formatCurrencyInr(displayedSummary.net), if (displayedSummary.net >= 0) Teal700 else Rose600, Modifier.weight(1f))
                }
            }
        }

        // Budget meter
        item {
            SectionCard {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Monthly Budget", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                        Text(
                            if (budget.monthlyBudget > 0) "${budgetStatus.percent}% used" else "Not set",
                            style = MaterialTheme.typography.labelMedium,
                            color = when (budgetStatus.level) {
                                BudgetLevel.OVER -> Rose600
                                BudgetLevel.DANGER -> Rose600
                                BudgetLevel.WARN -> Amber500
                                BudgetLevel.OK -> Emerald600
                            }
                        )
                    }
                    LinearProgressIndicator(
                        progress = { if (budget.monthlyBudget > 0) (budgetStatus.percent / 100f).coerceIn(0f, 1f) else 0f },
                        color = when (budgetStatus.level) {
                            BudgetLevel.OVER, BudgetLevel.DANGER -> Rose600
                            BudgetLevel.WARN -> Amber500
                            BudgetLevel.OK -> Emerald600
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(10.dp)
                            .clip(RoundedCornerShape(999.dp))
                    )
                    Text(
                        text = if (budget.monthlyBudget > 0) {
                            if (budgetStatus.over) "Over by ${DateUtils.formatCurrencyInr(-budgetStatus.remaining)}"
                            else "${DateUtils.formatCurrencyInr(budgetStatus.remaining)} remaining · Goal ${DateUtils.formatCurrencyInr(budget.savingsGoal)}"
                        } else "Tap the gear icon to set monthly and category limits.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        // Category breakdown donut + bar chart using Compose Canvas
        if (sortedCats.isNotEmpty()) {
            item {
                SectionCard {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Text("Spending by Category", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        val totalSpent = sortedCats.sumOf { it.value }.coerceAtLeast(1.0)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(16.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center, modifier = Modifier.size(116.dp)) {
                                Canvas(modifier = Modifier.size(116.dp)) {
                                    val strokeWidth = 20.dp.toPx()
                                    val diameter = size.minDimension - strokeWidth
                                    val topLeft = Offset((size.width - diameter) / 2f, (size.height - diameter) / 2f)
                                    val arcSize = Size(diameter, diameter)
                                    var startAngle = -90f
                                    sortedCats.take(6).forEachIndexed { idx, (_, amount) ->
                                        val sweep = ((amount / totalSpent) * 360.0).toFloat().coerceAtLeast(2f)
                                        drawArc(
                                            color = chartColors[idx % chartColors.size],
                                            startAngle = startAngle,
                                            sweepAngle = (sweep - 2f).coerceAtLeast(1f),
                                            useCenter = false,
                                            topLeft = topLeft,
                                            size = arcSize,
                                            style = Stroke(width = strokeWidth, cap = StrokeCap.Butt)
                                        )
                                        startAngle += sweep
                                    }
                                    val remainingAngle = (270f - startAngle).coerceAtLeast(0f)
                                    if (remainingAngle > 1f) {
                                        drawArc(
                                            color = chartColors[6 % chartColors.size].copy(alpha = 0.65f),
                                            startAngle = startAngle,
                                            sweepAngle = remainingAngle,
                                            useCenter = false,
                                            topLeft = topLeft,
                                            size = arcSize,
                                            style = Stroke(width = strokeWidth, cap = StrokeCap.Butt)
                                        )
                                    }
                                }
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Text("Total", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    Text(
                                        DateUtils.formatCurrencyInr(totalSpent),
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                                sortedCats.take(4).forEachIndexed { idx, (cat, amount) ->
                                    val pct = ((amount / totalSpent) * 100.0).toInt()
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(9.dp)
                                                .clip(RoundedCornerShape(3.dp))
                                                .background(chartColors[idx % chartColors.size])
                                        )
                                        Text(cat, style = MaterialTheme.typography.labelSmall, modifier = Modifier.weight(1f), maxLines = 1)
                                        Text("$pct%", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.SemiBold)
                                    }
                                }
                            }
                        }

                        val maxVal = sortedCats.maxOf { it.value }.coerceAtLeast(1.0)
                        sortedCats.take(6).forEachIndexed { idx, (cat, amount) ->
                            val color = chartColors[idx % chartColors.size]
                            val catLimit = budget.categoryBudgets[cat]
                            val effective = FinanceEngine.categoryAvailable(
                                CategoryBudgetMonthInput(catLimit, prevSummary.expenseByCategory[cat] ?: 0.0),
                                catLimit,
                                budget.rollover
                            )
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text(cat, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Medium)
                                    Text(
                                        buildString {
                                            append(DateUtils.formatCurrencyInr(amount))
                                            if (effective != null) append(" / ${DateUtils.formatCurrencyInr(effective)}")
                                        },
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Canvas(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(8.dp)
                                ) {
                                    drawRoundRect(
                                        color = Color.LightGray.copy(alpha = 0.25f),
                                        cornerRadius = CornerRadius(12f, 12f),
                                        size = size
                                    )
                                    val ratio = (amount / maxVal).toFloat().coerceIn(0f, 1f)
                                    drawRoundRect(
                                        color = color,
                                        cornerRadius = CornerRadius(12f, 12f),
                                        size = Size(size.width * ratio, size.height)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // Recurring Bills section
        item {
            SectionCard {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Recurring (${recurringTransactions.count { it.active }})", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        TextButton(onClick = { showRecurringDialog = true }) { Text("+ Add") }
                    }
                    if (recurringTransactions.none { it.active }) {
                        Text("No recurring subscriptions or rent schedules yet.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    } else {
                        recurringTransactions.filter { it.active }.forEach { r ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("${r.title} (${r.frequency})", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                                    Text("${r.category} · ${DateUtils.formatCurrencyInr(r.amount)}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                IconButton(onClick = { onDeleteRecurring(r.id) }) {
                                    Icon(Icons.Outlined.Delete, contentDescription = "Delete recurring", tint = MaterialTheme.colorScheme.error)
                                }
                            }
                        }
                    }
                    if (upcomingBills.isNotEmpty()) {
                        HorizontalDivider()
                        Text("Upcoming in 30 days", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                        upcomingBills.take(3).forEach { b ->
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text("${b.title} · ${DateUtils.formatShortDate(b.date)}", style = MaterialTheme.typography.bodySmall)
                                Text(DateUtils.formatCurrencyInr(b.amount), style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold)
                            }
                        }
                    }
                }
            }
        }

        // Search & Filter Ledger
        item {
            SectionCard {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null) },
                        trailingIcon = {
                            if (searchQuery.isNotEmpty()) {
                                IconButton(onClick = { searchQuery = "" }) {
                                    Icon(Icons.Outlined.Close, contentDescription = "Clear search")
                                }
                            }
                        },
                        placeholder = { Text("Search title, category, method...") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("finance_search_input")
                    )
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        listOf("all" to "All", "expense" to "Expenses", "income" to "Income").forEach { (id, label) ->
                            FilterChip(
                                selected = typeFilter == id,
                                onClick = { typeFilter = id },
                                label = { Text(label) },
                                modifier = Modifier.testTag("finance_type_$id")
                            )
                        }
                        if (availableCategories.isNotEmpty()) {
                            availableCategories.forEach { cat ->
                                FilterChip(
                                    selected = categoryFilter == cat,
                                    onClick = { categoryFilter = if (categoryFilter == cat) null else cat },
                                    label = { Text(cat) }
                                )
                            }
                        }
                    }
                }
            }
        }

        // Date-grouped Ledger
        if (groups.isEmpty()) {
            item {
                EmptyStatePanel(
                    icon = Icons.Outlined.AccountBalanceWallet,
                    title = if (monthTxs.isEmpty()) "No transactions this month" else "No matching transactions",
                    description = if (monthTxs.isEmpty()) "Log expenses or income via UPI, Card, Cash, or Bank Transfer." else "Try clearing your search or filter chips.",
                    actionLabel = if (monthTxs.isEmpty()) "Log Transaction" else "Clear Filters",
                    onAction = {
                        if (monthTxs.isEmpty()) showAddTx = true
                        else {
                            searchQuery = ""
                            typeFilter = "all"
                            categoryFilter = null
                        }
                    }
                )
            }
        } else {
            groups.forEach { g ->
                item(key = "hdr-${g.key}") {
                    Text(g.label, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                }
                items(g.items, key = { it.id }) { tx ->
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .clickable { editingTx = tx }
                            .testTag("transaction_item_card"),
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                    ) {
                        Row(
                            modifier = Modifier.padding(start = 14.dp, top = 10.dp, bottom = 10.dp, end = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(tx.title, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                                Text(
                                    buildString {
                                        append("${tx.category} · ${tx.paymentMethod}")
                                        if (tx.notes.isNotBlank()) append(" · ${tx.notes}")
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Text(
                                text = "${if (tx.type == "income") "+" else "-"}${DateUtils.formatCurrencyInr(tx.amount)}",
                                color = if (tx.type == "income") Emerald600 else Rose600,
                                fontWeight = FontWeight.Bold,
                                style = MaterialTheme.typography.bodyMedium
                            )
                            IconButton(onClick = { editingTx = tx }) {
                                Icon(Icons.Outlined.Edit, contentDescription = "Edit transaction", tint = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            IconButton(onClick = { onDeleteTransaction(tx.id) }) {
                                Icon(Icons.Outlined.Delete, contentDescription = "Delete transaction", tint = MaterialTheme.colorScheme.onSurfaceVariant)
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
private fun SummaryPill(label: String, value: String, color: Color, modifier: Modifier = Modifier) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(value, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = color)
        }
    }
}

@Composable
private fun AddTransactionDialog(
    initial: TransactionItem? = null,
    defaultPaymentMethod: String,
    onDismiss: () -> Unit,
    onSave: (TransactionItem) -> Unit
) {
    var type by remember(initial) { mutableStateOf(initial?.type ?: "expense") }
    var title by remember(initial) { mutableStateOf(initial?.title ?: "") }
    var amountStr by remember(initial) {
        mutableStateOf(
            initial?.let {
                if (it.amount % 1.0 == 0.0) it.amount.toLong().toString() else it.amount.toString()
            }.orEmpty()
        )
    }
    var category by remember(initial) { mutableStateOf(initial?.category ?: FinanceEngine.EXPENSE_CATEGORIES.first()) }
    var paymentMethod by remember(initial) { mutableStateOf(initial?.paymentMethod ?: defaultPaymentMethod.ifBlank { "UPI" }) }
    var date by remember(initial) { mutableStateOf(initial?.date ?: DateUtils.todayString()) }
    var notes by remember(initial) { mutableStateOf(initial?.notes ?: "") }

    val cats = if (type == "income") FinanceEngine.INCOME_CATEGORIES else FinanceEngine.EXPENSE_CATEGORIES
    if (category !in cats) category = cats.first()

    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(
            modifier = Modifier.fillMaxWidth().padding(16.dp),
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surface
        ) {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()).padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(if (initial == null) "Log Transaction" else "Edit Transaction", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(selected = type == "expense", onClick = { type = "expense" }, label = { Text("Expense") })
                    FilterChip(selected = type == "income", onClick = { type = "income" }, label = { Text("Income") })
                }
                OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("Title") }, singleLine = true, modifier = Modifier.fillMaxWidth().testTag("tx_title_input"))
                OutlinedTextField(
                    value = amountStr,
                    onValueChange = { amountStr = it },
                    label = { Text("Amount (₹)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("tx_amount_input")
                )
                Text("Category", style = MaterialTheme.typography.labelLarge)
                Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    cats.forEach { c -> FilterChip(selected = category == c, onClick = { category = c }, label = { Text(c) }) }
                }
                Text("Payment Method", style = MaterialTheme.typography.labelLarge)
                Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    FinanceEngine.PAYMENT_METHODS.forEach { pm ->
                        FilterChip(selected = paymentMethod == pm, onClick = { paymentMethod = pm }, label = { Text(pm) })
                    }
                }
                OutlinedTextField(value = date, onValueChange = { date = it }, label = { Text("Date (YYYY-MM-DD)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = notes, onValueChange = { notes = it }, label = { Text("Notes (optional)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    TextButton(onClick = onDismiss) { Text("Cancel") }
                    Button(
                        onClick = {
                            val amt = amountStr.toDoubleOrNull() ?: 0.0
                            if (title.isNotBlank() && amt > 0.0) {
                                val next = (initial ?: TransactionItem()).copy(
                                    title = title.trim(),
                                    amount = amt,
                                    type = type,
                                    category = category,
                                    date = date.trim(),
                                    paymentMethod = paymentMethod,
                                    notes = notes.trim()
                                )
                                onSave(next)
                                onDismiss()
                            }
                        },
                        enabled = title.isNotBlank() && (amountStr.toDoubleOrNull() ?: 0.0) > 0.0,
                        modifier = Modifier.testTag("save_tx_button")
                    ) { Text(if (initial == null) "Save" else "Update") }
                }
            }
        }
    }
}

@Composable
private fun BudgetSettingsDialog(
    initial: BudgetSettings,
    onDismiss: () -> Unit,
    onSave: (BudgetSettings) -> Unit
) {
    var monthly by remember { mutableStateOf(if (initial.monthlyBudget > 0) initial.monthlyBudget.toInt().toString() else "") }
    var savings by remember { mutableStateOf(if (initial.savingsGoal > 0) initial.savingsGoal.toInt().toString() else "") }
    var rollover by remember { mutableStateOf(initial.rollover) }
    var catName by remember { mutableStateOf(FinanceEngine.EXPENSE_CATEGORIES.first()) }
    var catAmount by remember { mutableStateOf("") }
    var catMap by remember { mutableStateOf(initial.categoryBudgets) }

    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(
            modifier = Modifier.fillMaxWidth().padding(16.dp),
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surface
        ) {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()).padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text("Budget Settings", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                OutlinedTextField(value = monthly, onValueChange = { monthly = it }, label = { Text("Monthly Budget (₹)") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = savings, onValueChange = { savings = it }, label = { Text("Savings Goal (₹)") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true, modifier = Modifier.fillMaxWidth())
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("Rollover category budgets", style = MaterialTheme.typography.bodyMedium)
                    Switch(checked = rollover, onCheckedChange = { rollover = it })
                }
                HorizontalDivider()
                Text("Category Limit", style = MaterialTheme.typography.labelLarge)
                Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    FinanceEngine.EXPENSE_CATEGORIES.take(8).forEach { c ->
                        FilterChip(selected = catName == c, onClick = { catName = c }, label = { Text(c) })
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(value = catAmount, onValueChange = { catAmount = it }, label = { Text("Limit ₹") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true, modifier = Modifier.weight(1f))
                    OutlinedButton(onClick = {
                        val v = catAmount.toDoubleOrNull()
                        if (v != null && v >= 0) {
                            catMap = catMap + (catName to v)
                            catAmount = ""
                        }
                    }) { Text("Set") }
                }
                catMap.forEach { (k, v) ->
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(k, style = MaterialTheme.typography.bodySmall)
                        Text(DateUtils.formatCurrencyInr(v), style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold)
                    }
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    TextButton(onClick = onDismiss) { Text("Cancel") }
                    Button(onClick = {
                        onSave(BudgetSettings(monthly.toDoubleOrNull() ?: 0.0, savings.toDoubleOrNull() ?: 0.0, catMap, rollover))
                        onDismiss()
                    }) { Text("Save") }
                }
            }
        }
    }
}

@Composable
private fun AddRecurringDialog(
    onDismiss: () -> Unit,
    onSave: (RecurringTransactionItem) -> Unit
) {
    var title by remember { mutableStateOf("") }
    var amount by remember { mutableStateOf("") }
    var frequency by remember { mutableStateOf("monthly") }
    var category by remember { mutableStateOf("Subscriptions") }

    Dialog(onDismissRequest = onDismiss) {
        Surface(shape = RoundedCornerShape(24.dp), color = MaterialTheme.colorScheme.surface) {
            Column(modifier = Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("New Recurring Bill", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("Name") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = amount, onValueChange = { amount = it }, label = { Text("Amount (₹)") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true, modifier = Modifier.fillMaxWidth())
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(selected = frequency == "monthly", onClick = { frequency = "monthly" }, label = { Text("Monthly") })
                    FilterChip(selected = frequency == "weekly", onClick = { frequency = "weekly" }, label = { Text("Weekly") })
                }
                OutlinedTextField(value = category, onValueChange = { category = it }, label = { Text("Category") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    TextButton(onClick = onDismiss) { Text("Cancel") }
                    Button(
                        onClick = {
                            val amt = amount.toDoubleOrNull() ?: 0.0
                            if (title.isNotBlank() && amt > 0) {
                                onSave(RecurringTransactionItem(title = title.trim(), amount = amt, category = category.trim().ifBlank { "Subscriptions" }, frequency = frequency, dayOfMonth = null, startDate = DateUtils.todayString()))
                                onDismiss()
                            }
                        },
                        enabled = title.isNotBlank() && (amount.toDoubleOrNull() ?: 0.0) > 0
                    ) { Text("Add") }
                }
            }
        }
    }
}
