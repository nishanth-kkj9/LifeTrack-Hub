package com.aistudio.lifetrackhub.domain

import androidx.annotation.Keep
import kotlinx.serialization.Serializable

@Keep
@Serializable
data class Subtask(
    val id: String = "",
    val title: String = "",
    val completed: Boolean = false,
    val estimatedMinutes: Int? = null
)

@Keep
@Serializable
data class TaskItem(
    val id: String = "",
    val title: String = "",
    val description: String = "",
    val category: String = "personal", // study, work, personal, finance, health, project, other
    val priority: String = "medium",   // urgent, high, medium, low
    val dueDate: String = "",          // YYYY-MM-DD
    val dueTime: String? = null,       // HH:mm
    val completed: Boolean = false,
    val completedAt: Long? = null,
    val subtasks: List<Subtask> = emptyList(),
    val createdAt: Long = 0L,
    val tags: List<String> = emptyList(),
    val estimatedMinutes: Int? = null,
    val actualMinutes: Int? = null,
    val starred: Boolean = false,
    val recurring: String = "none",    // none, daily, weekdays, weekly, monthly
    val status: String = "todo",       // todo, in_progress, in_review, done
    val notes: String = "",
    val updatedAt: Long = 0L,
    val deletedAt: Long? = null
) {
    val active: Boolean get() = deletedAt == null
}

@Keep
@Serializable
data class TransactionItem(
    val id: String = "",
    val title: String = "",
    val amount: Double = 0.0,
    val type: String = "expense",      // income, expense
    val category: String = "Other",
    val date: String = "",             // YYYY-MM-DD
    val paymentMethod: String = "UPI",
    val notes: String = "",
    val createdAt: Long = 0L,
    val updatedAt: Long = 0L,
    val deletedAt: Long? = null
) {
    val active: Boolean get() = deletedAt == null
}

@Keep
@Serializable
data class RecurringTransactionItem(
    val id: String = "",
    val title: String = "",
    val amount: Double = 0.0,
    val type: String = "expense",
    val category: String = "Subscriptions",
    val paymentMethod: String = "Card",
    val frequency: String = "monthly", // weekly, monthly
    val dayOfMonth: Int? = 1,
    val startDate: String = "",
    val endDate: String? = null,
    val lastGeneratedOn: String? = null,
    val createdAt: Long = 0L,
    val updatedAt: Long = 0L,
    val deletedAt: Long? = null
) {
    val active: Boolean get() = deletedAt == null
}

@Keep
@Serializable
data class BudgetSettings(
    val monthlyBudget: Double = 8000.0,
    val savingsGoal: Double = 2000.0,
    val categoryBudgets: Map<String, Double> = emptyMap(),
    val rollover: Boolean = true
)

/** Unused legacy data kept to preserve saved Room, Firestore, and backup compatibility. */
@Keep
@Serializable
data class ExamTopic(
    val id: String = "",
    val title: String = "",
    val completed: Boolean = false
)

/** Unused legacy data kept to preserve saved Room, Firestore, and backup compatibility. */
@Keep
@Serializable
data class ExamReminder(
    val id: String = "",
    val subject: String = "",
    val courseCode: String = "",
    val examDate: String = "",         // YYYY-MM-DD
    val examTime: String = "09:00",    // HH:mm
    val roomOrVenue: String = "",
    val targetScore: String = "",
    val status: String = "not_started", // not_started, studying, reviewing, ready
    val topics: List<ExamTopic> = emptyList(),
    val studyGuide: String = "",
    val createdAt: Long = 0L,
    val updatedAt: Long = 0L,
    val deletedAt: Long? = null
) {
    val active: Boolean get() = deletedAt == null
}

@Keep
@Serializable
data class VacationPeriod(
    val id: String = "",
    val startDate: String = "",
    val endDate: String = "",
    val reason: String = ""
)

@Keep
@Serializable
data class HabitItem(
    val id: String = "",
    val name: String = "",
    val category: String = "Personal",
    val targetDaysPerWeek: Int = 7,
    val completedDates: List<String> = emptyList(),
    val streak: Int = 0,
    val bestStreak: Int = 0,
    val createdAt: Long = 0L,
    val scheduleType: String = "daily", // daily, weekly_target, custom_days
    val customDays: List<Int> = emptyList(), // 0=Sun..6=Sat
    val vacationPeriods: List<VacationPeriod> = emptyList(),
    val notes: Map<String, String> = emptyMap(),
    val reminderTime: String? = null,
    val habitScore: Int = 0,
    val habitHealth: String = "Building",
    val updatedAt: Long = 0L,
    val deletedAt: Long? = null
) {
    val active: Boolean get() = deletedAt == null
}

@Keep
@Serializable
data class DailyLifeMetric(
    val id: String = "",
    val date: String = "", // YYYY-MM-DD
    val sleepHours: Double? = null,
    val sleepQuality: Int? = null,
    val energyLevel: Int? = null,
    val moodLevel: Int? = null,
    val stressLevel: Int? = null,
    val waterLitres: Double? = null,
    val stepsCount: Int? = null,
    val focusHours: Double? = null,
    val screenTimeHours: Double? = null,
    val workoutDone: Boolean? = null,
    val journalNotes: String = "",
    val updatedAt: Long = 0L,
    val deletedAt: Long? = null
) {
    val active: Boolean get() = deletedAt == null
}

@Keep
@Serializable
data class QuickNote(
    val id: String = "",
    val title: String = "",
    val content: String = "",
    val category: String = "General",
    val pinned: Boolean = false,
    val archived: Boolean = false,
    val createdAt: Long = 0L,
    val contentUpdatedAt: Long = 0L,
    val updatedAt: Long = 0L,
    val deletedAt: Long? = null
) {
    val active: Boolean get() = deletedAt == null
}

/** Unused legacy data kept to preserve saved Room, Firestore, and backup compatibility. */
@Keep
@Serializable
data class VtuSubjectRecord(
    val id: String = "",
    val code: String = "",
    val name: String = "",
    val credits: Double = 3.0,
    val cieMarks: Int? = null,
    val seeMarks: Int? = null,
    val gradePoint: Int? = null,
    val gradeLetter: String? = null,
    val attendedClasses: Int = 0,
    val totalClasses: Int = 0
)

/** Unused legacy data kept to preserve saved Room, Firestore, and backup compatibility. */
@Keep
@Serializable
data class VtuSemesterData(
    val semesterNumber: Int = 1,
    val scheme: String = "2022",
    val branch: String = "Computer Science & Engg (CSE)",
    val subjects: List<VtuSubjectRecord> = emptyList(),
    val sgpa: Double? = null,
    val totalCredits: Double? = null
)

/** Unused legacy data kept to preserve saved Room, Firestore, and backup compatibility. */
@Keep
@Serializable
data class VtuProfile(
    val usn: String = "",
    val studentName: String = "",
    val fatherName: String = "",
    val collegeCode: String = "",
    val collegeName: String = "",
    val branchCode: String = "",
    val scheme: String = "2022",
    val currentSemester: Int = 3,
    val branch: String = "Computer Science & Engg (CSE)",
    val admissionYear: Int = 2024,
    val batch: String = "2024 - 2028",
    val semesters: List<VtuSemesterData> = emptyList(),
    val targetCgpa: Double = 8.5,
    val attendanceThreshold: Int = 85, // 85 or 75
    val lastSyncedAt: Long? = null,
    val activeBacklogs: Int = 0,
    val rankInClass: Int? = null
)

@Keep
@Serializable
data class UserAppData(
    val tasks: List<TaskItem> = emptyList(),
    val transactions: List<TransactionItem> = emptyList(),
    val recurringTransactions: List<RecurringTransactionItem> = emptyList(),
    val budget: BudgetSettings = BudgetSettings(),
    /** Unused legacy data kept to preserve saved Room, Firestore, and backup compatibility. */
    val exams: List<ExamReminder> = emptyList(),
    val habits: List<HabitItem> = emptyList(),
    val notes: List<QuickNote> = emptyList(),
    val dailyMetrics: List<DailyLifeMetric> = emptyList(),
    /** Unused legacy data kept to preserve saved Room, Firestore, and backup compatibility. */
    val vtuProfile: VtuProfile = VtuProfile(),
    val masterPlan: String = "",
    val lastUpdated: Long = 0L,
    val version: Int = 1
)

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}
