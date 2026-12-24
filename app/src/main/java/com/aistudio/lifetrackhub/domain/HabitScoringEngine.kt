package com.aistudio.lifetrackhub.domain

import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sqrt

data class HabitStrengthAnalysis(
    val strengthScore: Int,
    val completionRate: Int,
    val currentStreak: Int,
    val bestStreak: Int,
    val backlogDays: Int,
    val isDueToday: Boolean,
    val isOnVacationToday: Boolean,
    val healthLabel: String,
    val levelLabel: String
)

object HabitScoringEngine {
    val CATEGORIES = listOf("Study", "Health", "Fitness", "Mindfulness", "Finance", "Personal", "Other")
    private val iso = DateTimeFormatter.ISO_LOCAL_DATE

    fun isDateInVacation(dateStr: String, vacations: List<VacationPeriod>): Boolean =
        vacations.any { it.startDate.isNotBlank() && it.endDate.isNotBlank() && dateStr >= it.startDate && dateStr <= it.endDate }

    fun isDueOnDate(habit: HabitItem, dateStr: String): Boolean {
        if (isDateInVacation(dateStr, habit.vacationPeriods)) return false
        if (habit.scheduleType == "weekly_target") return false
        if (habit.scheduleType == "custom_days" && habit.customDays.isNotEmpty()) {
            return habit.customDays.contains(DateUtils.jsDayOfWeek(dateStr))
        }
        return true
    }

    fun todayStatus(habit: HabitItem, todayStr: String = DateUtils.todayString()): String = when {
        habit.completedDates.contains(todayStr) -> "COMPLETED"
        isDateInVacation(todayStr, habit.vacationPeriods) || !isDueOnDate(habit, todayStr) -> "REST"
        else -> "DUE"
    }

    private fun healthLabel(score: Int): Pair<String, String> = when {
        score >= 85 -> "Excellent" to "Mastered"
        score >= 70 -> "Strong" to "Strong"
        score >= 50 -> "Stable" to "Developing"
        score >= 25 -> "Building" to "Building"
        else -> "Needs focus" to "Needs Focus"
    }

    /** Loop Habit Tracker exponential-decay strength engine computed directly from completedDates. */
    fun analyze(habit: HabitItem, todayStr: String = DateUtils.todayString()): HabitStrengthAnalysis {
        val today = DateUtils.parseDate(todayStr) ?: LocalDate.now()
        val uniqueDates = habit.completedDates.filter { it <= todayStr }.distinct().sorted()
        val completionSet = uniqueDates.toSet()
        val onVacToday = isDateInVacation(todayStr, habit.vacationPeriods)
        val dueToday = isDueOnDate(habit, todayStr)

        val earliestAllowed = today.minusDays(365)
        var startDate = when {
            uniqueDates.isNotEmpty() -> DateUtils.parseDate(uniqueDates.first()) ?: today
            habit.createdAt > 0L -> DateUtils.parseDate(DateUtils.epochToLocalDateString(habit.createdAt)) ?: today
            else -> today
        }
        if (startDate.isBefore(earliestAllowed)) startDate = earliestAllowed
        if (startDate.isAfter(today)) startDate = today

        val targetPerWeek = habit.targetDaysPerWeek.coerceIn(1, 7)

        if (habit.scheduleType == "weekly_target") {
            val freq = targetPerWeek / 7.0
            val mult = 0.5.pow(sqrt(freq) / 13.0)
            var weekStart = DateUtils.mondayOfWeek(startDate)
            val currentMonday = DateUtils.mondayOfWeek(today)
            var score = 0.0
            var streak = 0
            var bestStreak = 0
            var checksThisWeek = 0

            while (!weekStart.isAfter(currentMonday)) {
                val isCurrentWeek = weekStart == currentMonday
                val evalStart = if (weekStart.isBefore(startDate)) startDate else weekStart
                val evalEnd = if (isCurrentWeek) today else weekStart.plusDays(6)
                var checks = 0; var vacDays = 0; var evalDays = 0
                var d = evalStart
                while (!d.isAfter(evalEnd)) {
                    val ds = d.format(iso)
                    evalDays++
                    if (completionSet.contains(ds)) checks++
                    else if (isDateInVacation(ds, habit.vacationPeriods)) vacDays++
                    d = d.plusDays(1)
                }
                val effTarget = if (isCurrentWeek) targetPerWeek else min(targetPerWeek, max(0, evalDays - vacDays))
                if (isCurrentWeek) checksThisWeek = checks
                if (checks >= effTarget && effTarget > 0) {
                    repeat(max(checks, evalDays - vacDays)) { score = score * mult + (1.0 - mult) }
                    streak++; bestStreak = max(bestStreak, streak)
                } else {
                    repeat(checks) { score = score * mult + (1.0 - mult) }
                    if (!isCurrentWeek) {
                        repeat(max(0, effTarget - checks)) { score *= mult }
                        streak = 0
                    }
                }
                weekStart = weekStart.plusDays(7)
            }
            val strength = (score * 100.0).roundToInt().coerceIn(0, 100)
            val last28Start = today.minusDays(27).format(iso)
            val checks28 = uniqueDates.count { it >= last28Start && it <= todayStr }
            val rate = ((checks28.toDouble() / (4.0 * targetPerWeek)) * 100.0).roundToInt().coerceIn(0, 100)
            val (h, l) = healthLabel(strength)
            return HabitStrengthAnalysis(strength, rate, streak, bestStreak, max(0, targetPerWeek - checksThisWeek), dueToday, onVacToday, h, l)
        }

        val hasCustom = habit.scheduleType == "custom_days" && habit.customDays.isNotEmpty()
        val mult = if (hasCustom) {
            0.5.pow(1.0 / (13.0 * (habit.customDays.size.coerceIn(1, 7) / 7.0)))
        } else {
            0.5.pow(1.0 / 13.0)
        }

        var score = 0.0
        var runStreak = 0
        var bestStreak = 0
        var currentStreak = 0
        var missedWindow = 0
        var completed30 = 0
        var due30 = 0
        val last30 = today.minusDays(29)
        val last7 = today.minusDays(7)

        val totalDays = ChronoUnit.DAYS.between(startDate, today).toInt() + 1
        for (i in 0 until totalDays) {
            val d = startDate.plusDays(i.toLong())
            val ds = d.format(iso)
            val done = completionSet.contains(ds)
            val vac = isDateInVacation(ds, habit.vacationPeriods)
            val due = isDueOnDate(habit, ds)

            if (!d.isBefore(last30)) {
                if (done) completed30++
                if (due || done) due30++
            }
            when {
                done -> {
                    score = score * mult + (1.0 - mult)
                    runStreak++
                    bestStreak = max(bestStreak, runStreak)
                }
                vac || !due -> Unit // preserve streak & score
                else -> {
                    score *= mult
                    if (!d.isBefore(last7) && d.isBefore(today)) missedWindow++
                    if (d != today) runStreak = 0 // yesterday grace
                }
            }
            if (d == today) currentStreak = runStreak
        }

        val strength = (score * 100.0).roundToInt().coerceIn(0, 100)
        val rate = if (due30 > 0) ((completed30.toDouble() / due30.toDouble()) * 100.0).roundToInt().coerceIn(0, 100) else 0
        val (h, l) = healthLabel(strength)
        return HabitStrengthAnalysis(strength, rate, currentStreak, bestStreak, missedWindow, dueToday, onVacToday, h, l)
    }

    fun recalculate(habit: HabitItem, todayStr: String = DateUtils.todayString()): HabitItem {
        val analysis = analyze(habit, todayStr)
        return habit.copy(
            streak = analysis.currentStreak,
            bestStreak = max(habit.bestStreak, analysis.bestStreak),
            habitScore = analysis.strengthScore,
            habitHealth = analysis.healthLabel
        )
    }
}
