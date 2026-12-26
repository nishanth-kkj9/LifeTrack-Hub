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
import androidx.compose.material.icons.outlined.CalendarToday
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.EventRepeat
import androidx.compose.material.icons.outlined.PieChart
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.Button
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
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
import com.aistudio.lifetrackhub.ui.components.SectionHeader
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import java.util.Locale

private val MONEY_TABS = listOf(
    "transactions" to "Transactions",
    "budgets" to "Budgets",
    "recurring" to "Recurring"
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FinancesScreen(
    transactions: List<TransactionItem>,
    recurringTransactions: List<RecurringTransactionItem>,
    budget: BudgetSettings,
    onAddTransactionClick: () -> Unit,
    onEditTransaction: (TransactionItem) -> Unit,
    onDeleteTransaction: (String) -> Unit,
    onAddRecurring: (RecurringTransactionItem) -> Unit,
    onDeleteRecurring: (String) -> Unit,
    onUpdateBudget: (BudgetSettings) -> Unit
) {
    var selectedMonth by rememberSaveable { mutableStateOf(DateUtils.monthKey()) }
    var activeTab by rememberSaveable { mutableStateOf("transactions") }
    var showBudgetDialog by remember { mutableStateOf(false) }
    var showRecurringDialog by remember { mutableStateOf(false) }
    var searchQuery by rememberSaveable { mutableStateOf("") }
    var typeFilter by rememberSaveable { mutableStateOf("all") }
    var categoryFilter by rememberSaveable { mutableStateOf<String?>(null) }

    val today = DateUtils.todayString()
    val prevMonthKey = remember(selectedMonth) { DateUtils.shiftMonthKey(selectedMonth, -1) }
    val summary = remember(transactions, selectedMonth, today) {
        FinanceEngine.summarizeMonth(transactions, selectedMonth, today)
    }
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
    val activeRecurring = remember(recurringTransactions) { recurringTransactions.filter { it.active } }
    val upcomingBills = remember(recurringTransactions, today) {
        FinanceEngine.getUpcomingBills(recurringTransactions, today, 30)
    }
    val sortedCats = remember(summary.expenseByCategory) {
        summary.expenseByCategory.entries.sortedByDescending { it.value }
    }
    val budgetCategoryKeys = remember(sortedCats, budget.categoryBudgets) {
        val keys = sortedCats.map { it.key }.toMutableList()
        budget.categoryBudgets.keys.sorted().forEach { k ->
            if (k !in keys) keys.add(k)
        }
        keys
    }

    val colorScheme = MaterialTheme.colorScheme
    val chartColors = remember(colorScheme) {
        listOf(
            colorScheme.primary,
            colorScheme.tertiary,
            colorScheme.secondary,
            colorScheme.error,
            colorScheme.primary.copy(alpha = 0.6f),
            colorScheme.tertiary.copy(alpha = 0.6f),
            colorScheme.secondary.copy(alpha = 0.6f)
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

    val selectedTabIndex = MONEY_TABS.indexOfFirst { it.first == activeTab }.coerceAtLeast(0)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .testTag("finances_screen")
    ) {
        // Month switcher
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(
                onClick = { selectedMonth = DateUtils.shiftMonthKey(selectedMonth, -1) },
                modifier = Modifier.testTag("money_prev_month_button")
            ) {
                Icon(Icons.AutoMirrored.Rounded.KeyboardArrowLeft, contentDescription = "Previous month")
            }
            Text(
                text = DateUtils.formatMonthLabel(selectedMonth),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
            IconButton(
                onClick = { selectedMonth = DateUtils.shiftMonthKey(selectedMonth, 1) },
                modifier = Modifier.testTag("money_next_month_button")
            ) {
                Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, contentDescription = "Next month")
            }
        }

        // Single summary card: income, expense, balance, and budget
        SectionCard(
            modifier = Modifier
                .padding(horizontal = 16.dp)
                .padding(bottom = 8.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    SummaryMetric(
                        label = "Income",
                        value = DateUtils.formatCurrencyInr(summary.income),
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.weight(1f)
                    )
                    SummaryMetric(
                        label = "Expense",
                        value = DateUtils.formatCurrencyInr(summary.expense),
                        color = MaterialTheme.colorScheme.error,
                        modifier = Modifier.weight(1f)
                    )
                    SummaryMetric(
                        label = "Balance",
                        value = DateUtils.formatCurrencyInr(summary.net),
                        color = if (summary.net >= 0) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.error,
                        modifier = Modifier.weight(1f)
                    )
                }

                val hasBudget = budget.monthlyBudget > 0.0
                val budgetColor = when (budgetStatus.level) {
                    BudgetLevel.OVER, BudgetLevel.DANGER -> MaterialTheme.colorScheme.error
                    BudgetLevel.WARN -> MaterialTheme.colorScheme.tertiary
                    BudgetLevel.OK -> MaterialTheme.colorScheme.primary
                }
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(8.dp))
                        .clickable { showBudgetDialog = true }
                        .padding(vertical = 4.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = if (hasBudget) {
                                "Budget · ${DateUtils.formatCurrencyInr(budget.monthlyBudget)}"
                            } else {
                                "Monthly budget"
                            },
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = if (hasBudget) "${budgetStatus.percent}% used" else "Set budget",
                            style = MaterialTheme.typography.labelMedium,
                            color = if (hasBudget) budgetColor else MaterialTheme.colorScheme.primary
                        )
                    }
                    LinearProgressIndicator(
                        progress = { if (hasBudget) (budgetStatus.percent / 100f).coerceIn(0f, 1f) else 0f },
                        color = budgetColor,
                        trackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(6.dp)
                            .clip(RoundedCornerShape(999.dp))
                    )
                    Text(
                        text = when {
                            !hasBudget -> "Tap to set monthly and category limits"
                            budgetStatus.over -> "Over by ${DateUtils.formatCurrencyInr(-budgetStatus.remaining)}"
                            else -> "${DateUtils.formatCurrencyInr(budgetStatus.remaining)} left · Goal ${DateUtils.formatCurrencyInr(budget.savingsGoal)}"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = if (budgetStatus.over) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        // PrimaryTabRow: Transactions, Budgets, Recurring
        PrimaryTabRow(
            selectedTabIndex = selectedTabIndex,
            containerColor = MaterialTheme.colorScheme.background
        ) {
            MONEY_TABS.forEachIndexed { idx, (id, label) ->
                Tab(
                    selected = selectedTabIndex == idx,
                    onClick = { activeTab = id },
                    text = { Text(label, maxLines = 1) },
                    modifier = Modifier.testTag("money_tab_$id")
                )
            }
        }

        LazyColumn(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
            contentPadding = PaddingValues(bottom = 96.dp)
        ) {
            when (activeTab) {
                "transactions" -> {
                    item {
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
                            placeholder = { Text("Search transactions") },
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 8.dp)
                                .testTag("finance_search_input")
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
                            listOf("all" to "All", "expense" to "Expenses", "income" to "Income").forEach { (id, label) ->
                                FilterChip(
                                    selected = typeFilter == id,
                                    onClick = { typeFilter = id },
                                    label = { Text(label) },
                                    modifier = Modifier.testTag("finance_type_$id")
                                )
                            }
                            availableCategories.forEach { cat ->
                                FilterChip(
                                    selected = categoryFilter == cat,
                                    onClick = { categoryFilter = if (categoryFilter == cat) null else cat },
                                    label = { Text(cat) }
                                )
                            }
                        }
                    }

                    if (groups.isEmpty()) {
                        item {
                            val hasFilter = searchQuery.isNotBlank() || typeFilter != "all" || categoryFilter != null
                            EmptyStatePanel(
                                icon = Icons.Outlined.AccountBalanceWallet,
                                title = if (hasFilter) "No matching transactions" else "No transactions this month",
                                description = if (hasFilter) {
                                    "Clear your search or filters to view all entries."
                                } else {
                                    "Tap + to log an expense or income."
                                },
                                actionLabel = if (hasFilter) "Reset filters" else "Add expense",
                                onAction = {
                                    if (hasFilter) {
                                        searchQuery = ""
                                        typeFilter = "all"
                                        categoryFilter = null
                                    } else {
                                        onAddTransactionClick()
                                    }
                                }
                            )
                        }
                    } else {
                        groups.forEach { g ->
                            item(key = "hdr-${g.key}") {
                                Spacer(Modifier.height(8.dp))
                                SectionHeader(title = g.label)
                            }
                            items(g.items, key = { it.id }) { tx ->
                                SwipeableTransactionRow(
                                    tx = tx,
                                    onClick = { onEditTransaction(tx) },
                                    onDelete = { onDeleteTransaction(tx.id) }
                                )
                            }
                        }
                    }
                }

                "budgets" -> {
                    item {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(start = 16.dp, end = 8.dp, top = 8.dp, bottom = 4.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Spending by category",
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                            TextButton(
                                onClick = { showBudgetDialog = true },
                                modifier = Modifier.testTag("edit_budget_button")
                            ) {
                                Icon(Icons.Outlined.Settings, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Edit limits")
                            }
                        }
                    }

                    if (sortedCats.isEmpty() && budgetCategoryKeys.isEmpty()) {
                        item {
                            EmptyStatePanel(
                                icon = Icons.Outlined.PieChart,
                                title = "No spending yet",
                                description = "Add expenses to see your category breakdown, or set monthly limits now.",
                                actionLabel = "Set budget",
                                onAction = { showBudgetDialog = true }
                            )
                        }
                    } else {
                        if (sortedCats.isNotEmpty()) {
                            item {
                                val totalSpent = sortedCats.sumOf { it.value }.coerceAtLeast(1.0)
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 16.dp, vertical = 12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(20.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center, modifier = Modifier.size(120.dp)) {
                                        Canvas(modifier = Modifier.size(120.dp)) {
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
                                                    color = chartColors[6 % chartColors.size].copy(alpha = 0.55f),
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
                                            Text(
                                                text = "Spent",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                            Text(
                                                text = DateUtils.formatCurrencyInr(totalSpent),
                                                style = MaterialTheme.typography.labelLarge,
                                                color = MaterialTheme.colorScheme.onSurface
                                            )
                                        }
                                    }
                                    Column(
                                        modifier = Modifier.weight(1f),
                                        verticalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        sortedCats.take(5).forEachIndexed { idx, (cat, amount) ->
                                            val pct = ((amount / totalSpent) * 100.0).toInt()
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                                            ) {
                                                Box(
                                                    modifier = Modifier
                                                        .size(10.dp)
                                                        .clip(RoundedCornerShape(3.dp))
                                                        .background(chartColors[idx % chartColors.size])
                                                )
                                                Text(
                                                    text = cat,
                                                    style = MaterialTheme.typography.bodySmall,
                                                    modifier = Modifier.weight(1f),
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                                Text(
                                                    text = "$pct%",
                                                    style = MaterialTheme.typography.labelMedium,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                        }
                                    }
                                }
                                HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp))
                            }
                        }

                        item {
                            Spacer(Modifier.height(8.dp))
                            SectionHeader(title = "Categories")
                        }
                        val maxSpent = sortedCats.maxOfOrNull { it.value }?.coerceAtLeast(1.0) ?: 1.0
                        items(budgetCategoryKeys, key = { "cat-$it" }) { cat ->
                            val idx = sortedCats.indexOfFirst { it.key == cat }.coerceAtLeast(0)
                            val spent = summary.expenseByCategory[cat] ?: 0.0
                            val catLimit = budget.categoryBudgets[cat]
                            val effectiveLimit = FinanceEngine.categoryAvailable(
                                CategoryBudgetMonthInput(catLimit, prevSummary.expenseByCategory[cat] ?: 0.0),
                                catLimit,
                                budget.rollover
                            )
                            val over = effectiveLimit != null && spent > effectiveLimit
                            val ratio = when {
                                effectiveLimit != null && effectiveLimit > 0.0 -> (spent / effectiveLimit).toFloat().coerceIn(0f, 1f)
                                else -> (spent / maxSpent).toFloat().coerceIn(0f, 1f)
                            }
                            val barColor = if (over) MaterialTheme.colorScheme.error else chartColors[idx % chartColors.size]
                            ListItem(
                                headlineContent = {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = cat,
                                            style = MaterialTheme.typography.bodyLarge,
                                            modifier = Modifier.weight(1f),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = buildString {
                                                append(DateUtils.formatCurrencyInr(spent))
                                                if (effectiveLimit != null) append(" / ${DateUtils.formatCurrencyInr(effectiveLimit)}")
                                            },
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = if (over) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                },
                                supportingContent = {
                                    LinearProgressIndicator(
                                        progress = { ratio },
                                        color = barColor,
                                        trackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(top = 6.dp)
                                            .height(4.dp)
                                            .clip(RoundedCornerShape(999.dp))
                                    )
                                },
                                colors = ListItemDefaults.colors(containerColor = Color.Transparent)
                            )
                            HorizontalDivider(
                                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f),
                                modifier = Modifier.padding(horizontal = 16.dp)
                            )
                        }
                    }
                }

                "recurring" -> {
                    item {
                        SectionHeader(
                            title = "Schedules (${activeRecurring.size})",
                            actionLabel = "Add",
                            onAction = { showRecurringDialog = true },
                            modifier = Modifier.padding(top = 8.dp)
                        )
                    }
                    if (activeRecurring.isEmpty()) {
                        item {
                            EmptyStatePanel(
                                icon = Icons.Outlined.EventRepeat,
                                title = "No recurring bills",
                                description = "Add rent, subscriptions, or weekly expenses to track upcoming bills.",
                                actionLabel = "Add recurring bill",
                                onAction = { showRecurringDialog = true }
                            )
                        }
                    } else {
                        items(activeRecurring, key = { "rec-${it.id}" }) { r ->
                            ListItem(
                                headlineContent = { Text(r.title, style = MaterialTheme.typography.bodyLarge) },
                                supportingContent = {
                                    Text(
                                        "${r.category} · ${r.frequency.replaceFirstChar { it.uppercase() }}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                },
                                trailingContent = {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Text(
                                            text = DateUtils.formatCurrencyInr(r.amount),
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                        IconButton(onClick = { onDeleteRecurring(r.id) }) {
                                            Icon(
                                                Icons.Outlined.Delete,
                                                contentDescription = "Delete ${r.title}",
                                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                },
                                colors = ListItemDefaults.colors(containerColor = Color.Transparent)
                            )
                            HorizontalDivider(
                                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f),
                                modifier = Modifier.padding(horizontal = 16.dp)
                            )
                        }
                    }

                    if (upcomingBills.isNotEmpty()) {
                        item {
                            Spacer(Modifier.height(12.dp))
                            SectionHeader(title = "Upcoming in 30 days")
                        }
                        items(upcomingBills, key = { "bill-${it.key}" }) { b ->
                            ListItem(
                                headlineContent = { Text(b.title, style = MaterialTheme.typography.bodyLarge) },
                                supportingContent = {
                                    Text(
                                        "${DateUtils.formatShortDate(b.date)} · ${b.category}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                },
                                trailingContent = {
                                    Text(
                                        text = DateUtils.formatCurrencyInr(b.amount),
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                },
                                colors = ListItemDefaults.colors(containerColor = Color.Transparent)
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
private fun SummaryMetric(
    label: String,
    value: String,
    color: Color,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            text = value,
            style = MaterialTheme.typography.titleMedium,
            color = color,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SwipeableTransactionRow(
    tx: TransactionItem,
    onClick: () -> Unit,
    onDelete: () -> Unit
) {
    val dismissState = rememberSwipeToDismissBoxState()
    LaunchedEffect(dismissState.currentValue) {
        if (dismissState.currentValue == SwipeToDismissBoxValue.EndToStart) {
            onDelete()
            dismissState.snapTo(SwipeToDismissBoxValue.Settled)
        }
    }

    SwipeToDismissBox(
        state = dismissState,
        enableDismissFromStartToEnd = false,
        enableDismissFromEndToStart = true,
        backgroundContent = {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(MaterialTheme.colorScheme.errorContainer)
                    .padding(horizontal = 20.dp),
                contentAlignment = Alignment.CenterEnd
            ) {
                Icon(
                    imageVector = Icons.Outlined.Delete,
                    contentDescription = "Delete transaction",
                    tint = MaterialTheme.colorScheme.onErrorContainer
                )
            }
        }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(MaterialTheme.colorScheme.background)
        ) {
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
                        text = buildString {
                            append(tx.category)
                            append(" · ")
                            append(tx.paymentMethod)
                            if (tx.notes.isNotBlank()) append(" · ${tx.notes}")
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                },
                trailingContent = {
                    Text(
                        text = "${if (tx.type == "income") "+" else "-"}${DateUtils.formatCurrencyInr(tx.amount)}",
                        style = MaterialTheme.typography.bodyLarge,
                        color = if (tx.type == "income") MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error
                    )
                },
                colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(onClick = onClick)
                    .testTag("transaction_item_card")
            )
            HorizontalDivider(
                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f),
                modifier = Modifier.padding(horizontal = 16.dp)
            )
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
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surface
        ) {
            Column(
                modifier = Modifier
                    .verticalScroll(rememberScrollState())
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text("Budget settings", style = MaterialTheme.typography.titleLarge)
                OutlinedTextField(
                    value = monthly,
                    onValueChange = { monthly = it },
                    label = { Text("Monthly budget (₹)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = savings,
                    onValueChange = { savings = it },
                    label = { Text("Savings goal (₹)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Rollover category budgets", style = MaterialTheme.typography.bodyMedium)
                    Switch(checked = rollover, onCheckedChange = { rollover = it })
                }
                HorizontalDivider()
                Text("Category limits", style = MaterialTheme.typography.labelLarge)
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FinanceEngine.EXPENSE_CATEGORIES.forEach { c ->
                        FilterChip(selected = catName == c, onClick = { catName = c }, label = { Text(c) })
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(
                        value = catAmount,
                        onValueChange = { catAmount = it },
                        label = { Text("Limit (₹)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedButton(onClick = {
                        val v = catAmount.toDoubleOrNull()
                        if (v != null && v >= 0) {
                            catMap = catMap + (catName to v)
                            catAmount = ""
                        }
                    }) {
                        Text("Set")
                    }
                }
                catMap.entries.sortedBy { it.key }.forEach { (k, v) ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(k, style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
                        Text(DateUtils.formatCurrencyInr(v), style = MaterialTheme.typography.bodySmall)
                        IconButton(onClick = { catMap = catMap - k }) {
                            Icon(Icons.Outlined.Close, contentDescription = "Remove $k limit")
                        }
                    }
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    TextButton(onClick = onDismiss) { Text("Cancel") }
                    Button(onClick = {
                        onSave(
                            BudgetSettings(
                                monthlyBudget = monthly.toDoubleOrNull() ?: 0.0,
                                savingsGoal = savings.toDoubleOrNull() ?: 0.0,
                                categoryBudgets = catMap,
                                rollover = rollover
                            )
                        )
                        onDismiss()
                    }) {
                        Text("Save")
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AddRecurringDialog(
    onDismiss: () -> Unit,
    onSave: (RecurringTransactionItem) -> Unit
) {
    var title by remember { mutableStateOf("") }
    var amount by remember { mutableStateOf("") }
    var frequency by remember { mutableStateOf("monthly") }
    var category by remember { mutableStateOf("Subscriptions") }
    var startDate by remember { mutableStateOf(DateUtils.todayString()) }
    var showDatePicker by remember { mutableStateOf(false) }

    if (showDatePicker) {
        val initialMillis = remember(startDate) {
            val d = DateUtils.parseDate(startDate) ?: LocalDate.now()
            d.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
        }
        val datePickerState = rememberDatePickerState(initialSelectedDateMillis = initialMillis)
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        datePickerState.selectedDateMillis?.let { millis ->
                            startDate = Instant.ofEpochMilli(millis).atZone(ZoneOffset.UTC).toLocalDate().toString()
                        }
                        showDatePicker = false
                    }
                ) {
                    Text("OK")
                }
            },
            dismissButton = {
                TextButton(onClick = { showDatePicker = false }) { Text("Cancel") }
            }
        ) {
            DatePicker(state = datePickerState)
        }
    }

    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surface
        ) {
            Column(
                modifier = Modifier
                    .verticalScroll(rememberScrollState())
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text("New recurring bill", style = MaterialTheme.typography.titleLarge)
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = amount,
                    onValueChange = { raw ->
                        if (raw.isEmpty() || raw.matches(Regex("""^\d*\.?\d{0,2}$"""))) {
                            amount = raw
                        }
                    },
                    label = { Text("Amount (₹)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(selected = frequency == "monthly", onClick = { frequency = "monthly" }, label = { Text("Monthly") })
                    FilterChip(selected = frequency == "weekly", onClick = { frequency = "weekly" }, label = { Text("Weekly") })
                }
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FinanceEngine.EXPENSE_CATEGORIES.forEach { c ->
                        FilterChip(selected = category == c, onClick = { category = c }, label = { Text(c) })
                    }
                }
                ListItem(
                    headlineContent = { Text("Start date") },
                    supportingContent = { Text(DateUtils.formatShortDate(startDate)) },
                    leadingContent = { Icon(Icons.Outlined.CalendarToday, contentDescription = null) },
                    colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { showDatePicker = true }
                )
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    TextButton(onClick = onDismiss) { Text("Cancel") }
                    Button(
                        onClick = {
                            val amt = amount.toDoubleOrNull() ?: 0.0
                            if (title.isNotBlank() && amt > 0.0) {
                                onSave(
                                    RecurringTransactionItem(
                                        title = title.trim(),
                                        amount = amt,
                                        category = category,
                                        frequency = frequency,
                                        dayOfMonth = null,
                                        startDate = startDate
                                    )
                                )
                                onDismiss()
                            }
                        },
                        enabled = title.isNotBlank() && (amount.toDoubleOrNull() ?: 0.0) > 0.0
                    ) {
                        Text("Add")
                    }
                }
            }
        }
    }
}
