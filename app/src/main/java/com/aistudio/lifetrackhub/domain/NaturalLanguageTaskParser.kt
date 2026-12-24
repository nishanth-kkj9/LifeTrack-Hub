package com.aistudio.lifetrackhub.domain

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalTime
import java.util.Locale

data class ParsedTaskInput(
    val title: String,
    val dueDate: String,
    val dueTime: String? = null,
    val priority: String = "medium",
    val category: String = "study",
    val tags: List<String> = emptyList(),
    val estimatedMinutes: Int = 25,
    val recurring: String = "none"
)

object NaturalLanguageTaskParser {
    private val KNOWN_CATEGORIES = setOf("study", "work", "personal", "finance", "health", "project")
    private val MONTH_MAP = mapOf(
        "jan" to 1, "january" to 1,
        "feb" to 2, "february" to 2,
        "mar" to 3, "march" to 3,
        "apr" to 4, "april" to 4,
        "may" to 5,
        "jun" to 6, "june" to 6,
        "jul" to 7, "july" to 7,
        "aug" to 8, "august" to 8,
        "sep" to 9, "sept" to 9, "september" to 9,
        "oct" to 10, "october" to 10,
        "nov" to 11, "november" to 11,
        "dec" to 12, "december" to 12
    )
    private val MONTH_PATTERN =
        "jan(?:uary)?|feb(?:ruary)?|mar(?:ch)?|apr(?:il)?|may|june?|july?|aug(?:ust)?|sept?(?:ember)?|oct(?:ober)?|nov(?:ember)?|dec(?:ember)?"

    fun parse(
        rawInput: String,
        today: LocalDate = LocalDate.now(),
        nowTime: LocalTime = LocalTime.now()
    ): ParsedTaskInput {
        val original = rawInput.trim()
        var text = original
        var targetDate = today
        var hasExplicitDate = false
        var dueTime: String? = null
        var priority = "medium"
        var category = "study"
        val tags = mutableListOf<String>()
        var estimatedMinutes: Int? = null
        var recurring = "none"

        // 1. Tags: #category or #tag
        val tagRegex = Regex("""(?:^|\s)#([a-zA-Z0-9_-]+)""")
        tagRegex.findAll(text).forEach { m ->
            val clean = m.groupValues[1].lowercase(Locale.ROOT)
            tags.add(clean)
            if (clean in KNOWN_CATEGORIES) category = clean
        }
        text = text.replace(tagRegex, " ").replace(Regex("""\s{2,}"""), " ").trim()

        // 2. Duration: ~30m, 45min, 2h
        val estRegex = Regex("""(?:^|\s)(~?(\d+)\s*(m|min|mins|minutes|h|hr|hrs|hours))(?=\s|$|[,.!?])""", RegexOption.IGNORE_CASE)
        estRegex.find(text)?.let { m ->
            val amount = m.groupValues[2].toIntOrNull()
            val unit = m.groupValues[3].lowercase(Locale.ROOT)
            if (amount != null && amount > 0) {
                estimatedMinutes = if (unit.startsWith("h")) amount * 60 else amount
            }
            text = text.replaceFirst(m.groupValues[1], " ").replace(Regex("""\s{2,}"""), " ").trim()
        }

        // 3. Priority: !urgent / !p1 / !high / !low / edge p1..p4
        fun applyPriority(token: String) {
            priority = when (token.lowercase(Locale.ROOT)) {
                "1", "p1", "urgent", "asap" -> "urgent"
                "2", "p2", "high" -> "high"
                "3", "p3", "med", "medium" -> "medium"
                "4", "p4", "low" -> "low"
                else -> priority
            }
        }
        val bangRegex = Regex("""(?:^|\s)!(p?[1-4]|urgent|asap|high|med|medium|low)(?=\s|$|[,.!?])""", RegexOption.IGNORE_CASE)
        bangRegex.findAll(text).forEach { applyPriority(it.groupValues[1]) }
        text = text.replace(bangRegex, " ").replace(Regex("""\s{2,}"""), " ").trim()

        val startPri = Regex("""^(p[1-4]|urgent(?!\s+care\b)|asap)(?=\s|$|[,.!?])""", RegexOption.IGNORE_CASE)
        startPri.find(text)?.let {
            applyPriority(it.groupValues[1])
            text = text.replaceFirst(it.value, " ").replace(Regex("""\s{2,}"""), " ").trim()
        }
        val endPri = Regex("""(?:^|\s)(p[1-4]|urgent|asap)[,.!?]*$""", RegexOption.IGNORE_CASE)
        endPri.find(text)?.let {
            applyPriority(it.groupValues[1])
            text = text.removeRange(it.range).trim()
        }

        // 4. Recurrence
        val rules = listOf(
            Regex("""\b(every\s*day|daily)\b""", RegexOption.IGNORE_CASE) to "daily",
            Regex("""\b(every\s*weekday|weekdays)\b""", RegexOption.IGNORE_CASE) to "weekdays",
            Regex("""\b(every\s*week|weekly)\b""", RegexOption.IGNORE_CASE) to "weekly",
            Regex("""\b(every\s*month|monthly)\b""", RegexOption.IGNORE_CASE) to "monthly"
        )
        for ((regex, value) in rules) {
            if (regex.containsMatchIn(text)) {
                recurring = value
                text = text.replace(regex, " ").replace(Regex("""\s{2,}"""), " ").trim()
                break
            }
        }

        val hadTonight = Regex("""\btonight\b(?!['’]s)""", RegexOption.IGNORE_CASE).containsMatchIn(text)

        // 5. Time
        val atTimeRegex = Regex("""(?:^|\s)((?:at\b|@)\s*(\d{1,2})(?::(\d{2}))?\s*(am|pm)?)(?=\s|$|[,.!?])""", RegexOption.IGNORE_CASE)
        val amPmRegex = Regex("""(?:^|\s)((\d{1,2})(?::(\d{2}))?\s*(am|pm))(?=\s|$|[,.!?])""", RegexOption.IGNORE_CASE)
        val colonRegex = Regex("""(?:^|\s)((\d{1,2}):(\d{2}))(?=\s|$|[,.!?])""")
        val timeMatch = atTimeRegex.find(text) ?: amPmRegex.find(text) ?: colonRegex.find(text)
        if (timeMatch != null) {
            val phrase = timeMatch.groupValues[1]
            var hours = timeMatch.groupValues[2].toIntOrNull() ?: -1
            val minutes = timeMatch.groupValues.getOrNull(3)?.takeIf { it.isNotEmpty() }?.toIntOrNull() ?: 0
            val meridian = timeMatch.groupValues.getOrNull(4)?.lowercase(Locale.ROOT).orEmpty()

            if (meridian == "pm" && hours in 1..11) {
                hours += 12
            } else if (meridian == "am" && hours == 12) {
                hours = 0
            } else if (meridian.isEmpty()) {
                if (hadTonight && hours in 1..11) {
                    hours += 12
                } else if (hours in 1..6) {
                    val refMins = nowTime.hour * 60 + nowTime.minute
                    val pmMins = (hours + 12) * 60 + minutes
                    if (refMins <= pmMins) hours += 12
                } else if (hours in 7..11) {
                    val refMins = nowTime.hour * 60 + nowTime.minute
                    val amMins = hours * 60 + minutes
                    val pmMins = (hours + 12) * 60 + minutes
                    if (refMins > amMins && refMins <= pmMins) hours += 12
                }
            }
            if (hours in 0..23 && minutes in 0..59) {
                dueTime = String.format(Locale.US, "%02d:%02d", hours, minutes)
                text = text.replaceFirst(phrase, " ").replace(Regex("""\s{2,}"""), " ").trim()
            }
        }

        // 6. Dates
        val todayRe = Regex("""(?:^|\s)((?:(?:on|by|due)\s+)?(?:today|tonight)\b(?!['’]s))""", RegexOption.IGNORE_CASE)
        val tmrwRe = Regex("""(?:^|\s)((?:(?:on|by|due)\s+)?(?:tomorrow|tmrw)\b(?!['’]s))""", RegexOption.IGNORE_CASE)
        val inDaysRe = Regex("""(?:^|\s)((?:(?:on|by|due)\s+)?in\s+(\d+)\s+days?)\b""", RegexOption.IGNORE_CASE)
        val nextWeekRe = Regex("""(?:^|\s)((?:(?:on|by|due)\s+)?next\s+week)\b""", RegexOption.IGNORE_CASE)
        val nextMonthRe = Regex("""(?:^|\s)((?:(?:on|by|due)\s+)?next\s+month)\b""", RegexOption.IGNORE_CASE)
        val dayMonthRe = Regex("""(?:^|\s)((?:(?:on|by|due)\s+)?(\d{1,2})(?:st|nd|rd|th)?\s+($MONTH_PATTERN))(?=\s|$|[,.!?])""", RegexOption.IGNORE_CASE)
        val monthDayRe = Regex("""(?:^|\s)((?:(?:on|by|due)\s+)?($MONTH_PATTERN)\s+(\d{1,2})(?:st|nd|rd|th)?)(?=\s|$|[,.!?])""", RegexOption.IGNORE_CASE)

        val todayM = todayRe.find(text)
        val tmrwM = tmrwRe.find(text)
        val inDaysM = inDaysRe.find(text)
        val nextWeekM = nextWeekRe.find(text)
        val nextMonthM = nextMonthRe.find(text)
        val dayMonthM = dayMonthRe.find(text)
        val monthDayM = monthDayRe.find(text)

        when {
            todayM != null -> {
                targetDate = today
                hasExplicitDate = true
                text = text.replaceFirst(todayM.groupValues[1], " ").trim()
            }
            tmrwM != null -> {
                targetDate = today.plusDays(1)
                hasExplicitDate = true
                text = text.replaceFirst(tmrwM.groupValues[1], " ").trim()
            }
            inDaysM != null -> {
                val days = inDaysM.groupValues[2].toLongOrNull() ?: 0L
                targetDate = today.plusDays(days)
                hasExplicitDate = true
                text = text.replaceFirst(inDaysM.groupValues[1], " ").trim()
            }
            nextWeekM != null -> {
                var diff = (DayOfWeek.MONDAY.value - today.dayOfWeek.value + 7) % 7
                if (diff == 0) diff = 7
                targetDate = today.plusDays(diff.toLong())
                hasExplicitDate = true
                text = text.replaceFirst(nextWeekM.groupValues[1], " ").trim()
            }
            nextMonthM != null -> {
                targetDate = today.plusMonths(1)
                hasExplicitDate = true
                text = text.replaceFirst(nextMonthM.groupValues[1], " ").trim()
            }
            dayMonthM != null || monthDayM != null -> {
                val phrase = dayMonthM?.groupValues?.get(1) ?: monthDayM!!.groupValues[1]
                val day = (dayMonthM?.groupValues?.get(2) ?: monthDayM!!.groupValues[3]).toIntOrNull()
                val mToken = (dayMonthM?.groupValues?.get(3) ?: monthDayM!!.groupValues[2]).lowercase(Locale.ROOT)
                val month = MONTH_MAP[mToken]
                if (month != null && day != null && day in 1..31) {
                    var candidate = runCatching { LocalDate.of(today.year, month, day) }.getOrNull()
                    if (candidate != null) {
                        if (candidate.isBefore(today)) {
                            candidate = runCatching { LocalDate.of(today.year + 1, month, day) }.getOrNull() ?: candidate
                        }
                        targetDate = candidate
                        hasExplicitDate = true
                        text = text.replaceFirst(phrase, " ").trim()
                    }
                }
            }
            else -> {
                val weekdays = listOf(
                    DayOfWeek.SUNDAY to "sunday|sun",
                    DayOfWeek.MONDAY to "monday|mon",
                    DayOfWeek.TUESDAY to "tuesday|tues|tue",
                    DayOfWeek.WEDNESDAY to "wednesday|wed",
                    DayOfWeek.THURSDAY to "thursday|thurs|thur|thu",
                    DayOfWeek.FRIDAY to "friday|fri",
                    DayOfWeek.SATURDAY to "saturday|sat"
                )
                for ((dow, pat) in weekdays) {
                    val re = Regex("""(?:(?:^|\s)((?:next|this|on|by|due)\s*:?\s+(?:$pat))(?=\s|$|[,.!?])|^\s*($pat)\s*$)""", RegexOption.IGNORE_CASE)
                    val m = re.find(text)
                    if (m != null) {
                        val phrase = m.groupValues[1].ifEmpty { m.groupValues[2] }
                        var diff = dow.value - today.dayOfWeek.value
                        if (diff <= 0) diff += 7
                        targetDate = today.plusDays(diff.toLong())
                        hasExplicitDate = true
                        text = text.replaceFirst(phrase, " ").trim()
                        break
                    }
                }
            }
        }

        if (hasExplicitDate || dueTime != null) {
            text = text.replace(Regex("""(?:\s+\b(?:on|by|at|due))+\s*$""", RegexOption.IGNORE_CASE), "")
        }

        val cleanTitle = text
            .trim('-', '–', '—', ':', ',', ' ')
            .replace(Regex("""\s{2,}"""), " ")
            .ifBlank { original }

        return ParsedTaskInput(
            title = cleanTitle,
            dueDate = targetDate.toString(),
            dueTime = dueTime,
            priority = priority,
            category = category,
            tags = tags.distinct(),
            estimatedMinutes = estimatedMinutes ?: 25,
            recurring = recurring
        )
    }
}
