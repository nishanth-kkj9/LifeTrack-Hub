package com.aistudio.lifetrackhub

import com.aistudio.lifetrackhub.domain.BudgetLevel
import com.aistudio.lifetrackhub.domain.CategoryBudgetMonthInput
import com.aistudio.lifetrackhub.domain.CorrelationEngine
import com.aistudio.lifetrackhub.domain.DailyLifeMetric
import com.aistudio.lifetrackhub.domain.FinanceEngine
import com.aistudio.lifetrackhub.domain.HabitItem
import com.aistudio.lifetrackhub.domain.HabitScoringEngine
import com.aistudio.lifetrackhub.domain.NaturalLanguageTaskParser
import com.aistudio.lifetrackhub.domain.RecurringTransactionItem
import com.aistudio.lifetrackhub.domain.ReminderDigestBuilder
import com.aistudio.lifetrackhub.domain.TaskFilterSortEngine
import com.aistudio.lifetrackhub.domain.TaskItem
import com.aistudio.lifetrackhub.domain.TaskSortOption
import com.aistudio.lifetrackhub.domain.TransactionItem
import com.aistudio.lifetrackhub.domain.UserAppData
import com.aistudio.lifetrackhub.domain.VacationPeriod
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.LocalTime

class DomainEnginesTest {

    // ---------- HabitScoringEngine ----------

    @Test
    fun habitScoringTracksStreaksCustomDaysAndVacations() {
        val today = "2026-12-20" // Sunday
        val dates = (0L..6L).map { LocalDate.parse(today).minusDays(it).toString() }
        val daily = HabitItem(
            id = "h1",
            name = "Read 20 mins",
            scheduleType = "daily",
            completedDates = dates,
            createdAt = 1L
        )
        val analysis = HabitScoringEngine.analyze(daily, today)
        assertEquals(7, analysis.currentStreak)
        assertEquals(7, analysis.bestStreak)
        assertTrue(analysis.strengthScore > 0)
        assertEquals("COMPLETED", HabitScoringEngine.todayStatus(daily, today))

        // Vacation preserves streak across missed days
        val withVac = HabitItem(
            id = "h2",
            name = "Morning Run",
            scheduleType = "daily",
            completedDates = listOf("2026-12-16", "2026-12-17", "2026-12-20"),
            vacationPeriods = listOf(VacationPeriod("v1", "2026-12-18", "2026-12-19", "Trip")),
            createdAt = 1L
        )
        val vacAnalysis = HabitScoringEngine.analyze(withVac, today)
        assertEquals(3, vacAnalysis.currentStreak)
        assertFalse(HabitScoringEngine.isDueOnDate(withVac, "2026-12-18"))
    }

    // ---------- FinanceEngine ----------

    @Test
    fun financeEngineSummarizesBudgetsRolloverAndRecurringIdempotently() {
        val txs = listOf(
            TransactionItem(id = "t1", title = "Allowance", amount = 10000.0, type = "income", category = "Allowance & Grants", date = "2026-12-01"),
            TransactionItem(id = "t2", title = "Lunch", amount = 250.0, type = "expense", category = "Food & Dining", date = "2026-12-05"),
            TransactionItem(id = "t3", title = "Future Bill", amount = 500.0, type = "expense", category = "Bills & Utilities", date = "2026-12-28"),
            TransactionItem(id = "t4", title = "Deleted", amount = 900.0, type = "expense", category = "Shopping", date = "2026-12-06", deletedAt = 123L)
        )
        val summary = FinanceEngine.summarizeMonth(txs, "2026-12", todayStr = "2026-12-20")
        assertEquals(10000.0, summary.income, 0.01)
        assertEquals(250.0, summary.expense, 0.01)
        assertEquals(9750.0, summary.net, 0.01)
        assertEquals(2, summary.count)

        assertEquals(BudgetLevel.OK, FinanceEngine.budgetStatus(500.0, 1000.0).level)
        assertEquals(BudgetLevel.WARN, FinanceEngine.budgetStatus(750.0, 1000.0).level)
        assertEquals(BudgetLevel.DANGER, FinanceEngine.budgetStatus(920.0, 1000.0).level)
        assertEquals(BudgetLevel.OVER, FinanceEngine.budgetStatus(1200.0, 1000.0).level)

        val rolloverAvail = FinanceEngine.categoryAvailable(
            prevMonth = CategoryBudgetMonthInput(limit = 2000.0, spent = 1500.0),
            thisLimit = 2000.0,
            rollover = true
        )
        assertEquals(2500.0, rolloverAvail ?: 0.0, 0.01)

        val schedule = RecurringTransactionItem(
            id = "rec1",
            title = "Internet",
            amount = 799.0,
            category = "Mobile & Internet",
            frequency = "monthly",
            dayOfMonth = 15,
            startDate = "2026-10-15"
        )
        val firstRun = FinanceEngine.materializeRecurringTransactions(emptyList(), listOf(schedule), todayStr = "2026-12-20", now = 100L)
        assertEquals(3, firstRun.generatedCount)
        assertTrue(firstRun.changed)

        val secondRun = FinanceEngine.materializeRecurringTransactions(firstRun.transactions, firstRun.recurringTransactions, todayStr = "2026-12-20", now = 200L)
        assertEquals(0, secondRun.generatedCount)
        assertFalse(secondRun.changed)
    }

    // ---------- CorrelationEngine ----------

    @Test
    fun correlationEngineEnforcesMinimumSampleAndComputesPearson() {
        val twoDays = listOf(
            DailyLifeMetric(id = "1", date = "2026-12-01", sleepHours = 6.0, moodLevel = 3),
            DailyLifeMetric(id = "2", date = "2026-12-02", sleepHours = 8.0, moodLevel = 5)
        )
        assertTrue(CorrelationEngine.analyzeLifeMetricCorrelations(twoDays).isEmpty())

        val positive = CorrelationEngine.calculatePearsonCorrelation(listOf(1.0, 2.0, 3.0, 4.0), listOf(2.0, 4.0, 6.0, 8.0))
        assertEquals(1.0, positive, 0.01)

        val negative = CorrelationEngine.calculatePearsonCorrelation(listOf(1.0, 2.0, 3.0, 4.0), listOf(8.0, 6.0, 4.0, 2.0))
        assertEquals(-1.0, negative, 0.01)

        val flat = CorrelationEngine.calculatePearsonCorrelation(listOf(5.0, 5.0, 5.0), listOf(1.0, 2.0, 3.0))
        assertEquals(0.0, flat, 0.001)
    }

    // ---------- NaturalLanguageTaskParser ----------

    @Test
    fun naturalLanguageParserExtractsFieldsAccurately() {
        val today = LocalDate.of(2026, 12, 20)
        val parsed = NaturalLanguageTaskParser.parse(
            rawInput = "OS lab report tomorrow 5pm !high #study 45m weekly",
            today = today,
            nowTime = LocalTime.of(9, 0)
        )
        assertEquals("OS lab report", parsed.title)
        assertEquals("2026-12-21", parsed.dueDate)
        assertEquals("17:00", parsed.dueTime)
        assertEquals("high", parsed.priority)
        assertEquals("study", parsed.category)
        assertEquals(45, parsed.estimatedMinutes)
        assertEquals("weekly", parsed.recurring)
        assertTrue(parsed.tags.contains("study"))
    }

    // ---------- FinanceEngine.summarizeDateRange ----------

    @Test
    fun financeEngineSummarizesCustomDateRange() {
        val txs = listOf(
            TransactionItem(id = "r1", title = "Old Expense", amount = 400.0, type = "expense", category = "Shopping", date = "2026-12-01"),
            TransactionItem(id = "r2", title = "Snacks", amount = 120.0, type = "expense", category = "Food & Dining", date = "2026-12-15"),
            TransactionItem(id = "r3", title = "Stipend", amount = 2000.0, type = "income", category = "Allowance & Grants", date = "2026-12-18"),
            TransactionItem(id = "r4", title = "Bus", amount = 80.0, type = "expense", category = "Transport", date = "2026-12-20"),
            TransactionItem(id = "r5", title = "Future", amount = 999.0, type = "expense", category = "Bills & Utilities", date = "2026-12-25"),
            TransactionItem(id = "r6", title = "Deleted", amount = 500.0, type = "expense", category = "Shopping", date = "2026-12-19", deletedAt = 10L)
        )
        val week = FinanceEngine.summarizeDateRange(txs, startDate = "2026-12-14", endDate = "2026-12-20")
        assertEquals(2000.0, week.income, 0.01)
        assertEquals(200.0, week.expense, 0.01)
        assertEquals(1800.0, week.net, 0.01)
        assertEquals(3, week.count)
    }

    // ---------- ReminderDigestBuilder ----------

    @Test
    fun reminderDigestBuilderHandlesCaughtUpAndActionableItems() {
        val today = "2026-12-20"
        val emptyDigest = ReminderDigestBuilder.build(UserAppData(), todayStr = today)
        assertFalse(emptyDigest.hasActionableItems)
        assertEquals("You're all caught up", emptyDigest.title)

        val busy = UserAppData(
            tasks = listOf(
                TaskItem(id = "1", title = "Submit Lab", dueDate = "2026-12-19"),
                TaskItem(id = "2", title = "Read Chapter", dueDate = today),
                TaskItem(id = "3", title = "Done Task", dueDate = "2026-12-18", completed = true)
            ),
            habits = listOf(
                HabitItem(id = "h1", name = "Workout", scheduleType = "daily", completedDates = emptyList(), createdAt = 1L)
            )
        )
        val digest = ReminderDigestBuilder.build(busy, todayStr = today)
        assertTrue(digest.hasActionableItems)
        assertEquals("1 overdue task to review", digest.title)
        assertEquals("1", digest.firstTaskId)
        assertEquals("Submit Lab", digest.firstTaskTitle)
        assertTrue(digest.body.contains("Submit Lab"))
        assertTrue(digest.body.contains("1 overdue"))
        assertTrue(digest.body.contains("1 due today"))
        assertTrue(digest.body.contains("1 habit left"))

        val widgetTasks = ReminderDigestBuilder.pickTodayOpenTasks(
            tasks = listOf(
                TaskItem(id = "future", title = "Future Task", dueDate = "2026-12-25"),
                TaskItem(id = "today_low", title = "Today Low", dueDate = today, priority = "low", dueTime = "14:00"),
                TaskItem(id = "today_early", title = "Today Early", dueDate = today, priority = "medium", dueTime = "09:00"),
                TaskItem(id = "overdue", title = "Overdue", dueDate = "2026-12-19", priority = "low"),
                TaskItem(id = "today_late", title = "Today Late", dueDate = today, priority = "urgent", dueTime = "18:00"),
                TaskItem(id = "done", title = "Done", dueDate = today, completed = true)
            ),
            todayStr = today,
            limit = 3
        )
        assertEquals(listOf("overdue", "today_early", "today_low"), widgetTasks.map { it.id })
    }

    // ---------- TaskFilterSortEngine ----------

    @Test
    fun taskFilterSortEngineSearchesFiltersAndSortsDeterministically() {
        val today = "2026-12-20"
        val tasks = listOf(
            TaskItem(id = "t1", title = "Oldest Low", priority = "low", category = "personal", dueDate = "2026-12-25", createdAt = 100L),
            TaskItem(id = "t2", title = "Urgent Lab", priority = "urgent", category = "study", dueDate = "2026-12-22", tags = listOf("priority-tag"), createdAt = 200L),
            TaskItem(id = "t3", title = "Overdue Bill", priority = "medium", category = "finance", dueDate = "2026-12-18", createdAt = 300L),
            TaskItem(id = "t4", title = "Done Study", priority = "high", category = "study", dueDate = today, completed = true, createdAt = 400L)
        )

        val smart = TaskFilterSortEngine.filterAndSort(tasks, "active", TaskSortOption.SMART, todayStr = today)
        assertEquals(listOf("t3", "t2", "t1"), smart.map { it.id })

        val byPriority = TaskFilterSortEngine.filterAndSort(tasks, "active", TaskSortOption.PRIORITY, todayStr = today)
        assertEquals(listOf("t2", "t3", "t1"), byPriority.map { it.id })

        val byDue = TaskFilterSortEngine.filterAndSort(tasks, "active", TaskSortOption.DUE_DATE, todayStr = today)
        assertEquals(listOf("t3", "t2", "t1"), byDue.map { it.id })

        val byNewest = TaskFilterSortEngine.filterAndSort(tasks, "all", TaskSortOption.NEWEST, todayStr = today)
        assertEquals(listOf("t4", "t3", "t2", "t1"), byNewest.map { it.id })

        val searched = TaskFilterSortEngine.filterAndSort(tasks, "all", TaskSortOption.SMART, searchQuery = "priority-tag", todayStr = today)
        assertEquals(listOf("t2"), searched.map { it.id })

        val byCategory = TaskFilterSortEngine.filterAndSort(tasks, "all", TaskSortOption.SMART, categoryFilter = "study", todayStr = today)
        assertEquals(listOf("t2", "t4"), byCategory.map { it.id })
    }
}
