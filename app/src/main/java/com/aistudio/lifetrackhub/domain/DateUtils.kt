package com.aistudio.lifetrackhub.domain

import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.YearMonth
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.util.Locale

object DateUtils {
    private val isoDate = DateTimeFormatter.ISO_LOCAL_DATE
    private val monthYearFmt = DateTimeFormatter.ofPattern("MMMM yyyy", Locale.getDefault())
    private val shortDateFmt = DateTimeFormatter.ofPattern("d MMM yyyy", Locale.getDefault())
    private val dayHeaderFmt = DateTimeFormatter.ofPattern("EEEE, MMMM d", Locale.getDefault())
    private val compactDayFmt = DateTimeFormatter.ofPattern("EEE, MMM d", Locale.getDefault())

    fun todayString(): String = LocalDate.now().format(isoDate)

    fun offsetDateString(daysOffset: Long, base: LocalDate = LocalDate.now()): String =
        base.plusDays(daysOffset).format(isoDate)

    fun parseDate(ymd: String): LocalDate? = runCatching {
        LocalDate.parse(ymd.trim().take(10), isoDate)
    }.getOrNull()

    fun monthKey(ymd: String = todayString()): String =
        if (ymd.length >= 7 && ymd[4] == '-') ymd.substring(0, 7) else YearMonth.now().toString()

    fun shiftMonthKey(ym: String, deltaMonths: Long): String {
        val parsed = runCatching { YearMonth.parse(ym) }.getOrNull() ?: YearMonth.now()
        return parsed.plusMonths(deltaMonths).toString()
    }

    fun formatMonthLabel(ym: String): String {
        val parsed = runCatching { YearMonth.parse(ym) }.getOrNull() ?: return ym
        return parsed.format(monthYearFmt)
    }

    fun formatShortDate(ymd: String): String = parseDate(ymd)?.format(shortDateFmt) ?: ymd

    fun formatTodayFullHeader(): String = LocalDate.now().format(dayHeaderFmt)

    fun formatTodayCompact(): String = LocalDate.now().format(compactDayFmt)

    fun greetingForCurrentHour(): String {
        val hour = LocalTime.now().hour
        return when {
            hour in 5..11 -> "Good morning"
            hour in 12..16 -> "Good afternoon"
            else -> "Good evening"
        }
    }

    fun epochToLocalDateString(epochMs: Long): String =
        Instant.ofEpochMilli(epochMs).atZone(ZoneId.systemDefault()).toLocalDate().format(isoDate)

    fun daysUntil(ymd: String, from: LocalDate = LocalDate.now()): Long? {
        val target = parseDate(ymd) ?: return null
        return ChronoUnit.DAYS.between(from, target)
    }

    fun formatAppTime(hhmm: String?, use24Hour: Boolean): String {
        if (hhmm.isNullOrBlank()) return ""
        val parts = hhmm.split(":")
        if (parts.size < 2) return hhmm
        val h = parts[0].toIntOrNull() ?: return hhmm
        val m = parts[1].toIntOrNull() ?: return hhmm
        return if (use24Hour) {
            String.format(Locale.US, "%02d:%02d", h.coerceIn(0, 23), m.coerceIn(0, 59))
        } else {
            val amPm = if (h >= 12) "PM" else "AM"
            val h12 = when {
                h == 0 -> 12
                h > 12 -> h - 12
                else -> h
            }
            String.format(Locale.US, "%d:%02d %s", h12, m.coerceIn(0, 59), amPm)
        }
    }

    /** 0 = Sunday, 1 = Monday, ..., 6 = Saturday (matches JS Date.getDay()) */
    fun jsDayOfWeek(ymd: String): Int {
        val d = parseDate(ymd) ?: return 1
        return when (d.dayOfWeek) {
            DayOfWeek.SUNDAY -> 0
            DayOfWeek.MONDAY -> 1
            DayOfWeek.TUESDAY -> 2
            DayOfWeek.WEDNESDAY -> 3
            DayOfWeek.THURSDAY -> 4
            DayOfWeek.FRIDAY -> 5
            DayOfWeek.SATURDAY -> 6
        }
    }

    fun mondayOfWeek(date: LocalDate): LocalDate {
        val delta = (date.dayOfWeek.value - 1).toLong() // MON=1 -> 0, SUN=7 -> 6
        return date.minusDays(delta)
    }

    fun isTaskOverdue(task: TaskItem, nowDate: LocalDate = LocalDate.now(), nowTime: LocalTime = LocalTime.now()): Boolean {
        if (task.completed || !task.active || task.dueDate.isBlank()) return false
        val due = parseDate(task.dueDate) ?: return false
        if (due.isBefore(nowDate)) return true
        if (due.isEqual(nowDate) && !task.dueTime.isNullOrBlank()) {
            val t = runCatching { LocalTime.parse(task.dueTime) }.getOrNull()
            if (t != null && t.isBefore(nowTime)) return true
        }
        return false
    }

    fun formatCurrencyInr(amount: Double): String {
        val absVal = kotlin.math.abs(amount)
        val formatted = if (absVal % 1.0 == 0.0) {
            String.format(Locale.US, "%,.0f", absVal)
        } else {
            String.format(Locale.US, "%,.2f", absVal)
        }
        return if (amount < 0) "-₹$formatted" else "₹$formatted"
    }

    fun relativeTimestamp(epochMs: Long): String {
        if (epochMs <= 0L) return "Recently"
        val diffMin = ((System.currentTimeMillis() - epochMs) / 60_000L).coerceAtLeast(0L)
        return when {
            diffMin < 1 -> "Just now"
            diffMin < 60 -> "${diffMin}m ago"
            diffMin < 1440 -> "${diffMin / 60}h ago"
            diffMin < 10080 -> "${diffMin / 1440}d ago"
            else -> formatShortDate(epochToLocalDateString(epochMs))
        }
    }

    fun newId(prefix: String): String =
        "${prefix}-${System.currentTimeMillis()}-${(1000..9999).random()}"
}
