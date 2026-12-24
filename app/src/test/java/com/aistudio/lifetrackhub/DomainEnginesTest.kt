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
import com.aistudio.lifetrackhub.domain.TransactionItem
import com.aistudio.lifetrackhub.domain.VacationPeriod
import com.aistudio.lifetrackhub.domain.VtuEngine
import com.aistudio.lifetrackhub.domain.VtuSemesterData
import com.aistudio.lifetrackhub.domain.VtuSubjectRecord
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.LocalTime

class DomainEnginesTest {

    // ---------- VtuEngine ----------

    @Test
    fun vtuSgpaCgpaAndPercentageExcludeFGradesFromCgpa() {
        val subjects = listOf(
            VtuSubjectRecord("1", "BCS301", "Maths", 4.0, cieMarks = 45, seeMarks = 45, gradePoint = 10, gradeLetter = "O"),
            VtuSubjectRecord("2", "BCS302", "DDCO", 4.0, cieMarks = 40, seeMarks = 40, gradePoint = 9, gradeLetter = "A+"),
            VtuSubjectRecord("3", "BCS303", "OS", 4.0, cieMarks = 20, seeMarks = 10, gradePoint = 0, gradeLetter = "F")
        )
        // SGPA includes failed course credits: (4*10 + 4*9 + 4*0) / 12 = 76 / 12 = 6.33
        val (sgpa, totalCredits) = VtuEngine.calculateSgpa(subjects, "2022")
        assertEquals(6.33, sgpa, 0.01)
        assertEquals(12.0, totalCredits, 0.001)

        // CGPA excludes F-grade courses: (4*10 + 4*9) / 8 = 76 / 8 = 9.5
        val sem = VtuSemesterData(3, "2022", "CSE", subjects, sgpa, totalCredits)
        val (cgpa, passedCredits, pct) = VtuEngine.calculateCumulativeCgpa(listOf(sem))
        assertEquals(9.5, cgpa, 0.01)
        assertEquals(8.0, passedCredits, 0.001)
        assertEquals(87.5, pct, 0.01)
        assertEquals("First Class with Distinction (FCD)", VtuEngine.degreeClassTitle(cgpa))
    }

    @Test
    fun vtuUsnDecoderAndAttendanceReports() {
        val decoded = VtuEngine.decodeUsn("1ms22cs084")
        assertTrue(decoded.valid)
        assertEquals("MS", decoded.collegeCode)
        assertEquals("CS", decoded.branchCode)
        assertEquals(2022, decoded.admissionYear)
        assertEquals("2022", decoded.estimatedScheme)
        assertEquals("084", decoded.rollNumber)

        val invalid = VtuEngine.decodeUsn("BAD-USN")
        assertFalse(invalid.valid)

        val safe = VtuEngine.calculateAttendanceReport(attended = 90, total = 100, threshold = 85)
        assertEquals("safe", safe.status)
        assertEquals(5, safe.classesCanBunk)
        assertEquals(0, safe.classesToAttend)

        val warning = VtuEngine.calculateAttendanceReport(attended = 78, total = 100, threshold = 85)
        assertEquals("warning", warning.status)
        assertTrue(warning.reachable)
        assertNotNull(warning.classesToAttend)
        assertTrue((warning.classesToAttend ?: 0) > 0)

        val danger = VtuEngine.calculateAttendanceReport(attended = 60, total = 100, threshold = 85)
        assertEquals("danger", danger.status)
    }

    @Test
    fun vtuSeeTargetsAndResultParser() {
        val targets = VtuEngine.calculateSeeTargets(cieOutOf50 = 40, scheme = "2022")
        assertTrue(targets.cieEligible)
        assertEquals(18, targets.minSeeToPass)
        val oTarget = targets.targets.first { it.grade == "O" }
        assertTrue(oTarget.achievable)
        assertEquals(50, oTarget.neededSee50)

        val parsed = VtuEngine.parseVtuResultText(
            """
            USN: 1MS22CS084
            Semester: 3
            BCS301 Mathematics 44 42 P
            BCSL305 Data Structures Lab 48 47 P
            """.trimIndent(),
            scheme = "2022"
        )
        assertEquals("1MS22CS084", parsed.extractedUsn)
        assertEquals(3, parsed.extractedSem)
        assertEquals(2, parsed.extractedSubjects.size)
        assertEquals(1.5, parsed.extractedSubjects[1].credits, 0.001)
    }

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
}
