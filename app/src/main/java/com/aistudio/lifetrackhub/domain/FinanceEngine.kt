package com.aistudio.lifetrackhub.domain

import java.time.LocalDate
import java.time.YearMonth
import kotlin.math.roundToInt

enum class BudgetLevel { OK, WARN, DANGER, OVER }

data class MonthSummary(
    val income: Double,
    val expense: Double,
    val net: Double,
    val expenseByCategory: Map<String, Double>,
    val count: Int
)

data class BudgetStatusResult(
    val percent: Int,
    val remaining: Double,
    val over: Boolean,
    val level: BudgetLevel
)

data class TransactionDateGroup(
    val key: String,
    val label: String,
    val date: String? = null,
    val isUpcoming: Boolean = false,
    val items: List<TransactionItem>
)

data class CategoryBudgetMonthInput(
    val limit: Double?,
    val spent: Double
)

data class UpcomingBillItem(
    val key: String,
    val scheduleId: String,
    val title: String,
    val amount: Double,
    val category: String,
    val paymentMethod: String,
    val frequency: String,
    val date: String
)

data class RecurringMaterializationResult(
    val transactions: List<TransactionItem>,
    val recurringTransactions: List<RecurringTransactionItem>,
    val generatedCount: Int,
    val changed: Boolean
)

object FinanceEngine {
    val EXPENSE_CATEGORIES = listOf(
        "Food & Dining",
        "Groceries",
        "Housing & Rent",
        "Tuition & Education",
        "Books & Supplies",
        "Transportation",
        "Travel",
        "Bills & Utilities",
        "Mobile & Internet",
        "Subscriptions",
        "Entertainment",
        "Shopping",
        "Health & Wellness",
        "Fees & Fines",
        "Other"
    )

    val INCOME_CATEGORIES = listOf(
        "Salary & Wages",
        "Freelance & Gigs",
        "Allowance & Grants",
        "Investments & Savings",
        "Other"
    )

    val PAYMENT_METHODS = listOf(
        "UPI",
        "Card",
        "Cash",
        "Bank Transfer",
        "Online Wallet",
        "Other"
    )

    private fun roundMoney(value: Double): Double = (value * 100.0).roundToInt() / 100.0

    fun summarizeMonth(
        transactions: List<TransactionItem>,
        targetMonth: String,
        todayStr: String = DateUtils.todayString()
    ): MonthSummary = summarizeTransactions(transactions, todayStr, DateUtils.monthKey(targetMonth))

    fun summarizeAllTime(
        transactions: List<TransactionItem>,
        todayStr: String = DateUtils.todayString()
    ): MonthSummary = summarizeTransactions(transactions, todayStr, null)

    fun summarizeDateRange(
        transactions: List<TransactionItem>,
        startDate: String,
        endDate: String
    ): MonthSummary {
        var income = 0.0
        var expense = 0.0
        var count = 0
        val byCat = linkedMapOf<String, Double>()

        for (tx in transactions) {
            if (!tx.active) continue
            if (tx.date.isBlank() || tx.date < startDate || tx.date > endDate) continue
            if (!tx.amount.isFinite()) continue

            count++
            if (tx.type == "income") {
                income += tx.amount
            } else if (tx.type == "expense") {
                expense += tx.amount
                val cat = tx.category.ifBlank { "Other" }
                byCat[cat] = roundMoney((byCat[cat] ?: 0.0) + tx.amount)
            }
        }

        val roundedIncome = roundMoney(income)
        val roundedExpense = roundMoney(expense)
        return MonthSummary(
            income = roundedIncome,
            expense = roundedExpense,
            net = roundMoney(roundedIncome - roundedExpense),
            expenseByCategory = byCat,
            count = count
        )
    }

    private fun summarizeTransactions(
        transactions: List<TransactionItem>,
        todayStr: String,
        targetMonth: String?
    ): MonthSummary {
        var income = 0.0
        var expense = 0.0
        var count = 0
        val byCat = linkedMapOf<String, Double>()

        for (tx in transactions) {
            if (!tx.active) continue
            if (tx.date.isBlank() || tx.date > todayStr) continue
            if (targetMonth != null && DateUtils.monthKey(tx.date) != targetMonth) continue
            if (!tx.amount.isFinite()) continue

            count++
            if (tx.type == "income") {
                income += tx.amount
            } else if (tx.type == "expense") {
                expense += tx.amount
                val cat = tx.category.ifBlank { "Other" }
                byCat[cat] = roundMoney((byCat[cat] ?: 0.0) + tx.amount)
            }
        }

        val roundedIncome = roundMoney(income)
        val roundedExpense = roundMoney(expense)
        return MonthSummary(
            income = roundedIncome,
            expense = roundedExpense,
            net = roundMoney(roundedIncome - roundedExpense),
            expenseByCategory = byCat,
            count = count
        )
    }

    fun budgetStatus(spent: Double, budget: Double): BudgetStatusResult {
        val safeSpent = if (spent.isFinite()) spent else 0.0
        val safeBudget = if (budget.isFinite() && budget > 0.0) budget else 0.0
        if (safeBudget <= 0.0) {
            return BudgetStatusResult(0, 0.0, false, BudgetLevel.OK)
        }
        val percent = ((safeSpent / safeBudget) * 100.0).roundToInt()
        val remaining = roundMoney(safeBudget - safeSpent)
        val over = safeSpent > safeBudget
        val level = when {
            over || percent > 100 -> BudgetLevel.OVER
            percent >= 90 -> BudgetLevel.DANGER
            percent >= 70 -> BudgetLevel.WARN
            else -> BudgetLevel.OK
        }
        return BudgetStatusResult(percent, remaining, over, level)
    }

    fun categoryAvailable(
        prevMonth: CategoryBudgetMonthInput?,
        thisLimit: Double?,
        rollover: Boolean
    ): Double? {
        if (thisLimit == null || !thisLimit.isFinite() || thisLimit < 0.0) return null
        if (!rollover || prevMonth == null || prevMonth.limit == null || !prevMonth.limit.isFinite() || prevMonth.limit < 0.0) {
            return roundMoney(thisLimit)
        }
        val prevSpent = if (prevMonth.spent.isFinite()) prevMonth.spent else 0.0
        val prevRemaining = roundMoney(prevMonth.limit - prevSpent)
        return roundMoney(thisLimit + prevRemaining)
    }

    fun groupByDate(
        transactions: List<TransactionItem>,
        todayStr: String = DateUtils.todayString()
    ): List<TransactionDateGroup> {
        val today = DateUtils.parseDate(todayStr) ?: LocalDate.now()
        val yesterdayStr = DateUtils.offsetDateString(-1, today)
        val upcoming = mutableListOf<TransactionItem>()
        val byDate = linkedMapOf<String, MutableList<TransactionItem>>()

        for (tx in transactions) {
            if (!tx.active || tx.date.isBlank()) continue
            if (tx.date > todayStr) {
                upcoming.add(tx)
            } else {
                byDate.getOrPut(tx.date) { mutableListOf() }.add(tx)
            }
        }

        val groups = mutableListOf<TransactionDateGroup>()
        if (upcoming.isNotEmpty()) {
            groups.add(
                TransactionDateGroup(
                    key = "upcoming",
                    label = "Upcoming",
                    isUpcoming = true,
                    items = upcoming.sortedWith(compareBy<TransactionItem> { it.date }.thenByDescending { it.createdAt })
                )
            )
        }

        for (date in byDate.keys.sortedDescending()) {
            val items = byDate[date]!!.sortedByDescending { it.createdAt }
            val label = when (date) {
                todayStr -> "Today"
                yesterdayStr -> "Yesterday"
                else -> DateUtils.formatShortDate(date)
            }
            groups.add(TransactionDateGroup(key = date, label = label, date = date, items = items))
        }
        return groups
    }

    fun clampMonthlyDate(year: Int, month1: Int, dayOfMonth: Int): String {
        val ym = YearMonth.of(year, month1.coerceIn(1, 12))
        val safeDay = dayOfMonth.coerceIn(1, ym.lengthOfMonth())
        return ym.atDay(safeDay).toString()
    }

    fun enumerateOccurrences(
        schedule: RecurringTransactionItem,
        maxDate: String,
        afterDateExclusive: String? = null
    ): List<String> {
        if (!schedule.active) return emptyList()
        val start = DateUtils.parseDate(schedule.startDate) ?: return emptyList()
        val max = DateUtils.parseDate(maxDate) ?: return emptyList()
        val end = schedule.endDate?.let { DateUtils.parseDate(it) }?.let { if (it.isBefore(max)) it else max } ?: max
        if (end.isBefore(start)) return emptyList()

        val out = mutableListOf<String>()
        if (schedule.frequency == "weekly") {
            var cursor = start
            var steps = 0
            while (!cursor.isAfter(end) && steps < 1000) {
                val ymd = cursor.toString()
                if (afterDateExclusive == null || ymd > afterDateExclusive) {
                    out.add(ymd)
                }
                cursor = cursor.plusDays(7)
                steps++
            }
        } else if (schedule.frequency == "monthly") {
            val anchorDay = schedule.dayOfMonth?.takeIf { it in 1..31 } ?: start.dayOfMonth
            val baseYm = YearMonth.from(start)
            var offset = 0L
            while (offset < 240L) {
                val ym = baseYm.plusMonths(offset)
                val candidate = clampMonthlyDate(ym.year, ym.monthValue, anchorDay)
                val candidateDate = DateUtils.parseDate(candidate) ?: break
                if (candidateDate.isAfter(end)) break
                if (!candidateDate.isBefore(start) && (afterDateExclusive == null || candidate > afterDateExclusive)) {
                    out.add(candidate)
                }
                offset++
            }
        }
        return out
    }

    fun materializeRecurringTransactions(
        transactions: List<TransactionItem>,
        recurringTransactions: List<RecurringTransactionItem>,
        todayStr: String = DateUtils.todayString(),
        now: Long = System.currentTimeMillis()
    ): RecurringMaterializationResult {
        if (recurringTransactions.isEmpty()) {
            return RecurringMaterializationResult(transactions, recurringTransactions, 0, false)
        }
        val seenIds = transactions.map { it.id }.toMutableSet()
        val generated = mutableListOf<TransactionItem>()
        var schedulesChanged = false

        val nextSchedules = recurringTransactions.map { schedule ->
            if (!schedule.active || !schedule.amount.isFinite() || schedule.amount <= 0.0) return@map schedule
            val lastGen = schedule.lastGeneratedOn?.takeIf { DateUtils.parseDate(it) != null }
            val dueDates = enumerateOccurrences(schedule, todayStr, lastGen)
            if (dueDates.isEmpty()) return@map schedule

            var latestDate = lastGen
            for (occDate in dueDates) {
                val txId = "rec-${schedule.id}-$occDate"
                if (seenIds.add(txId)) {
                    generated.add(
                        TransactionItem(
                            id = txId,
                            title = schedule.title,
                            amount = schedule.amount,
                            type = schedule.type,
                            category = schedule.category.ifBlank { "Other" },
                            date = occDate,
                            paymentMethod = schedule.paymentMethod.ifBlank { "Other" },
                            notes = "Recurring (${schedule.frequency})",
                            createdAt = now,
                            updatedAt = now
                        )
                    )
                }
                if (latestDate == null || occDate > latestDate) latestDate = occDate
            }

            if (latestDate != null && latestDate != schedule.lastGeneratedOn) {
                schedulesChanged = true
                schedule.copy(lastGeneratedOn = latestDate, updatedAt = now)
            } else {
                schedule
            }
        }

        val changed = generated.isNotEmpty() || schedulesChanged
        if (!changed) {
            return RecurringMaterializationResult(transactions, recurringTransactions, 0, false)
        }
        return RecurringMaterializationResult(
            transactions = generated.reversed() + transactions,
            recurringTransactions = nextSchedules,
            generatedCount = generated.size,
            changed = true
        )
    }

    fun getUpcomingBills(
        recurringTransactions: List<RecurringTransactionItem>,
        todayStr: String = DateUtils.todayString(),
        windowDays: Long = 30
    ): List<UpcomingBillItem> {
        val today = DateUtils.parseDate(todayStr) ?: return emptyList()
        if (windowDays < 1) return emptyList()
        val windowEnd = today.plusDays(windowDays).toString()
        val items = mutableListOf<UpcomingBillItem>()

        for (schedule in recurringTransactions) {
            if (!schedule.active || schedule.type != "expense") continue
            for (date in enumerateOccurrences(schedule, windowEnd, todayStr)) {
                items.add(
                    UpcomingBillItem(
                        key = "${schedule.id}-$date",
                        scheduleId = schedule.id,
                        title = schedule.title,
                        amount = schedule.amount,
                        category = schedule.category,
                        paymentMethod = schedule.paymentMethod,
                        frequency = schedule.frequency,
                        date = date
                    )
                )
            }
        }
        return items.sortedWith(compareBy<UpcomingBillItem> { it.date }.thenBy { it.title })
    }
}
